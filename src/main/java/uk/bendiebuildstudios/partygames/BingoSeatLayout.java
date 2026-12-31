package uk.bendiebuildstudios.partygames;

import java.util.Collection;
import java.util.List;
import java.util.Comparator;

/** Pick only table lists in the current dimension. Hall-specific chair dictionaries are excluded. */
final class BingoSeatLayout {
    private BingoSeatLayout(){}
    static List<String> orderedKeys(Collection<String> keys,String suffix,String preferred){
        return keys.stream().filter(k->k.endsWith(suffix)&&k.length()>suffix.length()
                &&k.substring(0,k.length()-suffix.length()).matches("[A-Za-z0-9_-]+"))
            .sorted(Comparator.comparing((String k)->!k.equals(preferred)).thenComparing(Comparator.naturalOrder())).toList();
    }
}
