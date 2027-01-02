package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Curated subsets of already supplied non-film chart groups. No downloads
 * or metadata guesses; a pack exists only for matching installed offers. */
final class RideArtistPacks {
    record Pack(String id,String artist,List<RideSongEntitlements.Offer> songs){
        Pack{songs=List.copyOf(songs);}
    }
    private record Definition(String id,String artist,List<String> titles){}
    private static final List<Definition> DEFINITIONS=List.of(
        new Definition("ride_pack_juice_wrld","Juice WRLD",List.of("Lucid Dreams","Robbery","Come & Go")),
        new Definition("ride_pack_post_malone","Post Malone",List.of("Sunflower","Circles","Goodbyes")),
        new Definition("ride_pack_kid_laroi","The Kid LAROI",List.of("STAY","What Just Happened","Thousand Miles"))
    );
    private RideArtistPacks(){}
    static String normalize(String s){return s==null?"":s.strip().toLowerCase(Locale.ROOT).replace("&"," and ").replaceAll("\\s+"," ");}
    static boolean primaryCredit(String credit,String artist){
        String a=normalize(artist),c=normalize(credit);
        if(a.isBlank()||c.isBlank())return false;
        if(c.equals(a))return true;
        if(!c.startsWith(a))return false;
        String tail=c.substring(a.length());
        return tail.matches("^\\s*(?:,|/|\\+).*")||tail.matches("^\\s+(?:ft\\.?|feat\\.?|featuring|and|x|with)(?:\\s+.*)$");
    }
    static List<Pack> curate(Collection<RideSongEntitlements.Offer> offers){
        var result=new ArrayList<Pack>();
        for(var d:DEFINITIONS){
            var songs=new ArrayList<RideSongEntitlements.Offer>();var seen=new HashSet<String>();
            for(String wanted:d.titles()){
                var match=offers.stream().filter(o->!o.separatelyPriced()&&normalize(o.title()).equals(normalize(wanted))&&primaryCredit(o.artist(),d.artist()))
                    .sorted(Comparator.comparing(RideSongEntitlements.Offer::entitlement)).findFirst().orElse(null);
                if(match!=null&&seen.add(match.entitlement()))songs.add(match);
            }
            if(songs.size()>=2)result.add(new Pack(d.id(),d.artist(),songs));
        }
        return List.copyOf(result);
    }
    /** 20% off the real remaining unowned chart-group price; never charge
     * already-owned songs, and never turn a positive tiny price negative. */
    static int discountedTotal(long subtotal){
        if(subtotal<=0)return 0;
        return (int)Math.max(1,Math.min(Integer.MAX_VALUE,(subtotal/5)*4+(subtotal%5)*4/5));
    }
}
