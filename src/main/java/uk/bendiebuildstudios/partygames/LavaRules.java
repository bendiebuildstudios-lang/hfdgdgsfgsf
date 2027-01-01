package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Pure local game rules. Positions are arena-relative grid cells; no Minecraft world mutation. */
final class LavaRules {
    enum Mode { PARKOUR, DRAGON, GUARDIAN }
    static final int MAX_HEALTH=20, BRIDGES=8, BRIDGE_DURATION=320;
    record Layout(int start,int finish,List<Integer> safe){}
    static int tile(int width,int x,int z){return z*width+x;}
    static int at(int width,int length,int x,int z){return x<0||x>=width||z<0||z>=length?-1:tile(width,x,z);}
    static int x(int width,int cell){return cell%width;}
    static int z(int width,int cell){return cell/width;}
    static boolean valid(int width,int length,int cell){return cell>=0&&cell<width*length;}
    static boolean validSize(int width,int length){return width>=5&&width<=41&&length>=9&&length<=80&&width*length<=2400;}
    static Layout generate(int width,int length,long seed){
        if(!validSize(width,length))throw new IllegalArgumentException("Invalid arena size");
        Random random=new Random(seed);LinkedHashSet<Integer> safe=new LinkedHashSet<>();
        int px=width/2,pz=0,start=tile(width,px,pz);
        for(int x=Math.max(0,px-3);x<=Math.min(width-1,px+3);x++)safe.add(tile(width,x,0));
        // Route advances 1-2 rows, at most one lateral cell: maximum jump centre distance sqrt(5).
        while(pz<length-1){
            int step=length-1-pz==1?1:2;
            int shift=random.nextInt(3)-1;
            px=Math.max(1,Math.min(width-2,px+shift));pz+=step;
            safe.add(tile(width,px,pz));
            if(random.nextInt(5)==0)safe.add(tile(width,Math.max(0,Math.min(width-1,px+(random.nextBoolean()?1:-1))),pz));
        }
        int finish=tile(width,px,length-1);
        safe.add(tile(width,px-1,length-1));safe.add(tile(width,px+1,length-1));
        return new Layout(start,finish,List.copyOf(safe));
    }
    static boolean reachable(int w,int l,Collection<Integer> safe,int start,int finish){
        if(!valid(w,l,start)||!valid(w,l,finish)||!safe.contains(start)||!safe.contains(finish))return false;
        Set<Integer> seen=new HashSet<>(),cells=new HashSet<>(safe);ArrayDeque<Integer> queue=new ArrayDeque<>();queue.add(start);seen.add(start);
        while(!queue.isEmpty()){
            int n=queue.removeFirst();if(n==finish)return true;
            for(int dz=-2;dz<=2;dz++)for(int dx=-2;dx<=2;dx++){
                // Up to two blocks forward, with at most a one-block sideways shift.
                if(dx*dx+dz*dz>5||(dx==0&&dz==0))continue;
                int k=at(w,l,x(w,n)+dx,z(w,n)+dz);
                if(cells.contains(k)&&seen.add(k))queue.addLast(k);
            }
        }
        return false;
    }
    static final class Session {
        final int width,length,start,finish;final Set<Integer> permanent;
        final Mode mode;final boolean multiplayer;final Map<Integer,Integer> bridges=new HashMap<>();
        int ticks,health=MAX_HEALTH,falls,checkpoint,remaining=BRIDGES,nextDamage;
        boolean recovering,complete,eliminated;double hazardX,hazardZ;
        Session(int width,int length,int start,int finish,Collection<Integer> safe,Mode mode){this(width,length,start,finish,safe,mode,false);}
        Session(int width,int length,int start,int finish,Collection<Integer> safe,Mode mode,boolean multiplayer){
            if(!validSize(width,length)||!reachable(width,length,safe,start,finish))throw new IllegalArgumentException("Unreachable course");
            this.width=width;this.length=length;this.start=start;this.finish=finish;
            permanent=Set.copyOf(safe);this.mode=Objects.requireNonNull(mode);this.multiplayer=multiplayer;checkpoint=start;resetHazard();
        }
        boolean isSafe(int cell){return permanent.contains(cell)||bridges.containsKey(cell);}
        boolean isBridge(int cell){return bridges.containsKey(cell);}
        boolean pulseWarning(){return mode==Mode.GUARDIAN&&ticks>=60&&ticks%100>=78;}
        boolean pulseActive(){return mode==Mode.GUARDIAN&&ticks>=60&&ticks%100<14;}
        boolean hazardVisible(){return mode!=Mode.PARKOUR&&!complete&&!eliminated&&ticks>=40;}
        boolean build(int cell,int playerCell,boolean grounded){
            if(complete||eliminated||recovering||remaining==0||!grounded||!isSafe(playerCell)||!valid(width,length,cell)||isSafe(cell))return false;
            int dx=x(width,cell)-x(width,playerCell),dz=z(width,cell)-z(width,playerCell);
            if(dx*dx+dz*dz>16)return false;
            bridges.put(cell,ticks+BRIDGE_DURATION);remaining--;return true;
        }
        private void resetHazard(){hazardX=x(width,checkpoint)+.5;hazardZ=z(width,checkpoint)-4.5;}
        private void lose(){if(ticks>=nextDamage){health=Math.max(0,health-2);nextDamage=ticks+10;if(multiplayer&&health==0)eliminated=true;}}
        private void recover(){if(!recovering){recovering=true;falls++;}}
        /** One client tick. Contact is true when standing on the real floor or falling below it. */
        void tick(double localX,double localZ,int cell,boolean contact,boolean floorLevel){
            if(complete||eliminated)return;++ticks;bridges.entrySet().removeIf(e->e.getValue()<=ticks);
            if(recovering){
                if(contact&&floorLevel&&cell==checkpoint){recovering=false;health=MAX_HEALTH;nextDamage=ticks+25;resetHazard();}
                else if(contact&&!floorLevel||contact&&!isSafe(cell))lose();
                return;
            }
            if(contact){
                if(!floorLevel||!isSafe(cell)){if(multiplayer){lose();}else{recover();lose();return;}}else {
                if(permanent.contains(cell)){checkpoint=cell;if(cell==finish){complete=true;return;}}
                }
            }
            if(eliminated)return;
            if(mode==Mode.PARKOUR||ticks<60)return;
            double dx=localX-hazardX,dz=localZ-hazardZ,dist=Math.hypot(dx,dz);
            double speed=mode==Mode.DRAGON?.105:.073;
            if(dist>.2){double d=Math.min(speed,dist);hazardX+=dx/dist*d;hazardZ+=dz/dist*d;}
            boolean caught=mode==Mode.DRAGON?dist<1.55:(pulseActive()?dist<3.25:dist<1.1);
            if(caught){lose();if(health==0&&!multiplayer)recover();}
        }
        int progress(){return complete?100:Math.min(99,100*z(width,checkpoint)/Math.max(1,length-1));}
    }
}
