package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Bounded near-first refresh queue. New chunk loads add only affected columns
 * and never restart a full mask rebuild or discard another range's second pass. */
final class TowerSurveyRefreshQueue {
    private record Work(long due,int passes){}
    private final Map<TowerSurveyRemovalMask.Range,Work> pending=new LinkedHashMap<>();
    boolean empty(){return pending.isEmpty();}
    int size(){return pending.size();}
    void clear(){pending.clear();}
    void add(Collection<TowerSurveyRemovalMask.Range> ranges,long now,int delay){
        for(var r:ranges){var old=pending.get(r);pending.put(r,new Work(old==null?now+delay:Math.min(old.due(),now+delay),2));}
    }
    List<TowerSurveyRemovalMask.Range> ready(long now,int cx,int cy,int cz,int limit){
        var list=new ArrayList<TowerSurveyRemovalMask.Range>();
        pending.forEach((r,w)->{if(w.due()<=now)list.add(r);});
        list.sort(Comparator.comparingLong((TowerSurveyRemovalMask.Range r)->distance(r,cx,cy,cz))
            .thenComparingInt(TowerSurveyRemovalMask.Range::minY).thenComparingInt(TowerSurveyRemovalMask.Range::minZ).thenComparingInt(TowerSurveyRemovalMask.Range::minX));
        return List.copyOf(list.subList(0,Math.min(limit,list.size())));
    }
    private static long distance(TowerSurveyRemovalMask.Range r,int x,int y,int z){
        long dx=x<r.minX()?r.minX()-x:x>r.maxX()?x-r.maxX():0,dy=y<r.minY()?r.minY()-y:y>r.maxY()?y-r.maxY():0,dz=z<r.minZ()?r.minZ()-z:z>r.maxZ()?z-r.maxZ():0;
        return dx*dx+dy*dy+dz*dz;
    }
    void done(TowerSurveyRemovalMask.Range r,long now){var old=pending.get(r);if(old==null)return;if(old.passes()<=1)pending.remove(r);else pending.put(r,new Work(now+20,old.passes()-1));}
    void retry(TowerSurveyRemovalMask.Range r,long now){var old=pending.get(r);if(old!=null)pending.put(r,new Work(now+10,old.passes()));}
    static List<TowerSurveyRemovalMask.Range> column(List<TowerSurveyRemovalMask.Range> ranges,int cx,int cz){
        var selected=new ArrayList<TowerSurveyRemovalMask.Range>();
        for(var r:ranges)if(cx>=r.minX()&&cx<=r.maxX()&&cz>=r.minZ()&&cz<=r.maxZ())selected.add(new TowerSurveyRemovalMask.Range(cx,r.minY(),cz,cx,r.maxY(),cz));
        return List.copyOf(selected);
    }
}
