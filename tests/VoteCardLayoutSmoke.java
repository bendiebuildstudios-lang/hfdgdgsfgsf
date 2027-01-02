package uk.bendiebuildstudios.partygames;

import java.nio.file.*;

public final class VoteCardLayoutSmoke {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        for(int w:new int[]{180,240,320,480,640,1000})for(int h:new int[]{70,100,140,220,400})for(int n=1;n<=3;n++){
            var cards=VoteCardLayout.cards(12,w,44,44+h,n);check(cards.size()==n,"only actual options rendered: "+n);
            int right=0;for(var c:cards){
                check(c.x()>=12&&c.x()+c.w()<=12+w&&c.y()>=44&&c.y()+c.h()<=44+h,"card within panel");
                check(c.imageSize()>0&&c.imageX()+c.imageSize()<=c.x()+c.w(),"square image within card");
                check(c.titleY()>=c.imageY()+c.imageSize()&&c.buttonY()>c.titleY()&&c.countY()>=c.buttonY()+c.buttonH(),"preview/title/vote/live count separate");
                check(c.x()>=right,"no overlap");right=c.x()+c.w();
            }
            check(Math.abs((cards.getFirst().x()+cards.getLast().x()+cards.getLast().w())/2.0-(12+w/2.0))<=1,"options centered");
        }
        check(VoteCardLayout.cards(0,400,0,200,6).size()==3,"paged maximum 3");
        check(VoteCardLayout.cards(0,400,0,200,2).size()==2,"two options remain two");
        check(VoteCardLayout.cards(0,30,0,50,3).isEmpty(),"tiny pane safely falls back");
        var wide=VoteCardLayout.contain(0,0,100,400,200);check(wide.w()==100&&wide.h()==50&&wide.y()==25,"landscape aspect preserved");
        var tall=VoteCardLayout.contain(10,20,100,200,400);check(tall.w()==50&&tall.h()==100&&tall.x()==35,"portrait aspect preserved");
        String base="src/main/java/uk/bendiebuildstudios/partygames/";
        String ui=Files.readString(Path.of(base+"VoteCardUi.java"));
        check(ui.contains("VoteCardLayout.contain")&&ui.contains("readNBytes(24)")&&ui.contains("NO SAVED PREVIEW"),"local image proportions and honest map fallback");
        String bingo=Files.readString(Path.of(base+"PartyGamesImageVoteScreen.java"));
        check(bingo.contains("VoteCardUi.ThemeArt")&&bingo.contains("remoteCounts")&&bingo.contains("broadcast()")&&bingo.contains("remoteTicks"),"Bingo theme image/tally display");
        String maps=Files.readString(Path.of(base+"PartyMinigameMapScreen.java"));
        check(maps.contains("VoteCardLayout.cards")&&maps.contains("activeVoteCounts()")&&maps.contains("tickActiveVote()")&&maps.contains("WALK TO PADS / CLOSE"),"general cards retain shared world lifecycle");
        String hg=Files.readString(Path.of(base+"HungerLobbyScreen.java"));
        check(hg.contains("expandedMapVote")&&hg.contains("HungerPublicLobby.votes()")&&hg.contains("HungerPublicLobby.localVote(map)"),"both HG lobby paths use original voting");
        String relay=Files.readString(Path.of(base+"PartyGamesRelayClient.java"));
        check(relay.contains("vote_display_tally")&&relay.contains("VoteDisplayTally.receive(data)")&&relay.contains("PartyWorldVotePads.accept(game,maps"),"aggregate host relay and pads");
        System.out.println("Vote cards: responsive square art, aspect-preserving fit, truthful tallies and existing vote routes passed");
    }
}
