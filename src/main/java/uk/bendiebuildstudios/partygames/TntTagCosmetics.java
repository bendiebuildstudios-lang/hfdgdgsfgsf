package uk.bendiebuildstudios.partygames;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** This stack is for render extraction only. Never put it into a real inventory. */
final class TntTagCosmetics {
    private TntTagCosmetics(){}
    static ItemStack equipped(){return stack(CosmeticProfile.equippedTntSkin());}
    static ItemStack stack(String id){
        var stack=new ItemStack(Items.TNT);
        if(TntTagCatalog.offer(id)!=null&&!TntTagCatalog.CLASSIC.equals(id))
            stack.set(DataComponents.ITEM_MODEL,Identifier.fromNamespaceAndPath("partygames",id));
        return stack;
    }
}
