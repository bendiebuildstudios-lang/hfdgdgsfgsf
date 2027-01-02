package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.util.function.Function;

/** A soft texture-refinement target must never become a geometry exclusion in FULL mode. */
final class TowerCoverageBudget {
    private TowerCoverageBudget(){}
    static int slots(int existing,int requested,int limit,boolean full){
        if(existing<0||requested<0)throw new IllegalArgumentException("Negative coverage size");
        return full?requested:Math.max(0,limit-existing);
    }
    static int[] refinement(int[] wanted,int existing,int softTextureLimit){
        // Every discovered patch receives at least one tile, even if the atlas is full.
        int[] safe=wanted.clone();for(int i=0;i<safe.length;i++)safe[i]=Math.max(1,Math.min(4,safe[i]));
        int allowance=Math.max(safe.length,Math.max(0,softTextureLimit-existing));
        return TowerPerspectiveProjection.budget(safe,allowance);
    }
    static int total(int[] count){int sum=0;for(int n:count)sum=Math.addExact(sum,Math.multiplyExact(n,n));return sum;}
    /** Numeric choices are explicit persistent local preferences; FULL is diagnostic only. */
    static int standardPreference(String text){
        if(text==null)return 36000;
        try{int value=Integer.parseInt(text.trim());return value>=36000&&value<=48000?value:36000;}
        catch(NumberFormatException ignored){return 36000;}
    }
    record Augmented<T>(List<T> tiles,int addedFaces,int skippedFaces,int extraTiles){}
    /** Preserve the exact prior tile list/order/UVs. Append only complete groups for
     * previously absent physical faces; never force a detailed baseline into flat fallback. */
    static <T,K> Augmented<T> augment(List<T> baseline,List<T> discovered,Function<T,K> face,Comparator<List<T>> priority,int atlasLimit){
        var known=new HashSet<K>();
        for(T tile:baseline){K key=face.apply(tile);if(key!=null)known.add(key);}
        var groups=new LinkedHashMap<K,List<T>>();
        for(T tile:discovered){K key=face.apply(tile);if(key!=null&&!known.contains(key))groups.computeIfAbsent(key,k->new ArrayList<>()).add(tile);}
        var ordered=new ArrayList<>(groups.values());ordered.sort(priority);
        var result=new ArrayList<>(baseline);int added=0,skipped=0;
        for(var group:ordered){
            if((long)result.size()+group.size()>atlasLimit){skipped++;continue;}
            result.addAll(group);added++;
        }
        return new Augmented<>(List.copyOf(result),added,skipped,result.size()-baseline.size());
    }
    static boolean coarse(int existing,int fine,int softTextureLimit){return (long)existing+Math.max(1,fine)>softTextureLimit;}
}
