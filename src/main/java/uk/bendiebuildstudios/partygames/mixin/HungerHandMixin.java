package uk.bendiebuildstudios.partygames.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.PartyMinigameState;
@Mixin(ItemInHandRenderer.class)
public abstract class HungerHandMixin {
    @Shadow private ItemStack mainHandItem;
    @Unique private ItemStack partyGames$original;
    @Inject(method="submitHandsWithItems",at=@At("HEAD"))
    private void partyGames$heldModel(float partial,PoseStack pose,SubmitNodeCollector collector,LocalPlayer player,int light,CallbackInfo ci){
        ItemStack actual=uk.bendiebuildstudios.partygames.MemoryBuilders.heldStack();
        if(actual==null)actual=PartyMinigameState.hungerHeldStack();
        if(actual!=null){partyGames$original=mainHandItem;mainHandItem=actual;}
    }
    @Inject(method="submitHandsWithItems",at=@At("RETURN"))
    private void partyGames$restoreHand(float partial,PoseStack pose,SubmitNodeCollector collector,LocalPlayer player,int light,CallbackInfo ci){
        if(partyGames$original!=null){mainHandItem=partyGames$original;partyGames$original=null;}
    }
}
