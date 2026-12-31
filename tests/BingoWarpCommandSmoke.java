package uk.bendiebuildstudios.partygames;
public final class BingoWarpCommandSmoke {
    public static void main(String[] args){
        if(!BingoWarpCommand.normalize("visit bendie").equals("/visit bendie"))throw new AssertionError();
        if(!BingoWarpCommand.normalize(" /warp Disney ").equals("/warp Disney"))throw new AssertionError();
        for(String bad:new String[]{"","/","/visit\nbendie","/visit §ab","/visit\tname","//visit x"})if(!BingoWarpCommand.normalize(bad).isEmpty())throw new AssertionError(bad);
        System.out.println("Bingo travel command validation passed");
    }
}
