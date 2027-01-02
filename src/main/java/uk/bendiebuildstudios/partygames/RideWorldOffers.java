package uk.bendiebuildstudios.partygames;

import java.util.Map;
import java.util.function.Predicate;

/** Shop entitlements are independent of visual rendering's premium flag.
 * Existing paid overlay product IDs unlock their associated worlds, not a second purchase. */
final class RideWorldOffers {
    private static final Map<String,String> PAID=Map.of(
        "DEADPOOL","ride_environment_deadpool",
        "FRUITNINJA","ride_environment_fruitninja",
        "UFO","ride_environment_nebula",
        "WINTER","ride_environment_aurora",
        "CANDYLAND","ride_environment_candyland",
        "HAUNTED","ride_environment_haunted",
        "NETHER","ride_environment_nether"
    );
    private RideWorldOffers(){}
    static String productId(String theme){return theme==null?null:PAID.get(theme);}
    static boolean paid(String theme){return productId(theme)!=null;}
    static boolean allowed(String theme,boolean collectionOnly,Predicate<String> owned){
        if(theme==null||collectionOnly)return false;String id=productId(theme);return id==null||owned.test(id);
    }
    static Map<String,String> offers(){return PAID;}
}
