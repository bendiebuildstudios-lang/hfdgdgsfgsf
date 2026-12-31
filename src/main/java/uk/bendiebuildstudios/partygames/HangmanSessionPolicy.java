package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Small, testable rules for party roster recovery and Hangman's virtual set-piece picking. */
final class HangmanSessionPolicy {
    private HangmanSessionPolicy(){}
    private static boolean valid(String id){return id!=null&&!id.isBlank()&&id.length()<=80;}
    static boolean reconcileScores(Map<String,Integer> scores,Collection<String> roster,String authority,Set<String> withdrawn){
        if(!valid(authority))return false;
        var current=new LinkedHashSet<String>();current.add(authority);
        if(roster!=null)for(String id:roster)if(valid(id)&&!withdrawn.contains(id)&&current.size()<64)current.add(id);
        boolean changed=scores.keySet().removeIf(id->!current.contains(id));
        for(String id:current)if(!scores.containsKey(id)){scores.put(id,0);changed=true;}
        return changed;
    }
    static String nextTurn(Map<String,Integer> scores,String setter,String previous){
        List<String> order=new ArrayList<>(scores.keySet());
        if(order.isEmpty())return "";
        int start=order.indexOf(previous);
        for(int i=1;i<=order.size();i++){
            String id=order.get(Math.floorMod(start+i,order.size()));
            if(!id.equals(setter))return id;
        }
        return "";
    }
    static boolean canGuess(String id,String turn,String setter,Map<String,Integer> scores,boolean active){
        return active&&valid(id)&&id.equals(turn)&&!id.equals(setter)&&scores.containsKey(id);
    }
    static String secret(String raw){String s=raw==null?"":raw.strip().toUpperCase(Locale.ROOT);return s.matches("[A-Z]{3,16}")?s:"";}
    static String theme(String raw,String secret){
        String t=raw==null?"":raw.strip();if(t.isBlank())t="Custom";
        if(t.length()>28||!t.matches("[A-Za-z0-9][A-Za-z0-9 ,.'&_-]*")||t.toUpperCase(Locale.ROOT).contains(secret))return "";
        return t;
    }
    static boolean protectSolo(boolean hasMatch,boolean party,boolean active){return hasMatch&&!party&&active;}
    static final long KEEPALIVE_MS=1600,PENDING_MS=2600;
    static boolean keepaliveDue(long now,long last){return now>=last&&now-last>=KEEPALIVE_MS;}
    static boolean guessTimedOut(long now,long sent){return now>=sent&&now-sent>=PENDING_MS;}
    private static double lx(int r,double x,double z){return switch(r){case 0->x;case 1->-z;case 2->-x;case 3->z;default->Double.NaN;};}
    private static double lz(int r,double x,double z){return switch(r){case 0->z;case 1->x;case 2->-z;case 3->-x;default->Double.NaN;};}
    /** Ray distance to the actual displayed slab/fence/toy, not an inflated empty rectangle. */
    static double displayHit(int x,double surface,int z,int rotation,int misses,double ex,double ey,double ez,double dx,double dy,double dz,double reach){
        if(rotation<0||rotation>3||!Double.isFinite(surface)||!Double.isFinite(reach)||reach<=0)return Double.POSITIVE_INFINITY;
        double len=Math.sqrt(dx*dx+dy*dy+dz*dz);if(!Double.isFinite(len)||len<1e-8)return Double.POSITIVE_INFINITY;
        double px=lx(rotation,ex-x-.5,ez-z-.5),py=ey-surface-.018,pz=lz(rotation,ex-x-.5,ez-z-.5);
        double vx=lx(rotation,dx/len,dz/len),vy=dy/len,vz=lz(rotation,dx/len,dz/len);
        if(!Double.isFinite(px)||!Double.isFinite(py)||!Double.isFinite(pz))return Double.POSITIVE_INFINITY;
        double best=Double.POSITIVE_INFINITY;
        double[][] frame={{-1.488,0,-1.488,1.488,.5,.488},{-1.12,.5,-.96,-.88,4.5,-.72},{-1.12,4.26,-.96,.88,4.5,-.72},{-.96,4.04,-.94,-.72,4.31,-.74}};
        double[][] toy={{.38,3.28,-1.14,.98,3.88,-.54},{.38,2.38,-.99,.98,3.28,-.69},{.08,2.38,-.99,.38,3.28,-.69},{.98,2.38,-.99,1.28,3.28,-.69},{.38,1.48,-.99,.68,2.38,-.69},{.68,1.48,-.99,.98,2.38,-.69}};
        for(double[] b:frame)best=Math.min(best,box(b,px,py,pz,vx,vy,vz,reach));
        for(int i=0;i<Math.max(0,Math.min(6,misses));i++)best=Math.min(best,box(toy[i],px,py,pz,vx,vy,vz,reach));
        return best;
    }
    private static double box(double[] b,double x,double y,double z,double vx,double vy,double vz,double reach){
        double lo=0,hi=reach;double[] pos={x,y,z},dir={vx,vy,vz};
        for(int axis=0;axis<3;axis++){
            double d=dir[axis],p=pos[axis];
            if(Math.abs(d)<1e-9){if(p<b[axis]||p>b[axis+3])return Double.POSITIVE_INFINITY;continue;}
            double a=(b[axis]-p)/d,c=(b[axis+3]-p)/d;
            lo=Math.max(lo,Math.min(a,c));hi=Math.min(hi,Math.max(a,c));
            if(lo>hi)return Double.POSITIVE_INFINITY;
        }
        return hi>=0&&lo<=reach?lo:Double.POSITIVE_INFINITY;
    }
}
