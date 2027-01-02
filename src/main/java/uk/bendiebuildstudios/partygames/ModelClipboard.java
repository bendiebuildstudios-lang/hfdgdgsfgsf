package uk.bendiebuildstudios.partygames;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Local model clipboard, limited to the client-visible item model of nearby
 * display entities, frames and armor stands. It never writes entity or inventory data. */
public final class ModelClipboard {
    private static final double REACH=6.0, NEARBY_REACH=12.0;
    private static final int NEARBY_MAX=5;
    private enum Slot {AUTO,HEAD,MAIN,OFF}
    private record Entry(Object world,ItemStack item,String model,String origin){}
    private record Candidate(Entity entity,ItemStack item,String origin,Vec3 centre,double radius,double depth){}
    private static Entry entry;
    private ModelClipboard(){}
    private static Entry current(){
        var mc=Minecraft.getInstance();if(entry!=null&&(mc.player==null||mc.level!=entry.world()))entry=null;return entry;
    }
    public static boolean armed(){return current()!=null;}
    /** Only explicit cosmetic capture commands use this helper. Gameplay and
     * vanilla interactions continue to read the real inventory directly. */
    public static ItemStack source(){
        Entry e=current();if(e!=null)return e.item().copyWithCount(1);
        var p=Minecraft.getInstance().player;return p==null?ItemStack.EMPTY:p.getMainHandItem().copyWithCount(1);
    }
    static String exactModel(){Entry e=current();return e==null?"":e.model();}
    static String encodeSource(){Entry e=current();return e!=null?e.model():HeldModel.encode(source());}
    static String sourceName(){var item=source();return item.isEmpty()?"Model":item.getHoverName().getString();}
    /** First-person visual substitution only, in the existing render pass.
     * Suspended while playing any minigame, using a real item or in menus. */
    public static ItemStack heldPreview(){
        var mc=Minecraft.getInstance();Entry e=current();
        if(e==null||mc.gui.screen()!=null||!mc.options.getCameraType().isFirstPerson()||mc.player.isUsingItem()||PartyGameLeave.anyGame())return null;
        return e.item().copyWithCount(1);
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("getmodel").executes(c->capture(Slot.AUTO,c.getSource()))
            .then(ClientCommands.literal("nearby").executes(c->nearby(c.getSource())))
            .then(ClientCommands.literal("head").executes(c->capture(Slot.HEAD,c.getSource())))
            .then(ClientCommands.literal("mainhand").executes(c->capture(Slot.MAIN,c.getSource())))
            .then(ClientCommands.literal("offhand").executes(c->capture(Slot.OFF,c.getSource())))
            .then(ClientCommands.literal("clear").executes(c->{entry=null;return feedback(c.getSource(),"Model clipboard cleared. Cosmetic commands now use your real held item.",true);}))
            .then(ClientCommands.literal("status").executes(c->{Entry e=current();return feedback(c.getSource(),e==null?"Clipboard is empty. Use /getmodel on a visible model, or /getmodel nearby to choose.":"Clipboard: "+describe(e.item())+" • "+e.origin()+" • cosmetic commands use this until /getmodel clear.",true);}))
            .then(ClientCommands.literal("preview").executes(c->{Entry e=current();if(e==null)return feedback(c.getSource(),"Capture a visible model first.",false);return PartyGamesClient.deferCommandScreen(()->Minecraft.getInstance().gui.setScreen(new Preview(e)));}));
    }
    private static int feedback(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§e")+text));return ok?1:0;}
    private static String describe(ItemStack item){
        String id=BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
        var model=item.get(DataComponents.ITEM_MODEL);
        return item.getHoverName().getString()+" ("+id+", damage "+item.getDamageValue()+(item.get(DataComponents.CUSTOM_MODEL_DATA)!=null?", custom model data":"")+(model!=null?", item model "+model:"")+")";
    }
    private static boolean supported(Entity e){return e instanceof Display.ItemDisplay||e instanceof Display.BlockDisplay||e instanceof ItemFrame||e instanceof ArmorStand;}
    private static double blockLimit(Minecraft mc,Vec3 eye,Vec3 end){
        var hit=mc.level.clip(new ClipContext(eye,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,mc.player));
        return hit.getType()==HitResult.Type.MISS?eye.distanceTo(end):eye.distanceTo(hit.getLocation());
    }
    private static Vec3 rotated(double x,double y,double z,float yaw){
        double theta=Math.toRadians(-yaw),c=Math.cos(theta),s=Math.sin(theta);return new Vec3(x*c+z*s,y,-x*s+z*c);
    }
    private static void candidate(List<Candidate> out,Minecraft mc,Entity entity,ItemStack item,String origin,Vec3 center,double radius,Vec3 eye,Vec3 end,double limit){
        if(!Double.isFinite(center.x+center.y+center.z+radius)||radius<=0)return;
        if(item.isEmpty()&&end==null)return; // nearby picker only offers actual visible item models
        double distance=eye.distanceTo(center);
        if(end==null){
            if(distance>NEARBY_REACH||blockLimit(mc,eye,center)+(entity instanceof ItemFrame?.12:.025)<distance)return;
            out.add(new Candidate(entity,item,origin,center,radius,distance));return;
        }
        AABB bounds=new AABB(center.x-radius,center.y-radius,center.z-radius,center.x+radius,center.y+radius,center.z+radius);
        var point=bounds.clip(eye,end);if(point.isEmpty()&&!bounds.contains(eye))return;
        double depth=bounds.contains(eye)?0:eye.distanceTo(point.get());
        if(depth>limit+.05||eye.distanceTo(center)>REACH+1)return;
        // A generous custom-model bounding box may cross a wall. Do not pick
        // a hidden entity through it; the model's visible centre must also be clear.
        if(blockLimit(mc,eye,center)+(entity instanceof ItemFrame?.12:.025)<eye.distanceTo(center))return;
        out.add(new Candidate(entity,item,origin,center,radius,depth));
    }
    private static void display(List<Candidate> out,Minecraft mc,Display display,Vec3 eye,Vec3 end,double limit){
        var state=display.renderState();if(state==null)return;
        Vec3 centre=display.position();double radius=.46;
        try{
            var transform=state.transformation().get(display.calculateInterpolationProgress(1f));
            var shift=transform.translation();var scale=transform.scale();
            if(!Float.isFinite(shift.x()+shift.y()+shift.z()+scale.x()+scale.y()+scale.z())||Math.abs(shift.x())>4||Math.abs(shift.y())>4||Math.abs(shift.z())>4)return;
            centre=centre.add(rotated(shift.x(),shift.y(),shift.z(),display.getYRot()));
            double maxScale=Math.max(Math.abs(scale.x()),Math.max(Math.abs(scale.y()),Math.abs(scale.z())));if(maxScale<.02)return;
            radius=Math.max(.18,Math.min(1.50,.42*maxScale));
        }catch(RuntimeException ex){return;}
        if(display instanceof Display.ItemDisplay itemDisplay){
            var visible=itemDisplay.itemRenderState();if(visible==null||visible.itemStack().isEmpty())return;
            candidate(out,mc,display,visible.itemStack(),"item display",centre,radius,eye,end,limit);
        }else if(display instanceof Display.BlockDisplay){
            // Block states contain no held-item/damage/custom-model components.
            candidate(out,mc,display,ItemStack.EMPTY,"block display",centre,radius,eye,end,limit);
        }
    }
    private static void stand(List<Candidate> out,Minecraft mc,ArmorStand stand,Slot slot,Vec3 eye,Vec3 end,double limit){
        double height=stand.isSmall()?.98:1.975,scale=stand.isSmall()?.5:1;
        if(slot==Slot.AUTO||slot==Slot.HEAD){var item=stand.getItemBySlot(EquipmentSlot.HEAD);if(!item.isEmpty())candidate(out,mc,stand,item,"armor stand head",stand.position().add(0,height*.91,0),.35*scale,eye,end,limit);}
        // Do not copy equipment on an invisible/no-arm stand unless it is
        // the rendered head or one of the explicitly displayed hand models.
        if(!stand.showArms())return;
        int main=stand.getMainArm()==HumanoidArm.RIGHT?1:-1;
        if(slot==Slot.AUTO||slot==Slot.MAIN){var item=stand.getMainHandItem();if(!item.isEmpty())candidate(out,mc,stand,item,"armor stand main hand",stand.position().add(rotated(-main*.42*scale,height*.57,.05,stand.getYRot())),.40*scale,eye,end,limit);}
        if(slot==Slot.AUTO||slot==Slot.OFF){var item=stand.getOffhandItem();if(!item.isEmpty())candidate(out,mc,stand,item,"armor stand off hand",stand.position().add(rotated(main*.42*scale,height*.57,.05,stand.getYRot())),.40*scale,eye,end,limit);}
    }
    private static int capture(Slot slot,FabricClientCommandSource src){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return feedback(src,"Join a world and aim at a visible item model.",false);
        if(PartyGameLeave.anyGame())return feedback(src,"Leave the active minigame before copying a model.",false);
        Vec3 eye=mc.player.getEyePosition(1f),end=eye.add(mc.player.getLookAngle().scale(REACH));
        double limit=blockLimit(mc,eye,end);Entity direct=null;
        if(mc.hitResult instanceof EntityHitResult hit){direct=hit.getEntity();if(!supported(direct)||slot!=Slot.AUTO&&!(direct instanceof ArmorStand))limit=Math.min(limit,eye.distanceTo(hit.getLocation()));}
        var candidates=new ArrayList<Candidate>();
        for(Entity entity:mc.level.getEntities(mc.player,mc.player.getBoundingBox().inflate(9),ModelClipboard::supported)){
            if(!entity.isAlive()||!entity.shouldRenderAtSqrDistance(eye.distanceToSqr(entity.position())))continue;
            if(entity instanceof Display display&&slot==Slot.AUTO)display(candidates,mc,display,eye,end,limit);
            else if(entity instanceof ItemFrame frame&&slot==Slot.AUTO&&!frame.getItem().isEmpty()){
                Vec3 centre=frame.getBoundingBox().getCenter();candidate(candidates,mc,frame,frame.getItem(),"item frame",centre,.34,eye,end,limit);
            }else if(entity instanceof ArmorStand stand)stand(candidates,mc,stand,slot,eye,end,limit);
        }
        if(candidates.isEmpty()){
            feedback(src,"No matching model directly in aim. Mainhand/offhand/head select armor stand equipment only; item displays use /getmodel. Trying nearby visible models...",true);
            return nearby(src);
        }
        candidates.sort(Comparator.comparingDouble(Candidate::depth));Candidate chosen=candidates.getFirst();
        if(chosen.item().isEmpty()){
            feedback(src,"That is a block display, not an ItemStack. Trying nearby visible item models instead.",true);return nearby(src);
        }
        // If two separately equipped slots overlap, don't guess the item.
        if(slot==Slot.AUTO&&chosen.entity() instanceof ArmorStand&&candidates.stream().skip(1).anyMatch(c->c.entity()==chosen.entity()&&Math.abs(c.depth()-chosen.depth())<.20))return nearby(src);
        String error=arm(chosen);
        return feedback(src,error==null?copiedMessage():error,error==null);
    }
    private static String arm(Candidate chosen){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||PartyGameLeave.anyGame())return "Join a world and leave the active game before copying.";
        var captured=RideCosmeticSnapshot.capture(chosen.item());if(!captured.ok())return captured.error();
        entry=new Entry(mc.level,captured.live().copyWithCount(1),captured.model(),chosen.origin());return null;
    }
    private static String copiedMessage(){
        Entry e=current();return "Copied "+describe(e.item())+" from "+e.origin()+". Render-only hand preview armed; cosmetic commands use the copy until /getmodel clear. Real inventory unchanged.";
    }
    private static List<Candidate> nearbyCandidates(Minecraft mc){
        if(mc.player==null||mc.level==null||PartyGameLeave.anyGame())return List.of();
        Vec3 eye=mc.player.getEyePosition(1f);
        var found=new ArrayList<Candidate>();
        // Display translation is bounded in display() to four blocks per axis.
        // Search anchor positions within 20, then filter by the actual rendered
        // centre, vanilla render distance, and block line of sight.
        for(Entity entity:mc.level.getEntities(mc.player,mc.player.getBoundingBox().inflate(20),ModelClipboard::supported)){
            if(!entity.isAlive()||!entity.shouldRenderAtSqrDistance(eye.distanceToSqr(entity.position())))continue;
            if(entity instanceof Display.ItemDisplay display)display(found,mc,display,eye,null,NEARBY_REACH);
            else if(entity instanceof ItemFrame frame&&!frame.getItem().isEmpty())candidate(found,mc,frame,frame.getItem(),"item frame",frame.getBoundingBox().getCenter(),.34,eye,null,NEARBY_REACH);
            else if(entity instanceof ArmorStand stand)stand(found,mc,stand,Slot.AUTO,eye,null,NEARBY_REACH);
        }
        found.sort(Comparator.comparingDouble(Candidate::depth).thenComparingInt(c->c.entity().getId()).thenComparing(Candidate::origin));
        return List.copyOf(found.subList(0,Math.min(NEARBY_MAX,found.size())));
    }
    private static int nearby(FabricClientCommandSource src){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||PartyGameLeave.anyGame())return feedback(src,"Join a world and leave the active minigame before copying.",false);
        var world=mc.level;
        return PartyGamesClient.deferCommandScreen(()->{
            if(mc.level==world)mc.gui.setScreen(new Nearby(world));
        });
    }
    private static final class Nearby extends Screen{
        private final Object world;
        private List<Candidate> rows=List.of();
        private String status="";
        private int rowHeight,left,contentWidth,top;
        Nearby(Object world){super(Component.literal("Nearby visible models"));this.world=world;}
        @Override protected void init(){
            var mc=Minecraft.getInstance();
            rows=mc.level==world?nearbyCandidates(mc).stream().map(c->new Candidate(c.entity(),c.item().copyWithCount(1),c.origin(),c.centre(),c.radius(),c.depth())).toList():List.of();
            contentWidth=Math.min(width-12,362);left=(width-contentWidth)/2;top=38;
            rowHeight=Math.max(19,Math.min(42,(height-top-38)/NEARBY_MAX));
            for(int i=0;i<rows.size();i++){
                Candidate row=rows.get(i);int y=top+i*rowHeight;
                addRenderableWidget(Button.builder(Component.literal("COPY"),b->pick(row)).bounds(left+contentWidth-58,y+(rowHeight-18)/2,54,18).build());
            }
            addRenderableWidget(Button.builder(Component.literal("REFRESH"),b->{status="";clearWidgets();init();}).bounds(width/2-92,height-25,90,19).build());
            addRenderableWidget(Button.builder(Component.literal("CLOSE"),b->onClose()).bounds(width/2+2,height-25,90,19).build());
        }
        private void pick(Candidate row){
            var mc=Minecraft.getInstance();
            if(mc.level!=world||mc.player==null||PartyGameLeave.anyGame()){status="World/game changed. Nothing copied.";return;}
            Candidate live=nearbyCandidates(mc).stream().filter(c->c.entity()==row.entity()&&c.origin().equals(row.origin())&&ItemStack.isSameItemSameComponents(c.item(),row.item())).findFirst().orElse(null);
            if(live==null){status="That model moved, changed or is no longer visible. Refresh.";return;}
            String error=arm(live);
            if(error!=null){status=error;return;}
            mc.player.sendSystemMessage(Component.literal("§a"+copiedMessage()));onClose();
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
            g.fill(0,0,width,height,0xff101a2b);
            g.centeredText(font,Component.literal("NEARBY MODELS"),width/2,9,0xff71e8eb);
            g.centeredText(font,Component.literal("Closest 5 visible items • within 12 blocks"),width/2,22,0xffadc6df);
            if(rows.isEmpty())g.centeredText(font,Component.literal("No visible supported item models nearby."),width/2,top+12,0xffffd46c);
            for(int i=0;i<rows.size();i++){
                Candidate c=rows.get(i);int y=top+i*rowHeight;
                g.fill(left,y,left+contentWidth,y+rowHeight-2,0xff1c2a40);
                g.fill(left,y,left+2,y+rowHeight-2,0xff61dce0);
                int size=rowHeight>=34?32:16;var pose=g.pose();pose.pushMatrix();try{pose.translate(left+5f,y+(rowHeight-size)/2f);pose.scale(size/16f,size/16f);g.item(c.item(),0,0);}finally{pose.popMatrix();}
                int tx=left+size+10,available=Math.max(8,contentWidth-size-74);
                String name=font.plainSubstrByWidth(c.item().getHoverName().getString(),available);
                String detail=c.origin()+" • "+String.format(java.util.Locale.ROOT,"%.1f blocks",c.depth());
                int lineY=y+(rowHeight>=28?3:1);
                g.text(font,Component.literal(name),tx,lineY,0xfff3f7ff);
                g.text(font,Component.literal(font.plainSubstrByWidth(detail,available)),tx,lineY+9,0xffa6c5dc);
                if(rowHeight>=40)g.text(font,Component.literal(font.plainSubstrByWidth(BuiltInRegistries.ITEM.getKey(c.item().getItem())+" • damage "+c.item().getDamageValue()+(c.item().get(DataComponents.CUSTOM_MODEL_DATA)!=null?" • custom model":""),available)),tx,lineY+22,0xff91e0ce);
            }
            if(!status.isBlank())g.centeredText(font,Component.literal(font.plainSubstrByWidth(status,width-8)),width/2,height-37,0xffffd46c);
            super.extractRenderState(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
    static void hud(GuiGraphicsExtractor g){
        Entry e=current();var mc=Minecraft.getInstance();if(e==null||mc.gui.screen()!=null||PartyGameLeave.anyGame())return;
        int w=Math.min(142,Math.max(70,g.guiWidth()/3)),x=g.guiWidth()-w-6,y=g.guiHeight()-62;
        if(y<38)return;g.fill(x,y,x+w,y+25,0xd9172032);g.fill(x,y,x+2,y+25,0xff61e1e7);
        g.item(e.item(),x+4,y+4);g.text(mc.font,Component.literal("MODEL COPY"),x+23,y+3,0xff85eef4);
        g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(e.item().getHoverName().getString(),w-27)),x+23,y+14,0xfff2f4ff);
    }
    private static final class Preview extends Screen{
        private final Entry captured;
        Preview(Entry e){super(Component.literal("Copied model preview"));captured=e;}
        @Override protected void init(){
            addRenderableWidget(Button.builder(Component.literal("CLOSE"),b->onClose()).bounds(width/2-102,height-28,100,20).build());
            addRenderableWidget(Button.builder(Component.literal("CLEAR COPY"),b->{if(entry==captured)entry=null;onClose();}).bounds(width/2+2,height-28,100,20).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
            g.fill(0,0,width,height,0xff111a2c);int cx=width/2;
            g.centeredText(font,Component.literal("MODEL CLIPBOARD • "+captured.origin()),cx,12,0xff71e8eb);
            g.centeredText(font,Component.literal(font.plainSubstrByWidth(describe(captured.item()),width-16)),cx,27,0xffffffff);
            int size=Math.max(20,Math.min(108,Math.min(width/2,height-96)));var pose=g.pose();pose.pushMatrix();try{pose.translate(cx-size/2f,(height-size)/2f);pose.scale(size/16f,size/16f);g.item(captured.item(),0,0);}finally{pose.popMatrix();}
            g.centeredText(font,Component.literal("Only the local model is copied. Inventory is unchanged."),cx,height-44,0xffadc6df);super.extractRenderState(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
}
