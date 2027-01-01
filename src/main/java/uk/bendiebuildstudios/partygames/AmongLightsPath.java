package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.util.function.Predicate;

/** Client-only route planning over recorded playable floor columns. */
final class AmongLightsPath {
    record Cell(int x,int y,int z){
        double distance2(Cell b){double dx=x-b.x,dy=y-b.y,dz=z-b.z;return dx*dx+dy*dy+dz*dz;}
    }
    private AmongLightsPath(){}
    static List<Cell> plan(Collection<Cell> floor,Cell start,Cell goal,Predicate<Cell> passable){
        if(floor.isEmpty())return List.of();
        Set<Cell> cells=new HashSet<>(floor);
        Map<Cell,Boolean> allowed=new HashMap<>();
        Predicate<Cell> open=c->cells.contains(c)&&allowed.computeIfAbsent(c,passable::test);
        Cell origin=null;double closest=16.01;
        for(Cell c:cells){
            double d=c.distance2(start);
            if(d<closest&&open.test(c)){origin=c;closest=d;if(d==0)break;}
        }
        if(origin==null)return List.of();
        Map<Cell,Cell> back=new HashMap<>();
        ArrayDeque<Cell> next=new ArrayDeque<>();
        back.put(origin,null);next.add(origin);
        Cell best=null;double bestDistance=Double.MAX_VALUE;
        int[][] dirs={{1,0},{-1,0},{0,1},{0,-1}};
        while(!next.isEmpty()&&back.size()<=40000){
            Cell c=next.removeFirst();double d=c.distance2(goal);
            if(d<bestDistance){best=c;bestDistance=d;if(d<=1)break;}
            for(int[] step:dirs)for(int dy:new int[]{0,1,-1}){
                Cell n=new Cell(c.x+step[0],c.y+dy,c.z+step[1]);
                if(!back.containsKey(n)&&open.test(n)){back.put(n,c);next.addLast(n);}
            }
        }
        // The existing repair interaction accepts a nearby approach, not the wall/panel itself.
        if(best==null||bestDistance>16)return List.of();
        List<Cell> path=new ArrayList<>();
        for(Cell c=best;c!=null;c=back.get(c))path.add(c);
        Collections.reverse(path);
        return List.copyOf(path);
    }
}
