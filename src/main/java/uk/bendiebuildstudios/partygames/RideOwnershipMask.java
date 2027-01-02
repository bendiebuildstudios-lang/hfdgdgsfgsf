package uk.bendiebuildstudios.partygames;

import java.util.Collection;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

/** A reversible local shop-testing overlay. Permanent owned.* receipts and
 * other games' keys are never deleted or rewritten by the mask. */
final class RideOwnershipMask {
    private static final String ACTIVE="rideTest.active",MASK="rideTest.mask.",BACKUP="rideTest.beforeEquip.",
        REWARD="rideReward.",MIGRATED="rideSongCatalogMigratedV1",ABSENT="<absent>";
    private static final List<String> CATEGORIES=List.of("saber","block","environment");
    record Plan(Set<String> ids,int protectedCount){
        Plan{ids=Set.copyOf(ids);}
        int songs(){return (int)ids.stream().filter(id->id.startsWith("ride_song_")).count();}
        int cosmetics(){return ids.size()-songs();}
    }
    private RideOwnershipMask(){}
    static boolean rideId(String id){
        return id!=null&&id.matches("ride_(?:song|saber|block|environment)_[a-z0-9_-]{1,50}")&&id.length()<=64;
    }
    static boolean active(Properties p){return Boolean.parseBoolean(p.getProperty(ACTIVE,"false"));}
    static boolean markedReward(Properties p,String id){return rideId(id)&&Boolean.parseBoolean(p.getProperty(REWARD+id,"false"));}
    static boolean masked(Properties p,String id){return rideId(id)&&active(p)&&!markedReward(p,id)&&Boolean.parseBoolean(p.getProperty(MASK+id,"false"));}
    static Set<String> masks(Properties p){
        var result=new TreeSet<String>();
        if(active(p))for(String key:p.stringPropertyNames())if(key.startsWith(MASK)){
            String id=key.substring(MASK.length());if(masked(p,id))result.add(id);
        }
        return Set.copyOf(result);
    }
    /** Existing known receipt markers (including old versioned Battle Pass
     * claims and gift inbox entries) remain protected. */
    static Set<String> receiptRewards(Properties p){
        var ids=new TreeSet<String>();
        for(String key:p.stringPropertyNames()){
            String id="";
            if(key.startsWith(REWARD)&&Boolean.parseBoolean(p.getProperty(key)))id=key.substring(REWARD.length());
            else if(key.startsWith("passClaim.")&&Boolean.parseBoolean(p.getProperty(key))){
                String[] parts=key.split("\\.");if(parts.length>=4)id=parts[3];
            }else if(key.startsWith("giftInbox.")&&key.endsWith(".reward"))id=p.getProperty(key,"");
            if(rideId(id))ids.add(id);
        }
        return Set.copyOf(ids);
    }
    static Plan plan(Properties p,Collection<String> paid,Collection<String> protectedIds,boolean developer){
        var ids=new TreeSet<String>();var protectedSet=new TreeSet<String>(receiptRewards(p));protectedSet.addAll(protectedIds);
        var skipped=new TreeSet<String>();
        for(String id:paid){
            if(!rideId(id)||!(developer||Boolean.parseBoolean(p.getProperty("owned."+id,"false"))))continue;
            if(protectedSet.contains(id))skipped.add(id);else ids.add(id);
        }
        return new Plan(ids,skipped.size());
    }
    static boolean apply(Properties p,Plan plan){
        if(active(p)||plan==null||plan.ids.isEmpty()||plan.ids.stream().anyMatch(id->!rideId(id)))return false;
        for(String c:CATEGORIES)p.setProperty(BACKUP+c,p.getProperty("rideEquip."+c,ABSENT));
        for(String id:plan.ids)p.setProperty(MASK+id,"true");
        p.setProperty(ACTIVE,"true");
        return true;
    }
    static boolean undo(Properties p){
        if(!active(p))return false;
        for(String c:CATEGORIES){
            String key=BACKUP+c,old=p.getProperty(key,ABSENT);
            if(ABSENT.equals(old))p.remove("rideEquip."+c);else p.setProperty("rideEquip."+c,old);
        }
        for(String key:new TreeSet<>(p.stringPropertyNames()))if(key.equals(ACTIVE)||key.startsWith(MASK)||key.startsWith(BACKUP))p.remove(key);
        return true;
    }
    static void markReward(Properties p,String id){
        if(!rideId(id))return;
        p.setProperty(REWARD+id,"true");p.remove(MASK+id);
    }
    /** Copy genuine prior per-chart receipts into their stable group entitlement.
     * Keep legacy receipts intact; only the group's current mask controls play. */
    static boolean migrateGroups(Properties p,java.util.Map<String,Set<String>> legacy,Collection<String> protectedIds){
        var protectedSet=new TreeSet<String>(receiptRewards(p));protectedSet.addAll(protectedIds);
        boolean changed=false;
        for(var entry:legacy.entrySet()){
            String group=entry.getKey();if(!rideId(group)||!group.startsWith("ride_song_"))continue;
            boolean owned=false,reward=false;
            for(String prior:entry.getValue()){
                if(!rideId(prior)||!prior.startsWith("ride_song_")||!Boolean.parseBoolean(p.getProperty("owned."+prior,"false")))continue;
                owned=true;if(protectedSet.contains(prior))reward=true;
            }
            if(owned&&!Boolean.parseBoolean(p.getProperty("owned."+group,"false"))){p.setProperty("owned."+group,"true");changed=true;}
            if(reward&&!markedReward(p,group)){markReward(p,group);changed=true;}
        }
        return changed;
    }
    /** Grandfather installed unpriced charts only once per saved profile. */
    static boolean grandfather(Properties p,Collection<String> ids){
        if(Boolean.parseBoolean(p.getProperty(MIGRATED,"false")))return false;
        for(String id:ids)if(rideId(id)&&id.startsWith("ride_song_"))p.setProperty("owned."+id,"true");
        p.setProperty(MIGRATED,"true");return true;
    }
}
