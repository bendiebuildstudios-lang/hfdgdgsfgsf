#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/PartyCardRules.java "$P/"
cat > "$P/FamilyCardsSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class FamilyCardsSmoke {
  static void check(boolean v,String label){if(!v)throw new AssertionError(label);}
  public static void main(String[] args) {
    long now=1000;
    PartyCardRules game=new PartyCardRules(new Random(93));
    check(game.join("a")&&game.join("b"),"join");
    check(!game.join("a")&&!game.start(now),"duplicates / min players");
    check(game.join("c")&&game.join("d")&&game.start(now),"start");
    check(game.round==1&&game.phase==PartyCardRules.Phase.SUBMIT,"first round");
    Set<Integer> dealt=new HashSet<>();
    for(String id:game.players.keySet()){
      List<Integer> hand=game.hand(id);check(hand.size()==5,"five cards");
      for(int card:hand)check(dealt.add(card),"private hands distinct");
    }
    String judge=game.judge;
    List<String> voters=game.players.keySet().stream().filter(id->!id.equals(judge)).toList();
    check(!game.submit(judge,game.hand(judge).get(0),now+1),"judge can't submit");
    check(!game.submit(voters.get(0),game.hand(voters.get(1)).get(0),now+1),"cannot submit other hand");
    check(!game.submit("unknown",game.hand(voters.get(0)).get(0),now+1),"unknown actor rejected");
    int first=game.hand(voters.get(0)).get(0);
    for(String id:voters){
      int card=game.hand(id).get(0);
      check(game.submit(id,card,now+10),"valid answer");
      check(!game.submit(id,card,now+11),"one submission");
    }
    check(game.phase==PartyCardRules.Phase.JUDGE&&game.options.size()==3,"judge after answers");
    check(!game.choose(voters.get(0),first,now+12),"judge only");
    check(game.choose(judge,first,now+12),"winner");
    check(game.score(voters.get(0))==1&&game.phase==PartyCardRules.Phase.RESULT,"point awarded");
    check(!game.choose(judge,first,now+13),"one vote");
    long result=game.deadline;
    check(game.tick(result,Set.of())&&game.round==2&&!game.judge.equals(judge),"rotation");
    dealt.clear();
    for(String id:game.players.keySet())for(int card:game.hand(id))check(dealt.add(card),"refilled hands distinct");
    long cutoff=game.deadline;
    check(!game.submit(voters.get(0),game.hand(voters.get(0)).get(0),cutoff),"late submission rejected");
    check(game.tick(cutoff,Set.of())&&game.phase==PartyCardRules.Phase.RESULT,"empty timeout");
    check(game.tick(game.deadline,Set.of())&&game.round==3,"timeout proceeds");
    String roundJudge=game.judge;
    check(game.remove(roundJudge,game.deadline-1000)&&game.phase==PartyCardRules.Phase.RESULT,"judge left");
    check(game.tick(game.deadline,Set.of())&&game.round==4,"next judge after departure");
    check(game.remove(game.players.keySet().iterator().next(),game.deadline-100)&&game.phase==PartyCardRules.Phase.FINISHED,"too few players finish");
    PartyCardRules solo=new PartyCardRules(new Random(14));
    solo.join("me");solo.join("bee");solo.join("frog");check(solo.start(now),"practice setup");
    Set<String> bots=Set.of("bee","frog");
    if(!solo.judge.equals("me"))check(solo.submit("me",solo.hand("me").get(0),now+1),"practice human answer");
    check(!solo.tick(now+1300,bots),"bots wait so the cards can be read");
    solo.tick(now+PartyCardRules.BOT_SUBMIT_DELAY_MS+PartyCardRules.BOT_STAGGER_MS,bots);
    check(solo.phase==PartyCardRules.Phase.JUDGE,"bot responses");
    long judgeStart=solo.deadline-PartyCardRules.JUDGE_MS;
    if(solo.judge.equals("me"))check(solo.choose("me",solo.options.get(0),judgeStart+1000),"practice human judge");
    else {check(!solo.tick(judgeStart+2000,bots),"bot judge reading time");check(solo.tick(judgeStart+PartyCardRules.BOT_JUDGE_DELAY_MS,bots),"practice bot judge");}
    check(solo.phase==PartyCardRules.Phase.RESULT,"practice round scored");
    check(new HashSet<>(PartyCardRules.ANSWERS).size()==PartyCardRules.ANSWERS.size(),"answer deck unique");
    check(PartyCardRules.ANSWERS.size()>=PartyCardRules.MAX_PLAYERS*PartyCardRules.HAND_SIZE,"deck capacity");
    System.out.println("Family cards rules smoke passed.");
  }
}
JAVA
javac -d "$DIR" "$P"/*.java
java -cp "$DIR" uk.bendiebuildstudios.partygames.FamilyCardsSmoke
