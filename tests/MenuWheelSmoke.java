package uk.bendiebuildstudios.partygames;
import java.nio.file.Files;
import java.nio.file.Path;
public final class MenuWheelSmoke {
    public static void main(String[] args)throws Exception{
        for(int count=0;count<70;count++)for(int page=0;page<Math.max(1,count);page++){
            int last=Math.max(0,count-1);
            if(MenuWheel.page(page,count,1)!=Math.max(0,page-1)||MenuWheel.page(page,count,-1)!=Math.min(last,page+1)||MenuWheel.page(page,count,0)!=page)throw new AssertionError("Wheel direction/limits");
            if(MenuWheel.page(page,count,Double.NaN)!=page)throw new AssertionError("Invalid delta");
        }
        for(String name:new String[]{"PartyGamesMenuScreen","PartyRideShopScreen","TntTagShopScreen","PartyCheckersScreen","BuildBattleWallShop","SharedPartyGame","PartyGiftScreen","PartyMinigameMapScreen","HungerLobbyScreen","HungerArsenalScreen","QuickDuelScreen","BuildBattle"}){
            String s=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/"+name+".java"));
            if(!s.contains("mouseScrolled(double mx,double my,double sx,double sy)")||!s.contains("MenuWheel.page("))throw new AssertionError("No wheel paging: "+name);
        }
        System.out.println("Menu wheel paging bounds and menu integration passed.");
    }
}
