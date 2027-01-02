package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Survey v2 state token: namespace:block[a=b;c=d], never commas in CSV. */
final class TowerSurveyStateKey {
    static String base(String key){int i=key.indexOf('[');return i<0?key:key.substring(0,i);}
    static boolean explicit(String key){return key.indexOf('[')>=0;}
    static boolean partial(String key){
        String n=base(key);return n.endsWith("_stairs")||n.endsWith("_trapdoor")||n.endsWith("_carpet")||n.endsWith("_slab")||n.endsWith("_fence")||n.endsWith("_fence_gate")||n.endsWith("_door")||n.endsWith("_wall")||n.endsWith("_pane")||n.equals("minecraft:iron_bars")||n.equals("minecraft:glass_pane")||n.equals("minecraft:moss_carpet")||n.equals("minecraft:snow")||n.endsWith("_button")||n.endsWith("_pressure_plate");
    }
    static String normalize(String key){
        if(key==null||key.length()>512)return null;
        String base=base(key);
        if(base.length()>160||!base.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))return null;
        if(!explicit(key))return base;
        if(!key.endsWith("]")||!partial(base))return null;
        String body=key.substring(base.length()+1,key.length()-1);if(body.isEmpty())return null;
        var properties=new TreeMap<String,String>();
        for(String part:body.split(";",-1)){
            String[] pair=part.split("=",-1);
            if(pair.length!=2||!pair[0].matches("[a-z0-9_]{1,40}")||!pair[1].matches("[a-z0-9_]{1,40}")||properties.put(pair[0],pair[1])!=null||properties.size()>16)return null;
        }
        return encode(base,properties);
    }
    static String encode(String base,Map<String,String> properties){
        if(properties.isEmpty())return base;
        var j=new StringJoiner(";",base+"[","]");new TreeMap<>(properties).forEach((k,v)->j.add(k+"="+v));return j.toString();
    }
    static Map<String,String> properties(String key){
        if(!explicit(key))return Map.of();var result=new LinkedHashMap<String,String>();String body=key.substring(base(key).length()+1,key.length()-1);
        for(String part:body.split(";")){String[] pair=part.split("=",2);result.put(pair[0],pair[1]);}return result;
    }
    /** Unknown old state cannot prove a state-only change. */
    static boolean sameForComparison(String a,String b){return base(a).equals(base(b))&&(!explicit(a)||!explicit(b)||a.equals(b));}
    private TowerSurveyStateKey(){}
}
