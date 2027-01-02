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
    static final List<String> GAMES=List.of("hungergames","amongus","hidenseek","hotpotato","rockpaperscissors","checkers","murdermystery","memorybuilders","connectfour","tictactoe","memorymatch","drawguess","garticphone","npat","hangman","guesswho","partycards","buildguess","buildbattle","rhythm","ride","memoryfour","lava");
    static final List<String> BINGO=List.of("british","american","arcade","image");
    static final List<String> PAGES=List.of("home","party","comingsoon","inventory","shop","redeem","battlepass","crates","playbingo","minigames","coin","emerald","mic");
    static final List<String> ALL;
    static {
        var ids=new ArrayList<String>();ids.addAll(GAMES);ids.addAll(BINGO);ids.addAll(PAGES);ALL=List.copyOf(ids);
    }
    static String canonical(String input){
        String key=input.toLowerCase(Locale.ROOT).replace("_","").replace("-","");
        return switch(key){
            case "categories" -> "npat";
            case "hg","br","battleroyale" -> "hungergames";
            case "hideandseek" -> "hidenseek";
            case "rps" -> "rockpaperscissors";
            case "connect4" -> "connectfour";
            case "ttt" -> "tictactoe";
            case "skribbl","skribblio","drawandguess" -> "drawguess";
            case "familycards","cardsagainsthumanity" -> "partycards";
            case "buildandguess" -> "buildguess";
            case "guitarhero","keyboardhero","keyboardwarrior" -> "rhythm";
            case "rhythmride","beatsaber" -> "ride";
            case "floorislava" -> "lava";
            case "insideout" -> "memoryfour";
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
        if(current==null)return ItemStack.EMPTY;
        if(model.isBlank()){
            cache.remove(id);
            var item=switch(id){
                case "hungergames","murdermystery"->net.minecraft.world.item.Items.IRON_SWORD;
                case "amongus"->net.minecraft.world.item.Items.COMPASS;
                case "hidenseek"->net.minecraft.world.item.Items.OAK_LEAVES;
                case "hotpotato"->net.minecraft.world.item.Items.BAKED_POTATO;
                case "checkers"->net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("minecraft:red_dye"));
                case "rockpaperscissors"->net.minecraft.world.item.Items.SHEARS;
                case "memorybuilders"->net.minecraft.world.item.Items.BRICKS;
                case "connectfour"->net.minecraft.world.item.Items.REDSTONE;
                case "tictactoe"->net.minecraft.world.item.Items.PAPER;
                case "memorymatch"->net.minecraft.world.item.Items.PAINTING;
                case "drawguess"->net.minecraft.world.item.Items.BRUSH;
                case "garticphone"->net.minecraft.world.item.Items.WRITABLE_BOOK;
                case "hangman"->net.minecraft.world.item.Items.NAME_TAG;
                case "guesswho"->net.minecraft.world.item.Items.PLAYER_HEAD;
                case "npat"->net.minecraft.world.item.Items.WRITABLE_BOOK;
                case "partycards"->net.minecraft.world.item.Items.PAPER;
                case "buildguess"->net.minecraft.world.item.Items.OAK_PLANKS;
                case "buildbattle"->net.minecraft.world.item.Items.BRICKS;
                case "rhythm"->net.minecraft.world.item.Items.NOTE_BLOCK;
                case "ride"->net.minecraft.world.item.Items.MINECART;
                case "memoryfour"->net.minecraft.world.item.Items.ENDER_PEARL;
                case "lava"->net.minecraft.world.item.Items.LAVA_BUCKET;
                case "emerald"->net.minecraft.world.item.Items.EMERALD;
                default->net.minecraft.world.item.Items.AIR;
            };
            return item==net.minecraft.world.item.Items.AIR?ItemStack.EMPTY:new ItemStack(item);
        }
        Cached value=cache.get(id);
        if(value!=null&&value.model().equals(model))return value.stack();
        ItemStack stack=HeldModel.decode(model,"minecraft:air");
        cache.put(id,new Cached(model,stack));
        return stack;
    }
}
