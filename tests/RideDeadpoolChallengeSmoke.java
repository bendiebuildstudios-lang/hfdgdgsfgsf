package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
public final class RideDeadpoolChallengeSmoke {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void test(RhythmEngine.Chart chart){
        check(RideDeadpoolChallenge.official(chart));
        var game=new RhythmEngine(chart);check(game.press(8,0)==RhythmEngine.Hit.WRONG);
        for(var n:chart.notes()){var h=game.pressNote(n.lane(),n.ms(),n.ms()+50);check(h!=null&&h!=RhythmEngine.Hit.MISS&&h!=RhythmEngine.Hit.WRONG);}
        check(!RideDeadpoolChallenge.complete(game,RideDeadpoolChallenge.AUDIO,true));
        game.tick(chart.durationMs()+game.window()+1);
        check(game.wrong()>0&&game.perfect()<chart.notes().size()&&game.misses()==0&&game.hits()==chart.notes().size());
        check(RideDeadpoolChallenge.complete(game,RideDeadpoolChallenge.AUDIO,true));
        check(!RideDeadpoolChallenge.complete(game,RideDeadpoolChallenge.AUDIO,false));
        check(!RideDeadpoolChallenge.complete(game,"other",true));
        var miss=new RhythmEngine(chart);for(int i=1;i<chart.notes().size();i++){var n=chart.notes().get(i);miss.pressNote(n.lane(),n.ms(),n.ms());}miss.tick(chart.durationMs()+miss.window()+1);
        check(miss.misses()==1&&!RideDeadpoolChallenge.complete(miss,RideDeadpoolChallenge.AUDIO,true));
        var altered=new RhythmEngine.Chart(chart.id(),chart.title(),chart.bpm(),chart.durationMs(),chart.difficulty(),chart.notes().subList(1,chart.notes().size()));check(!RideDeadpoolChallenge.official(altered));
    }
    static RhythmEngine.Chart parse(String lines){
        var out=new ArrayList<RhythmEngine.Note>();for(String s:lines.strip().split("\\s+")){String[] split=s.split(":");out.add(new RhythmEngine.Note(Long.parseLong(split[0]),Integer.parseInt(split[1])));}
        return new RhythmEngine.Chart(RideDeadpoolChallenge.SONG,"Bye Bye Bye",120,202134,RhythmEngine.Difficulty.HARD,out);
    }
    public static void main(String[] args)throws Exception{
        test(parse(Files.readString(Path.of(args[0],"hard.txt"))));
        test(parse(Files.readString(Path.of(args[0],"expert.txt"))));
        System.out.println("Deadpool official-chart challenge smoke passed (all genuine zero misses, wrong presses allowed, unranked/miss/modification rejected)");
    }
}
