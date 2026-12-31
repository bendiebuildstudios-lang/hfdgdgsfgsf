package uk.bendiebuildstudios.partygames;
import java.util.List;
public final class BingoSeatLayoutSmoke {
    public static void main(String[] args){
        var keys=List.of("disney|overworld","british|overworld","american|overworld","disney|overworld|chairs","american|nether");
        var actual=BingoSeatLayout.orderedKeys(keys,"|overworld","british|overworld");
        if(!actual.equals(List.of("british|overworld","american|overworld","disney|overworld")))throw new AssertionError(actual);
        var all=BingoSeatLayout.orderedKeys(keys,"|overworld","all|overworld");
        if(!all.equals(List.of("american|overworld","british|overworld","disney|overworld")))throw new AssertionError(all);
        if(!BingoSeatLayout.orderedKeys(keys,"|nether","disney|nether").equals(List.of("american|nether")))throw new AssertionError("dimension guard");
        System.out.println("Universal Bingo seat layout checks passed");
    }
}
