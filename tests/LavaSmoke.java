package uk.bendiebuildstudios.partygames;
import java.util.*;
final class LavaSmoke {
    private static void check(boolean v,String msg){if(!v)throw new AssertionError(msg);}
    public static void main(String[] args){
        for(int w:new int[]{5,13,30,41})for(int l:new int[]{9,35,58,80})if(LavaRules.validSize(w,l))for(long seed=0;seed<100;seed++){
            var a=LavaRules.generate(w,l,seed);
            check(a.equals(LavaRules.generate(w,l,seed)),"deterministic seed");
            check(LavaRules.reachable(w,l,a.safe(),a.start(),a.finish()),"jump-connected route");
            check(a.safe().stream().allMatch(t->LavaRules.valid(w,l,t)),"safe cells remain in grid");
            check(a.safe().contains(a.start())&&a.safe().contains(a.finish()),"both endpoints safe");
        }
        int w=13,l=35;var m=LavaRules.generate(w,l,7);int bad=0;while(m.safe().contains(bad))bad++;
        var solo=new LavaRules.Session(w,l,m.start(),m.finish(),m.safe(),LavaRules.Mode.PARKOUR,false);
        solo.tick(0,0,bad,false,true);check(solo.health==20&&!solo.recovering,"airborne over lava");
        solo.tick(0,0,bad,true,true);check(solo.health==18&&solo.recovering,"solo contact drains simulated health");
        solo.tick(0,0,m.start(),true,true);check(solo.health==20&&!solo.recovering&&solo.falls==1,"manual checkpoint recovery");
        var race=new LavaRules.Session(w,l,m.start(),m.finish(),m.safe(),LavaRules.Mode.PARKOUR,true);
        race.tick(0,0,bad,true,true);check(race.health==18&&!race.recovering,"multiplayer does not reset checkpoint");
        race.tick(0,0,m.start(),true,true);check(race.health==18,"no free multiplayer health reset");
        for(int i=0;i<110;i++)race.tick(0,0,bad,true,true);
        check(race.health==0&&race.eliminated&&!race.recovering,"zero HP eliminates");
        var finish=new LavaRules.Session(w,l,m.start(),m.finish(),m.safe(),LavaRules.Mode.PARKOUR,true);
        finish.tick(0,0,m.finish(),true,true);check(finish.complete&&finish.progress()==100,"standing on finish ends run");
        int target=-1;for(int i=0;i<w*l;i++){int dx=LavaRules.x(w,i)-LavaRules.x(w,m.start()),dz=LavaRules.z(w,i)-LavaRules.z(w,m.start());if(!m.safe().contains(i)&&dx*dx+dz*dz<=16){target=i;break;}}
        var build=new LavaRules.Session(w,l,m.start(),m.finish(),m.safe(),LavaRules.Mode.PARKOUR,true);
        check(target>=0&&build.build(target,m.start(),true)&&build.isBridge(target)&&build.remaining==7,"bridge placed locally");
        for(int i=0;i<=LavaRules.BRIDGE_DURATION;i++)build.tick(0,0,m.start(),true,true);
        check(!build.isBridge(target)&&!build.isSafe(target),"temporary bridge expires");
        var ids=List.of("host","guest");var state=new LavaRaceState(ids,10000,0);
        check(!state.accept("guest",20,100,"finished",1,10001),"unready player cannot spawn halfway and win");
        check(state.accept("host",20,0,"ready",1,9000)&&state.accept("guest",20,0,"ready",1,9000),"both racers ready");
        check(state.accept("host",20,10,"running",2,11000)&&state.accept("guest",20,8,"running",2,11000),"both running");
        check(state.accept("guest",0,8,"eliminated",3,12000),"guest elimination");
        state.tick(15000,Set.copyOf(ids));check(state.ended&&state.winner.equals("host"),"last standing wins");
        var noShow=new LavaRaceState(ids,10000,0);
        noShow.accept("host",20,0,"ready",1,9000);noShow.accept("host",20,5,"running",2,11000);
        noShow.tick(15000,Set.copyOf(ids));check(noShow.rows.get("guest").status().equals("eliminated")&&!noShow.ended,"no show removed; single actual racer does not auto-win");
        var first=new LavaRaceState(ids,10000,0);first.accept("host",20,0,"ready",1,9000);first.accept("guest",20,0,"ready",1,9000);
        check(first.accept("guest",18,100,"finished",2,11000)&&first.ended&&first.winner.equals("guest"),"first finisher wins");
        var withdrew=new LavaRaceState(ids,10000,0);withdrew.accept("guest",20,0,"ready",1,9000);withdrew.accept("guest",20,0,"waiting",2,9500);
        check(!withdrew.accept("guest",20,100,"finished",3,11000),"leaving start removes eligibility");
        System.out.println("Floor lava generation, jump, recovery, bridge, party eligibility, elimination and winner smoke tests passed");
    }
}
