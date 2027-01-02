package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Single local render-only TNT marker above the actual current carrier.
 * The vanilla extracted player position avoids lagging a tick behind jumps. */
public final class HotPotatoCarrierVisual {
    private HotPotatoCarrierVisual(){}
    private record Marker(Player carrier,EntityRenderState state,double height){}
    private static volatile Marker marker;
    private static long retryAfter;
    private static boolean warned;
    public static void extract(Player player,EntityRenderState state){
        if(state!=null&&PartyMinigameState.carriesPotato(player))marker=new Marker(player,state,player.getBbHeight());
    }
    static boolean visible(){
        var mc=Minecraft.getInstance();var carrier=PartyMinigameState.potatoCarrierEntity();
        return carrier!=null&&mc.level!=null&&!(carrier==mc.player&&mc.options.getCameraType().isFirstPerson());
    }
    static ItemStack model(){
        // The held accessor exists for compatibility, but no hand is replaced.
        // Remote/nonmod carriers get the viewer's equipped visual style.
        ItemStack stack=PartyMinigameState.hotPotatoHeldStack();
        if(stack==null||stack.isEmpty())stack=TntTagCosmetics.equipped();
        return stack==null||stack.isEmpty()?new ItemStack(Items.TNT):stack;
    }
    static void render(LevelRenderContext ctx,PoseStack pose){
        if(!visible())return;var mc=Minecraft.getInstance();var carrier=PartyMinigameState.potatoCarrierEntity();Marker m=marker;
        if(m==null||m.carrier()!=carrier||!ctx.levelState().entityRenderStates.contains(m.state()))return;
        if(System.currentTimeMillis()<retryAfter)return;
        ItemStackRenderState render;
        try{
            render=new ItemStackRenderState();mc.getItemModelResolver().updateForTopItem(render,model(),ItemDisplayContext.FIXED,mc.level,carrier,carrier.getId());
            if(render.isEmpty()){render=new ItemStackRenderState();mc.getItemModelResolver().updateForTopItem(render,new ItemStack(Items.TNT),ItemDisplayContext.FIXED,mc.level,carrier,carrier.getId());}
            if(render.isEmpty())return;
        }catch(RuntimeException ex){
            retryAfter=System.currentTimeMillis()+3000;
            if(!warned){warned=true;System.err.println("[Party Games] TNT head model skipped: "+ex.getClass().getSimpleName());}
            return;
        }
        double phase=(System.nanoTime()%6_000_000_000L)/6_000_000_000.0;
        double bob=.055*Math.sin(phase*Math.PI*6);
        pose.pushPose();try{
            pose.translate(m.state().x,m.state().y+m.height()+.40+bob,m.state().z);
            pose.mulPose(Axis.YP.rotationDegrees((float)(phase*360)));pose.scale(.92f,.92f,.92f);
            render.submit(pose,ctx.submitNodeCollector(),15728880,OverlayTexture.NO_OVERLAY,0);
        }catch(RuntimeException ex){
            retryAfter=System.currentTimeMillis()+3000;
            if(!warned){warned=true;System.err.println("[Party Games] TNT head submit skipped: "+ex.getClass().getSimpleName());}
        }finally{pose.popPose();}
    }
}
