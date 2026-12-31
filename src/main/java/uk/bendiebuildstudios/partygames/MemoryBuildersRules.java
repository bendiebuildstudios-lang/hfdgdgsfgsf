package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Matching relative positions and block types; extra and missing blocks reduce accuracy. */
final class MemoryBuildersRules {
    static final int SIZE=5, CELLS=125;
    static int cell(int x,int y,int z){return y*25+z*5+x;}
    static boolean inside(int x,int y,int z){return x>=0&&x<5&&y>=0&&y<5&&z>=0&&z<5;}
    static int accuracy(Map<Integer,String> target,Map<Integer,String> build){
        var all=new HashSet<Integer>(target.keySet());all.addAll(build.keySet());
        if(all.isEmpty())return 100;
        long correct=all.stream().filter(k->target.containsKey(k)&&Objects.equals(target.get(k),build.get(k))).count();
        return (int)(100*correct/all.size());
    }
    static int memoryTicks(int round){return 20*Math.max(2,5-(round-1));}
    static int buildTicks(int round){return 20*Math.max(8,30-4*(round-1));}
    static Map<String,Integer> inventory(Map<Integer,String> target){
        Map<String,Integer> counts=new LinkedHashMap<>();for(String block:target.values())counts.merge(block,1,Integer::sum);return counts;
    }
    static Map<Integer,String> pattern(int round){
        Map<Integer,String> out=new LinkedHashMap<>();
        switch(Math.floorMod(round-1,6)){
            case 0->{for(int x=1;x<=3;x++)for(int y=0;y<3;y++)out.put(cell(x,y,2),"red_wool");
                out.put(cell(2,3,2),"brown_wool");out.put(cell(2,4,2),"brown_wool");out.put(cell(3,4,2),"green_wool");}
            case 1->{for(int y=0;y<3;y++)out.put(cell(2,y,2),"green_wool");out.put(cell(1,1,2),"lime_wool");
                out.put(cell(2,3,2),"yellow_wool");out.put(cell(2,4,2),"pink_wool");out.put(cell(1,3,2),"pink_wool");out.put(cell(3,3,2),"pink_wool");}
            case 2->{for(int x=1;x<=3;x++)for(int y=0;y<3;y++)out.put(cell(x,y,2),"white_wool");
                out.put(cell(2,0,2),"brown_wool");for(int x=0;x<5;x++)out.put(cell(x,3,2),"red_wool");for(int x=1;x<=3;x++)out.put(cell(x,4,2),"red_wool");}
            case 3->{for(int y=0;y<3;y++)out.put(cell(2,y,2),"brown_wool");
                for(int x=1;x<=3;x++)for(int z=1;z<=3;z++)out.put(cell(x,3,z),"red_wool");out.put(cell(2,4,2),"white_wool");out.put(cell(1,3,1),"white_wool");}
            case 4->{for(int y=0;y<3;y++)out.put(cell(2,y,2),"brown_wool");
                for(int x=1;x<=3;x++)for(int z=1;z<=3;z++)out.put(cell(x,3,z),"green_wool");out.put(cell(2,4,2),"lime_wool");out.put(cell(3,3,1),"red_wool");}
            default->{for(int x=0;x<5;x++)out.put(cell(x,0,2),"brown_wool");for(int y=1;y<5;y++)out.put(cell(2,y,2),"white_wool");
                for(int x=1;x<=3;x++)out.put(cell(x,2,2),"white_wool");out.put(cell(2,4,2),"blue_wool");out.put(cell(4,1,2),"brown_wool");}
        }
        return out;
    }
}
