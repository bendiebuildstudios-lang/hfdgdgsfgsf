package uk.bendiebuildstudios.partygames;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Pure shared practice-name and arena spawn-slot rules. */
final class PracticeBotRoster {
    private PracticeBotRoster(){}
    static boolean valid(String name){return name!=null&&!name.isBlank()&&name.matches("[A-Za-z0-9_ -]{1,24}");}
    static void remember(Map<String,String> roster,String name){
        if(valid(name))roster.putIfAbsent(name.toLowerCase(Locale.ROOT),name);
    }
    static List<String> names(Collection<String> local,Collection<String> shared){
        Map<String,String> names=new LinkedHashMap<>();local.forEach(n->remember(names,n));shared.forEach(n->remember(names,n));return List.copyOf(names.values());
    }
    static int firstFree(Collection<Integer> used,int limit){
        for(int slot=1;slot<=limit;slot++)if(!used.contains(slot))return slot;
        return 0;
    }
    static String autoName(int slot,Collection<String> used){
        int number=Math.max(1,slot);while(true){String name="Bot "+number;if(used.stream().noneMatch(name::equalsIgnoreCase))return name;number++;}
    }
}
