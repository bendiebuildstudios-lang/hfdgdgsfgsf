package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Bounded event timeline; explicit time permits deterministic replay checks. */
final class HotPotatoFeedTimeline {
    static final long LIFE=8000;
    static final int MAX=4;
    record Event(long id,String name,long left){}
    private record Entry(long id,String name,long until){}
    private final List<Entry> entries=new ArrayList<>();
    private long seen;
    private String remoteRound="";
    void reset(){entries.clear();seen=0;remoteRound="";}
    private static boolean valid(String name){return name!=null&&!name.isBlank()&&name.length()<=48&&name.codePoints().noneMatch(Character::isISOControl)&&!name.contains("§");}
    private void expire(long now){entries.removeIf(e->e.until()<=now);}
    private void prepend(Entry e){entries.add(0,e);while(entries.size()>MAX)entries.removeLast();}
    void exploded(String name,long now){if(!valid(name))return;expire(now);prepend(new Entry(++seen,name,now+LIFE));}
    List<Event> snapshot(long now){expire(now);var out=new ArrayList<Event>();for(int i=entries.size()-1;i>=0;i--){Entry e=entries.get(i);out.add(new Event(e.id(),e.name(),Math.min(LIFE,e.until()-now)));}return List.copyOf(out);}
    void receive(String identity,List<Event> events,long now){
        if(!remoteRound.equals(identity)){reset();remoteRound=identity;}
        expire(now);if(events==null||events.size()>MAX)return;
        var ordered=new ArrayList<>(events);ordered.sort(Comparator.comparingLong(Event::id));
        for(Event e:ordered)if(e.id()>seen&&e.id()<=100000&&e.left()>0&&e.left()<=LIFE&&valid(e.name())){seen=e.id();prepend(new Entry(e.id(),e.name(),now+e.left()));}
    }
    List<String> names(long now){expire(now);return entries.stream().map(Entry::name).toList();}
}
