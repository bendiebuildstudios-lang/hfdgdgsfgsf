package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/** Discovers walkable connected storeys inside the recorded room footprint.
 * Never scans adjacent XZ columns or an unconnected room underneath the map.
 * All block reads are local-only, and the search is incrementally bounded.
 */
final class MysteryRoomFloors {
    private static final int HEIGHT_RANGE=16, MAX_FLOORS=40000, WORK_PER_TICK=192;
    private static final int[][] DIRECTIONS={{1,0},{-1,0},{0,1},{0,-1}};
    private final Set<Long> columns=new HashSet<>();
    private final Set<PartyMapEditor.Point> examined=new HashSet<>(), found=new LinkedHashSet<>();
    private final ArrayDeque<PartyMapEditor.Point> pending=new ArrayDeque<>();
    private final Set<PartyMapEditor.Point> deferred=new HashSet<>();
    private List<PartyMapEditor.Point> seeds=List.of(), spawnCache=List.of();
    private ClientLevel level;
    private int seedIndex,minY,maxY,ticks,revision;
    private boolean dirty;
    void reset(Set<PartyMapEditor.Point> area){
        seeds=List.copyOf(area);columns.clear();int lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE;
        for(var p:seeds){
            columns.add(column(p.x(),p.z()));lo=Math.min(lo,p.y());hi=Math.max(hi,p.y());
        }
        minY=lo==Integer.MAX_VALUE?0:lo-HEIGHT_RANGE;
        maxY=hi==Integer.MIN_VALUE?0:hi+HEIGHT_RANGE;
        clearProgress();
    }
    private void clearProgress(){
        examined.clear();found.clear();pending.clear();deferred.clear();
        seedIndex=ticks=0;spawnCache=List.of();dirty=true;revision++;
    }
    private static long column(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private boolean inRegion(PartyMapEditor.Point p){
        return p.y()>=minY&&p.y()<=maxY&&columns.contains(column(p.x(),p.z()));
    }
    private void enqueue(PartyMapEditor.Point p){
        if(inRegion(p)&&examined.add(p))pending.addLast(p);
    }
    void tick(ClientLevel current){
        if(current!=level){level=current;clearProgress();}
        if(level==null||seeds.isEmpty()||found.size()>=MAX_FLOORS)return;
        // Interleave the original floor seeds with the expanding search.
        for(int i=0;i<64&&seedIndex<seeds.size();i++)enqueue(seeds.get(seedIndex++));
        if(++ticks%100==0&&!deferred.isEmpty()){
            int limit=128;var it=deferred.iterator();
            while(limit-->0&&it.hasNext()){pending.addLast(it.next());it.remove();}
        }
        for(int i=0;i<WORK_PER_TICK&&!pending.isEmpty()&&found.size()<MAX_FLOORS;i++){
            var p=pending.removeFirst();BlockPos b=new BlockPos(p.x(),p.y(),p.z());
            if(!level.hasChunkAt(b)){deferred.add(p);continue;}
            if(!walkable(level,b)||!found.add(p))continue;
            dirty=true;revision++;
            // Walkable surfaces connect only via a normal one-block step.
            // No vertical shafts, arbitrary lower-storey seeding, or diagonals through walls.
            for(var dir:DIRECTIONS)for(int dy=-1;dy<=1;dy++)
                enqueue(new PartyMapEditor.Point(p.x()+dir[0],p.y()+dy,p.z()+dir[1]));
        }
    }
    static boolean walkable(ClientLevel level,BlockPos p){
        if(!level.hasChunkAt(p))return false;
        if(level.getBlockState(p).getCollisionShape(level,p).isEmpty())return false;
        for(int h=1;h<=2;h++){
            var above=p.above(h);var s=level.getBlockState(above);
            if(!s.getCollisionShape(level,above).isEmpty()||!s.getFluidState().isEmpty())return false;
        }
        return true;
    }
    boolean contains(double x,double y,double z,int padding){
        return MurderRoomScope.atArea(found,x,y,z,padding);
    }
    int revision(){return revision;}
    List<PartyMapEditor.Point> floors(){
        if(dirty){spawnCache=List.copyOf(found);dirty=false;}
        return spawnCache;
    }
}
