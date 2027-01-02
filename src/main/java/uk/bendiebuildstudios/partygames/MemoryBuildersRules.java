package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Matching relative positions and block types; extra and missing blocks reduce accuracy. */
final class MemoryBuildersRules {
    static final int SIZE=9, CELLS=SIZE*SIZE*SIZE;
    static boolean overlap(int ax,int ay,int az,int bx,int by,int bz){
        return Math.abs((long)ax-bx)<SIZE&&Math.abs((long)ay-by)<SIZE&&Math.abs((long)az-bz)<SIZE;
    }
    static boolean validSelection(long dx,long dy,long dz){return dx==SIZE&&dz==SIZE&&(dy==1||dy==SIZE);}
    static int centerCell(){return SIZE/2;}
    static int practiceBotCapacity(int plots){return Math.max(0,plots-1);}
    // Odd-width models align exactly with cell 4. Even widths have the unavoidable
    // half-block offset; put the spare cell consistently on the positive edge.
    static int centeredStart(int span){return (SIZE-span)/2;}
    /** Decorative ocean monument: never enters the reference/score/inventory maps. */
    static final Map<Integer,String> MONUMENT=monument();
    private static Map<Integer,String> monument(){
        var blocks=new LinkedHashMap<Integer,String>();
        String prism="prismarine",brick="prismarine_bricks",dark="dark_prismarine",light="sea_lantern";
        for(int x=0;x<SIZE;x++)for(int z=0;z<SIZE;z++){
            boolean edge=x==0||z==0||x==SIZE-1||z==SIZE-1;
            blocks.put(cell(x,0,z),edge?dark:brick);
        }
        // Four open archways; stepped, lit corners leave the centre and Guardian
        // beam above the structure unobstructed.
        for(int x:new int[]{1,7})for(int z:new int[]{1,7}){
            for(int y=1;y<=4;y++)blocks.put(cell(x,y,z),y==3?light:prism);
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(Math.abs(dx)+Math.abs(dz)<=1)blocks.put(cell(x+dx,5,z+dz),dark);
            blocks.put(cell(x,6,z),light);
        }
        for(int i=2;i<=6;i++){
            blocks.put(cell(i,4,1),i==4?light:brick);blocks.put(cell(i,4,7),i==4?light:brick);
            blocks.put(cell(1,4,i),i==4?light:brick);blocks.put(cell(7,4,i),i==4?light:brick);
        }
        for(int x:new int[]{2,6})for(int z:new int[]{2,6})blocks.put(cell(x,1,z),light);
        // Sunken altar, with an open vertical shaft rather than a solid roof.
        for(int x=3;x<=5;x++)for(int z=3;z<=5;z++)blocks.put(cell(x,1,z),x==4&&z==4?light:dark);
        return Collections.unmodifiableMap(blocks);
    }
    private static final List<String> PATTERN_NAMES=List.of(
        "Cherry Apple","Garden Mushroom","Bumblebee","Little Sailboat",
        "Lucky Duck","Mini Rocket","Apple Tree","Castle Gate",
        "Friendly Dinosaur","Rainbow Bridge","Party Cupcake","Windmill",
        "Treasure Chest","Little Penguin","Lighthouse","Hot Air Balloon",
        "Tea Cup","Picnic Table","Garden Flower","Kitchen Chair","Birdhouse","Mailbox",
        "Wrapped Present","Bedside Lamp","Footbridge","Toy Car","Little Boat","Simple House",
        "Ice Cream Cone","Snowman","Flower Pot","Watering Can","Toy Train","Pencil Holder",
        "Park Bench","Small Tent","Bookshelf","Garden Well","Toy Drum","Tiny Robot");
    private static final Set<String> COLORS=Set.of("red_wool","brown_wool","green_wool","lime_wool",
        "yellow_wool","pink_wool","white_wool","blue_wool","black_wool");

