#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
PKG=uk/bendiebuildstudios/partygames
mkdir -p "$TMP/$PKG"
cp "$ROOT/src/main/java/$PKG/WorldVotePadPolicy.java" "$TMP/$PKG/"
cat > "$TMP/$PKG/WorldVotePadPolicySmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
public class WorldVotePadPolicySmoke {
    static void expect(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        var s=WorldVotePadPolicy.idle();
        var t=WorldVotePadPolicy.move(s,"Map A",true);expect(t.vote().isBlank());
        t=WorldVotePadPolicy.move(t.state(),"Map A",true);expect(t.vote().isBlank());
        t=WorldVotePadPolicy.move(t.state(),"",true);expect(t.vote().isBlank()&&t.state().armed());
        t=WorldVotePadPolicy.move(t.state(),"Map A",true);expect(t.vote().equals("Map A"));
        t=WorldVotePadPolicy.move(t.state(),"Map A",true);expect(t.vote().isBlank());
        t=WorldVotePadPolicy.move(t.state(),"Map B",true);expect(t.vote().equals("Map B"));
        t=WorldVotePadPolicy.move(t.state(),"Map C",false);expect(t.vote().isBlank()&&!t.state().armed());
        t=WorldVotePadPolicy.move(t.state(),"Map C",true);expect(t.vote().isBlank());
        expect(WorldVotePadPolicy.contains(5.4,70,9.4,5.5,70,9.5));
        expect(!WorldVotePadPolicy.contains(5.4,71,9.4,5.5,70,9.5));
        expect(!WorldVotePadPolicy.contains(6.2,70,9.4,5.5,70,9.5));
        System.out.println("Map vote pad entry, revote, outsider/expired reset, floor and bounds passed");
    }
}
JAVA
javac -d "$TMP/out" "$TMP/$PKG/"*.java
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.WorldVotePadPolicySmoke
