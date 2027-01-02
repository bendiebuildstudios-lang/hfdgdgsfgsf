package uk.bendiebuildstudios.partygames;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
final class ParadeGuestInteractionSmoke {
    static void need(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static ParadeGuestInteraction.Candidate c(String id,double d,boolean deck,boolean aimed){return new ParadeGuestInteraction.Candidate(id,d,0,120,0,15,deck,aimed);}
    public static void main(String[]args)throws Exception{
        var g=new ParadeGuestInteraction();
        var a=List.of(c("cast_1_1",2,false,false),c("ship_1",3,true,false),c("cast_2_-1",4,false,false),c("cast_3_1",5,false,false),c("cast_4_1",6,false,false),c("cast_5_1",7,false,false),c("cast_6_1",8,false,true),c("far",9,false,true));
        need(g.update(a,0,false).values().stream().noneMatch(p->p.wave()>0),"fade-in");
        var p=g.update(a,300,false);need(p.get("cast_1_1").wave()>.8,"first nearby performer waves");
        need(Math.abs(p.get("ship_1").bodyYaw())<=32&&Math.abs(p.get("cast_1_1").headYaw())<=72,"bounded natural turns");
        g.update(a,500,false);g.update(a,1000,false);p=g.update(a,1500,false);
        need(p.values().stream().filter(v->v.wave()>0).count()==3&&p.size()<=6,"bounded concurrent greetings");
        g.update(a,3000,false);p=g.update(a,3500,false);
        need(p.get("cast_1_1").wave()==0,"same actor cooldown");
        g.reset();g.update(a,0,true);p=g.update(a,300,false);
        need(p.containsKey("cast_6_1")&&p.get("cast_6_1").wave()>.8,"aimed cast priority even behind five closer guests");
        need(!p.containsKey("far"),"radius bound");
        need(g.update(List.of(),600,false).isEmpty(),"clear offscreen/absent cast");
        for(String k:List.of("boundary_cast_1","club_goofy","buzz","woody","deadpool"))need(!ParadeGuestInteraction.eligible(k,false),"scripted cast excluded");
        need(ParadeGuestInteraction.eligible("mickey",false)&&!ParadeGuestInteraction.eligible("mickey",true),"Mickey finale preserved");
        String base="src/main/java/uk/bendiebuildstudios/partygames/";
        String core=Files.readString(Path.of(base+"PartyParade.java")),extra=Files.readString(Path.of(base+"PartyParadeExtraFloats.java")),model=Files.readString(Path.of(base+"mixin/ParadeGuestWaveMixin.java"));
        need(core.contains("guestUse=c.options.keyUse.isDown()")&&core.contains("guestVisible(c,eye,point)")&&core.contains("PartyParadeBoundary.warning()"),"user input and visibility/sidewalk guards");
        need(core.contains("a.role(),a.pose(),pose.bodyYaw()")&&core.contains("ParadeGuestWave.mark(avatar,guest)"),"unchanged route plus native wave");
        need(extra.contains("decorativeGuestWave(\"marvel_hulk\"")&&extra.contains("decorativeGuestWave(\"stitch\""),"float performers included");
        need(model.contains("ParadeGuestWave.get(state)")&&model.contains("sleeve.zRot=arm.zRot"),"native raised waving arm and sleeve");
        System.out.println("Parade guest interaction scheduler + source entry smoke passed.");
    }
}
