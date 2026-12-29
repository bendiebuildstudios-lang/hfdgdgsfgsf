package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

/** Backward-compatible model snapshots, preserving damage and every item component. */
public final class HeldModel {
    private HeldModel() {}
    public static String encode(ItemStack stack) {
        var level=Minecraft.getInstance().level;
        if(level==null || stack.isEmpty())return "";
        var ops=RegistryOps.create(JsonOps.INSTANCE,level.registryAccess());
        return ItemStack.CODEC.encodeStart(ops,stack.copyWithCount(1)).result().map(Object::toString).orElse("");
    }
    public static ItemStack decode(String serialized,String legacyId) {
        var level=Minecraft.getInstance().level;
        if(level!=null && serialized!=null && !serialized.isBlank()){
            try {
                var ops=RegistryOps.create(JsonOps.INSTANCE,level.registryAccess());
                var stack=ItemStack.CODEC.parse(ops,JsonParser.parseString(serialized)).result().orElse(ItemStack.EMPTY);
                if(!stack.isEmpty())return stack;
            }catch(RuntimeException ignored){}
        }
        try{return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(legacyId)));}
        catch(RuntimeException ignored){return ItemStack.EMPTY;}
    }
}
