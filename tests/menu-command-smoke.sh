#!/usr/bin/env bash
set -euo pipefail
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
src=src/main/java/uk/bendiebuildstudios/partygames
cat > "$tmp/MenuCommandSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class MenuCommandSmoke {
    static void check(String raw, MenuCommandRouting.Destination expected) {
        if (MenuCommandRouting.route(raw)!=expected) throw new AssertionError(raw);
    }
    public static void main(String[] args) {
        var mini=MenuCommandRouting.Destination.MINIGAMES;
        var hg=MenuCommandRouting.Destination.HUNGER_GAMES;
        for(String s:new String[]{"/minigames","partyminigames","party minigames"})check(s,mini);
        for(String s:new String[]{"/hg","/br","hungergames","hunger games","battleroyale","battle royale","battle_royale"})check(s,hg);
        for(String s:new String[]{"amongus","among us","among_us"})check(s,MenuCommandRouting.Destination.AMONG_US);
        for(String s:new String[]{"hidenseek","hideandseek","hide and seek","hide_and_seek"})check(s,MenuCommandRouting.Destination.HIDE_AND_SEEK);
        check("party",MenuCommandRouting.Destination.PARTY);
        for(String s:new String[]{"party list","party invite Alex","hungergames start","amongus test map","bingo","warp","minigames extra"})check(s,null);
        System.out.println("Menu command routing passed");
    }
}
JAVA
javac -d "$tmp" "$src/MenuCommandRouting.java" "$tmp/MenuCommandSmoke.java"
java -cp "$tmp" uk.bendiebuildstudios.partygames.MenuCommandSmoke