    static int cell(int x,int y,int z){return y*SIZE*SIZE+z*SIZE+x;}
    static boolean inside(int x,int y,int z){return x>=0&&x<SIZE&&y>=0&&y<SIZE&&z>=0&&z<SIZE;}
    static int accuracy(Map<Integer,String> target,Map<Integer,String> build){
        var all=new HashSet<Integer>(target.keySet());all.addAll(build.keySet());
        if(all.isEmpty())return 100;
        long correct=all.stream().filter(k->target.containsKey(k)&&Objects.equals(target.get(k),build.get(k))).count();
        return (int)(100*correct/all.size());
    }
    static final int MEMORY_TITLE_TICKS=80,MEMORY_COUNTDOWN_TICKS=120;
    static int memoryTicks(int round){return MEMORY_TITLE_TICKS+MEMORY_COUNTDOWN_TICKS;}
    static int buildTicks(int round){return 20*Math.max(8,45-4*(round-1));}
    static Map<String,Integer> inventory(Map<Integer,String> target){
        Map<String,Integer> counts=new LinkedHashMap<>();
        for(String block:target.values())counts.merge(block,1,Integer::sum);
        return counts;
    }
    static int patternCount(){return PATTERN_NAMES.size();}
    static String patternName(int round){return PATTERN_NAMES.get(Math.floorMod(round-1,PATTERN_NAMES.size()));}

    /** One stable shuffled deck per match; no repeats before every model has appeared. */
    static int patternIndexForRound(int round,long seed){
        int count=patternCount();
        List<Integer> deck=new ArrayList<>(count);
        for(int i=0;i<count;i++)deck.add(i);
        Collections.shuffle(deck,new Random(seed));
        return deck.get((int)Math.floorMod((long)round-1,count));
    }
    static Map<Integer,String> patternForRound(int round,long seed){
        return pattern(patternIndexForRound(round,seed)+1);
    }
    static String patternNameForRound(int round,long seed){
        return PATTERN_NAMES.get(patternIndexForRound(round,seed));
    }

