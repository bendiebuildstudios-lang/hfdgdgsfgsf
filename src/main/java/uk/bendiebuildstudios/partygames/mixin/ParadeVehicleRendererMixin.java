package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.bendiebuildstudios.partygames.PartyParadeVehicleMask;
@Mixin(EntityRenderer.class)
public abstract class ParadeVehicleRendererMixin {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true)
    private void partyGames$hideParadeVehicle(Entity e,Frustum f,double x,double y,double z,CallbackInfoReturnable<Boolean> ci){
        if(PartyParadeVehicleMask.hides(e))ci.setReturnValue(false);
    }
}
