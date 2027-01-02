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
        BitSet marked=new BitSet(w*h*d),opaqueMarked=new BitSet(w*h*d);int added=0,changed=0,removed=0,unknown=0;
        var removedMask=legacy?null:new TowerSurveyRemovalMask.Builder();
        // Intern base IDs once. Old ID-only rows cannot prove same-block state changes.
        Map<String,Integer> ids=new HashMap<>();
        int[] baselineId=new int[baseline.palette.size()],capturedId=new int[captured.palette.size()];
        for(int i=0;i<baselineId.length;i++)baselineId[i]=ids.computeIfAbsent(TowerSurveyStateKey.base(baseline.palette.get(i)),k->ids.size());
        for(int i=0;i<capturedId.length;i++)capturedId[i]=ids.computeIfAbsent(TowerSurveyStateKey.base(captured.palette.get(i)),k->ids.size());
        boolean[] baselineExplicit=new boolean[baselineId.length],capturedExplicit=new boolean[capturedId.length],partial=new boolean[capturedId.length],baselineGrass=new boolean[baselineId.length],capturedGrass=new boolean[capturedId.length];
        for(int i=0;i<baselineId.length;i++){baselineExplicit[i]=TowerSurveyStateKey.explicit(baseline.palette.get(i));baselineGrass[i]=TowerSurveyStateKey.base(baseline.palette.get(i)).equals("minecraft:grass_block");}
        for(int i=0;i<capturedId.length;i++){capturedExplicit[i]=TowerSurveyStateKey.explicit(captured.palette.get(i));partial[i]=TowerSurveyStateKey.partial(captured.palette.get(i));capturedGrass[i]=TowerSurveyStateKey.base(captured.palette.get(i)).equals("minecraft:grass_block");}
        for(int x=0;x<w;x++)for(int z=0;z<d;z++){
            if(baseline.sample(x,0,z)<0||captured.sample(x,0,z)<0){unknown++;continue;}
            for(int y=0;y<h;y++){int old=baseline.get(x,y,z),now=captured.get(x,y,z);
                if(capturedGrass[now])continue;
                if(now==0){if(old!=0&&!baselineGrass[old]){removed++;if(removedMask!=null)removedMask.add(baseline.minX+x,baseline.minY+y,baseline.minZ+z,old);}continue;}
                if(old==0)added++;else if(baselineId[old]!=capturedId[now]||baselineExplicit[old]&&capturedExplicit[now]&&!baseline.palette.get(old).equals(captured.palette.get(now)))changed++;else continue;
                if(added+changed>MAX_CHANGED)throw new IllegalArgumentException("More than "+MAX_CHANGED+" new/changed solid blocks; use a smaller captured survey region.");
                int cell=(x*d+z)*h+y;marked.set(cell);if(!partial[now])opaqueMarked.set(cell);
            }
        }
        Map<Integer,List<Cell>> chunks=new LinkedHashMap<>();int cd=(d+15)/16,ch=(h+15)/16;
        for(int i=marked.nextSetBit(0);i>=0;i=marked.nextSetBit(i+1)){
            int x=i/h/d,y=i%h,z=i/h%d,mask=0;
            if(x==0||!opaqueMarked.get(i-d*h))mask|=1;if(x+1==w||!opaqueMarked.get(i+d*h))mask|=2;
            if(y==0||!opaqueMarked.get(i-1))mask|=4;if(y+1==h||!opaqueMarked.get(i+1))mask|=8;
            if(z==0||!opaqueMarked.get(i-h))mask|=16;if(z+1==d||!opaqueMarked.get(i+h))mask|=32;
            int material=captured.get(x,y,z);
            // Thin and multipart models must survive even when all neighboring
            // cells changed: their genuine top/side surfaces are not full cubes.
            if(mask==0&&!partial[material])continue;if(partial[material])mask=63;
            int key=((x/16)*cd+z/16)*ch+y/16;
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
                if(old!=0&&!TowerSurveyStateKey.base(baseline.palette.get(old)).equals("minecraft:grass_block")&&captured.get(x,y,z)==0)mask.add(baseline.minX+x,baseline.minY+y,baseline.minZ+z,old);
            }
        }
        return mask.build(baseline.palette);
    }
    private TowerSurveyDelta(){}
}
