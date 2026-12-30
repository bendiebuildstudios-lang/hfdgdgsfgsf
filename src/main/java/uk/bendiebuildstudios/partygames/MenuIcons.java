package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** One saved held-item snapshot per menu target, with a per-screen render cache. */
final class MenuIcons {
    static final List<String> GAMES=List.of("hungergames","amongus","hidenseek","hotpotato","rockpaperscissors","checkers","chess","gofish");
    static final List<String> BINGO=List.of("british","american","arcade","image");
    static final List<String> PAGES=List.of("home","party","comingsoon","inventory","shop","redeem","battlepass","crates","playbingo","minigames");
    static final List<String> ALL;
    static {
        var ids=new ArrayList<String>();ids.addAll(GAMES);ids.addAll(BINGO);ids.addAll(PAGES);ALL=List.copyOf(ids);
    }
    static String canonical(String input){
        String key=input.toLowerCase(Locale.ROOT).replace("_","").replace("-","");
        return switch(key){
            case "hg","br","battleroyale" -> "hungergames";
            case "hideandseek" -> "hidenseek";
            case "rps" -> "rockpaperscissors";
            case "britishbingo","90ball" -> "british";
            case "americanbingo","75ball" -> "american";
            case "arcadebingo" -> "arcade";
            case "imagebingo" -> "image";
            case "redeemcode","code" -> "redeem";
            case "crate","crateroom" -> "crates";
            default -> key;
        };
    }
    private record Cached(String model,ItemStack stack){}
    private final Map<String,Cached> cache=new HashMap<>();
    private Object level;
    ItemStack stack(String id){
        String model=CosmeticProfile.menuIconModel(id);
        var current=Minecraft.getInstance().level;
        if(current!=level){cache.clear();level=current;}
        if(model.isBlank()||current==null){cache.remove(id);return ItemStack.EMPTY;}
        Cached value=cache.get(id);
        if(value!=null&&value.model().equals(model))return value.stack();
        ItemStack stack=HeldModel.decode(model,"minecraft:air");
        cache.put(id,new Cached(model,stack));
        return stack;
    }
}
