package uk.bendiebuildstudios.partygames;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public final class TowerVerifiedCueCorrectionsSmoke {
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        var dir=Path.of("src/main/resources/assets/partygames/nightshow");
        NightShowFireworks.Sheet cues;try(var in=Files.newInputStream(dir.resolve("fireworks-verified.tsv"))){cues=NightShowFireworks.read(in);}
        check(cues.regions().size()==2&&cues.labels().isEmpty()&&cues.bursts().isEmpty(),"Only two verified narrow visual regions");
        check(NightShowFireworks.merge(cues,cues).regions().size()==2,"local duplicate regions idempotent");
        List<InputStream> inputs=new ArrayList<>();for(int i=0;i<96;i++){Path q=dir.resolve(String.format(Locale.ROOT,"reference-%02d.mpv1.gz",i));if(!Files.exists(q))break;inputs.add(Files.newInputStream(q));}
        var raw=NightShowFrames.read(inputs);var layer=NightShowFireworks.apply(raw,cues);
        var fixed=TowerVerifiedCueCorrections.apply(layer);
        int classified=0,corrected=0;
        for(int f=0;f<raw.frames().size();f++){
            var original=raw.frames().get(f);var base=layer.drones().frames().get(f);var now=fixed.drones().frames().get(f);
            check(original.count()==base.count()+layer.track().classifiedCount(f),"only classified points leave drone layer");
            check(base.count()==now.count()&&Arrays.equals(base.x(),now.x())&&Arrays.equals(base.y(),now.y()),"color correction keeps drone placement");
            check(original.projection()==now.projection(),"projection data unchanged");
            classified+=layer.track().classifiedCount(f);
            long ms=f*raw.period();
            for(int i=0;i<base.count();i++){
                int expected=TowerVerifiedCueCorrections.color(ms,base.x()[i],base.y()[i],base.color()[i]);
                check(now.color()[i]==expected,"only narrow verified color window changes");
                if(expected!=base.color()[i]){corrected++;check((TowerVerifiedCueCorrections.displayColor(expected)&255)>0,"display retains brightness");}
            }
        }
        check(classified>1000&&corrected>1000,"actual supplied reference contains both verified regions and corrected formation");
        check(TowerVerifiedCueCorrections.color(318400,-1400,600,0xc7c8e0)==0xc7c8e0,"outside time unchanged");
        check(TowerVerifiedCueCorrections.color(319000,-500,600,0xc7c8e0)==0xc7c8e0,"outside region unchanged");
        check(TowerVerifiedCueCorrections.color(319000,-1400,600,0xff3010)==0xff3010,"different hue unchanged");
        check(TowerVerifiedCueCorrections.displayColor(0xff3010)==TowerDroneColor.solid(0xff3010),"other colors use existing policy");
        System.out.println("Verified premiere fireworks regions and localized blue-violet correction pass; classified="+classified+", corrected="+corrected);
    }
}
