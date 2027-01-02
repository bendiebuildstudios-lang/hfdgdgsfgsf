#!/usr/bin/env bash
set -eu
root=$(cd "$(dirname "$0")/.." && pwd)
pkg=uk/bendiebuildstudios/partygames
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/$pkg"
cp "$root/src/main/java/$pkg/BuildingArenaRules.java" "$tmp/$pkg/"
cat > "$tmp/$pkg/BuildingArenaSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
public final class BuildingArenaSmoke {
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args){
        check(BuildingArenaRules.warpName("Bingo-Hall_2").equals("Bingo-Hall_2"),"valid independent arena warp");
        for(String bad:new String[]{"", "no spaces", "warp admin", "/warp foo", "foo;op admin","foo\nstop","foo:bar","foo/../../x","x".repeat(49)})
            check(BuildingArenaRules.warpName(bad).isEmpty(),"command injection rejected");
        check(BuildingArenaRules.inside(0,0,0,8)&&BuildingArenaRules.inside(7.99,7.99,7.99,8),"legacy inside 8³");
        check(BuildingArenaRules.inside(8.99,8.99,8.99,9)&&!BuildingArenaRules.inside(9.26,1,1,9),"9³ boundary");
        check(BuildingArenaRules.inside(4.5,1,4.5,9)&&BuildingArenaRules.inside(14.99,14.99,14.99,15)&&!BuildingArenaRules.inside(15.26,1,1,15),"Memory Builders centre and fifteen-block Build & Guess");
        check(BuildingArenaRules.inside(-.2,-.5,8.2,8),"slab and edge tolerances");
        check(!BuildingArenaRules.inside(-.26,0,1,8)&&!BuildingArenaRules.inside(8.26,0,1,8)&&!BuildingArenaRules.inside(1,-.61,1,8)&&!BuildingArenaRules.inside(1,8.26,1,8),"outside all 3 axes");
        check(!BuildingArenaRules.inside(Double.NaN,0,0,8)&&!BuildingArenaRules.inside(Double.POSITIVE_INFINITY,0,0,8),"malformed telemetry");
        check(BuildingArenaRules.insideMemoryFlight(-2,12,10,9)&&!BuildingArenaRules.inside(-2,12,10,9),"expanded flight margin keeps build volume unchanged");
        check(!BuildingArenaRules.insideMemoryFlight(-2.26,1,1,9)&&!BuildingArenaRules.insideMemoryFlight(1,13.26,1,9)&&!BuildingArenaRules.insideMemoryFlight(1,1,11.26,9),"flight boundary still enforced");
        int n=0;for(int i=0;i<90;i++)n=BuildingArenaRules.outsideTicks(false,false,n);
        check(n==0,"initial approach does not start elimination");
        for(int i=1;i<=59;i++){n=BuildingArenaRules.outsideTicks(true,false,n);check(n==i&&n<BuildingArenaRules.RETURN_TICKS,"60 authoritative ticks needed");}
        check(BuildingArenaRules.outsideTicks(true,null,n)==59,"unloaded/stale position cannot advance countdown");
        check(BuildingArenaRules.outsideTicks(true,true,n)==0,"re-enter clears countdown");
        check(BuildingArenaRules.outsideTicks(true,false,n)==60,"sixtieth outside tick eliminates");
        check(BuildingArenaRules.secondsLeft(1)==3&&BuildingArenaRules.secondsLeft(20)==2&&BuildingArenaRules.secondsLeft(40)==1&&BuildingArenaRules.secondsLeft(60)==0,"visible seconds count");
        check(BuildingArenaRules.MEMORY_RETURN_GRACE_TICKS==140,"7-second full return grace");
        int count=35;for(int i=0;i<200;i++)count=BuildingArenaRules.memoryOutsideTicks(false,0,true,false,count);
        check(count==0,"memorising never advances boundary penalty");
        for(int grace=140;grace>0;grace--)count=BuildingArenaRules.memoryOutsideTicks(true,grace,true,false,count);
        check(count==0,"return grace never advances boundary penalty");
        for(int i=0;i<60;i++)count=BuildingArenaRules.memoryOutsideTicks(true,0,true,false,count);
        check(count==60,"build phase retains exact three-second penalty after entry");
        check(BuildingArenaRules.memoryOutsideTicks(true,0,false,false,0)==0,"initial approach remains safe");
        System.out.println("Building arena warps, volume, memory viewing grace and countdown verified.");
    }
}
JAVA
javac -d "$tmp/classes" "$tmp/$pkg/"*.java
java -cp "$tmp/classes" uk.bendiebuildstudios.partygames.BuildingArenaSmoke
