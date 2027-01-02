package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Stage-relative explicit surface markers. No world ID or absolute coordinates in the mask. */
final class TowerProjectionMarkers {
    static final int MAX_MARKERS=12000,MAX_CANDIDATES=90000;
    static final int SEA_RADIUS=4, MAX_MARGIN=8;
    record Seed(int x,int y,int z){
        Seed {if(x< -MAX_MARGIN||y< -MAX_MARGIN||z< -MAX_MARGIN||x>255+MAX_MARGIN||y>255+MAX_MARGIN||z>255+MAX_MARGIN)throw new IllegalArgumentException("Marker outside supported stage margin");}
        boolean inside(int w,int h,int d){return x>=0&&y>=0&&z>=0&&x<w&&y<h&&z<d;}
    }
    record Mask(List<Integer> positions,boolean only,int radius,List<Seed> outside,List<Seed> sea){
        Mask(List<Integer> positions,boolean only){this(positions,only,4);}
        Mask(List<Integer> positions,boolean only,int radius){this(positions,only,radius,List.of(),List.of());}
        Mask {
            positions=List.copyOf(positions);outside=List.copyOf(outside);sea=List.copyOf(sea);
            if(radius<1||radius>8)throw new IllegalArgumentException("Marker radius must be 1–8 blocks");
            if(positions.size()+outside.size()>MAX_MARKERS||sea.size()>MAX_MARKERS||new HashSet<>(positions).size()!=positions.size()||positions.stream().anyMatch(p->p<0||p>0xffffff)||new HashSet<>(outside).size()!=outside.size()||new HashSet<>(sea).size()!=sea.size())throw new IllegalArgumentException("Invalid marker mask");
        }
        static Mask empty(){return new Mask(List.of(),false);}
        int glowCount(){return positions.size()+outside.size();}
        boolean hasGlow(){return glowCount()>0;}
        boolean hasAny(){return hasGlow()||!sea.isEmpty();}
        Mask only(boolean value){return new Mask(positions,value,radius,outside,sea);}
        Mask radius(int value){return new Mask(positions,only,value,outside,sea);}
        Mask clearSea(){return new Mask(positions,only,radius,outside,List.of());}
        Mask clearGlow(){return new Mask(List.of(),false,radius,List.of(),sea);}
        Mask checked(int w,int h,int d){
            for(int p:positions)if(x(p)>=w||y(p)>=h||z(p)>=d)throw new IllegalArgumentException("Marker outside stage");
            for(var p:outside)if(p.inside(w,h,d)||!near(p,w,h,d,MAX_MARGIN))throw new IllegalArgumentException("Invalid outside glowstone seed");
            for(var p:sea)if(!near(p,w,h,d,MAX_MARGIN))throw new IllegalArgumentException("Sea lantern outside stage margin");
            return this;
        }
        String packed(){StringJoiner out=new StringJoiner(",");for(int p:positions)out.add(Integer.toString(p,36));return out.toString();}
        List<Seed> glowSeeds(){var out=new ArrayList<Seed>(glowCount());for(int p:positions)out.add(new Seed(x(p),y(p),z(p)));out.addAll(outside);return List.copyOf(out);}
        Mask merge(List<Seed> glow,List<Seed> exclusions,int w,int h,int d){
            var merged=new LinkedHashSet<>(glowSeeds());merged.addAll(glow);var seas=new LinkedHashSet<>(sea);seas.addAll(exclusions);
            if(merged.size()>MAX_MARKERS||seas.size()>MAX_MARKERS)throw new IllegalArgumentException("12,000 marker limit exceeded for a color");
            var packed=new ArrayList<Integer>();var off=new ArrayList<Seed>();
            for(var p:merged){if(p.inside(w,h,d))packed.add(pack(p.x,p.y,p.z));else off.add(p);}
            return new Mask(packed,only,radius,off,List.copyOf(seas)).checked(w,h,d);
        }
    }
    static Mask decode(String text,boolean only,int w,int h,int d){return decode(text,only,4,w,h,d);}
    static Mask decode(String text,boolean only,int radius,int w,int h,int d){
        if(text.length()>MAX_MARKERS*6)throw new IllegalArgumentException("Marker mask too large");
        var out=new ArrayList<Integer>();if(!text.isEmpty())for(String word:text.split(",",-1)){
            if(out.size()>=MAX_MARKERS||!word.matches("[0-9a-z]{1,5}"))throw new IllegalArgumentException("Invalid marker encoding");out.add(Integer.parseInt(word,36));
        }return new Mask(out,only,radius).checked(w,h,d);
    }
    static String encodeSeeds(List<Seed> seeds){
        var out=new StringJoiner(",");
        for(var p:seeds)out.add(Integer.toString(p.x,36)+":"+Integer.toString(p.y,36)+":"+Integer.toString(p.z,36));
        return out.toString();
    }
    static List<Seed> decodeSeeds(String text){
        if(text==null||text.isBlank())return List.of();
        if(text.length()>MAX_MARKERS*12)throw new IllegalArgumentException("Invalid dual marker seeds");
        var out=new ArrayList<Seed>();
        for(String word:text.split(",",-1)){
            if(out.size()>=MAX_MARKERS||!word.matches("-?[0-9a-z]{1,2}:-?[0-9a-z]{1,2}:-?[0-9a-z]{1,2}"))throw new IllegalArgumentException("Invalid dual marker coordinate");
            String[] p=word.split(":");out.add(new Seed(Integer.parseInt(p[0],36),Integer.parseInt(p[1],36),Integer.parseInt(p[2],36)));
        }return List.copyOf(out);
    }
    static boolean near(Seed seed,int w,int h,int d,int radius){
        int dx=seed.x<0?-seed.x:Math.max(0,seed.x-w+1),dy=seed.y<0?-seed.y:Math.max(0,seed.y-h+1),dz=seed.z<0?-seed.z:Math.max(0,seed.z-d+1);
        return dx*dx+dy*dy+dz*dz<=radius*radius;
    }
    static int pack(int x,int y,int z){if((x|y|z)<0||x>255||y>255||z>255)throw new IllegalArgumentException("Marker outside stage");return (x<<16)|(y<<8)|z;}
    static int x(int p){return p>>>16;}static int y(int p){return (p>>>8)&255;}static int z(int p){return p&255;}
    static <T> List<T> evenly(List<T> items,int count){if(count<=0)return List.of();if(items.size()<=count)return List.copyOf(items);var out=new ArrayList<T>(count);for(int i=0;i<count;i++)out.add(items.get((int)((long)i*items.size()/count)));return List.copyOf(out);}
    private record SeaCache(Mask mask,int w,int h,int d,BitSet cells){}
    private static volatile SeaCache seaCache;
    private static BitSet seaCells(Mask mask,int w,int h,int d){
        var old=seaCache;if(old!=null&&old.mask==mask&&old.w==w&&old.h==h&&old.d==d)return old.cells;
        var result=new BitSet(w*h*d);
        for(var seed:mask.sea)visit(seed,w,h,d,SEA_RADIUS,(x,y,z)->{result.set((z*h+y)*w+x);return true;});
        seaCache=new SeaCache(mask,w,h,d,result);return result;
    }
    static boolean excludes(Mask mask,int w,int h,int d,int x,int y,int z){
        return !mask.sea.isEmpty()&&x>=0&&y>=0&&z>=0&&x<w&&y<h&&z<d&&seaCells(mask,w,h,d).get((z*h+y)*w+x);
    }
    static int excludedCount(Mask mask,int w,int h,int d){return mask.sea.isEmpty()?0:seaCells(mask,w,h,d).cardinality();}
    private interface CellVisitor{boolean cell(int x,int y,int z);}
    private static boolean visit(Seed seed,int w,int h,int d,int r,CellVisitor visitor){
        int X=seed.x,Y=seed.y,Z=seed.z;
        for(int z=Math.max(0,Z-r);z<=Math.min(d-1,Z+r);z++)for(int y=Math.max(0,Y-r);y<=Math.min(h-1,Y+r);y++)for(int x=Math.max(0,X-r);x<=Math.min(w-1,X+r);x++){
            if((x-X)*(x-X)+(y-Y)*(y-Y)+(z-Z)*(z-Z)<=r*r&&!visitor.cell(x,y,z))return false;
        }return true;
    }
    /** Exact deduplication; sea exclusions win BEFORE candidate allocation. */
    static List<Integer> expanded(Mask mask,int w,int h,int d){
        mask.checked(w,h,d);var seen=new BitSet(w*h*d);var out=new ArrayList<Integer>();int r=mask.radius();
        BitSet sea=mask.sea.isEmpty()?new BitSet():seaCells(mask,w,h,d);
        for(var seed:mask.glowSeeds())if(!visit(seed,w,h,d,r,(x,y,z)->{
            int index=(z*h+y)*w+x;if(seen.get(index)||sea.get(index))return true;
            seen.set(index);if(out.size()>=MAX_CANDIDATES)return false;out.add(pack(x,y,z));return true;
        }))return null;
        return List.copyOf(out);
    }
    /** A deliberately placed adjacent marker points at this exposed face, independent of audience eye. */
    static boolean pointsToward(Set<Seed> glow,int x,int y,int z,int nx,int ny,int nz){
        if(Math.abs(nx)+Math.abs(ny)+Math.abs(nz)!=1)return false;
        for(int step=1;step<=2;step++)if(glow.contains(new Seed(x+step*nx,y+step*ny,z+step*nz)))return true;
        return false;
    }
    record AppendBudget(int retained,int available,int omitted){}
    static AppendBudget appendBudget(int existing,int limit,int requested){
        if(existing<0||limit<existing||requested<0)throw new IllegalArgumentException("Invalid marker tile budget");int capacity=limit-existing;return new AppendBudget(existing,capacity,Math.max(0,requested-capacity));
    }
    private TowerProjectionMarkers(){}
}
