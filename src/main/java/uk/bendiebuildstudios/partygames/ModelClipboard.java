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
    private static final double REACH=6.0;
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
            .then(ClientCommands.literal("head").executes(c->capture(Slot.HEAD,c.getSource())))
            .then(ClientCommands.literal("mainhand").executes(c->capture(Slot.MAIN,c.getSource())))
            .then(ClientCommands.literal("offhand").executes(c->capture(Slot.OFF,c.getSource())))
            .then(ClientCommands.literal("clear").executes(c->{entry=null;return feedback(c.getSource(),"Model clipboard cleared. Cosmetic commands now use your real held item.",true);}))
            .then(ClientCommands.literal("status").executes(c->{Entry e=current();return feedback(c.getSource(),e==null?"Clipboard is empty. Look directly at a visible model and use /getmodel.":"Clipboard: "+describe(e.item())+" • "+e.origin()+" • cosmetic commands use this until /getmodel clear.",true);}))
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
        if(candidates.isEmpty())return feedback(src,"No visible item model directly in aim. Move closer; for armor stands aim at the head or hand and use /getmodel head, mainhand or offhand.",false);
        candidates.sort(Comparator.comparingDouble(Candidate::depth));Candidate chosen=candidates.getFirst();
        if(chosen.item().isEmpty())return feedback(src,"That is a block display, not an ItemStack. Its block state has no held item or custom-model components to copy.",false);
        // If two separately equipped slots overlap, don't guess the item.
        if(slot==Slot.AUTO&&chosen.entity() instanceof ArmorStand&&candidates.stream().skip(1).anyMatch(c->c.entity()==chosen.entity()&&Math.abs(c.depth()-chosen.depth())<.20))return feedback(src,"Multiple armor-stand items overlap. Use /getmodel head, mainhand or offhand aimed at the item.",false);
        var captured=RideCosmeticSnapshot.capture(chosen.item());if(!captured.ok())return feedback(src,captured.error(),false);
        entry=new Entry(mc.level,captured.live().copyWithCount(1),captured.model(),chosen.origin());
        return feedback(src,"Copied "+describe(captured.live())+" from "+chosen.origin()+". Render-only hand preview armed; cosmetic commands use the copy until /getmodel clear. Real inventory unchanged.",true);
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
