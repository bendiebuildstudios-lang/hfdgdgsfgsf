package uk.bendiebuildstudios.partygames;

import java.util.Locale;

/** Film identity is independent of cosmetic ownership and ordinary environment preferences.
 * Exact source IDs are preferred; narrow title/artist fallbacks support explicitly imported revisions. */
final class RideDisneyCollection {
    private RideDisneyCollection(){}
    static RideScenery theme(String id,String title,String artist){
        String key=id==null?"":id.toLowerCase(Locale.ROOT);
        RideScenery exact=switch(key){
            case "bs_11505","bs_6307"->RideScenery.DISNEY_BIGHERO;
            case "bs_119ed"->RideScenery.DISNEY_CARS;
            case "bs_19605"->RideScenery.DISNEY_STITCH;
            case "bs_1b6c2"->RideScenery.DISNEY_PIRATES;
            case "bs_3f8b8"->RideScenery.DEADPOOL;
            case "bs_42673","bs_592"->RideScenery.DISNEY_AVENGERS;
            case "bs_1b51","bs_525b"->RideScenery.DISNEY_TOYSTORY;
            case "bs_139b"->RideScenery.DISNEY_TANGLED;
            default->null;
        };
        if(exact!=null)return exact;
        String t=normal(title),a=normal(artist);
        if(t.equals("immortals")&&a.contains("fall out boy"))return RideScenery.DISNEY_BIGHERO;
        if(t.equals("life is a highway")&&(a.contains("rascal flatts")||a.contains("cars")))return RideScenery.DISNEY_CARS;
        if(t.equals("burning love")&&(a.contains("elvis presley")||a.contains("lilo")))return RideScenery.DISNEY_STITCH;
        if(t.equals("hes a pirate")&&(a.contains("pirate")||a.contains("klaus badelt")||a.contains("hans zimmer")))return RideScenery.DISNEY_PIRATES;
        if(t.equals("bye bye bye")&&a.contains("nsync"))return RideScenery.DEADPOOL;
        if(t.equals("the avengers")&&a.contains("alan silvestri")||t.equals("avengers infinity war cover")&&a.contains("norman duck"))return RideScenery.DISNEY_AVENGERS;
        if((t.equals("youve got a friend in me")||t.equals("youve got a friend in me toy story")||t.equals("real ver youve got a friend in me"))&&a.contains("randy newman"))return RideScenery.DISNEY_TOYSTORY;
        if(t.equals("ive got a dream")&&(a.contains("tangled")||a.contains("alan menken")||a.contains("brad garrett")))return RideScenery.DISNEY_TANGLED;
        if(t.equals("married life")&&a.contains("michael giacchino"))return RideScenery.DISNEY_UP;
        return null;
    }
    static String film(RideScenery scenery){return scenery==null?null:scenery==RideScenery.DEADPOOL?"Deadpool & Wolverine":scenery.title;}
    private static String normal(String s){return s==null?"":s.toLowerCase(Locale.ROOT).replace("'","").replace("’","").replaceAll("[^a-z0-9]+"," ").trim();}
}
