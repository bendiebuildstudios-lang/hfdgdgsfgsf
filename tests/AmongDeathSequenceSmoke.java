package uk.bendiebuildstudios.partygames;
import java.util.*;
public class AmongDeathSequenceSmoke{
    static void ok(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        Set<Integer> variants=new HashSet<>();
        Random rng=new Random(82);
        for(int i=0;i<200;i++)variants.add(AmongDeathSequence.choose(rng));
        ok(variants.equals(Set.of(0,1,2)),"three host-chosen variants");
        for(long ms:new long[]{0,400,580,800,1200,1800,2200}){
            var slash=AmongDeathSequence.motion(0,ms);var blast=AmongDeathSequence.motion(1,ms);var tendril=AmongDeathSequence.motion(2,ms);
            for(var p:List.of(slash,blast,tendril))ok(Float.isFinite(p.attackerX()+p.victimX()+p.victimY()+p.victimRotation()+p.fade()),"finite animation");
        }
        ok(!AmongDeathSequence.motion(0,750).equals(AmongDeathSequence.motion(1,750))&&!AmongDeathSequence.motion(1,750).equals(AmongDeathSequence.motion(2,750)),"distinct motions");
        ok(AmongDeathSequence.motion(0,0).fade()==1&&AmongDeathSequence.motion(0,2200).fade()==0,"fade boundary");
        for(int[] size:new int[][]{{160,90},{320,180},{854,480},{1920,1080}}){
            var l=AmongDeathSequence.layout(size[0],size[1]);
            ok(l.left()>0&&l.right()<size[0]&&l.top()>size[1]/2&&l.bottom()<size[1],"compact bottom area");
            ok(l.right()-l.left()<=244&&l.bottom()-l.top()<=79&&l.scale()>0,"bounded panel");
        }
        ok(AmongDeathSequence.visible("victim","killer","killer",true,650),"killer receives its own kill");
        ok(AmongDeathSequence.visible("victim","killer","victim",true,650),"victim receives actual attacker");
        ok(!AmongDeathSequence.visible("victim","killer","other-impostor",true,650),"other impostor not told who killed");
        ok(!AmongDeathSequence.visible("victim","killer","crewmate",true,650),"unrelated viewer never sees kill");
        ok(!AmongDeathSequence.visible("victim","killer","killer",false,650),"meeting cleared body");
        ok(!AmongDeathSequence.visible("victim","killer","killer",true,2201),"expired event not replayed");
        ok(AmongDeathSequence.visible("victim","","victim",true,900)&&!AmongDeathSequence.visible("victim","","other",true,900),"legacy snapshot is victim-only");
        System.out.println("AmongDeathSequenceSmoke PASS");
    }
}
