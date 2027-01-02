package uk.bendiebuildstudios.partygames;

import java.util.LinkedHashMap;
import java.util.OptionalInt;

/** Retain the real pre-game FOV through overlapping stop/start transitions. */
final class GameFovLease {
    private final LinkedHashMap<String,Integer> owners=new LinkedHashMap<>();
    private Integer original;
    int acquire(String owner,int current){
        if(owners.isEmpty())original=current;
        int target=owner.equals("ride")?77:90;
        owners.remove(owner);owners.put(owner,target);
        return target;
    }
    OptionalInt release(String owner){
        if(!owners.containsKey(owner))return OptionalInt.empty();
        String latest="";for(String key:owners.keySet())latest=key;
        owners.remove(owner);
        if(owners.isEmpty()&&original!=null){int result=original;original=null;return OptionalInt.of(result);}
        if(!latest.equals(owner))return OptionalInt.empty();
        int next=90;for(int value:owners.values())next=value;
        return OptionalInt.of(next);
    }
}
