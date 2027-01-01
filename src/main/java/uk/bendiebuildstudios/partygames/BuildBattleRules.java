package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Pure Build Battle geometry, compact boards, trusted command validation and vote scoring. */
final class BuildBattleRules {
    static final int SIZE=27,HEIGHT=50,CELLS=SIZE*SIZE*HEIGHT,MAX_PLAYERS=12,MAX_BLOCKS=1500;
    static final int THEME_TICKS=20*20,BUILD_TICKS=20*180,TRAVEL_TICKS=20*30,REVIEW_TICKS=20*20,RESULT_TICKS=20*4,FINISH_TICKS=20*15;
    static final List<String> RATINGS=List.of("red_terracotta","pink_terracotta","lime_terracotta","green_terracotta","purple_terracotta","yellow_terracotta");
    static final List<String> RATING_LABELS=List.of("SUPER POOP","BAD","OKAY","GOOD","EPIC","LEGENDARY");
    static final int[] RATING_COLORS={0xffe94d4d,0xffea8fba,0xffa8df44,0xff248b43,0xffa45cd7,0xffffdb4d};
    static final List<String> PALETTE=List.of(
        "red_wool","brown_wool","green_wool","lime_wool","yellow_wool","pink_wool","white_wool","blue_wool","black_wool",
        "orange_wool","magenta_wool","light_blue_wool","gray_wool","light_gray_wool","cyan_wool","purple_wool",
        "white_concrete","orange_concrete","magenta_concrete","light_blue_concrete","yellow_concrete","lime_concrete","pink_concrete","gray_concrete","light_gray_concrete","cyan_concrete","purple_concrete","blue_concrete","brown_concrete","green_concrete","red_concrete","black_concrete",
        "oak_planks","spruce_planks","birch_planks","jungle_planks","acacia_planks","dark_oak_planks","mangrove_planks","cherry_planks","bamboo_planks","crimson_planks","warped_planks",
        "oak_log","spruce_log","birch_log","jungle_log","acacia_log","dark_oak_log","mangrove_log","cherry_log",
        "stone","cobblestone","smooth_stone","stone_bricks","mossy_stone_bricks","bricks","sandstone","red_sandstone","smooth_sandstone","smooth_quartz","quartz_block","purpur_block","end_stone_bricks","deepslate_bricks","polished_blackstone_bricks","mud_bricks",
        "white_terracotta","orange_terracotta","magenta_terracotta","light_blue_terracotta","yellow_terracotta","lime_terracotta","pink_terracotta","gray_terracotta","light_gray_terracotta","cyan_terracotta","purple_terracotta","blue_terracotta","brown_terracotta","green_terracotta","red_terracotta","black_terracotta",
        "grass_block","dirt","coarse_dirt","podzol","moss_block","sand","red_sand","gravel","clay","snow_block","ice","packed_ice","blue_ice",
        "gold_block","iron_block","diamond_block","emerald_block","lapis_block","redstone_block","copper_block","amethyst_block","coal_block","obsidian","crying_obsidian","sea_lantern","glowstone","shroomlight",
        "glass","white_stained_glass","red_stained_glass","blue_stained_glass","green_stained_glass","yellow_stained_glass","pink_stained_glass","black_stained_glass",
        "oak_leaves","spruce_leaves","birch_leaves","jungle_leaves","acacia_leaves","dark_oak_leaves","cherry_leaves","azalea_leaves","flowering_azalea_leaves"
    );
    static boolean overlap(int ax,int ay,int az,int bx,int by,int bz){
        return Math.abs((long)ax-bx)<SIZE&&Math.abs((long)ay-by)<HEIGHT&&Math.abs((long)az-bz)<SIZE;
    }
    static String travelCommand(String kind,String target){
        if(kind==null||target==null)return "";
        return switch(kind){
            case "warp"->target.matches("[A-Za-z0-9_-]{1,48}")?"warp "+target:"";
            case "visit"->target.matches("[A-Za-z0-9_]{1,16}")?"visit "+target:"";
            default->"";
        };
    }
    static boolean inside(int x,int y,int z){return x>=0&&x<SIZE&&y>=0&&y<HEIGHT&&z>=0&&z<SIZE;}
    static int cell(int x,int y,int z){return y*SIZE*SIZE+z*SIZE+x;}
    static boolean canPlace(Map<Integer,String> blocks,int cell,String block){
        if(cell<0||cell>=CELLS||blocks.size()>=MAX_BLOCKS||!PALETTE.contains(block)||blocks.containsKey(cell))return false;
        int x=cell%SIZE,y=cell/(SIZE*SIZE),z=cell/SIZE%SIZE;
        if(y==0)return true;
        for(int[] d:new int[][]{{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}})
            if(inside(x+d[0],y+d[1],z+d[2])&&blocks.containsKey(cell(x+d[0],y+d[1],z+d[2])))return true;
        return false;
    }
    // 3 base36 cell characters plus 2 palette characters; max 7,500 bytes per plot.
    static String pack(Map<Integer,String> board){
        if(board.size()>MAX_BLOCKS)throw new IllegalArgumentException("Build too large");
        StringBuilder out=new StringBuilder(board.size()*5);
        board.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->{int n=e.getKey(),color=PALETTE.indexOf(e.getValue());if(n<0||n>=CELLS||color<0)throw new IllegalArgumentException("Invalid block");String code=Integer.toString(n,36);String c=Integer.toString(color,36);out.append("0".repeat(3-code.length())).append(code).append("0".repeat(2-c.length())).append(c);});
        return out.toString();
    }
    static Map<Integer,String> unpack(String data){
        if(data==null||data.length()%5!=0||data.length()>MAX_BLOCKS*5)throw new IllegalArgumentException("Invalid battle board");
        var out=new LinkedHashMap<Integer,String>();int prior=-1;
        for(int i=0;i<data.length();i+=5){String code=data.substring(i,i+3);if(!code.matches("[0-9a-z]{3}")||!data.substring(i+3,i+5).matches("[0-9a-z]{2}"))throw new IllegalArgumentException();int n=Integer.parseInt(code,36),color=Integer.parseInt(data.substring(i+3,i+5),36);if(n<=prior||n>=CELLS||color<0||color>=PALETTE.size())throw new IllegalArgumentException("Invalid cell");out.put(n,PALETTE.get(color));prior=n;}
        return out;
    }
    static int themeWinner(List<Integer> offered,Map<String,Integer> votes,long seed){
        if(offered.isEmpty())throw new IllegalArgumentException();
        var counts=new LinkedHashMap<Integer,Integer>();for(int option:offered)counts.put(option,0);
        for(int option:votes.values())if(counts.containsKey(option))counts.merge(option,1,Integer::sum);
        int high=Collections.max(counts.values());var tied=counts.entrySet().stream().filter(e->e.getValue()==high).map(Map.Entry::getKey).toList();
        return tied.get(new Random(seed).nextInt(tied.size()));
    }
    static boolean validVote(String judge,String subject,int stars,Set<String> live,Map<String,Integer> ballots){
        return judge!=null&&subject!=null&&!judge.equals(subject)&&stars>=1&&stars<=6
            &&live.contains(judge)&&live.contains(subject)&&!ballots.containsKey(judge);
    }
    record Score(int sum,int count){
        Score{if(count<0||count>MAX_PLAYERS-1||sum<count||sum>count*6)throw new IllegalArgumentException("Invalid score");}
        double average(){return count==0?0:(double)sum/count;}
    }
    static Score score(Map<String,Integer> ballots){
        int sum=0;for(int n:ballots.values()){if(n<1||n>6)throw new IllegalArgumentException();sum+=n;}
        return new Score(sum,ballots.size());
    }
    static int compare(Score a,Score b){
        if(a.count()==0||b.count()==0)return Integer.compare(a.count(),b.count());
        return Long.compare((long)a.sum()*b.count(),(long)b.sum()*a.count());
    }
    static Set<String> winners(Map<String,Score> scores){
        Set<String> result=new LinkedHashSet<>();Score best=null;
        for(var e:scores.entrySet()){if(best==null||compare(e.getValue(),best)>0){best=e.getValue();result.clear();result.add(e.getKey());}
            else if(compare(e.getValue(),best)==0)result.add(e.getKey());}
        return result;
    }
    static Map<Integer,String> botBuild(int theme,int difficulty,long seed){
        var model=MemoryBuildersRules.botPlan(MemoryBuildersRules.pattern(theme),difficulty,seed);
        int small=MemoryBuildersRules.SIZE,d=(SIZE-small)/2;
        var out=new LinkedHashMap<Integer,String>();
        for(var e:model.entrySet()){
            int n=e.getKey(),x=n%small+d,z=n/small%small+d,y=n/(small*small);
            out.put(y*SIZE*SIZE+z*SIZE+x,e.getValue());
        }
        return out;
    }
}
