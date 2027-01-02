package uk.bendiebuildstudios.partygames;
public final class ToyManiaSmoke {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        var game=new ToyManiaRules();var flat=new ToyManiaRules(ToyManiaRules.ViewMode.SCREEN);long begin=0,total=0;
        check(ToyManiaRules.ViewMode.parse("screen")==ToyManiaRules.ViewMode.SCREEN&&ToyManiaRules.ViewMode.parse("3d")==ToyManiaRules.ViewMode.THREE_D&&game.view()==ToyManiaRules.ViewMode.THREE_D,"selectable legacy-compatible view modes");
        check(ToyManiaRules.SPACE_ALIEN_X>0&&ToyManiaRules.SPACE_BUZZ_X<0,"audience left alien/right Buzz");
        check(ToyManiaRules.audienceStrokeX(0,2,1,0,1)>ToyManiaRules.audienceStrokeX(0,2,1,6,1),"letter order follows audience left-to-right");
        check(ToyManiaRules.audienceStrokeX(0,2,1,0,1)>ToyManiaRules.audienceStrokeX(0,2,1,4,1),"glyph orientation follows audience left-to-right");
        for(var scene:ToyManiaRules.SCENES){
            check(game.cue(begin).transition(),"stage transition");
            check(!ToyManiaRules.screenVisible(ToyManiaRules.ViewMode.SCREEN,flat.cue(begin),true),"screen hidden at entry");
            check(!ToyManiaRules.screenVisible(ToyManiaRules.ViewMode.SCREEN,flat.cue(begin+scene.transition-1),true),"screen hidden until exact docking");
            check(ToyManiaRules.screenVisible(ToyManiaRules.ViewMode.SCREEN,flat.cue(begin+scene.transition),true),"screen revealed on live dock");
            check(!ToyManiaRules.screenVisible(ToyManiaRules.ViewMode.SCREEN,flat.cue(begin+scene.transition),false),"no shooting screen in layout preview");
            check(!ToyManiaRules.screenVisible(ToyManiaRules.ViewMode.THREE_D,game.cue(begin+scene.transition),true),"3D remains not a screen");
            for(int side:new int[]{-1,1}){
                double oldDoor=Double.POSITIVE_INFINITY,oldDepart=0,oldArrive=Double.POSITIVE_INFINITY;
                for(long delta=0;delta<=scene.transition;delta+=Math.max(1,scene.transition/120)){
                    var frame=ToyManiaRules.travel(delta/(double)scene.transition,side);
                    check(Math.abs(frame.departX())>=oldDepart-1e-8&&frame.arrivalZ()<=oldArrive+1e-8&&frame.doorZ()<=oldDoor+1e-8,"continuous directional travel "+scene);
                    check(frame.arrivalZ()>=0&&frame.arrivalZ()<=.251,"upright gallery docking "+scene);
                    if(frame.doorZ()<2.86&&frame.doorVisible())check(ToyManiaRules.doorInnerEdge(frame.doorAngle())>1.65,"door fully clear before moving toward cart "+scene);
                    if(!frame.arrivalVisible())check(frame.doorZ()>=2.86,"waiting corridor fixed "+scene);
                    oldDepart=Math.abs(frame.departX());oldArrive=frame.arrivalZ();oldDoor=frame.doorZ();
                    check(game.fire(begin+Math.min(scene.transition-1,delta),0,0,0,0,0,1)==null,"no scoring during travel");
                }
                var dock=ToyManiaRules.travel(1,side);check(dock.arrivalZ()==0&&!dock.doorVisible()&&dock.arrivalVisible(),"exact live docking "+scene);
            }
            long live=begin+scene.transition+1000;
            check(game.cue(live).scene()==scene&&!game.cue(live).transition(),"scene order");
            var ts=game.targets(live);var fs=flat.targets(live);check(!ts.isEmpty()&&ts.size()==fs.size(),"same targets in both views");
            for(int i=0;i<ts.size();i++){var a=ts.get(i);var b=fs.get(i);check(a.id()==b.id()&&a.x()==b.x()&&a.y()==b.y()&&a.size()==b.size()&&a.points()==b.points()&&a.color()==b.color()&&b.z()==ToyManiaRules.SCREEN_TARGET_Z,"identical target/chart motion on a flat plane");check(Math.abs(b.z()-.14-ToyManiaRules.SCREEN_FACE_Z)<.00001,"screen target plane");}
            check(flat.cue(live).scene()==scene&&!flat.cue(live).transition(),"same screen timeline");
            for(var target:ts){
                check(Math.abs(target.x())<3.5&&target.z()<4.5&&target.y()<1.8,"targets stay inside room");
                check(Double.isFinite(ToyManiaRules.rayDistance(0,0,0,target.x(),target.y(),target.z(),target)),"center ray hits");
                check(Double.isInfinite(ToyManiaRules.rayDistance(0,0,0,0,0,-1,target)),"backward ray misses");
            }
            var target=ts.stream().filter(a->{var f=fs.stream().filter(q->q.id()==a.id()).findFirst().orElseThrow();var h3=game.aim(live,0,0,0,a.x(),a.y(),a.z());var h2=flat.aim(live,0,0,0,f.x(),f.y(),f.z());return h3!=null&&h2!=null&&h3.id()==a.id()&&h2.id()==a.id();}).findFirst().orElseThrow();var hit=game.fire(live,0,0,0,target.x(),target.y(),target.z());check(hit!=null&&hit.score()>0,"click scoring");
            check(game.targets(live).stream().noneMatch(t->t.id()==hit.target().id()),"destroyed target removed");
            var f=fs.stream().filter(q->q.id()==target.id()).findFirst().orElseThrow();var fh=flat.fire(live,0,0,0,f.x(),f.y(),f.z());check(fh!=null&&fh.score()==hit.score()&&fh.target().id()==hit.target().id(),"same screen hit/scoring");
            check(flat.targets(live).stream().noneMatch(t->t.id()==fh.target().id()),"screen destroyed target removed");
            check(flat.fire(live,0,0,0,0,0,-1)==null,"screen backwards miss");
            check(game.fire(live,0,0,0,0,0,-1)==null,"miss returns null");
            long dock=begin+scene.transition,end=dock+scene.duration;
            if(scene==ToyManiaRules.Scene.VOLCANO||scene==ToyManiaRules.Scene.PLATES){long stop=end-(scene==ToyManiaRules.Scene.VOLCANO?7000:4000);
                for(var mode:new ToyManiaRules[]{game,flat}){
                    check(mode.canShoot(stop-1)&&!mode.targets(stop-1).isEmpty(),"Dino/Army last millisecond still shootable");
                    check(!mode.canShoot(stop)&&mode.targets(stop).isEmpty(),"Dino/Army stops precisely at requested early cutoff");
                    int shots=mode.shots(),hits=mode.hits(),score=mode.score();
                    check(mode.fire(stop,0,0,0,0,0,1)==null&&mode.fire(end-1,0,0,0,0,0,1)==null,"no Dino/Army shots in pre-exit");
                    check(mode.shots()==shots&&mode.hits()==hits&&mode.score()==score,"Dino/Army pre-exit no miss or scoring");
                    check(mode.cue(end-1).scene()==scene&&!mode.cue(end-1).transition(),"Dino/Army room/audio duration retained");
                }
                check(ToyManiaRules.screenVisible(ToyManiaRules.ViewMode.SCREEN,flat.cue(stop),true),"Dino/Army screen background remains in room, targets removed");
            }else{check(game.canShoot(end-1)&&flat.canShoot(end-1),"other gallery remains playable until original cutoff");}
            begin+=scene.duration+scene.transition;total+=scene.duration+scene.transition;
        }
        check(game.cue(total).done(),"finish");check(!ToyManiaRules.screenVisible(ToyManiaRules.ViewMode.SCREEN,flat.cue(total),true),"no shooting screen on exit/results");check(game.hits()==6&&game.shots()==12&&game.accuracy()==50,"score stats");
        check(flat.duration()==game.duration()&&flat.score()==game.score()&&flat.hits()==game.hits()&&flat.shots()==game.shots(),"screen mode same final result");
        check(game.duration()==total&&total==300500,"recorded ride timeline");System.out.println("Toy Mania smoke OK — six rounds, scoring, targeting, transitions and finish");
    }
}

