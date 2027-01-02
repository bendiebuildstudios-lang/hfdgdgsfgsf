package uk.bendiebuildstudios.partygames;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
public final class HotPotatoCarrierFeedSmoke {
    private static void need(boolean b,String message){if(!b)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        var host=new HotPotatoFeedTimeline();var guest=new HotPotatoFeedTimeline();
        host.exploded("Bendi",1000);host.exploded("Friend",1400);
        var first=host.snapshot(1600);guest.receive("session:1",first,2000);
        need(guest.names(2000).equals(List.of("Friend","Bendi")),"Newest explosion first");
        guest.receive("session:1",first,7000);need(guest.names(7000).size()==2,"Repeated snapshot not duplicated");
        need(guest.names(9801).isEmpty(),"Repeated snapshot did not restart expiry");
        guest.receive("session:1",first,10000);need(guest.names(10000).isEmpty(),"Expired events never replay");
        host.reset();host.exploded("NewRound",12000);guest.receive("session:2",host.snapshot(12000),12000);
        need(guest.names(12000).equals(List.of("NewRound")),"New round resets sequence");
        for(int i=0;i<10;i++)host.exploded("P"+i,12000+i);need(host.names(12020).size()==4,"Bounded entries");
        String base="src/main/java/uk/bendiebuildstudios/partygames/";
        String state=Files.readString(Path.of(base+"PartyMinigameState.java")),world=Files.readString(Path.of(base+"PartyGamesWorldRenderer.java")),marker=Files.readString(Path.of(base+"HotPotatoCarrierVisual.java")),mixin=Files.readString(Path.of(base+"mixin/HungerHandMixin.java")),outline=Files.readString(Path.of(base+"mixin/PlayerOutlineMixin.java"));
        need(state.contains("HotPotatoKillFeed.exploded(exploded.name)")&&state.contains("HotPotatoKillFeed.snapshot()")&&state.contains("HotPotatoKillFeed.receive(session,round"),"Authoritative event and sync");
        need(world.contains("!potatoMarker")&&world.contains("HotPotatoCarrierVisual.render")&&outline.contains("HotPotatoCarrierVisual.extract"),"World/extracted player hook");
        need(marker.contains("potatoCarrierEntity()")&&marker.contains("isFirstPerson()")&&marker.contains("ItemDisplayContext.FIXED"),"One actual carrier model/first-person policy");
        need(!mixin.contains("hotPotatoHeldStack()"),"No held item override");
        System.out.println("Hot Potato marker + authoritative bounded feed passed.");
    }
}
