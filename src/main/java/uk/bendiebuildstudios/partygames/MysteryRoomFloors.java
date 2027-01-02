package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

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
    private Set<PartyMapEditor.Point> recorded=Set.of();
    private boolean traceValid;
    private double lastX,lastY,lastZ;
    private int traceTick;
    private ClientLevel level;
    private int seedIndex,minY,maxY,ticks,revision;
    private final Map<PartyMapEditor.Point,Double> standings=new HashMap<>();
    private boolean dirty;
    void reset(Set<PartyMapEditor.Point> area){
        recorded=area;seeds=List.copyOf(area);columns.clear();int lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE;
        for(var p:seeds){
            columns.add(column(p.x(),p.z()));lo=Math.min(lo,p.y());hi=Math.max(hi,p.y());
        }
        minY=lo==Integer.MAX_VALUE?0:lo-HEIGHT_RANGE;
        maxY=hi==Integer.MIN_VALUE?0:hi+HEIGHT_RANGE;
        clearProgress();
    }
    private void clearProgress(){
        examined.clear();found.clear();pending.clear();deferred.clear();standings.clear();
        seedIndex=ticks=0;traceValid=false;traceTick=0;spawnCache=List.of();dirty=true;revision++;
    }
    private static long column(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private boolean inRegion(PartyMapEditor.Point p){
        return p.y()>=minY&&p.y()<=maxY&&columns.contains(column(p.x(),p.z()));
    }
    private void enqueue(PartyMapEditor.Point p){
        if(inRegion(p)&&examined.add(p))pending.addLast(p);
    }
    void tick(ClientLevel current,double viewerX,double viewerY,double viewerZ,boolean grounded){
        if(current!=level){level=current;clearProgress();}
        if(seedIndex==0&&!seeds.isEmpty()){
            var ordered=new ArrayList<>(seeds);
            ordered.sort(Comparator.comparingDouble(p->Math.abs(p.x()+.5-viewerX)+Math.abs(p.z()+.5-viewerZ)));
            seeds=List.copyOf(ordered);
        }
        if(level==null||seeds.isEmpty()||found.size()>=MAX_FLOORS)return;
        // Interleave the original floor seeds with the expanding search.
        for(int i=0;i<64&&seedIndex<seeds.size();i++)enqueue(seeds.get(seedIndex++));
        ++ticks;
        traceGrounded(viewerX,viewerY,viewerZ,grounded);
        if(ticks%100==0&&!deferred.isEmpty()){
            int limit=128;var it=deferred.iterator();
            while(limit-->0&&it.hasNext()){pending.addLast(it.next());it.remove();}
        }
        for(int i=0;i<WORK_PER_TICK&&!pending.isEmpty()&&found.size()<MAX_FLOORS;i++){
            var p=pending.removeFirst();BlockPos b=new BlockPos(p.x(),p.y(),p.z());
            if(!level.hasChunkAt(b)){deferred.add(p);continue;}
            double elevation=standingY(level,b);
            if(!Double.isFinite(elevation)||!found.add(p))continue;
            standings.put(p,elevation);
            dirty=true;revision++;
            // Walkable surfaces connect only via a normal one-block step.
            // No vertical shafts, arbitrary lower-storey seeding, or diagonals through walls.
            for(var dir:DIRECTIONS)for(int dy=-1;dy<=1;dy++)
                enqueue(new PartyMapEditor.Point(p.x()+dir[0],p.y()+dy,p.z()+dir[1]));
        }
    }
    /** Actual continuous movement can corroborate awkward partial-block stairs
     * that a centre-of-cell probe misses. No remote player or arbitrary floor
     * is ever a seed; a trace starts only from the already accepted room. */
    private void traceGrounded(double x,double y,double z,boolean grounded){
        if(!columns.contains(column((int)Math.floor(x),(int)Math.floor(z)))){
            traceValid=false;return;
        }
        if(!grounded){if(ticks-traceTick>20)traceValid=false;return;}
        int bx=(int)Math.floor(x),by=(int)Math.floor(y-1e-4),bz=(int)Math.floor(z);
        var point=new PartyMapEditor.Point(bx,by,bz);
        if(!inRegion(point)) {traceValid=false;return;}
        boolean known=MurderRoomScope.atArea(recorded,x,y,z,0)||contains(x,y,z,0);
        double dx=x-lastX,dy=y-lastY,dz=z-lastZ;
        boolean continuous=traceValid&&ticks-traceTick<=20&&dx*dx+dz*dz<=2.25&&Math.abs(dy)<=1.15;
        if(!known&&!continuous){traceValid=false;return;}
        BlockPos support=new BlockPos(bx,by,bz);
        if(!level.hasChunkAt(support)||level.getBlockState(support).getCollisionShape(level,support).isEmpty()){
            traceValid=false;return;
        }
        lastX=x;lastY=y;lastZ=z;traceTick=ticks;traceValid=true;
        if(found.add(point)){
            standings.put(point,y);dirty=true;revision++;
            for(var d:DIRECTIONS)for(int step=-1;step<=1;step++)
                enqueue(new PartyMapEditor.Point(bx+d[0],by+step,bz+d[1]));
        }
    }
    // A top slab in a ceiling is not a whole obstructed block; a staircase
    // also has different support heights. Use actual collision boxes and a
    // standing player's body height, instead of requiring two entirely air blocks.
    private static final double PLAYER_HEIGHT=1.8, HALF_WIDTH=.29, EPSILON=1e-5;
    private static double standingY(ClientLevel level,BlockPos p){
        if(!level.hasChunkAt(p))return Double.NaN;
        var shape=level.getBlockState(p).getCollisionShape(level,p);
        if(shape.isEmpty())return Double.NaN;
        // Test the middle and four side positions so the high tread of a stair
        // or a half-height slab can be used even with a narrow landing.
        double[][] sample={{.5,.5},{.30,.5},{.70,.5},{.5,.30},{.5,.70}};
        var supportBoxes=shape.toAabbs();
        for(var q:sample){
            double x=q[0],z=q[1],top=-1;
            for(AABB box:supportBoxes){
                if(x>=box.minX&&x<=box.maxX&&z>=box.minZ&&z<=box.maxZ)
                    top=Math.max(top,box.maxY);
            }
            if(top<=0)continue;
            double feet=p.getY()+top;
            double wx=p.getX()+x,wz=p.getZ()+z;
            if(clearance(level,wx,feet,wz))return feet;
        }
        return Double.NaN;
    }
    private static boolean clearance(ClientLevel level,double x,double y,double z){
        double x0=x-HALF_WIDTH,x1=x+HALF_WIDTH,y0=y+EPSILON,y1=y+PLAYER_HEIGHT,z0=z-HALF_WIDTH,z1=z+HALF_WIDTH;
        for(int bx=(int)Math.floor(x0);bx<=(int)Math.floor(x1-EPSILON);bx++)
            for(int bz=(int)Math.floor(z0);bz<=(int)Math.floor(z1-EPSILON);bz++)
                for(int by=(int)Math.floor(y0);by<=(int)Math.floor(y1-EPSILON);by++){
                    BlockPos pos=new BlockPos(bx,by,bz);
                    if(!level.hasChunkAt(pos))return false;
                    var state=level.getBlockState(pos);
                    if(!state.getFluidState().isEmpty())return false;
                    for(AABB box:state.getCollisionShape(level,pos).toAabbs()){
                        if(x0<bx+box.maxX-EPSILON&&x1>bx+box.minX+EPSILON&&
                            y0<by+box.maxY-EPSILON&&y1>by+box.minY+EPSILON&&
                            z0<bz+box.maxZ-EPSILON&&z1>bz+box.minZ+EPSILON)return false;
                    }
                }
        return true;
    }
    static boolean walkable(ClientLevel level,BlockPos p){return Double.isFinite(standingY(level,p));}
    boolean contains(double x,double y,double z,int padding){
        int bx=(int)Math.floor(x),by=(int)Math.floor(y),bz=(int)Math.floor(z);
        // Compare actual stand height and allow normal jump/crouch clearance
        // without granting the full vertical column or unrelated downstairs rooms.
        for(int dx=-padding;dx<=padding;dx++)for(int dz=-padding;dz<=padding;dz++)
            for(int dy=-3;dy<=1;dy++){
                Double feet=standings.get(new PartyMapEditor.Point(bx+dx,by+dy,bz+dz));
                if(feet!=null&&y>=feet-.75&&y<=feet+2.25)return true;
            }
        return false;
    }
    int revision(){return revision;}
    List<PartyMapEditor.Point> floors(){
        if(dirty){spawnCache=List.copyOf(found);dirty=false;}
        return spawnCache;
    }
}
