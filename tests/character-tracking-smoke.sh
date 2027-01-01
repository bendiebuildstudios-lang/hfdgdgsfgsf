#!/usr/bin/env bash
set -euo pipefail
T=$(mktemp -d);trap 'rm -rf "$T"' EXIT
cat > "$T/CharacterTrackingSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
class CharacterTrackingSmoke{
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        UUID id=UUID.randomUUID(),fake=UUID.randomUUID();
        var listed=Map.of(id,"indy");
        check(!CharacterTrackingRules.manual(fake,"","",null,listed),"blank NPC is not selected with disabled manual tracking");
        check(!CharacterTrackingRules.character(fake,"",Set.of(""),listed),"blank NPC never tracked");
        check(CharacterTrackingRules.manual(id,"Indy","indy",id,listed),"matching UUID/profile");
        check(!CharacterTrackingRules.manual(fake,"Indy","indy",id,listed),"fake UUID with matching profile name");
        check(!CharacterTrackingRules.manual(id,"Indy","indy",null,listed),"manual target must be pinned to listed UUID");
        check(!CharacterTrackingRules.character(fake,"Indy",Set.of("indy"),listed),"unlisted NPC rejected");
        check(CharacterTrackingRules.character(id,"INDY",Set.of("indy"),listed),"valid character profile");
        check(!CharacterTrackingRules.character(id,"OtherName",Set.of("othername"),listed),"mismatched tab profile");
        check(!CharacterTrackingRules.character(id,"Indy",Set.of("indy"),Map.of(id,"indy",fake,"indy")),"ambiguous listed duplicate rejected");
        check(CharacterTrackingRules.characters("§aCHARACTER Indy (server)\n[IF] CHARACTER: Mickey (DL2)\nOnline Characters: 2\nVisitor: character Other\nCHARACTER server").equals(Set.of("indy","mickey")),"only explicit listing rows, server ignored");
        check(CharacterTrackingRules.account(" ") .isEmpty()&&CharacterTrackingRules.account("Named NPC").isEmpty(),"reject blank/display names");
        System.out.println("Character tracking: disabled blank target, tab UUID/profile validation, NPC rejection and formatted lookup passed.");
    }
}
JAVA
javac -d "$T" src/main/java/uk/bendiebuildstudios/partygames/CharacterTrackingRules.java "$T/CharacterTrackingSmoke.java"
java -cp "$T" uk.bendiebuildstudios.partygames.CharacterTrackingSmoke
python3 - <<'PY'
from pathlib import Path
src=Path("src/main/java/uk/bendiebuildstudios/partygames")
t=(src/"PartyCharactersTracker.java").read_text()
c=(src/"PartyGamesClient.java").read_text()
w=(src/"PartyGamesWorldRenderer.java").read_text()
assert 'lookupTicksRemaining=0' in t and 'characterNames.clear()' in t and 'clearManualTarget();' in t
assert 'literal("clearall")' in c and 'literal("off")' in c and c.count("PartyCharactersTracker.clearAll();")>=3
assert 'PartyCharactersTracker::isManualTarget' in w
assert 'addEffect(' not in t and 'setGlowingTag(' not in t and 'setCustomName(' not in t
print("Clear-all, pending lookup cancellation, line identity and no entity mutations verified.")
PY
