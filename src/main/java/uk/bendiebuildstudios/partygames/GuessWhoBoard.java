package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.math.Axis;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;

public final class GuessWhoBoard {
    record Anchor(String dimension,double x,double y,double z,int rotation){}
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-guesswho-board.json");
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final int FULL_BRIGHT=15728880;
    private static Anchor saved,preview;
    private static boolean loaded;
    private static String previewTheme="disney";
    private static long previewUntil;
    private static Object previewWorld;
    private static List<GuessWhoThemes.Head> cached=List.of();
    private static List<ItemStack> models=List.of();
    private GuessWhoBoard(){}
    static String dimension(){var c=Minecraft.getInstance();return c.level==null?"":PartyNightShowSetup.scope();}
    static JsonObject encode(Anchor a){var q=new JsonObject();q.addProperty("dimension",a.dimension());q.addProperty("x",a.x());q.addProperty("y",a.y());q.addProperty("z",a.z());q.addProperty("rotation",a.rotation());return q;}
    static Anchor decode(JsonObject q){
        String d=q.get("dimension").getAsString();double x=q.get("x").getAsDouble(),y=q.get("y").getAsDouble(),z=q.get("z").getAsDouble();int rot=q.get("rotation").getAsInt();
        if(d.isBlank()||d.length()>512||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(x)>29_999_980||Math.abs(z)>29_999_980||Math.abs(y)>2048||rot<0||rot>3)throw new IllegalArgumentException("Invalid board anchor");
        return new Anchor(d,x,y,z,rot);
    }
    static Anchor saved(){
        if(!loaded){loaded=true;try{if(Files.isRegularFile(FILE))saved=decode(JsonParser.parseString(Files.readString(FILE)).getAsJsonObject());}catch(Exception ignored){}}
        return saved!=null&&saved.dimension().equals(dimension())?saved:null;
    }
    private static int feedback(FabricClientCommandSource c,String s,boolean ok){c.sendFeedback(Component.literal((ok?"§a":"§c")+s));return ok?1:0;}
    private static int set(FabricClientCommandSource src){
        var c=Minecraft.getInstance();
        if(PartyGuessWho.active())return feedback(src,"Finish the match before moving the board.",false);
        if(c.player==null||!(c.hitResult instanceof BlockHitResult hit)||hit.getDirection()!=Direction.UP)return feedback(src,"Aim at the floor at the centre of the future wall.",false);
        var p=hit.getBlockPos();int rotation=Math.floorMod(Math.round((180f-c.player.getYRot())/90f),4);
        var a=new Anchor(dimension(),p.getX()+.5,hit.getLocation().y,p.getZ()+.5,rotation);
        try{Files.createDirectories(FILE.getParent());var tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,encode(a).toString());try{Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}saved=a;loaded=true;}
        catch(Exception ex){return feedback(src,"Could not save board.",false);}
        preview=a;previewWorld=c.level;previewTheme="disney";previewUntil=System.currentTimeMillis()+60_000;
        return feedback(src,"Saved Guess Who wall. Stand in front; /amap guesswho preview <theme> or /guesswho start disney.",true);
    }
    private static int preview(String theme,FabricClientCommandSource src){
        if(PartyGuessWho.active())return feedback(src,"Finish the match first.",false);
        var a=saved();if(a==null||GuessWhoThemes.get(theme).size()!=24)return feedback(src,"Set the board first and choose a complete theme.",false);
        preview=a;previewTheme=GuessWhoThemes.key(theme);previewWorld=Minecraft.getInstance().level;previewUntil=System.currentTimeMillis()+60_000;
        return feedback(src,"Previewing "+theme+" for one minute. No world blocks changed.",true);
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){return ClientCommands.literal("guesswho")
        .executes(c->feedback(c.getSource(),"Aim at floor centre: /amap guesswho set • preview <theme> • preview stop. Play /guesswho.",true))
        .then(ClientCommands.literal("set").executes(c->set(c.getSource())))
        .then(ClientCommands.literal("preview").then(ClientCommands.literal("stop").executes(c->{preview=null;return 1;})).then(ClientCommands.argument("theme",StringArgumentType.word()).executes(c->preview(StringArgumentType.getString(c,"theme"),c.getSource()))));}
    private static Anchor current(){
        if(PartyGuessWho.hasMatch())return PartyGuessWho.anchor();
        if(preview!=null&&(previewWorld!=Minecraft.getInstance().level||System.currentTimeMillis()>previewUntil))preview=null;
        return preview;
    }
    public static boolean visible(){return current()!=null;}
    static boolean near(){var c=Minecraft.getInstance();var a=current();return c.player!=null&&a!=null&&a.dimension().equals(dimension())&&c.player.distanceToSqr(a.x(),a.y()+2,a.z())<=100;}
    private static float cx(int i){return (i%6-2.5f)*.94f;}
    private static float cy(int i){return 3.18f-i/6*.79f;}
    private static double localX(Anchor a,double x,double z){double r=Math.toRadians(a.rotation()*90.0);return Math.cos(r)*x-Math.sin(r)*z;}
    private static double localZ(Anchor a,double x,double z){double r=Math.toRadians(a.rotation()*90.0);return Math.sin(r)*x+Math.cos(r)*z;}
    static int hit(){
        var c=Minecraft.getInstance();var a=current();if(c.player==null||a==null)return -1;
        var eye=c.player.getEyePosition(1f);var d=c.player.getLookAngle();
        double ex=localX(a,eye.x-a.x(),eye.z-a.z()),ez=localZ(a,eye.x-a.x(),eye.z-a.z()),dx=localX(a,d.x,d.z),dz=localZ(a,d.x,d.z);
        if(ez<.3||dz>=-1e-6)return -1;
        double t=(.40-ez)/dz;if(t<0||t>6.5)return -1;
        double x=ex+dx*t,y=eye.y-a.y()+d.y*t;
        for(int i=0;i<24;i++)if(Math.abs(x-cx(i))<=.43&&Math.abs(y-cy(i))<=.36)return i;
        if(Math.abs(x-3.43)<.48&&Math.abs(y-2.8)<.32)return 24;
        if(Math.abs(x-3.43)<.48&&Math.abs(y-1.95)<.32)return 25;
        return -1;
    }
    private static void label(LevelRenderContext ctx,PoseStack stack,String text,float x,float y,float z,float max,int color){
        var font=Minecraft.getInstance().font;float size=Math.min(.025f,max/Math.max(1,font.width(text)));
        stack.pushPose();try{stack.translate(x,y,z);stack.scale(size,-size,size);
            ctx.submitNodeCollector().submitText(stack,-font.width(text)/2f,0,Component.literal(text).getVisualOrderText(),true,net.minecraft.client.gui.Font.DisplayMode.NORMAL,FULL_BRIGHT,color,0x36000000,0);
        }finally{stack.popPose();}
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        var a=current();var c=Minecraft.getInstance();
        if(a==null||c.player==null||c.level==null||!a.dimension().equals(dimension())||c.player.distanceToSqr(a.x(),a.y(),a.z())>4096)return;
        boolean live=PartyGuessWho.hasMatch();var heads=live?PartyGuessWho.heads():GuessWhoThemes.get(previewTheme);if(heads.size()!=24)return;
        if(!heads.equals(cached)){cached=List.copyOf(heads);var m=new ArrayList<ItemStack>();for(var h:heads)m.add(h.stack().isBlank()?ItemStack.EMPTY:HeldModel.decode(h.stack(),""));models=List.copyOf(m);}
        int mask=live?PartyGuessWho.mask():0,secret=live?PartyGuessWho.secret():-1;
        String displayTheme=live?PartyGuessWho.theme():previewTheme;
        var skins=new ArrayList<Identifier>();
        for(var h:heads)skins.add(displayTheme.equals("youtuber")&&h.stack().isBlank()?BendieSavedHeads.texture(h.name().replace(" ","")):null);
        stack.pushPose();try{
            stack.translate(a.x(),a.y(),a.z());stack.mulPose(Axis.YP.rotationDegrees(a.rotation()*90f));
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(WHITE),(p,out)->{
                box(out,p,-4.15f,0,-.18f,4.15f,4.10f,.0f,0xffedecef);
                box(out,p,-3.03f,.34f,.01f,3.03f,3.72f,.09f,0xff8d2638);
                box(out,p,-3.03f,3.68f,.04f,3.03f,3.78f,.16f,0xffffd275);
                box(out,p,-4.1f,0,.00f,-3.02f,.72f,.78f,0xffddd6ca);
                box(out,p,-4.03f,.72f,.01f,-3.11f,.85f,.82f,0xffdfbf63);
                for(int i=0;i<24;i++){
                    float x=cx(i),y=cy(i);boolean crossed=(mask&(1<<i))!=0;
                    box(out,p,x-.44f,y-.35f,.10f,x+.44f,y+.34f,.15f,crossed?0xff37262f:0xffad394a);
                    box(out,p,x-.34f,y-.26f,.14f,x+.34f,y-.20f,.48f,0xffe1dbd2);
                    if(crossed){
                        box(out,p,x-.23f,y-.23f,.15f,x+.23f,y+.23f,.19f,0xff4d3941);
                        for(int n=0;n<9;n++){float d=-.20f+n*.045f;box(out,p,x+d,y+d,.21f,x+d+.045f,y+d+.045f,.25f,0xfff06b78);box(out,p,x+d,y-d,.21f,x+d+.045f,y-d+.045f,.25f,0xfff06b78);}
                    }else if(models.get(i).isEmpty()&&skins.get(i)==null)head(out,p,heads.get(i),x,y+.035f,.30f,displayTheme);
                }
                box(out,p,2.95f,2.48f,.15f,3.91f,3.12f,.38f,0xffb08435);
                box(out,p,2.99f,2.53f,.37f,3.87f,3.07f,.40f,0xffeac15d);
                box(out,p,2.95f,1.63f,.15f,3.91f,2.27f,.38f,0xff35556e);
                box(out,p,2.99f,1.68f,.37f,3.87f,2.22f,.40f,0xff5aa5b3);
                if(secret>=0&&models.get(secret).isEmpty()&&skins.get(secret)==null)head(out,p,heads.get(secret),-3.57f,1.15f,.45f,displayTheme);
            });
            for(int i=0;i<24;i++){
                if((mask&(1<<i))==0){if(!models.get(i).isEmpty())item(ctx,stack,models.get(i),cx(i),cy(i)+.04f,.38f,.67f);else if(skins.get(i)!=null)skin(ctx,stack,skins.get(i),cx(i),cy(i)+.04f,.34f); }
                label(ctx,stack,heads.get(i).name()+(displayTheme.equals("youtuber")&&models.get(i).isEmpty()&&skins.get(i)==null?" *":""),cx(i),cy(i)-.30f,.50f,.79f,(mask&(1<<i))==0?0xffffffff:0xffa09a9d);
            }
            if(secret>=0){if(!models.get(secret).isEmpty())item(ctx,stack,models.get(secret),-3.57f,1.15f,.48f,.85f);else if(skins.get(secret)!=null)skin(ctx,stack,skins.get(secret),-3.57f,1.15f,.45f);label(ctx,stack,heads.get(secret).name(),-3.57f,.94f,.90f,.98f,0xffffe390);}
            label(ctx,stack,"YOUR SECRET",-3.57f,1.65f,.50f,1.05f,0xffffe390);
            if(displayTheme.equals("youtuber"))label(ctx,stack,"* Original placeholder (no saved skin)",0,.18f,.18f,5.6f,0xff34303a);
            label(ctx,stack,"END TURN",3.43f,2.88f,.46f,.84f,0xff171620);
            label(ctx,stack,"PRIVATE CHAT",3.43f,2.03f,.46f,.84f,0xff10202a);
            label(ctx,stack,"GUESS WHO • "+(live?PartyGuessWho.caption():previewTheme.toUpperCase(Locale.ROOT)),0,4.01f,.18f,5.8f,0xff23212a);
        }finally{stack.popPose();}
    }
    private static void item(LevelRenderContext ctx,PoseStack stack,ItemStack item,float x,float y,float z,float scale){
        var c=Minecraft.getInstance();var model=new ItemStackRenderState();
        c.getItemModelResolver().updateForTopItem(model,item,ItemDisplayContext.FIXED,c.level,null,0);
        stack.pushPose();try{stack.translate(x,y,z);stack.scale(scale,scale,scale);model.submit(stack,ctx.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);}finally{stack.popPose();}
    }
    /** A saved Minecraft skin atlas becomes a real 3D skull with base and outer layer; cache only. */
    private static void skin(LevelRenderContext ctx,PoseStack stack,Identifier id,float x,float y,float z){
        stack.pushPose();try{stack.translate(x,y,z);
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(id),(p,out)->{
                skull(out,p,.225f,0);skull(out,p,.238f,32);
            });
        }finally{stack.popPose();}
    }
    private static void skull(VertexConsumer out,PoseStack.Pose p,float r,int u){
        atlas(out,p,-r,-r,r,r,-r,r,r,r,r,-r,r,r,0,0,1,u+8,8,u+16,16);
        atlas(out,p,r,-r,-r,-r,-r,-r,-r,r,-r,r,r,-r,0,0,-1,u+24,8,u+32,16);
        atlas(out,p,-r,-r,-r,-r,-r,r,-r,r,r,-r,r,-r,-1,0,0,u,8,u+8,16);
        atlas(out,p,r,-r,r,r,-r,-r,r,r,-r,r,r,r,1,0,0,u+16,8,u+24,16);
        atlas(out,p,-r,r,r,r,r,r,r,r,-r,-r,r,-r,0,1,0,u+8,0,u+16,8);
        atlas(out,p,-r,-r,-r,r,-r,-r,r,-r,r,-r,-r,r,0,-1,0,u+16,0,u+24,8);
    }
    /** Local model coordinate helper; all shapes fit the same individual gallery cell. */
    private static void part(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float a,float b,float c,float d,float e,float f,int color){
        box(out,p,x+a,y+b,z+c,x+d,y+e,z+f,0xff000000|color);
    }
    private static void round(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float r,float h,int color){
        part(o,p,x,y,z,-r*.70f,-h,-r*.70f,r*.70f,h,r*.70f,color);
        part(o,p,x,y,z,-r,-h*.65f,-r*.68f,r,h*.65f,r*.68f,color);
        part(o,p,x,y,z,-r*.68f,-h*.65f,-r,r*.68f,h*.65f,r,color);
    }
    private static void head(VertexConsumer o,PoseStack.Pose p,GuessWhoThemes.Head h,float x,float y,float z,String theme){
        int c=h.color(),a=h.accent(),v=h.variant(),dark=0x282736;
        if(theme.equals("food")){
            switch(v){
                case 0->{round(o,p,x,y,z,.22f,.21f,0xd73545);part(o,p,x,y,z,-.025f,.18f,-.025f,.025f,.30f,.025f,0x704c30);part(o,p,x,y,z,.01f,.23f,-.035f,.15f,.27f,.045f,0x57963d);}
                case 1->{for(int i=0;i<5;i++){float dx=-.20f+i*.088f,dy=(i==0||i==4)?.05f:i==2?-.11f:-.07f;part(o,p,x+dx,y+dy,z,-.065f,-.06f,-.075f,.065f,.065f,.075f,0xf2d34d);}part(o,p,x,y,z,-.26f,.055f,-.05f,-.19f,.15f,.05f,0x786038);}
                case 2->{round(o,p,x,y,z,.22f,.21f,0xf39827);part(o,p,x,y,z,-.04f,.18f,-.035f,.04f,.23f,.035f,0x448d3b);}
                case 3->{round(o,p,x,y,z,.20f,.25f,0x3c6342);part(o,p,x,y,z,-.16f,-.18f,.14f,.16f,.18f,.20f,0xa8c662);round(o,p,x,y-.055f,z+.20f,.095f,.10f,0x865334);}
                case 4->{round(o,p,x,y,z,.23f,.17f,0xe2483d);part(o,p,x,y,z,-.12f,.14f,-.045f,.12f,.19f,.045f,0x4d973d);part(o,p,x,y,z,-.025f,.14f,-.12f,.025f,.19f,.12f,0x4d973d);}
                case 5->{round(o,p,x,y-.11f,z,.24f,.09f,0xe0a347);part(o,p,x,y,z,-.24f,-.07f,-.20f,.24f,.01f,.20f,0x75422a);part(o,p,x,y,z,-.24f,.01f,-.22f,.24f,.04f,.22f,0x84b449);part(o,p,x,y,z,-.23f,.04f,-.20f,.23f,.07f,.20f,0xf0ca43);round(o,p,x,y+.12f,z,.24f,.095f,0xe6ae50);for(int i=0;i<3;i++)part(o,p,x,y,z,-.14f+i*.11f,.205f,-.03f,-.11f+i*.11f,.22f,.025f,0xf3e5b9);}
                case 6->{part(o,p,x,y,z,-.18f,-.23f,-.14f,.18f,.02f,.14f,0xd8473e);for(int i=0;i<5;i++)part(o,p,x-.14f+i*.07f,y,z,-.025f,-.03f,-.05f,.035f,.20f+(i%3)*.03f,.05f,0xf3d256);part(o,p,x,y,z,-.04f,-.14f,.142f,.04f,-.06f,.153f,0xffd45a);}
                case 7->{for(int i=0;i<5;i++){float w=.23f-i*.043f,yy=.20f-i*.085f;part(o,p,x,y,z,-w,yy-.09f,-.07f,w,yy,.09f,i==0?0xa86734:0xffc85a);}for(int i=0;i<3;i++){float dx=(i-1)*.11f,dy=.10f-i*.085f;part(o,p,x+dx,y+dy,z,-.043f,-.043f,.09f,.043f,.043f,.12f,0xd74b45);}}
                case 8->{part(o,p,x,y,z,-.24f,-.16f,-.18f,.24f,.08f,.18f,0xf6eddf);part(o,p,x,y,z,-.25f,-.07f,-.19f,.25f,.02f,.19f,0x314934);part(o,p,x,y,z,-.23f,.08f,-.17f,.23f,.16f,.17f,0xe98569);for(int i=0;i<4;i++)part(o,p,x-.17f+i*.11f,y,z,-.025f,.157f,-.13f,.025f,.17f,.13f,0xf8b8a5);}
                case 9->{for(int i=0;i<8;i++){double t=i*Math.PI/4;round(o,p,x+(float)Math.cos(t)*.14f,y+(float)Math.sin(t)*.14f,z,.092f,.092f,0xc57b45);round(o,p,x+(float)Math.cos(t)*.14f,y+(float)Math.sin(t)*.14f,z+.07f,.084f,.081f,0xf192b5);}part(o,p,x,y,z,-.16f,.16f,.155f,-.10f,.19f,.17f,0xf6dc53);}
                case 10->{part(o,p,x,y,z,-.13f,-.22f,-.14f,.13f,-.045f,.14f,0xd5985d);part(o,p,x,y,z,-.17f,-.08f,-.15f,.17f,.045f,.15f,0xe1ae75);round(o,p,x,y+.095f,z,.20f,.15f,0xf4d6dc);round(o,p,x,y+.23f,z,.06f,.06f,0xd83e55);}
                case 11->{for(int j=0;j<3;j++)for(int i=0;i<3-j;i++)round(o,p,x+(i-(2-j)/2f)*.11f,y+.13f-j*.12f,z+(i%2)*.025f,.081f,.082f,0x9862b9+(j*0x050502));part(o,p,x,y,z,-.026f,.20f,-.03f,.026f,.27f,.03f,0x5d954c);}
                case 12->{round(o,p,x,y,z,.24f,.15f,0xf5da44);part(o,p,x,y,z,-.27f,-.04f,-.06f,-.20f,.04f,.06f,0xf3df6a);part(o,p,x,y,z,.20f,-.04f,-.06f,.27f,.04f,.06f,0xf3df6a);}
                case 13->{for(int i=0;i<5;i++){float w=.14f-i*.024f,yy=.15f-i*.075f;part(o,p,x,y,z,-w,yy-.075f,-w,w,yy,w,0xe9852c);}for(int i=-1;i<=1;i++)part(o,p,x+i*.06f,y,z,-.025f,.12f,-.026f,.025f,.28f,.026f,0x61993d);}
                case 14->{for(int i=0;i<4;i++){float w=.23f-i*.05f,yy=-.19f+i*.095f;part(o,p,x,y,z,-w,yy,-.085f,w,yy+.10f,.105f,i==0?0x589748:0xe75c5d);}for(int i=0;i<3;i++)part(o,p,x+(i-1)*.10f,y,z,-.018f,-.03f,.105f,.018f,.018f,.12f,0x443239);}
                case 15->{for(int i=0;i<5;i++){float w=.15f+Math.min(i,4-i)*.055f,yy=-.19f+i*.085f;part(o,p,x,y,z,-w,yy,-.12f,w,yy+.09f,.12f,0xeac064);}part(o,p,x,y,z,-.18f,.10f,.12f,.18f,.16f,.17f,0x72a847);part(o,p,x,y,z,-.14f,.02f,.12f,.14f,.09f,.15f,0xa96532);}
                case 16->{round(o,p,x,y,z,.23f,.21f,0xc39155);for(int i=0;i<5;i++){float dx=((i*7)%5-2)*.065f,dy=((i*3)%5-2)*.062f;part(o,p,x+dx,y+dy,z,-.03f,-.03f,.19f,.03f,.03f,.22f,0x65402b);}}
                case 17->{part(o,p,x,y,z,-.18f,-.23f,-.09f,.18f,.13f,.09f,0xa56c36);part(o,p,x,y,z,-.22f,.10f,-.09f,.22f,.22f,.09f,0xae7339);part(o,p,x,y,z,-.15f,-.17f,.09f,.15f,.14f,.13f,0xe9ba72);part(o,p,x,y,z,-.04f,.01f,.13f,.04f,.07f,.15f,0xffe481);}
                case 18->{for(int i=0;i<4;i++)round(o,p,x,y-.17f+i*.098f,z,.23f,.047f,0xe0a867);part(o,p,x,y,z,-.15f,.12f,-.15f,.15f,.16f,.15f,0x925331);part(o,p,x,y,z,-.055f,.16f,-.055f,.055f,.21f,.055f,0xffd96c);}
                case 19->{part(o,p,x,y,z,-.055f,-.26f,-.065f,.055f,.08f,.065f,0x72a04e);for(int i=0;i<4;i++)round(o,p,x+(i%2==0?-.11f:.10f),y+.07f+(i/2)*.09f,z+(i%2)*.04f,.12f,.11f,0x4c864c);}
                case 20->{for(int i=0;i<4;i++){float w=.10f+i*.033f,yy=-.22f+i*.10f;part(o,p,x,y,z,-w,yy,-w,w,yy+.10f,w,0xe14b55);}for(int i=0;i<4;i++)part(o,p,x-.13f+i*.087f,y,z,-.035f,.18f,-.065f,.035f,.22f,.065f,0x4b943f);for(int i=0;i<3;i++)part(o,p,x-.10f+i*.10f,y,z,-.012f,.01f,.17f,.012f,.04f,.185f,0xf5d46a);}
                case 21->{for(int i=0;i<4;i++){float w=.045f+i*.033f,yy=-.25f+i*.081f;part(o,p,x,y,z,-w,yy,-w,w,yy+.09f,w,0xc68b48);}round(o,p,x,y+.14f,z,.20f,.18f,0xf1e7d3);part(o,p,x,y,z,-.16f,.075f,.14f,.16f,.12f,.17f,0xffb3c6);}
                case 22->{part(o,p,x,y,z,-.18f,-.24f,-.06f,.18f,.23f,.06f,0x643d2f);for(int i=0;i<3;i++)for(int j=0;j<2;j++)part(o,p,x-.085f+j*.17f,y-.15f+i*.15f,z,-.072f,-.06f,.06f,.072f,.06f,.095f,0x87543a);}
                case 23->{part(o,p,x,y,z,-.18f,-.24f,-.14f,.18f,.09f,.14f,0xece2d4);for(int i=-1;i<=1;i++)part(o,p,x+i*.10f,y,z,-.025f,-.24f,.14f,.025f,.09f,.16f,0xd4433b);for(int i=0;i<5;i++)round(o,p,x+(i%3-1)*.10f,y+.12f+(i/3)*.08f,z+(i%2)*.06f,.075f,.075f,0xffe1a2);}
            }
            return;
        }
        boolean disney=theme.equals("disney");int face=disney&&(v==0||v==1||v==4||v==5||v==6||v==8||v==9||v==10||v==15||v==16)?0xf1c39e:c;
        round(o,p,x,y,z,.21f,.22f,face);
        if(!disney){part(o,p,x,y,z,-.22f,.15f,-.20f,.22f,.24f,.20f,a);if(v%5==0)part(o,p,x,y,z,-.24f,.16f,-.20f,.24f,.22f,.27f,a);}
        else switch(v){
            case 0,1->{part(o,p,x,y,z,-.28f,.13f,-.12f,-.08f,.32f,.11f,0x29262e);part(o,p,x,y,z,.08f,.13f,-.12f,.28f,.32f,.11f,0x29262e);part(o,p,x,y,z,-.23f,.14f,-.19f,.23f,.23f,.10f,0x29262e);if(v==1){part(o,p,x,y,z,-.14f,.22f,.09f,.14f,.31f,.20f,0xec5b8f);part(o,p,x,y,z,-.035f,.21f,.21f,.035f,.30f,.235f,0xfde9ec);}}
            case 2,3->{part(o,p,x,y,z,-.15f,-.16f,.14f,.15f,-.025f,.29f,0xf3ae39);part(o,p,x,y,z,-.19f,.18f,-.19f,.19f,.27f,.12f,v==2?0x5578c7:0xd56ba2);}
            case 4->{part(o,p,x,y,z,-.27f,-.21f,-.09f,-.19f,.18f,.09f,dark);part(o,p,x,y,z,.19f,-.21f,-.09f,.27f,.18f,.09f,dark);part(o,p,x,y,z,-.13f,-.16f,.15f,.13f,-.02f,.26f,0xd99968);part(o,p,x,y,z,-.11f,.20f,-.12f,.11f,.31f,.12f,0x6c9b49);}
            case 5,6->{int hat=v==5?0x8b5936:0xc85343;part(o,p,x,y,z,-.28f,.15f,-.26f,.28f,.21f,.26f,hat);part(o,p,x,y,z,-.16f,.20f,-.16f,.16f,.30f,.16f,hat);if(v==6)part(o,p,x,y,z,.14f,-.21f,-.10f,.22f,.11f,.08f,0x9f4831);}
            case 7->{part(o,p,x,y,z,-.24f,-.20f,-.19f,.24f,-.13f,.19f,0x8c5db4);part(o,p,x,y,z,-.25f,-.14f,-.17f,-.18f,.21f,.20f,0x7ccc67);part(o,p,x,y,z,.18f,-.14f,-.17f,.25f,.21f,.20f,0x7ccc67);part(o,p,x,y,z,-.22f,.17f,-.20f,.22f,.26f,.19f,0x7453a8);}
            case 8,9,10,15->{int hair=v==8?0xf3e6ae:v==9?0x915136:v==10?0xcc443f:0x715035;part(o,p,x,y,z,-.23f,.14f,-.21f,.23f,.24f,.17f,hair);part(o,p,x,y,z,-.23f,-.13f,-.20f,-.16f,.16f,.12f,hair);part(o,p,x,y,z,.16f,-.19f,-.20f,.23f,.16f,.12f,hair);if(v==8||v==9)part(o,p,x,y,z,.16f,-.26f,.10f,.25f,-.05f,.19f,hair);}
            case 11->{for(float i:new float[]{-.12f,.12f})round(o,p,x+i,y+.19f,z+.04f,.10f,.10f,0xaac768);part(o,p,x,y,z,-.16f,-.13f,.15f,.16f,-.09f,.22f,dark);}
            case 12,13->{int ear=v==12?0x537bc0:0x91cb67;part(o,p,x,y,z,-.30f,-.04f,-.12f,-.18f,.22f,.10f,ear);part(o,p,x,y,z,.18f,-.04f,-.12f,.30f,.22f,.10f,ear);if(v==13){part(o,p,x,y,z,-.026f,.19f,-.035f,.026f,.31f,.035f,ear);round(o,p,x,y+.32f,z,.052f,.052f,ear);}}
            case 14->{part(o,p,x,y,z,-.24f,.15f,-.12f,-.14f,.29f,.08f,0xdfc4a0);part(o,p,x,y,z,.14f,.15f,-.12f,.24f,.29f,.08f,0xdfc4a0);part(o,p,x,y,z,-.12f,.20f,-.18f,.12f,.24f,.16f,0x7956a0);}
            case 16->{part(o,p,x,y,z,-.19f,.17f,-.20f,.19f,.24f,.17f,0x322936);part(o,p,x,y,z,-.09f,.20f,-.07f,.09f,.30f,.07f,0xad3a46);}
            case 17->{part(o,p,x,y,z,-.22f,.12f,-.19f,.22f,.23f,.10f,dark);part(o,p,x,y,z,-.25f,.18f,-.10f,-.13f,.32f,.07f,dark);part(o,p,x,y,z,.13f,.18f,-.10f,.25f,.32f,.07f,dark);}
            case 18,19,22->{for(float side:new float[]{-1,1})round(o,p,x+side*.18f,y+.19f,z,.09f,.10f,c);part(o,p,x,y,z,-.115f,-.145f,.14f,.115f,-.04f,.235f,v==19?0xf8ba55:0xf1c395);part(o,p,x,y,z,-.04f,-.055f,.23f,.04f,-.015f,.26f,0x54343a);}
            case 20->{part(o,p,x,y,z,-.14f,.04f,.185f,.14f,.067f,.205f,0x292a31);}
            case 21->{part(o,p,x,y,z,-.22f,.14f,-.09f,-.12f,.31f,.09f,c);part(o,p,x,y,z,.12f,.14f,-.09f,.22f,.31f,.09f,c);part(o,p,x,y,z,-.10f,-.12f,.16f,.10f,-.035f,.25f,0xe493ac);}
            case 23->{part(o,p,x,y,z,-.05f,-.075f,.16f,.05f,.025f,.29f,0xea8b32);for(int j=-1;j<=1;j++)part(o,p,x+j*.05f,y,z,-.015f,.19f,-.02f,.015f,.29f,.02f,0x6b4c3b);}
        }
        for(float side:new float[]{-1,1}){float ex=x+side*.102f;part(o,p,ex,y,z,-.039f,.01f,.19f,.039f,.09f,.207f,v==20?0x292a31:0xf6f0e9);part(o,p,ex,y,z,-.020f,.018f,.207f,.020f,.078f,.225f,dark);}
        if(!disney||v!=2&&v!=3&&v!=20&&v!=23)part(o,p,x,y,z,-.065f,-.12f,.19f,.065f,-.085f,.215f,dark);
        if(!disney&&v%5==1)part(o,p,x,y,z,-.21f,.02f,.225f,.21f,.045f,.24f,dark);
    }
    private static void box(VertexConsumer o,PoseStack.Pose p,float a,float b,float c,float d,float e,float f,int color){
        face(o,p,a,b,f,d,b,f,d,e,f,a,e,f,0,0,1,0,0,1,1,color);
        face(o,p,d,b,c,a,b,c,a,e,c,d,e,c,0,0,-1,0,0,1,1,color);
        face(o,p,a,b,c,a,b,f,a,e,f,a,e,c,-1,0,0,0,0,1,1,color);
        face(o,p,d,b,f,d,b,c,d,e,c,d,e,f,1,0,0,0,0,1,1,color);
        face(o,p,a,e,f,d,e,f,d,e,c,a,e,c,0,1,0,0,0,1,1,color);
        face(o,p,a,b,c,d,b,c,d,b,f,a,b,f,0,-1,0,0,0,1,1,color);
    }
    private static void atlas(VertexConsumer o,PoseStack.Pose p,float x1,float y1,float z1,float x2,float y2,float z2,float x3,float y3,float z3,float x4,float y4,float z4,float nx,float ny,float nz,int u,int v,int u2,int v2){
        face(o,p,x1,y1,z1,x2,y2,z2,x3,y3,z3,x4,y4,z4,nx,ny,nz,u/64f,v/64f,u2/64f,v2/64f,-1);
    }
    private static void face(VertexConsumer o,PoseStack.Pose p,float x1,float y1,float z1,float x2,float y2,float z2,float x3,float y3,float z3,float x4,float y4,float z4,float nx,float ny,float nz,float u,float v,float u2,float v2,int color){
        vertex(o,p,x1,y1,z1,u,v2,nx,ny,nz,color);vertex(o,p,x2,y2,z2,u2,v2,nx,ny,nz,color);
        vertex(o,p,x3,y3,z3,u2,v,nx,ny,nz,color);vertex(o,p,x4,y4,z4,u,v,nx,ny,nz,color);
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int color){
        o.addVertex(p,x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);
    }
}
