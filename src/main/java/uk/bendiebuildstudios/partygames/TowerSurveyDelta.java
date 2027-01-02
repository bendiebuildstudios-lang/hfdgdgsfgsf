package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Bounded visual delta between the original survey and an explicitly
 * captured real singleplayer edit, in their shared original coordinates. */
final class TowerSurveyDelta {
    static final int MAX_CHANGED=250_000;
    record Cell(int x,int y,int z,int material,int mask){}
    record Chunk(int cx,int cy,int cz,List<Cell> cells){}
    record Delta(int minX,int minY,int minZ,List<String> palette,List<Chunk> chunks,int added,int changed,int removed,int unknownColumns,boolean legacy,TowerSurveyRemovalMask removals){}
    static Delta compare(TowerSurveyModel baseline,TowerSurveyModel captured,String scopeHash,String dimension,boolean allowLegacy){
        boolean legacy=validate(baseline,captured,scopeHash,dimension,allowLegacy);
        int w=baseline.width,h=baseline.height,d=baseline.depth;
        BitSet marked=new BitSet(w*h*d);int added=0,changed=0,removed=0,unknown=0;
        var removedMask=legacy?null:new TowerSurveyRemovalMask.Builder();
        // Remap baseline palette once: no string comparison per voxel.
        Map<String,Integer> ids=new HashMap<>();for(int i=0;i<captured.palette.size();i++)ids.put(captured.palette.get(i),i);
        int[] baselineId=new int[baseline.palette.size()];for(int i=0;i<baselineId.length;i++)baselineId[i]=ids.getOrDefault(baseline.palette.get(i),-1);
        for(int x=0;x<w;x++)for(int z=0;z<d;z++){
            if(baseline.sample(x,0,z)<0||captured.sample(x,0,z)<0){unknown++;continue;}
            for(int y=0;y<h;y++){int old=baseline.get(x,y,z),now=captured.get(x,y,z);
                if(now==0){if(old!=0){removed++;if(removedMask!=null)removedMask.add(baseline.minX+x,baseline.minY+y,baseline.minZ+z,old);}continue;}
                if(old==0)added++;else if(baselineId[old]!=now)changed++;else continue;
                if(added+changed>MAX_CHANGED)throw new IllegalArgumentException("More than "+MAX_CHANGED+" new/changed solid blocks; use a smaller captured survey region.");
                marked.set((x*d+z)*h+y);
            }
        }
        Map<Integer,List<Cell>> chunks=new LinkedHashMap<>();int cd=(d+15)/16,ch=(h+15)/16;
        for(int i=marked.nextSetBit(0);i>=0;i=marked.nextSetBit(i+1)){
            int x=i/h/d,y=i%h,z=i/h%d,mask=0;
            if(x==0||!marked.get(i-d*h))mask|=1;if(x+1==w||!marked.get(i+d*h))mask|=2;
            if(y==0||!marked.get(i-1))mask|=4;if(y+1==h||!marked.get(i+1))mask|=8;
            if(z==0||!marked.get(i-h))mask|=16;if(z+1==d||!marked.get(i+h))mask|=32;
            if(mask==0)continue;int key=((x/16)*cd+z/16)*ch+y/16;
            chunks.computeIfAbsent(key,k->new ArrayList<>()).add(new Cell(x,y,z,captured.get(x,y,z),mask));
        }
        var result=new ArrayList<Chunk>();for(var entry:chunks.entrySet()){int k=entry.getKey();result.add(new Chunk(k/ch/cd,k%ch,k/ch%cd,List.copyOf(entry.getValue())));}
        return new Delta(baseline.minX,baseline.minY,baseline.minZ,captured.palette,List.copyOf(result),added,changed,removed,unknown,legacy,removedMask==null?null:removedMask.build(baseline.palette));
    }
    private static boolean validate(TowerSurveyModel baseline,TowerSurveyModel captured,String scopeHash,String dimension,boolean allowLegacy){
        if(baseline.minX!=captured.minX||baseline.minY!=captured.minY||baseline.minZ!=captured.minZ||baseline.width!=captured.width||baseline.height!=captured.height||baseline.depth!=captured.depth)
            throw new IllegalArgumentException("Captured and baseline survey bounds differ. Use the capture from this same original survey.");
        var a=baseline.source;var b=captured.source;boolean legacy=a==null||b==null;
        if(a!=null&&b!=null&&!a.equals(b))throw new IllegalArgumentException("Survey source server/dimension identities differ.");
        for(var src:new TowerSurveyModel.Source[]{a,b})if(src!=null&&(!src.scopeHash().equals(scopeHash)||!src.dimension().equals(dimension)))throw new IllegalArgumentException("This survey was captured from a different server/dimension.");
        if(legacy&&!allowLegacy)throw new IllegalArgumentException("One survey has no source identity. Verify its original coordinates and use the explicit legacy option if appropriate.");
        return legacy;
    }
    /** Explicit fixed cube. No unverified columns or unbounded partial removals. */
    static TowerSurveyRemovalMask scopedRemovals(TowerSurveyModel baseline,TowerSurveyModel captured,String scopeHash,String dimension,int cx,int cy,int cz,int radius){
        validate(baseline,captured,scopeHash,dimension,false);
        if(radius<8||radius>32)throw new IllegalArgumentException("Scoped removal radius must be 8–32 blocks.");
        int x0=(int)Math.max(0,(long)cx-radius-baseline.minX),x1=(int)Math.min(baseline.width-1L,(long)cx+radius-baseline.minX);
        int y0=(int)Math.max(0,(long)cy-radius-baseline.minY),y1=(int)Math.min(baseline.height-1L,(long)cy+radius-baseline.minY);
        int z0=(int)Math.max(0,(long)cz-radius-baseline.minZ),z1=(int)Math.min(baseline.depth-1L,(long)cz+radius-baseline.minZ);
        var mask=new TowerSurveyRemovalMask.Builder();
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
            if(baseline.sample(x,0,z)<0||captured.sample(x,0,z)<0)continue;
            for(int y=y0;y<=y1;y++){int old=baseline.get(x,y,z);
                if(old!=0&&captured.get(x,y,z)==0)mask.add(baseline.minX+x,baseline.minY+y,baseline.minZ+z,old);
            }
        }
        return mask.build(baseline.palette);
    }
    private TowerSurveyDelta(){}
}
