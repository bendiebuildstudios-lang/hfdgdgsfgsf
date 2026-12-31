package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Pure shared rules for Build & Guess. No Minecraft or network dependencies. */
final class BuildGuessRules {
    static final int SIZE=15, CELLS=SIZE*SIZE*SIZE;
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
        if(cell<0||cell>=CELLS||!PALETTE.contains(block)||blocks.containsKey(cell))return false;
        int x=cell%SIZE,y=cell/(SIZE*SIZE),z=(cell/SIZE)%SIZE;
        if(y==0)return true;
        int[][] neighbours={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for(int[] d:neighbours){int a=x+d[0],b=y+d[1],c=z+d[2];if(a>=0&&a<SIZE&&b>=0&&b<SIZE&&c>=0&&c<SIZE&&blocks.containsKey(b*SIZE*SIZE+c*SIZE+a))return true;}
        return false;
    }
    // Fixed one-character codes cap a full 3375-cell board at 3375 bytes; the relay allows 64 KiB.
    static String encodeBlocks(Map<Integer,String> blocks){
        char[] data=new char[CELLS];Arrays.fill(data,'0');
        blocks.forEach((i,v)->{int code=PALETTE.indexOf(v);if(i<0||i>=CELLS||code<0)throw new IllegalArgumentException("Invalid building cell");data[i]=(char)('1'+code);});
        return new String(data);
    }
    static Map<Integer,String> decodeBlocks(String data){
        if(data.length()!=CELLS)throw new IllegalArgumentException("Invalid Build & Guess volume");
        Map<Integer,String> blocks=new LinkedHashMap<>();
        for(int i=0;i<CELLS;i++){int code=data.charAt(i)-'0';if(code<0||code>PALETTE.size())throw new IllegalArgumentException("Invalid palette code");if(code>0)blocks.put(i,PALETTE.get(code-1));}
        return blocks;
    }
}
