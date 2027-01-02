package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.bendiebuildstudios.partygames.PartyCharactersTracker;

@Mixin(EntityRenderer.class)
public abstract class PlayerOutlineMixin {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true)
    private void partyGames$hideEliminated(Entity entity,net.minecraft.client.renderer.culling.Frustum frustum,double x,double y,double z,CallbackInfoReturnable<Boolean> cir){
        if(uk.bendiebuildstudios.partygames.RideStageIsolation.hidesEntity(entity)||entity instanceof Player player&&(uk.bendiebuildstudios.partygames.PartyMinigameState.hideHungerPlayer(entity)||uk.bendiebuildstudios.partygames.NearbyPlayerVisibility.hides(entity)||uk.bendiebuildstudios.partygames.BuildBattle.hidePlayer(player)))cir.setReturnValue(false);
    }
    @Inject(method="createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",at=@At("RETURN"))
    private void partyGames$colourGlow(Entity entity,float partialTicks,CallbackInfoReturnable<EntityRenderState> cir) {
        uk.bendiebuildstudios.partygames.PartyPetHats.extract(entity,cir.getReturnValue());
        if(entity instanceof Player player && uk.bendiebuildstudios.partygames.PartyMinigameState.active() &&
            uk.bendiebuildstudios.partygames.PartyMinigameState.game()==uk.bendiebuildstudios.partygames.PartyMinigameState.Game.HUNGER_GAMES){
            var p=uk.bendiebuildstudios.partygames.PartyMinigameState.players().stream().filter(v->v.name.equalsIgnoreCase(player.getName().getString())).findFirst().orElse(null);
            if(p!=null&&p.alive){
                var state=cir.getReturnValue();
                float scale=p.powerups.scale();
                if(state instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState living){
                    living.scale*=scale;
                    if(state.nameTagAttachment!=null){
                        var tag=state.nameTagAttachment;
                        state.nameTagAttachment=new net.minecraft.world.phys.Vec3(tag.x,tag.y*scale,tag.z);
                    }
                }
                if(p.damageFlashTicks>0){
                    state.nameTag=Component.literal("-"+p.lastDamage).withColor(0xFF5C55);
                    state.nameTagAttachment=new net.minecraft.world.phys.Vec3(0,2.4*scale,0);
                }
            }
        }
        if(entity instanceof Player carrier && uk.bendiebuildstudios.partygames.PartyMinigameState.carriesPotato(carrier)){
            cir.getReturnValue().outlineColor=0xFFFF3030;
            uk.bendiebuildstudios.partygames.HotPotatoCarrierVisual.extract(carrier,cir.getReturnValue());
        }
        else if(entity instanceof Player player && PartyCharactersTracker.isTracked(player)){
            EntityRenderState state=cir.getReturnValue();
            state.outlineColor=0xFF55FF55;
            if(state.nameTag!=null)state.nameTag=Component.literal(state.nameTag.getString()).withColor(0x55FF55);
        }
    }
}
