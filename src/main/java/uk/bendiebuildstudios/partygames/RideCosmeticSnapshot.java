package uk.bendiebuildstudios.partygames;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

/**
 * Exact typed NBT item snapshots for custom Ride cosmetics. Unlike JsonOps,
 * NbtOps preserves custom_data byte/short/long/float tags and primitive arrays.
 * A model may be accepted only when its complete typed serialized data survives
 * compressed persistence and registry-aware decode/re-encode.
 */
final class RideCosmeticSnapshot {
    private static final String PREFIX="nbt64:";
    private static final int MAX_MODEL=131072;
    private static final long MAX_UNCOMPRESSED=2L*1024*1024;
    record Capture(String model,ItemStack live,String error){boolean ok(){return !model.isBlank()&&!live.isEmpty();}}
    private RideCosmeticSnapshot(){}
    private static Capture fail(String error){return new Capture("",ItemStack.EMPTY,error);}
    private static RegistryOps<Tag> ops(){var level=Minecraft.getInstance().level;if(level==null)throw new IllegalStateException("World not loaded");return RegistryOps.create(NbtOps.INSTANCE,level.registryAccess());}
    private static CompoundTag encodeTag(ItemStack stack,RegistryOps<Tag> ops){
        Tag tag=ItemStack.CODEC.encodeStart(ops,stack.copyWithCount(1)).result().orElse(null);
        return tag instanceof CompoundTag compound?compound:null;
    }
    private static ItemStack decodeTag(CompoundTag tag,RegistryOps<Tag> ops){
        return ItemStack.CODEC.parse(ops,tag).result().orElse(ItemStack.EMPTY);
    }
    private static CompoundTag read(String serialized)throws Exception{
        if(!serialized.startsWith(PREFIX)||serialized.length()>MAX_MODEL)return null;
        byte[] data=Base64.getDecoder().decode(serialized.substring(PREFIX.length()));
        if(data.length==0||data.length>MAX_MODEL)return null;
        try(var in=new ByteArrayInputStream(data)){return NbtIo.readCompressed(in,NbtAccounter.create(MAX_UNCOMPRESSED));}
    }
    static Capture capture(ItemStack original){
        if(original==null||original.isEmpty())return fail("Hold the actual custom saber item first.");
        try{
            // Render this untouched snapshot for the current world, not a rebuilt or fallback model.
            ItemStack live=original.copyWithCount(1);RegistryOps<Tag> registry=ops();
            CompoundTag typed=encodeTag(live,registry);
            if(typed==null)return fail("The held item could not be serialized as complete typed NBT data.");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();NbtIo.writeCompressed(typed,bytes);
            String saved=PREFIX+Base64.getEncoder().encodeToString(bytes.toByteArray());
            if(saved.length()>MAX_MODEL)return fail("The complete item snapshot exceeds the cosmetic size limit.");
            CompoundTag restored=read(saved);
            if(restored==null||!typed.equals(restored))return fail("The compressed snapshot changed typed item data.");
            ItemStack decoded=decodeTag(restored,registry);
            if(decoded.isEmpty())return fail("The typed item snapshot could not be decoded in this world's registry.");
            if(decoded.getItem()!=live.getItem())return fail("The restored item did not match the held item's material.");
            CompoundTag encodedAgain=encodeTag(decoded,registry);
            if(encodedAgain==null||!typed.equals(encodedAgain))
                return fail("Typed components changed during decode; the cosmetic was not overwritten.");
            // Serialized equality is stronger here than Java identity-sensitive component equality:
            // equal registry-aware NBT includes the same component patch and typed custom_data.
            return new Capture(saved,live,"");
        }catch(Exception e){return fail("Could not preserve the complete typed item snapshot ("+e.getClass().getSimpleName()+").");}
    }
    static ItemStack decode(String saved){
        if(saved==null||saved.isBlank())return ItemStack.EMPTY;
        // Backwards compatibility only; no legacy item ID fallback for any saved model.
        if(!saved.startsWith(PREFIX))return HeldModel.decode(saved,"minecraft:air");
        try{
            RegistryOps<Tag> registry=ops();CompoundTag tag=read(saved);if(tag==null)return ItemStack.EMPTY;
            ItemStack stack=decodeTag(tag,registry);if(stack.isEmpty())return ItemStack.EMPTY;
            CompoundTag encodedAgain=encodeTag(stack,registry);
            return tag.equals(encodedAgain)?stack:ItemStack.EMPTY;
        }catch(Exception ignored){return ItemStack.EMPTY;}
    }
}
