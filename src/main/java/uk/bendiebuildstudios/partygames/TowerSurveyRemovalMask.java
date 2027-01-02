package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Verified solid-to-air positions in original world coordinates. Sparse, immutable sections. */
final class TowerSurveyRemovalMask {
    static final int MAX_REMOVED=250_000;
    record Section(int x,int y,int z){}
    record Range(int minX,int minY,int minZ,int maxX,int maxY,int maxZ){
        int[] array(){return new int[]{minX,minY,minZ,maxX,maxY,maxZ};}
    }
    private record Entry(short position,int material){}
    private static final class SectionMask{
        final short[] positions;final int[] materials;
        SectionMask(List<Entry> entries){
            entries.sort(Comparator.comparingInt(Entry::position));
            positions=new short[entries.size()];materials=new int[entries.size()];
            for(int i=0;i<entries.size();i++){positions[i]=entries.get(i).position();materials[i]=entries.get(i).material();}
        }
        int material(int position){int i=Arrays.binarySearch(positions,(short)position);return i<0?-1:materials[i];}
    }
    private final Map<Long,SectionMask> masks;
    private final List<String> palette;
    private final List<Range> ranges;
    private final int count;
    private TowerSurveyRemovalMask(Map<Section,List<Entry>> entries,List<String> palette,int count){
        var built=new HashMap<Long,SectionMask>();
        entries.forEach((section,cells)->built.put(key(section.x,section.y,section.z),new SectionMask(cells)));
        this.masks=Map.copyOf(built);this.palette=List.copyOf(palette);this.count=count;this.ranges=dirtyRanges(entries.keySet());
    }
    static long key(int x,int y,int z){return ((long)x&0x3fffffL)<<42|((long)z&0x3fffffL)<<20|((long)y&0xfffffL);}
    static int local(int x,int y,int z){return (x&15)<<8|(z&15)<<4|(y&15);}
    int count(){return count;}
    int sections(){return masks.size();}
    List<Range> ranges(){return ranges;}
    String expected(int x,int y,int z){
        var section=masks.get(key(x>>4,y>>4,z>>4));
        if(section==null)return null;int material=section.material(local(x,y,z));
        return material<=0||material>=palette.size()?null:palette.get(material);
    }
    boolean matches(int x,int y,int z,String live){String expected=expected(x,y,z);return expected!=null&&expected.equals(live);}
    static final class Builder{
        private final Map<Section,List<Entry>> sections=new LinkedHashMap<>();
        private int count;private boolean overflow;
        void add(int x,int y,int z,int material){
            if(overflow)return;
            if(material<=0)throw new IllegalArgumentException("Removal baseline must be solid");
            if(++count>MAX_REMOVED){sections.clear();overflow=true;return;}
            var section=new Section(x>>4,y>>4,z>>4);
            sections.computeIfAbsent(section,k->new ArrayList<>()).add(new Entry((short)local(x,y,z),material));
        }
        TowerSurveyRemovalMask build(List<String> palette){return overflow?null:new TowerSurveyRemovalMask(sections,palette,count);}
    }
    private record Row(int y,int z){}
    /** Neighbor sections are required for newly exposed faces and AO; deduplicate
     * them and merge only adjacent X runs, never invalidate a huge unrelated cuboid. */
    static List<Range> dirtyRanges(Set<Section> sections){
        var rows=new HashMap<Row,TreeSet<Integer>>();
        for(Section s:sections)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++){
            var xs=rows.computeIfAbsent(new Row(s.y+dy,s.z+dz),k->new TreeSet<>());
            for(int dx=-1;dx<=1;dx++)xs.add(s.x+dx);
        }
        var order=new ArrayList<>(rows.keySet());order.sort(Comparator.comparingInt(Row::y).thenComparingInt(Row::z));
        var ranges=new ArrayList<Range>();
        for(Row row:order){
            Integer start=null,last=null;
            for(int x:rows.get(row)){
                if(start==null){start=last=x;continue;}
                if(x==last+1){last=x;continue;}
                ranges.add(new Range(start,row.y,row.z,last,row.y,row.z));start=last=x;
            }
            if(start!=null)ranges.add(new Range(start,row.y,row.z,last,row.y,row.z));
        }
        return List.copyOf(ranges);
    }
}
