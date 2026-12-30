package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Gift IDs use exactly the same ownership and inventory IDs as the shop. */
final class PartyGiftCatalog {
    static final String[] TABS={"Companions","Hats","Crates","Keys","Bingold","Other"};
    static final List<String> PETS=List.of("wolf","toy_duck","mini_bee","villager","enderman","ender_dragon","slime","fox","axolotl","panda","turtle","parrot","deadpool_pet");
    static final List<String> HATS=List.of("accessory_hat","accessory_scarf","accessory_wings","accessory_crown","accessory_glasses","accessory_bow","accessory_backpack","accessory_halo");
    static final List<String> CRATES=List.of("crate:crate_companion","crate:crate_rare","crate:crate_mythic");
    static List<String> items(int category){
        return switch(category){
            case 0 -> PETS;
            case 1 -> {var hats=new ArrayList<>(HATS);hats.addAll(CosmeticProfile.customHatIds());yield List.copyOf(hats);}
            case 2 -> CRATES;
            case 3 -> List.of("crate_key");
            default -> List.of();
        };
    }
    static String normalizeShopId(String id){
        return List.of("crate_companion","crate_rare","crate_mythic").contains(id)?"crate:"+id:id;
    }
    static boolean listed(String id){
        String normalized=normalizeShopId(id);
        for(int category=0;category<4;category++) if(items(category).contains(normalized))return true;
        return false;
    }
    static boolean valid(String id){
        return id!=null&&id.matches("^(?:bingold:[1-9][0-9]{0,5}|bingold:1000000|crate:crate_(?:companion|rare|mythic)|[a-z0-9_]{1,64})$");
    }
    static String label(String id){
        if(id==null||id.isBlank())return "Gift";
        if(id.startsWith("bingold:"))return id.substring(8)+" Bingold";
        if(id.startsWith("crate:"))return title(id.substring(6).replace("crate_",""))+" Crate";
        if(id.equals("crate_key"))return "Reusable Crate Key";
        if(id.equals("accessory_hat"))return "Mini Top Hat";
        if(CosmeticProfile.isCustomHat(id)){
            var hat=CosmeticProfile.customHat(id);if(hat!=null)return hat.name();
        }
        return title(id.replace("accessory_",""));
    }
    private static String title(String id){
        StringBuilder name=new StringBuilder();
        for(String word:id.split("_")){
            if(word.isBlank())continue;
            if(name.length()>0)name.append(' ');
            name.append(word.substring(0,1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return name.toString();
    }
    private PartyGiftCatalog(){}
}
