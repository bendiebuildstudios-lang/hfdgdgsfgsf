package uk.bendiebuildstudios.partygames;

import java.util.Arrays;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Explicit silent, local 3D shop viewer. Calls the actual scenery geometry
 * producer without activating a theme, launching a ride or buying an item. */
final class RideShop3DPreviewScreen extends Screen {
    private static final int BG=0xff080d19,WHITE=0xffedf5ff,MUTED=0xff9db2cc,BLUE=0xff48c8ff;
    private static final long SAMPLE_DURATION=180_000L;
    private final Screen parent;
    private final List<RideScenery> choices;
    private int index;
    private boolean detailed;
    private long started=System.nanoTime(),cachedFrame=-1;
    private RideScenery cachedTheme;
    private RideShopProjection.Canvas cached;
    private boolean cachedDetailed;
    RideShop3DPreviewScreen(Screen parent,RideShop.Product product){
        super(Component.literal("3D scenery preview"));this.parent=parent;
        choices=product.baseTheme()!=null?List.of(product.baseTheme()):Arrays.stream(RideScenery.values()).filter(t->!RideShop.requiresPurchase(t)&&!t.collectionOnly()).toList();
        if(!choices.isEmpty())detailed=!theme().supportsDimension(RideScenery.Dimension.THREE_D);
    }
    static boolean available(RideShop.Product p){return p!=null&&(p.category()==RideShop.Category.ENVIRONMENT||p.category()==RideShop.Category.SONG&&p.baseTheme()!=null);}
    static void open(Screen parent,RideShop.Product p){if(available(p)&&!PartyRhythmRide.active())Minecraft.getInstance().gui.setScreen(new RideShop3DPreviewScreen(parent,p));}
    private RideScenery theme(){return choices.isEmpty()?RideScenery.IMMERSIVE:choices.get(index);}
    private void reset(){started=System.nanoTime();cached=null;cachedFrame=-1;}
    private void next(int direction){index=Math.floorMod(index+direction,Math.max(1,choices.size()));detailed=!theme().supportsDimension(RideScenery.Dimension.THREE_D);reset();clearWidgets();init();}
    @Override protected void init(){
        int y=height-26,w=Math.max(34,Math.min(100,(width-18)/3)),x=(width-3*w-8)/2;
        addRenderableWidget(Button.builder(Component.literal("BACK TO SHOP"),b->onClose()).bounds(x,y,w,21).build());
        addRenderableWidget(Button.builder(Component.literal("RESTART"),b->reset()).bounds(x+w+4,y,w,21).build());
        var toggle=Button.builder(Component.literal(detailed?"3D EXTREME":"STANDARD 3D"),b->{detailed=!detailed;reset();clearWidgets();init();}).bounds(x+2*(w+4),y,w,21).build();
        toggle.active=theme().supportsDimension(RideScenery.Dimension.THREE_D)&&theme().supportsDimension(RideScenery.Dimension.EXTREME_3D)&&!theme().collectionOnly()&&!theme().premium();addRenderableWidget(toggle);
        if(choices.size()>1){addRenderableWidget(Button.builder(Component.literal("‹"),b->next(-1)).bounds(8,8,22,19).build());addRenderableWidget(Button.builder(Component.literal("›"),b->next(1)).bounds(width-30,8,22,19).build());}
    }
    private RideShopProjection.Canvas scene(int pw,int ph,long now){
        int rw=Math.min(160,Math.max(48,pw/2)),rh=Math.min(96,Math.max(28,Math.round(rw*(ph/(float)Math.max(1,pw)))));
        long frame=(Math.max(0,now)/85)*85;var theme=theme();
        if(cached!=null&&cached.w==rw&&cached.h==rh&&cachedTheme==theme&&cachedFrame==frame&&cachedDetailed==detailed)return cached;
        var canvas=new RideShopProjection.Canvas(rw,rh,BG,91,.49);
        long t=frame%SAMPLE_DURATION;
        RideScenery3D.Boxes sink=canvas::box;
        if(detailed)RideScenery3D.drawExtreme(theme,sink,t,.35,SAMPLE_DURATION);else RideScenery3D.draw(theme,sink,t,.35,SAMPLE_DURATION);
        // Representative rail and note silhouettes are preview-only geometry.
        // These use the same lane centers, block size and rail positions as the ride.
        float phase=(float)(Math.max(0,t)%160/160.0*1.35);
        for(int j=0;j<26;j++){float z=-2+j*1.35f-phase;canvas.box(-1.3f,-1.60f,z,2.6f,.11f,.25f,0xff45424d);}
        for(float x:new float[]{-.62f,.54f})canvas.box(x,-1.49f,-2.2f,.09f,.10f,33.6f,0xffb0a6b6);
        for(int j=0;j<6;j++){
            float z=3.2f+j*4.7f-(float)(t%1350/1350.0*4.7);if(z<2.4f)continue;int lane=j%2;
            float size=RideNoteVisual.CLASSIC_SIZE,x=RideNoteVisual.center(lane)-size*.5f,y=RideNoteVisual.CLASSIC_Y-size*.5f;
            canvas.box(x,y,z,size,size,.62f,lane==0?0xffff355b:0xff31b8ff);
        }
        cached=canvas;cachedFrame=frame;cachedTheme=theme;cachedDetailed=detailed;return canvas;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,BG);g.centeredText(font,Component.literal(theme().title+" • 3D PREVIEW"),width/2,10,WHITE);
        g.centeredText(font,Component.literal("Silent sample • no purchase or theme change"),width/2,24,MUTED);
        int x=8,y=39,w=Math.max(1,width-16),h=Math.max(1,height-72);
        long elapsed=Math.max(0,(System.nanoTime()-started)/1_000_000L);
        scene(w,h,elapsed).paint((a,b,c,d,col)->RideShop.rect(g,a,b,c,d,col),x,y,w,h);
        g.fill(x,y,x+w,y+1,BLUE);g.fill(x,y+h-1,x+w,y+h,BLUE);
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(choices.size()>1&&sy!=0){next(sy>0?-1:1);return true;}return super.mouseScrolled(mx,my,sx,sy);}
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}

    // Low-res reusable model thumbnails, separate from the scene viewer. All
    // product colors are taken from the real selected block, never equipped.
    private record BlockKey(int w,int h,int red,int blue,long pose,String style){}
    private static final Map<BlockKey,RideShopProjection.Canvas> BLOCKS=new LinkedHashMap<>(32,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<BlockKey,RideShopProjection.Canvas> e){return size()>32;}
    };
    static void blocks(GuiGraphicsExtractor g,RideShop.Product p,int x,int y,int w,int h,long time){
        int rw=Math.min(88,Math.max(16,w)),rh=Math.min(64,Math.max(12,h));
        long phase=Math.floorMod(time/75,84);BlockKey key=new BlockKey(rw,rh,p.red(),p.blue(),phase,p.id());
        var canvas=BLOCKS.computeIfAbsent(key,RideShop3DPreviewScreen::blockCanvas);
        canvas.paint((a,b,c,d,col)->RideShop.rect(g,a,b,c,d,col),x,y,w,h);
    }
    private static RideShopProjection.Canvas blockCanvas(BlockKey key){
        var canvas=new RideShopProjection.Canvas(key.w(),key.h(),0xff0a1328,62,.50);
        double yaw=key.pose()*Math.PI*2/84+.42,pitch=-.24;
        double z=Math.max(3.0,2.55*key.w()/Math.max(1.0,key.h()));
        double separation=z*Math.tan(Math.toRadians(31))*.52;
        for(int lane=0;lane<2;lane++){
            double tx=lane==0?-separation:separation,angle=yaw+(lane==0?0:.19),s=1.32,depth=1.45,half=s/2;
            int color=lane==0?key.red():key.blue();
            if(key.style().equals(RideBubbleTargets.ID)){
                RideBubbleTargets.draw3D((x,y,zz,bw,bh,bd,c)->canvas.modelBox(x,y,zz,bw,bh,bd,c,angle,pitch,tx,0,z),(float)-half,(float)-half,(float)(-depth/2),(float)s,(float)s,(float)depth,color);
                continue;
            }
            if(RideCreativeTargets.supports(key.style())){
                RideCreativeTargets.draw3D((x,y,zz,bw,bh,bd,c)->canvas.modelBox(x,y,zz,bw,bh,bd,c,angle,pitch,tx,0,z),key.style(),(float)-half,(float)-half,(float)(-depth/2),(float)s,(float)s,(float)depth,color);
                continue;
            }
            // Solid cuboid with the original hit-block front rim, shown from
            // different angles rather than painted as a colored flat square.
            canvas.modelBox(-half,-half,-depth/2,s,s,depth,color,angle,pitch,tx,0,z);
            double rim=.075,front=-depth/2-.013;
            canvas.modelBox(-half,-half,front,s,rim,.012,0xff303044,angle,pitch,tx,0,z);
            canvas.modelBox(-half,half-rim,front,s,rim,.012,0xffe6edff,angle,pitch,tx,0,z);
            canvas.modelBox(-half,-half,front,rim,s,.012,0xffb9c8ec,angle,pitch,tx,0,z);
            canvas.modelBox(half-rim,-half,front,rim,s,.012,0xffb9c8ec,angle,pitch,tx,0,z);
        }
        return canvas;
    }
}
