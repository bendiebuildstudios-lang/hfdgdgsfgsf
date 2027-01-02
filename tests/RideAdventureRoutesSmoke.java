package uk.bendiebuildstudios.partygames;

import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;

public final class RideAdventureRoutesSmoke {
    private record B(float x,float y,float z,float w,float h,float d,int c){}
    private record V(String id,float x,float y,float z){}
    private record Frame(java.util.List<B> boxes,java.util.List<V> blocks){}
    private static final long[] TIMES={0,300,2500,8000,16050,32000,64000,128037};
    private static final String[] THEMES={"ROOMS","HILLS","CORNERS","MINESHAFT","NETHER"};
    private static void require(boolean condition,String reason){if(!condition)throw new AssertionError(reason);}
    public static void main(String[] args){
        Set<String> all=new HashSet<>();
        for(String theme:THEMES){
            require(RideAdventureRoutes.supports(theme),theme);
            Set<Frame> frameSignatures=new HashSet<>();Frame previous=null;
            Set<String> ids=new HashSet<>();
            for(long t:TIMES){
                ArrayList<B> boxes=new ArrayList<>();ArrayList<V> blocks=new ArrayList<>();
                RideAdventureRoutes.draw3D(theme,(x,y,z,w,h,d,c)->boxes.add(new B(x,y,z,w,h,d,c)),(id,x,y,z)->blocks.add(new V(id,x,y,z)),t,180000);
                require(!boxes.isEmpty()&&boxes.size()<=650,"box budget "+theme+" "+boxes.size());
                if(theme.equals("HILLS")){
                    require(boxes.stream().allMatch(b->b.x>=-8.31f&&b.x+b.w<=8.31f),"narrow meadow shell and props");
                    require(boxes.stream().anyMatch(b->b.x==-2&&b.w==4&&b.z<=-19&&b.z+b.d>=46),"continuous rear rolling track bed");
                }
                if(theme.equals("ROOMS")){
                    require(boxes.stream().noneMatch(b->b.w>4&&b.d>4&&b.y>=-2.1f&&b.y+b.h<=-1.70f),"Room Rush must not have solid stage floor");
                    require(boxes.stream().anyMatch(b->b.w>10&&b.d>60&&b.y< -4.8f&&b.c==0xff080d23),"deep nighttime sky backdrop");
                    require(boxes.stream().filter(b->b.y< -2.5f&&b.w<.12f&&b.h<.12f&&b.d<.12f).count()>=70,"stars below rails");
                }
                require(blocks.size()<=320,"model budget "+theme+" "+blocks.size());
                for(B b:boxes){
                    require(Float.isFinite(b.x)&&Float.isFinite(b.y)&&Float.isFinite(b.z)&&b.w>0&&b.h>0&&b.d>0,"invalid geometry");
                    require(b.x+b.w<=-1.5f||b.x>=1.5f||b.y+b.h<=-1.70f||b.y>=3.6f||b.z>=45f||b.z+b.d<=-3f,"lane obstruction "+theme+" "+b);
                }
                for(V v:blocks){
                    require(v.id.startsWith("minecraft:")&&Float.isFinite(v.x)&&Float.isFinite(v.y)&&Float.isFinite(v.z),"invalid block "+v);
                    require(v.x+1<=-1.5f||v.x>=1.5f||v.y+1<=-1.7f||v.y>=3.6f,"block in lane "+theme+" "+v);
                    ids.add(v.id.contains("[")?v.id.substring(0,v.id.indexOf("[")).toString():v.id);
                }
                // Compare complete geometry instead of compressed int hashes, which can collide
                // when many records share a translated depth coordinate.
                Frame current=new Frame(java.util.List.copyOf(boxes),java.util.List.copyOf(blocks));require(!current.equals(previous),"frozen consecutive motion "+theme+" at "+t);previous=current;frameSignatures.add(current);
                final int[] count={0};
                RideAdventureRoutes.draw2D(theme,(x,y,w,h,c)->{require(x>=0&&y>=0&&w>0&&h>0&&x+w<=320&&y+h<=180,"2D clipping");count[0]++;},320,180,t,180000);
                require(count[0]>2&&count[0]<(theme.equals("ROOMS")||theme.equals("HILLS")||theme.equals("CORNERS")?600:4000),"2D budget "+theme+" "+count[0]);
            }
            require(frameSignatures.size()>=6,"frozen/repeated motion "+theme);
            if(theme.equals("MINESHAFT"))require(ids.containsAll(Set.of("minecraft:oak_log","minecraft:oak_fence","minecraft:cobweb","minecraft:spawner","minecraft:stone")),"missing mineshaft blocks");
            else if(theme.equals("NETHER"))require(ids.containsAll(Set.of("minecraft:netherrack","minecraft:nether_bricks","minecraft:magma_block","minecraft:glowstone","minecraft:crimson_stem","minecraft:lava")),"missing Nether blocks");
            else require(ids.isEmpty(),"unexpected vanilla blocks "+theme);
            all.addAll(ids);
        }
        require(all.size()>=18,"insufficient actual block variety");
        require(!RideAdventureRoutes.supports("WORLD"),"unrelated dispatch");
        System.out.println("Five adventure route smoke checks passed");
    }
}
