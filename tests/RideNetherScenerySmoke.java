package uk.bendiebuildstudios.partygames;
import java.util.*;

public final class RideNetherScenerySmoke {
    private record Box(float x,float y,float z,float w,float h,float d,int c){
        boolean contains(double a,double b,double c){return a>=x-.002&&a<=x+w+.002&&b>=y-.002&&b<=y+h+.002&&c>=z-.002&&c<=z+d+.002;}
    }
    private record Model(String id,float x,float y,float z){}
    private static void need(boolean cond,String why){if(!cond)throw new AssertionError(why);}
    private static boolean covers(List<Box> boxes,double x,double y,double z){return boxes.stream().anyMatch(b->b.contains(x,y,z));}
    public static void main(String[] args){
        Set<String> nativeKinds=new HashSet<>();
        for(long time:new long[]{0,300,2500,8123,16050,32000,64000,128037}){
            var boxes=new ArrayList<Box>();var models=new ArrayList<Model>();
            RideNetherScenery.draw((x,y,z,w,h,d,c)->boxes.add(new Box(x,y,z,w,h,d,c)),(id,x,y,z)->models.add(new Model(id,x,y,z)),time*.0065f,time);
            need(boxes.size()>30&&boxes.size()<650,"bounded cave geometry");
            need(models.size()<=320,"bounded native blocks "+models.size());
            // Exact former sky holes: both side walls meet the lower lava,
            // bottom and ceiling; the same sealed shell covers third person.
            for(double z=-19.9;z<48;z+=.9){
                for(double y=-4.95;y<7.0;y+=.23){
                    need(covers(boxes,-8.38,y,z)&&covers(boxes,8.38,y,z),"side seam exposed "+y+"/"+z);
                }
                for(double x=-8.4;x<8.5;x+=.4)need(covers(boxes,x,-4.88,z)&&covers(boxes,x,7.15,z),"foundation/ceiling leak");
            }
            for(double x=-8.4;x<8.5;x+=.3)for(double y=-4.95;y<7.0;y+=.3)
                need(covers(boxes,x,y,-19.87)&&covers(boxes,x,y,47.87),"rear/front seam exposed");
            for(Box b:boxes){need(Float.isFinite(b.x+b.y+b.z+b.w+b.h+b.d)&&b.w>0&&b.h>0&&b.d>0,"invalid cave box");
                need(b.x+b.w<=-1.5||b.x>=1.5||b.y+b.h<=-1.70||b.y>=3.6||b.z>=45||b.z+b.d<=-3,"cave obstructs lane");}
            int strips=0;for(Model m:models){
                String base=m.id.split("\\[",2)[0];nativeKinds.add(base);
                need(m.x+1<=-1.5||m.x>=1.5||m.y+1<=-1.7||m.y>=3.6,"native geometry obstructs lane");
                if(m.id.startsWith("minecraft:lava[run=")){int run=Integer.parseInt(m.id.substring(m.id.indexOf('=')+1,m.id.length()-1));strips++;need(m.y<-3&&m.z>=-20&&m.z+run<=48&&run<=16,"invalid lava strip");}
            }
            need(strips==40,"both 4-cell rivers completely tiled");
            for(int side:new int[]{-1,1})for(int row=0;row<4;row++){
                float x=side<0?-7.04f+row:3.10f+row;
                for(int z=-20;z<48;z+=16){int at=z,run=Math.min(16,48-z);need(models.stream().anyMatch(m->m.id.equals("minecraft:lava[run="+run+"]")&&Math.abs(m.x-x)<.01&&m.z==at),"lava channel hole");}
            }
        }
        need(nativeKinds.containsAll(Set.of("minecraft:lava","minecraft:netherrack","minecraft:nether_bricks","minecraft:basalt","minecraft:blackstone","minecraft:crimson_stem","minecraft:warped_stem","minecraft:soul_sand","minecraft:shroomlight","minecraft:glowstone","minecraft:magma_block")),"native terrain variety");
        System.out.println("Nether cave regression: all seams closed, real lava strips complete, bounded native terrain and clear track.");
    }
}
