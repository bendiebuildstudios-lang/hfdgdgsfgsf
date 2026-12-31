package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Pure shared rules for Build & Guess. No Minecraft or network dependencies. */
final class BuildGuessRules {
    static final int BUILD_TICKS=20*90, REVEAL_TICKS=20*6, FINISH_TICKS=20*8;
    static final List<String> PALETTE=List.of("red_wool","brown_wool","green_wool","lime_wool","yellow_wool","pink_wool","white_wool","blue_wool","black_wool");
    static final List<String> PROMPTS=List.of("apple","tree","flower","house","castle","boat","rocket","robot","snowman","fish","chair","mushroom","cake","heart","star","turtle","duck","cup","bridge","sword","crown","chest","balloon","car","book","cat","dog","bird","umbrella","slide","present","bed","train","windmill","ice cream","lighthouse");
    static String normalise(String s){
        if(s==null||s.length()>80)return "";
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]","").trim().replaceAll("\\s+"," ");
    }
    static boolean matches(String word,String guess){
        String a=normalise(word),b=normalise(guess);
        return !a.isBlank()&&(a.equals(b)||a.replace(" ","").equals(b.replace(" ",""))||b.equals(a+"s")||a.equals(b+"s"));
    }
    static int guessPoints(int ticks){return 100+Math.max(0,Math.min(BUILD_TICKS,ticks))*50/BUILD_TICKS;}
    static boolean canPlace(Map<Integer,String> blocks,int cell,String block){
        if(cell<0||cell>=125||!PALETTE.contains(block)||blocks.containsKey(cell))return false;
        int x=cell%5,y=cell/25,z=(cell/5)%5;
        if(y==0)return true;
        int[][] neighbours={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for(int[] d:neighbours){int a=x+d[0],b=y+d[1],c=z+d[2];if(MemoryBuildersRules.inside(a,b,c)&&blocks.containsKey(MemoryBuildersRules.cell(a,b,c)))return true;}
        return false;
    }
}
