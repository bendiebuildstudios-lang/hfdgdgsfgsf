package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.PartyParadeVehicleMask;
@Mixin(EntityRenderDispatcher.class)
public abstract class ParadeVehicleDispatcherMixin {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$hideParadeVehicle(Entity e,Frustum f,double x,double y,double z,CallbackInfoReturnable<Boolean> ci){
        if(uk.bendiebuildstudios.partygames.RideStageIsolation.hidesEntity(e)||PartyParadeVehicleMask.hides(e))ci.setReturnValue(false);
    }
    @Inject(method="extractEntity",at=@At("RETURN"),require=0)
    private void partyGames$rememberHiddenVehicle(Entity e,float delta,CallbackInfoReturnable<EntityRenderState> ci){
        PartyParadeVehicleMask.rememberRenderState(e,ci.getReturnValue());
        uk.bendiebuildstudios.partygames.RideStageIsolation.rememberRenderState(e,ci.getReturnValue());
    }
    @Inject(method="submit",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$skipHiddenVehicle(EntityRenderState state,CameraRenderState camera,double x,double y,double z,PoseStack stack,SubmitNodeCollector collector,CallbackInfo ci){
        if(uk.bendiebuildstudios.partygames.RideStageIsolation.hidesRenderState(state)||PartyParadeVehicleMask.hidesRenderState(state))ci.cancel();
    }
}
