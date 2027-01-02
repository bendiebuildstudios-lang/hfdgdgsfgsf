package uk.bendiebuildstudios.partygames;

import java.util.LinkedHashSet;
import java.util.OptionalInt;
import java.util.Set;

/** Retain the real pre-game FOV through overlapping stop/start transitions. */
final class GameFovLease {
    private final Set<String> owners=new LinkedHashSet<>();
    private Integer original;
    int acquire(String owner,int current){
        if(owners.isEmpty())original=current;
        owners.add(owner);
        return 90;
    }
    OptionalInt release(String owner){
        if(!owners.remove(owner)||!owners.isEmpty()||original==null)return OptionalInt.empty();
        int result=original;original=null;return OptionalInt.of(result);
    }
}