    private static void put(Map<Integer,String> out,int x,int y,int z,String color){
        if(!inside(x,y,z))throw new IllegalArgumentException("Pattern outside 9×9×9: "+x+","+y+","+z);
        String block=color+"_wool";
        if(!COLORS.contains(block))throw new IllegalArgumentException("Unsupported palette: "+color);
        out.put(cell(x,y,z),block);
    }
    private static void box(Map<Integer,String> out,int x0,int y0,int z0,int x1,int y1,int z1,String color){
        for(int y=y0;y<=y1;y++)for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++)put(out,x,y,z,color);
    }
    private static void cross(Map<Integer,String> out,int x,int y,int z,String color){
        put(out,x,y,z,color);put(out,x-1,y,z,color);put(out,x+1,y,z,color);
        put(out,x,y,z-1,color);put(out,x,y,z+1,color);
    }
    private static Map<Integer,String> ordered(Map<Integer,String> source){
        // Floor-up order makes the virtual NPC build look like a person assembling it.
        Map<Integer,String> out=new LinkedHashMap<>();
        source.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->out.put(e.getKey(),e.getValue()));
        return out;
    }
    /** Each original reference is a compact, genuinely 3D model that fits the plot. */
    static Map<Integer,String> pattern(int round){
        Map<Integer,String> out=new LinkedHashMap<>();
        switch(Math.floorMod(round-1,PATTERN_NAMES.size())){
            case 0->{ // Rounded cherry apple with a stem, shine and leaf.
                cross(out,3,0,3,"red");box(out,2,1,2,4,1,4,"red");cross(out,3,2,3,"red");
                put(out,2,1,2,"pink");put(out,3,3,3,"brown");put(out,3,4,3,"brown");
                put(out,4,4,3,"green");put(out,4,4,4,"lime");
            }
            case 1->{ // Cap overhangs a chunky stalk.
                box(out,3,0,3,4,2,4,"white");
                box(out,2,3,2,5,3,5,"red");box(out,3,4,3,4,4,4,"red");
                put(out,2,3,3,"white");put(out,4,3,5,"white");put(out,4,4,4,"white");
            }
            case 2->{ // Striped body, two wings, eyes and stinger.
                for(int z=2;z<=5;z++)box(out,3,1,z,4,2,z,z%2==0?"yellow":"black");
                box(out,3,1,1,4,2,1,"yellow");put(out,3,2,1,"black");put(out,4,2,1,"black");
                box(out,1,3,3,2,3,4,"white");box(out,5,3,3,6,3,4,"white");
                put(out,3,1,6,"black");
            }
            case 3->{ // Hull, mast and sail rising above the waterline.
                box(out,3,0,1,4,0,6,"brown");box(out,2,1,2,5,1,5,"brown");
                put(out,3,1,1,"brown");put(out,4,1,6,"brown");
                box(out,3,2,3,3,5,3,"brown");
                box(out,4,2,3,5,2,3,"white");box(out,4,3,3,5,3,3,"white");put(out,4,4,3,"white");
                put(out,3,6,3,"red");put(out,4,6,3,"red");
            }
            case 4->{ // Round body, raised head, two eyes and duck bill.
                cross(out,3,0,3,"yellow");box(out,2,1,2,4,1,4,"yellow");
                cross(out,3,2,3,"yellow");box(out,3,2,1,4,3,2,"yellow");
                put(out,3,3,1,"black");put(out,4,3,1,"black");
                put(out,3,2,0,"red");put(out,4,2,0,"red");put(out,3,2,5,"yellow");
            }
            case 5->{ // Four fins, tall hull, nose and blue window.
                box(out,3,0,3,4,0,4,"red");box(out,3,1,3,4,4,4,"white");
                box(out,3,5,3,4,5,4,"red");put(out,3,6,3,"red");
                put(out,2,0,3,"red");put(out,5,0,4,"red");put(out,4,0,2,"red");put(out,3,0,5,"red");
                put(out,3,3,3,"blue");put(out,4,3,3,"blue");put(out,3,4,3,"blue");
            }
            case 6->{ // A full canopy with bright leaves and fruit.
                box(out,3,0,3,3,3,3,"brown");cross(out,3,3,3,"green");
                box(out,2,4,2,4,4,4,"green");cross(out,3,5,3,"lime");put(out,3,6,3,"green");
                put(out,2,4,2,"red");put(out,4,4,3,"red");put(out,3,3,4,"red");
                put(out,2,3,3,"lime");put(out,4,3,3,"lime");
            }
            case 7->{ // Two hollow-looking gate towers, crenels and a small arch.
                box(out,1,0,3,2,3,4,"white");box(out,5,0,3,6,3,4,"white");
                box(out,3,2,3,4,3,4,"white");put(out,1,4,3,"red");put(out,2,4,4,"red");
                put(out,5,4,4,"red");put(out,6,4,3,"red");put(out,3,3,3,"brown");put(out,4,3,3,"brown");
            }
            case 8->{ // Long body, legs, side tail, neck and head.
                box(out,2,1,2,4,2,3,"green");box(out,2,0,2,2,0,3,"lime");box(out,4,0,2,4,0,3,"lime");
                put(out,1,1,3,"lime");put(out,0,1,4,"green");
                box(out,4,2,1,4,4,2,"green");box(out,4,4,0,5,4,1,"lime");
                put(out,5,4,0,"black");put(out,3,2,2,"lime");put(out,2,2,3,"lime");
            }
            case 9->{ // Two parallel colored arches with solid stepping stones.
                for(int z=3;z<=4;z++){
                    put(out,0,0,z,"red");put(out,1,0,z,"red");put(out,1,1,z,"pink");
                    put(out,2,2,z,"yellow");put(out,3,3,z,"lime");put(out,4,3,z,"green");
                    put(out,5,2,z,"blue");put(out,6,1,z,"pink");put(out,6,0,z,"red");put(out,7,0,z,"red");
                }
                box(out,2,0,3,5,0,4,"white");put(out,3,0,2,"blue");put(out,4,0,5,"blue");
            }
            case 10->{ // Wrapper, frosted top, icing swirl and cherry.
                box(out,2,0,2,4,0,4,"brown");box(out,2,1,2,4,1,4,"pink");
                box(out,2,2,2,4,2,4,"white");cross(out,3,3,3,"pink");put(out,3,4,3,"red");
                put(out,2,2,2,"pink");put(out,4,2,4,"pink");put(out,4,1,3,"brown");
            }
            case 11->{ // Square mill tower, slanted cap and four blade spokes.
                box(out,2,0,3,4,1,4,"brown");box(out,3,2,3,4,3,4,"white");
                box(out,3,4,3,4,4,4,"blue");put(out,3,5,3,"blue");
                put(out,3,3,2,"brown");box(out,3,4,2,3,6,2,"white");box(out,3,0,2,3,2,2,"white");
                box(out,0,3,2,2,3,2,"white");box(out,4,3,2,6,3,2,"white");
            }
            case 12->{ // Deep box, black lid seam, brass corner trim and lock.
                box(out,2,0,2,5,0,4,"brown");box(out,2,1,2,5,1,4,"brown");
                box(out,2,2,2,5,2,4,"black");box(out,2,3,2,5,3,4,"brown");
                for(int x:new int[]{2,5})for(int z:new int[]{2,4}){put(out,x,1,z,"yellow");put(out,x,3,z,"yellow");}
                put(out,3,2,2,"yellow");put(out,4,2,2,"yellow");
            }
            case 13->{ // Small penguin with contrasting breast, flippers and bill.
                put(out,2,0,2,"yellow");put(out,4,0,2,"yellow");
                box(out,2,0,3,4,2,4,"black");box(out,3,1,2,3,2,2,"white");
                box(out,2,3,3,4,4,4,"black");put(out,2,4,3,"white");put(out,4,4,3,"white");
                put(out,3,3,2,"yellow");put(out,1,1,3,"black");put(out,5,1,3,"black");
                put(out,3,0,2,"white");
            }
            case 14->{ // Striped tower with a glowing observation room and red roof.
                box(out,3,0,3,4,0,4,"white");box(out,3,1,3,4,1,4,"red");
                box(out,3,2,3,4,2,4,"white");box(out,3,3,3,4,3,4,"red");
                box(out,3,4,3,4,4,4,"white");box(out,2,5,2,5,5,5,"blue");
                box(out,3,6,3,4,6,4,"yellow");box(out,3,7,3,4,7,4,"red");
            }
            case 15->{ // Basket and rounded colorful balloon, with hanging ropes.
                box(out,3,0,3,4,0,4,"brown");
                for(int x:new int[]{3,4})for(int z:new int[]{3,4})put(out,x,1,z,"brown");
                cross(out,3,2,3,"pink");box(out,2,3,2,4,3,4,"pink");
                box(out,2,4,2,4,4,4,"yellow");box(out,2,5,2,4,5,4,"pink");
                cross(out,3,6,3,"yellow");put(out,3,7,3,"pink");
                put(out,3,2,4,"brown");put(out,4,2,3,"brown");
            }
            case 16->{ // Tea cup: hollow squared mug, matching handle.
                box(out,3,0,3,5,0,5,"blue");
                for(int y=1;y<=2;y++) for(int x=3;x<=5;x++)for(int z=3;z<=5;z++)
                    if(x==3||x==5||z==3||z==5)put(out,x,y,z,"blue");
                put(out,6,1,4,"blue");put(out,6,2,4,"blue");
            }
            case 17->{ // Table with four short legs.
                for(int x:new int[]{2,6})for(int z:new int[]{3,5})box(out,x,0,z,x,1,z,"brown");
                box(out,2,2,3,6,2,5,"brown");
            }
            case 18->{ // Flower with a stem and thick petals.
                box(out,4,0,4,4,2,4,"green");put(out,3,1,4,"lime");put(out,5,2,4,"lime");
                cross(out,4,3,4,"pink");cross(out,4,4,4,"pink");put(out,4,4,4,"yellow");
            }
            case 19->{ // Chair: four legs, flat seat and tall back.
                for(int x:new int[]{3,5})for(int z:new int[]{3,5})put(out,x,0,z,"brown");
                box(out,3,1,3,5,1,5,"brown");box(out,3,2,5,5,3,5,"brown");
            }
            case 20->{ // Birdhouse on a pole with a small opening.
                box(out,4,0,4,4,1,4,"brown");
                box(out,3,2,3,5,2,5,"brown");box(out,3,3,3,5,3,5,"yellow");
                put(out,4,3,3,"black");box(out,3,4,3,5,4,5,"red");
                box(out,4,5,3,4,5,5,"red");
            }
            case 21->{ // Mailbox on a post with a simple raised flag.
                box(out,4,0,4,4,1,4,"brown");box(out,2,2,3,6,2,5,"blue");
                box(out,3,3,3,5,3,5,"blue");put(out,4,2,3,"white");
                put(out,6,3,4,"red");put(out,6,4,4,"red");
            }
            case 22->{ // Compact present with crossed wrapping ribbons.
                box(out,3,0,3,5,2,5,"pink");
                box(out,4,0,3,4,2,5,"yellow");box(out,3,2,4,5,2,4,"yellow");
                put(out,3,3,4,"yellow");put(out,5,3,4,"yellow");
            }
            case 23->{ // Lamp: flat base, stalk, and bright shade.
                cross(out,4,0,4,"brown");box(out,4,1,4,4,3,4,"brown");
                box(out,3,4,3,5,4,5,"yellow");cross(out,4,5,4,"white");
            }
            case 24->{ // Footbridge with end supports and side railings.
                box(out,2,0,3,2,1,5,"brown");box(out,6,0,3,6,1,5,"brown");
                box(out,2,2,3,6,2,5,"brown");
                for(int x:new int[]{2,4,6})for(int z:new int[]{3,5})put(out,x,3,z,"white");
            }
            case 25->{ // Toy car with four black wheels and a cab.
                for(int x:new int[]{2,6})for(int z:new int[]{3,5})put(out,x,0,z,"black");
                box(out,2,1,3,6,1,5,"red");box(out,3,2,3,5,2,5,"red");
                box(out,4,2,3,4,2,5,"blue");
            }
            case 26->{ // Plain boat with a flat deck and blue seat.
                box(out,3,0,2,5,0,6,"brown");
                box(out,2,1,3,6,1,5,"brown");box(out,3,1,2,5,1,2,"brown");
                box(out,3,1,6,5,1,6,"brown");box(out,3,2,4,5,2,4,"blue");
            }
            case 27->{ // Simple little house with door and stepped roof.
                box(out,3,0,3,5,1,5,"white");put(out,4,0,3,"brown");put(out,4,1,3,"brown");
                box(out,2,2,3,6,2,5,"red");box(out,3,3,3,5,3,5,"red");box(out,4,4,3,4,4,5,"red");
            }
            case 28->{ // Ice cream with cone and a scoop.
                put(out,4,0,4,"brown");cross(out,4,1,4,"brown");
                box(out,3,2,3,5,2,5,"pink");cross(out,4,3,4,"pink");put(out,4,4,4,"red");
            }
            case 29->{ // Two snowballs, a simple hat and carrot nose.
                cross(out,4,0,4,"white");box(out,3,1,3,5,1,5,"white");
                cross(out,4,2,4,"white");box(out,3,3,3,5,3,5,"white");
                put(out,4,3,2,"red");put(out,3,3,3,"black");put(out,5,3,3,"black");
                cross(out,4,4,4,"black");put(out,4,5,4,"black");
            }
            case 30->{ // Flower pot and one small blue flower.
                box(out,3,0,3,5,0,5,"brown");box(out,3,1,3,5,1,5,"brown");
                put(out,4,1,4,"green");put(out,4,2,4,"green");cross(out,4,3,4,"blue");
                put(out,4,3,4,"yellow");
            }
            case 31->{ // Small watering can with a nozzle and handle.
                box(out,3,0,3,5,1,5,"blue");put(out,2,1,4,"blue");put(out,1,2,4,"blue");
                put(out,6,1,4,"blue");put(out,6,2,4,"blue");put(out,5,2,4,"blue");
            }
            case 32->{ // Engine with three pairs of wheels and a smokestack.
                for(int x:new int[]{2,4,6})for(int z:new int[]{3,5})put(out,x,0,z,"black");
                box(out,2,1,3,6,1,5,"red");box(out,2,2,3,3,2,5,"red");
                put(out,6,2,4,"black");put(out,6,3,4,"black");
            }
            case 33->{ // Pencil holder with visible sticks of different lengths.
                box(out,3,0,3,5,0,5,"blue");cross(out,4,1,4,"blue");
                box(out,3,2,4,3,3,4,"red");box(out,5,2,4,5,4,4,"yellow");
                box(out,4,2,3,4,3,3,"green");
            }
            case 34->{ // Park bench with seat, legs, and backrest.
                for(int x:new int[]{2,6})for(int z:new int[]{3,5})put(out,x,0,z,"black");
                box(out,2,1,3,6,1,5,"brown");box(out,2,2,5,6,2,5,"brown");
            }
            case 35->{ // A-frame tent with a colored canopy.
                for(int z=3;z<=5;z++){
                    put(out,2,0,z,"green");put(out,3,1,z,"green");put(out,4,2,z,"green");
                    put(out,5,1,z,"green");put(out,6,0,z,"green");
                }
                box(out,3,0,3,5,0,5,"brown");
            }
            case 36->{ // Bookshelf with shelf boards and colorful books.
                box(out,2,0,4,6,0,5,"brown");box(out,2,2,4,6,2,5,"brown");
                for(int x:new int[]{2,6})box(out,x,1,4,x,1,5,"brown");
                for(int x=3;x<=5;x++)box(out,x,1,4,x,1,5,x==3?"red":x==4?"green":"blue");
            }
            case 37->{ // Simple garden well with posts and a canopy.
                box(out,3,0,3,5,0,5,"white");put(out,4,0,4,"blue");
                box(out,3,1,4,3,2,4,"brown");box(out,5,1,4,5,2,4,"brown");
                box(out,3,3,3,5,3,5,"red");
            }
            case 38->{ // Toy drum with rim and two short drumsticks.
                box(out,3,0,3,5,0,5,"yellow");box(out,3,1,3,5,1,5,"red");
                box(out,3,2,3,5,2,5,"white");put(out,3,3,4,"brown");put(out,4,3,4,"brown");
            }
            case 39->{ // Friendly little robot with antenna and simple eyes.
                put(out,3,0,4,"blue");put(out,5,0,4,"blue");box(out,3,1,4,5,2,5,"white");
                box(out,3,3,4,5,3,5,"blue");put(out,3,3,4,"black");put(out,5,3,4,"black");
                put(out,2,2,4,"blue");put(out,6,2,4,"blue");put(out,4,4,4,"yellow");
            }
            default->throw new IllegalStateException("Unknown model");
        }
        return ordered(center(out));
    }

    private static Map<Integer,String> center(Map<Integer,String> source){
        if(source.isEmpty())return source;
        int minX=SIZE,maxX=0,minZ=SIZE,maxZ=0;
        for(int index:source.keySet()){
            int x=index%SIZE,z=(index/SIZE)%SIZE;
            minX=Math.min(minX,x);maxX=Math.max(maxX,x);minZ=Math.min(minZ,z);maxZ=Math.max(maxZ,z);
        }
        int dx=centeredStart(maxX-minX+1)-minX,dz=centeredStart(maxZ-minZ+1)-minZ;
        Map<Integer,String> out=new LinkedHashMap<>();
        for(var e:source.entrySet()){
            int n=e.getKey(),x=n%SIZE+dx,y=n/(SIZE*SIZE),z=(n/SIZE)%SIZE+dz;
            if(!inside(x,y,z))throw new IllegalArgumentException("Centered model outside build volume");
            out.put(cell(x,y,z),e.getValue());
        }
        return out;
    }

    /** A deterministic, legal imperfect plan. Correct blocks reserve their palette;
     *  every deliberate error spends only leftover blocks from the target inventory. */
    static Map<Integer,String> botPlan(Map<Integer,String> target,int difficulty,long seed){
        Objects.requireNonNull(target);
        int level=Math.max(0,Math.min(2,difficulty));
        var keys=new ArrayList<Integer>();
        for(var e:target.entrySet())if(e.getKey()!=null&&e.getKey()>=0&&e.getKey()<CELLS&&e.getValue()!=null&&COLORS.contains(e.getValue()))keys.add(e.getKey());
        Collections.sort(keys);
        if(keys.isEmpty())return new LinkedHashMap<>();
        Random rng=new Random(seed^(0x9e3779b97f4a7c15L*(level+1)));
        double aim=switch(level){case 0->0.44+rng.nextDouble()*0.12;case 1->0.64+rng.nextDouble()*0.09;default->0.79+rng.nextDouble()*0.09;};
        int mistakes=Math.max(1,(int)Math.ceil(keys.size()*(1.0-aim)));
        var shuffled=new ArrayList<>(keys);Collections.shuffle(shuffled,rng);
        var errors=new LinkedHashSet<>(shuffled.subList(0,mistakes));
        Map<String,Integer> available=new TreeMap<>();
        for(int index:keys)available.merge(target.get(index),1,Integer::sum);
        Map<Integer,String> out=new LinkedHashMap<>();
        for(int index:keys)if(!errors.contains(index))spend(out,available,index,target.get(index));
        for(int index:errors){
            String expected=target.get(index);
            int mode=rng.nextInt(3);
            if(mode==0)continue; // NPC skipped a remembered detail.
            if(mode==2){
                var choices=available.entrySet().stream().filter(e->e.getValue()>0&&!expected.equals(e.getKey())).map(Map.Entry::getKey).toList();
                if(!choices.isEmpty()){spend(out,available,index,choices.get(rng.nextInt(choices.size())));continue;}
            }
            int x=index%SIZE,y=index/(SIZE*SIZE),z=(index/SIZE)%SIZE;
            var options=new ArrayList<Integer>();
            for(int[] d:new int[][]{{1,0,0},{-1,0,0},{0,0,1},{0,0,-1},{0,-1,0},{0,1,0}}){
                int xx=x+d[0],yy=y+d[1],zz=z+d[2];
                if(inside(xx,yy,zz)){
                    int n=cell(xx,yy,zz);
                    if(!target.containsKey(n)&&!out.containsKey(n))options.add(n);
                }
            }
            if(!options.isEmpty())spend(out,available,options.get(rng.nextInt(options.size())),expected);
            // A completely surrounded or unavailable misplaced block is simply omitted.
        }
        return ordered(out);
    }
    private static void spend(Map<Integer,String> out,Map<String,Integer> available,int index,String block){
        if(index<0||index>=CELLS||out.containsKey(index)||available.getOrDefault(block,0)<=0)return;
        out.put(index,block);available.put(block,available.get(block)-1);
    }
}
