package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Stage-relative explicit surface markers. No world ID or absolute coordinates in the mask. */
final class TowerProjectionMarkers {
    static final int MAX_MARKERS=12000,MAX_CANDIDATES=45000;
    record Mask(List<Integer> positions,boolean only,int radius){
        Mask(List<Integer> positions,boolean only){this(positions,only,4);}
        Mask {positions=List.copyOf(positions);if(radius<1||radius>8)throw new IllegalArgumentException("Marker radius must be 1–8 blocks");if(positions.size()>MAX_MARKERS||new HashSet<>(positions).size()!=positions.size()||positions.stream().anyMatch(p->p<0||p>0xffffff))throw new IllegalArgumentException("Invalid marker mask");}
        static Mask empty(){return new Mask(List.of(),false);}
        Mask only(boolean value){return new Mask(positions,value,radius);}
        Mask radius(int value){return new Mask(positions,only,value);}
        Mask checked(int width,int height,int depth){for(int p:positions)if(x(p)>=width||y(p)>=height||z(p)>=depth)throw new IllegalArgumentException("Marker outside stage");return this;}
        String packed(){StringJoiner out=new StringJoiner(",");for(int p:positions)out.add(Integer.toString(p,36));return out.toString();}
    }
    static Mask decode(String text,boolean only,int w,int h,int d){return decode(text,only,4,w,h,d);}
    static Mask decode(String text,boolean only,int radius,int w,int h,int d){if(text.length()>MAX_MARKERS*6)throw new IllegalArgumentException("Marker mask too large");var out=new ArrayList<Integer>();if(!text.isEmpty())for(String word:text.split(",",-1)){if(out.size()>=MAX_MARKERS||!word.matches("[0-9a-z]{1,5}"))throw new IllegalArgumentException("Invalid marker encoding");out.add(Integer.parseInt(word,36));}return new Mask(out,only,radius).checked(w,h,d);}
    static int pack(int x,int y,int z){if((x|y|z)<0||x>255||y>255||z>255)throw new IllegalArgumentException("Marker outside stage");return (x<<16)|(y<<8)|z;}
    static int x(int p){return p>>>16;}static int y(int p){return (p>>>8)&255;}static int z(int p){return p&255;}
    static <T> List<T> evenly(List<T> items,int count){if(count<=0)return List.of();if(items.size()<=count)return List.copyOf(items);var out=new ArrayList<T>(count);for(int i=0;i<count;i++)out.add(items.get((int)((long)i*items.size()/count)));return List.copyOf(out);}
    /** Exact deduplication with bounded enumeration. Return null on overflow, never a misleading cropped mask. */
    static List<Integer> expanded(Mask mask,int w,int h,int d){
        mask.checked(w,h,d);var seen=new BitSet(w*h*d);var out=new ArrayList<Integer>();int r=mask.radius();
        for(int seed:mask.positions()){int X=x(seed),Y=y(seed),Z=z(seed);
            for(int z=Math.max(0,Z-r);z<=Math.min(d-1,Z+r);z++)for(int y=Math.max(0,Y-r);y<=Math.min(h-1,Y+r);y++)for(int x=Math.max(0,X-r);x<=Math.min(w-1,X+r);x++){
                if((x-X)*(x-X)+(y-Y)*(y-Y)+(z-Z)*(z-Z)>r*r)continue;int index=(z*h+y)*w+x;if(seen.get(index))continue;seen.set(index);if(out.size()>=MAX_CANDIDATES)return null;out.add(pack(x,y,z));
            }
        }return List.copyOf(out);
    }
    record AppendBudget(int retained,int available,int omitted){}
    static AppendBudget appendBudget(int existing,int limit,int requested){
        if(existing<0||limit<existing||requested<0)throw new IllegalArgumentException("Invalid marker tile budget");int capacity=limit-existing;return new AppendBudget(existing,capacity,Math.max(0,requested-capacity));
    }
    private TowerProjectionMarkers(){}
}
