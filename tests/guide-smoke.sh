#!/usr/bin/env bash
set -euo pipefail
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
cat > "$T/GuideSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class GuideSmoke {
  public static void main(String[] args){
    var modes=PartySetupGuides.modes();
    if(modes.size()!=new HashSet<>(modes).size()||modes.size()<31)throw new AssertionError("guide index");
    for(String mode:modes){
      if(!PartySetupGuides.known(mode)||PartySetupGuides.label(mode).equals("All tutorials")||PartySetupGuides.forMode(mode).size()<3)throw new AssertionError(mode);
    }
    Map<String,String> aliases=Map.of("br","hungergames","rhythm","keyboardhero","guitarhero","keyboardhero","ride","rhythmride","insideout","memoryfour","nightshow","show","stage","stageshow");
    for(var e:aliases.entrySet())if(!PartySetupGuides.forMode(e.getKey()).equals(PartySetupGuides.forMode(e.getValue())))throw new AssertionError(e.getKey());
    if(PartySetupGuides.known("unknown"))throw new AssertionError("unknown");
    for(String command:List.of("stage pos1","backdrop pos1","upper pos1","facing","viewer","watch on","test","start","stop")){
      if(PartySetupGuides.STAGE_SHOW.stream().noneMatch(s->s.contains(command)))throw new AssertionError(command);
    }
    System.out.println("All "+modes.size()+" guide categories, command aliases and stage setup validated.");
  }
}
JAVA
javac -d "$T" src/main/java/uk/bendiebuildstudios/partygames/PartySetupGuides.java "$T/GuideSmoke.java"
java -cp "$T" uk.bendiebuildstudios.partygames.GuideSmoke

# Same name pool and slot rules for each arena; no Minecraft runtime required.
javac -d "$T" src/main/java/uk/bendiebuildstudios/partygames/PracticeBotRoster.java tests/PracticeBotRosterSmoke.java
java -cp "$T" uk.bendiebuildstudios.partygames.PracticeBotRosterSmoke

# Common /ashow routes and ambiguous saved name handling.
javac -d "$T" src/main/java/uk/bendiebuildstudios/partygames/ShowCommandRouting.java tests/ShowCommandRoutingSmoke.java
java -cp "$T" uk.bendiebuildstudios.partygames.ShowCommandRoutingSmoke
