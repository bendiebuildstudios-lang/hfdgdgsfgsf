package uk.bendiebuildstudios.partygames;
import java.util.Locale;

/** Pure drawing-game rules, independent from Minecraft or the relay. */
final class PartyDrawingRules {
    private PartyDrawingRules(){}
    static int chainFor(int player,int phase,int size){return Math.floorMod(player-phase,size);}
    static int score(long timeLeft){return 100+(int)Math.max(0,Math.min(100,timeLeft/750));}
    static String guessKey(String text){return text==null?"":text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");}
    static boolean validStroke(int x,int y,int x2,int y2,int pen,int weight,int palette){
        return x>=0&&x<=1000&&y>=0&&y<=1000&&x2>=0&&x2<=1000&&y2>=0&&y2<=1000&&pen>=0&&pen<palette&&((weight>=1&&weight<=4)||(weight==0&&x==x2&&y==y2));
    }
}
