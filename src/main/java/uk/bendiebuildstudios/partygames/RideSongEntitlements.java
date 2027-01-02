package uk.bendiebuildstudios.partygames;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** One stable paid entitlement for each default supplied recording group.
 * Explicitly priced library chart authorizations remain separate. */
final class RideSongEntitlements {
    record Chart(String id,String title,String artist,int explicitPrice){}
    record Offer(String entitlement,String representative,String title,String artist,int price,List<String> variants,boolean separatelyPriced){
        Offer{variants=List.copyOf(variants);}
    }
    record Catalog(List<Offer> offers,Map<String,String> entitlementByChart,Map<String,Set<String>> legacyIds,Set<String> grandfatherIds){
        Catalog{offers=List.copyOf(offers);entitlementByChart=Map.copyOf(entitlementByChart);legacyIds=Map.copyOf(legacyIds);grandfatherIds=Set.copyOf(grandfatherIds);}
    }
    private RideSongEntitlements(){}
    static String entitlementForGroup(String key){
        if(key.startsWith("id:"))return "ride_song_"+key.substring(3);
        return "ride_song_group_"+UUID.nameUUIDFromBytes(("ride-song:"+key).getBytes(StandardCharsets.UTF_8)).toString().replace("-","");
    }
    static Catalog build(Collection<Chart> charts,int defaultPrice){
        if(defaultPrice<=0||defaultPrice>100000)throw new IllegalArgumentException("Invalid default price");
        Map<String,List<Chart>> groups=new TreeMap<>();
        Map<String,Chart> unique=new TreeMap<>();
        for(Chart c:charts)if(c!=null&&c.id()!=null&&c.id().matches("[a-z0-9_-]{1,40}")&&!c.id().equals("practice")&&c.explicitPrice()>=0&&c.explicitPrice()<=100000)
            unique.merge(c.id(),c,(a,b)->a.explicitPrice()>=b.explicitPrice()?a:b);
        for(Chart c:unique.values()){
            String key=c.explicitPrice()>0?"paid:"+c.id():RideSongGroups.key(c.id(),c.title(),c.artist());
            groups.computeIfAbsent(key,k->new ArrayList<>()).add(c);
        }
        List<Offer> offers=new ArrayList<>();Map<String,String> map=new TreeMap<>();Map<String,Set<String>> legacy=new TreeMap<>();Set<String> grandfather=new TreeSet<>();
        for(var entry:groups.entrySet()){
            String key=entry.getKey();List<Chart> list=entry.getValue();
            list.sort(Comparator.comparing(Chart::id));
            Chart rep=list.get(0);boolean separate=rep.explicitPrice()>0;
            String entitlement=separate?"ride_song_"+rep.id():entitlementForGroup(key);
            List<String> variants=list.stream().map(Chart::id).toList();
            var old=new TreeSet<String>();
            for(String id:variants){map.put(id,entitlement);old.add("ride_song_"+id);}
            legacy.put(entitlement,Set.copyOf(old));if(!separate)grandfather.add(entitlement);
            offers.add(new Offer(entitlement,rep.id(),rep.title(),rep.artist(),separate?rep.explicitPrice():defaultPrice,variants,separate));
        }
        offers.sort(Comparator.comparing((Offer o)->Objects.toString(o.title(),""),String.CASE_INSENSITIVE_ORDER).thenComparing(Offer::entitlement));
        return new Catalog(offers,map,legacy,grandfather);
    }
}
