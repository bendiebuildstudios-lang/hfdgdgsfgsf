package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Host-owned roster/results for one local-visual party race; no server world state changes. */
final class LavaRaceState {
    record Row(String id,int health,int progress,String status,int sequence,long seen){}
    private static final Set<String> STATES=Set.of("waiting","ready","running","eliminated","finished","left");
    private static final Set<String> TERMINAL=Set.of("eliminated","finished","left");
    final Map<String,Row> rows=new LinkedHashMap<>();final Set<String> joined=new HashSet<>();
    final long start;
    String winner="";boolean ended;
    LavaRaceState(Collection<String> ids,long start,long now){
        this.start=start;for(String id:ids)rows.put(id,new Row(id,20,0,"waiting",0,now));
    }
    static boolean terminal(String s){return TERMINAL.contains(s);}
    boolean accept(String id,int hp,int progress,String status,int seq,long now){
        Row old=rows.get(id);if(ended||old==null||terminal(old.status)||seq<=old.sequence||!STATES.contains(status)||hp<0||hp>20||progress<0||progress>100)return false;
        if(now<start-500&&!(status.equals("waiting")||status.equals("ready")||status.equals("left")))return false;
        if(now>=start+4000&&(status.equals("waiting")||status.equals("ready")))return false;
        if(old.status.equals("running")&&(status.equals("ready")||status.equals("waiting")))return false;
        if(status.equals("finished")&&(hp<=0||progress!=100))return false;
        if(status.equals("eliminated")&&hp!=0)return false;
        if(status.equals("ready")){if(now>start+250)return false;joined.add(id);}
        if(status.equals("waiting")&&now<start)joined.remove(id);
        if((status.equals("running")||status.equals("finished"))&&!joined.contains(id))return false;
        int health=Math.min(hp,old.health),best=Math.max(progress,old.progress);
        rows.put(id,new Row(id,health,best,status,seq,now));
        if(status.equals("finished")){winner=id;ended=true;}
        return true;
    }
    void tick(long now,Set<String> members){
        if(ended||now<start+4000)return;
        for(var e:rows.entrySet()){
            Row r=e.getValue();if(terminal(r.status))continue;
            if(!members.contains(r.id)||now-r.seen>6500||r.status.equals("waiting")||r.status.equals("ready"))
                e.setValue(new Row(r.id,0,r.progress,"eliminated",r.sequence,now));
        }
        List<Row> alive=rows.values().stream().filter(v->!terminal(v.status)).toList();
        if(alive.isEmpty()){ended=true;return;}
        if(alive.size()==1&&joined.size()>=2){ended=true;winner=alive.get(0).id;return;}
        if(now>start+420_000L){ended=true;List<Row> ranked=alive.stream().sorted(Comparator.comparingInt(Row::progress).reversed()).toList();if(ranked.size()==1||ranked.get(0).progress>ranked.get(1).progress)winner=ranked.get(0).id;}
    }
}
