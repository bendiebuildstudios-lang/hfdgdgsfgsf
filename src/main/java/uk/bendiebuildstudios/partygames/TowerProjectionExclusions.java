package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

/** Compact, stage-relative exclusions. Geometry stays an occluder; only the
 * projection quad is suppressed, including dark-fill. Never writes blocks. */
public final class TowerProjectionExclusions {
    public static final int ALL=63, MAX_REGIONS=64;
    private TowerProjectionExclusions(){}
    public record Region(int minX,int minY,int minZ,int maxX,int maxY,int maxZ,int faces){
        public Region {
            if(minX<0||minY<0||minZ<0||maxX<minX||maxY<minY||maxZ<minZ||maxX>255||maxY>255||maxZ>255||faces<1||faces>ALL)
                throw new IllegalArgumentException("Invalid projection exclusion region.");
        }
        public boolean contains(int x,int y,int z,int face){
            return (faces&face)!=0&&x>=minX&&x<=maxX&&y>=minY&&y<=maxY&&z>=minZ&&z<=maxZ;
        }
    }
    public static int face(int nx,int ny,int nz){
        return nx>0?1:nx<0?2:ny>0?4:ny<0?8:nz>0?16:nz<0?32:ALL;
    }
    public static List<Region> checked(List<Region> regions,int sx,int sy,int sz){
        if(regions==null)return List.of();
        if(regions.size()>MAX_REGIONS)throw new IllegalArgumentException("Maximum 64 exclusion regions.");
        for(var r:regions)if(r.maxX()>=sx||r.maxY()>=sy||r.maxZ()>=sz)throw new IllegalArgumentException("Exclusion lies outside stage bounds.");
        return List.copyOf(regions);
    }
    public static boolean excludes(List<Region> regions,int x,int y,int z,int face){
        for(var region:regions)if(region.contains(x,y,z,face))return true;
        return false;
    }
    public static JsonArray encode(List<Region> regions){
        var out=new JsonArray();
        for(var r:regions){var j=new JsonArray();j.add(r.minX());j.add(r.minY());j.add(r.minZ());j.add(r.maxX());j.add(r.maxY());j.add(r.maxZ());j.add(r.faces());out.add(j);}
        return out;
    }
    public static List<Region> decode(JsonElement value,int sx,int sy,int sz){
        if(value==null||value.isJsonNull())return List.of();
        if(!value.isJsonArray()||value.getAsJsonArray().size()>MAX_REGIONS)throw new IllegalArgumentException("Invalid projection exclusions.");
        var out=new ArrayList<Region>();
        for(var v:value.getAsJsonArray()){
            if(!v.isJsonArray()||v.getAsJsonArray().size()!=7)throw new IllegalArgumentException("Invalid projection exclusion entry.");
            var r=v.getAsJsonArray();int[] a=new int[7];
            for(int i=0;i<7;i++){double d=r.get(i).getAsDouble();if(!Double.isFinite(d)||d!=Math.rint(d)||d<0||d>255)throw new IllegalArgumentException("Invalid exclusion coordinate.");a[i]=(int)d;}
            out.add(new Region(a[0],a[1],a[2],a[3],a[4],a[5],a[6]));
        }
        return checked(out,sx,sy,sz);
    }
}
