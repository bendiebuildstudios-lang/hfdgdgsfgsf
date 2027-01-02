package uk.bendiebuildstudios.partygames;
public final class ToyManiaSmoke {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        var game=new ToyManiaRules();long begin=0,total=0;
        check(ToyManiaRules.SPACE_ALIEN_X>0&&ToyManiaRules.SPACE_BUZZ_X<0,"audience left alien/right Buzz");
        check(ToyManiaRules.audienceStrokeX(0,2,1,0,1)>ToyManiaRules.audienceStrokeX(0,2,1,6,1),"letter order follows audience left-to-right");
        check(ToyManiaRules.audienceStrokeX(0,2,1,0,1)>ToyManiaRules.audienceStrokeX(0,2,1,4,1),"glyph orientation follows audience left-to-right");
        for(var scene:ToyManiaRules.SCENES){
            check(game.cue(begin).transition(),"stage transition");long live=begin+scene.transition+1000;
            check(game.cue(live).scene()==scene&&!game.cue(live).transition(),"scene order");
            var ts=game.targets(live);check(!ts.isEmpty(),"targets present");
            for(var target:ts){
                check(Math.abs(target.x())<3.5&&target.z()<4.5&&target.y()<1.8,"targets stay inside room");
                check(Double.isFinite(ToyManiaRules.rayDistance(0,0,0,target.x(),target.y(),target.z(),target)),"center ray hits");
                check(Double.isInfinite(ToyManiaRules.rayDistance(0,0,0,0,0,-1,target)),"backward ray misses");
            }
            var target=ts.get(0);var hit=game.fire(live,0,0,0,target.x(),target.y(),target.z());check(hit!=null&&hit.score()>0,"click scoring");
            check(game.targets(live).stream().noneMatch(t->t.id()==hit.target().id()),"destroyed target removed");
            check(game.fire(live,0,0,0,0,0,-1)==null,"miss returns null");
            begin+=scene.duration+scene.transition;total+=scene.duration+scene.transition;
        }
        check(game.cue(total).done(),"finish");check(game.hits()==6&&game.shots()==12&&game.accuracy()==50,"score stats");
        check(game.duration()==total&&total==300500,"recorded ride timeline");System.out.println("Toy Mania smoke OK — six rounds, scoring, targeting, transitions and finish");
    }
}

