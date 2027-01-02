package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Compact immutable projection geometry from an explicitly verified survey comparison.
 * Unknown columns never turn into geometry; ignored grass edits use live sampling.
 * No server reads/writes and no retention of the two heavyweight editor models.
 */
final class TowerSurveyProjectionSource {
    static final int UNKNOWN=-1,LIVE=-2,AIR=0,SOLID=1;
    private final int x,y,z,w,h,d;
    private final TowerSurveyModel.Source source;
    private final List<String> palette;
    private final short[] cells;
    private final boolean[] solid;
    private TowerSurveyProjectionSource(TowerSurveyModel baseline,TowerSurveyModel capture){
        if(baseline.source==null||!baseline.source.equals(capture.source)||baseline.minX!=capture.minX||baseline.minY!=capture.minY||baseline.minZ!=capture.minZ||baseline.width!=capture.width||baseline.height!=capture.height||baseline.depth!=capture.depth)throw new IllegalArgumentException("Projection surveys do not match");
        x=capture.minX;y=capture.minY;z=capture.minZ;w=capture.width;h=capture.height;d=capture.depth;source=capture.source;palette=List.copyOf(capture.palette);
        cells=new short[w*h*d];Arrays.fill(cells,(short)UNKNOWN);
        solid=new boolean[palette.size()];boolean[] grass=new boolean[palette.size()],oldGrass=new boolean[baseline.palette.size()];
        for(int i=0;i<palette.size();i++){
            String id=TowerSurveyStateKey.base(palette.get(i));grass[i]=id.equals("minecraft:grass_block");
            solid[i]=i>0&&!id.endsWith("_leaves")&&!Set.of("minecraft:water","minecraft:lava","minecraft:kelp","minecraft:kelp_plant","minecraft:seagrass","minecraft:tall_seagrass").contains(id);
        }
        for(int i=0;i<oldGrass.length;i++)oldGrass[i]=TowerSurveyStateKey.base(baseline.palette.get(i)).equals("minecraft:grass_block");
        for(int ix=0;ix<w;ix++)for(int iz=0;iz<d;iz++){
            if(baseline.sample(ix,0,iz)<0||capture.sample(ix,0,iz)<0)continue;
            for(int iy=0;iy<h;iy++){int now=capture.get(ix,iy,iz),old=baseline.get(ix,iy,iz);cells[(ix*d+iz)*h+iy]=(short)(grass[now]||now==0&&oldGrass[old]?LIVE:now);}
        }
    }
    static TowerSurveyProjectionSource create(TowerSurveyModel baseline,TowerSurveyModel capture){return new TowerSurveyProjectionSource(baseline,capture);}
    boolean matches(String scopeHash,String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ){
        return source.scopeHash().equals(scopeHash)&&source.dimension().equals(dimension)&&minX>=x&&minY>=y&&minZ>=z&&maxX<(long)x+w&&maxY<(long)y+h&&maxZ<(long)z+d;
    }
    private int material(int wx,int wy,int wz){
        long ix=(long)wx-x,iy=(long)wy-y,iz=(long)wz-z;
        if(ix<0||ix>=w||iy<0||iy>=h||iz<0||iz>=d)return LIVE;
        return cells[((int)ix*d+(int)iz)*h+(int)iy];
    }
    int sample(int wx,int wy,int wz){int n=material(wx,wy,wz);return n<0?n:n==0?AIR:SOLID;}
    int surface(int wx,int wy,int wz){int n=material(wx,wy,wz);return n<0?n:solid[n]?SOLID:AIR;}
    String token(int wx,int wy,int wz){int n=material(wx,wy,wz);return n>0?palette.get(n):null;}
    private TowerSurveyProjectionSource(){throw new AssertionError();}
}
