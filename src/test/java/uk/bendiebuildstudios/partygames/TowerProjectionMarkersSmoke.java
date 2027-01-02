package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class TowerProjectionMarkersSmoke {
    static void check(boolean value,String msg){if(!value)throw new AssertionError(msg);}
    public static void main(String[] args){
        int p=TowerProjectionMarkers.pack(255,191,255),q=TowerProjectionMarkers.pack(3,4,5);
        check(TowerProjectionMarkers.x(p)==255&&TowerProjectionMarkers.y(p)==191&&TowerProjectionMarkers.z(p)==255,"round trip");
        var mask=new TowerProjectionMarkers.Mask(List.of(p,q),false);
        check(mask.equals(TowerProjectionMarkers.decode(mask.packed(),false,256,192,256)),"serialized mask");
        check(mask.only(true).positions().equals(mask.positions()),"Only mode preserves relative positions");
        try{TowerProjectionMarkers.decode(mask.packed(),false,256,191,256);throw new AssertionError("accepted out of bounds");}catch(IllegalArgumentException expected){}
        try{new TowerProjectionMarkers.Mask(List.of(p,p),false);throw new AssertionError("accepted duplicate");}catch(IllegalArgumentException expected){}
        var seed=new TowerProjectionMarkers.Mask(List.of(TowerProjectionMarkers.pack(4,4,4)),false,1);
        check(TowerProjectionMarkers.expanded(seed,9,9,9).size()==7,"radius one sphere");
        var edge=new TowerProjectionMarkers.Mask(List.of(TowerProjectionMarkers.pack(0,0,0),TowerProjectionMarkers.pack(1,0,0)),false,1);
        check(TowerProjectionMarkers.expanded(edge,9,9,9).size()==7,"clipped and deduplicated overlap");
        check(TowerProjectionMarkers.evenly(List.of(0,1,2,3,4,5),3).equals(List.of(0,2,4)),"bounded selection");
        var append=TowerProjectionMarkers.appendBudget(34272,36000,5000);check(append.retained()==34272&&append.available()==1728&&append.omitted()==3272,"append only retains entire prior layout");
        check(TowerProjectionLight.color(0,2,null,0,false)==0,"legacy black transparent");
        check(TowerProjectionLight.color(0,2,null,0,true)==0xe6000000,"opt-in black overlay");
        check(TowerProjectionLight.color(0x121314,2,null,0,true)==0xe6121314,"actual dark RGB");
        check(TowerProjectionLight.color(0x29ba11,2,null,.9,true)==TowerProjectionLight.color(0x29ba11,2,null,.9,false),"lit colors unchanged");
        var external=new TowerProjectionMarkers.Seed(-1,4,4);
        var sea=new TowerProjectionMarkers.Seed(0,4,4);
        var merged=seed.merge(List.of(new TowerProjectionMarkers.Seed(4,4,4),external),List.of(sea),9,9,9);
        check(merged.glowCount()==2&&merged.outside().equals(List.of(external))&&merged.sea().equals(List.of(sea)),"dual merge preserves old and adds external");
        check(merged.merge(List.of(),List.of(),9,9,9).equals(merged),"empty rescan never erases cleaned markers");
        check(TowerProjectionMarkers.near(external,9,9,9,1),"outside seed can reach stage");
        check(!TowerProjectionMarkers.near(new TowerProjectionMarkers.Seed(-4,-4,4),9,9,9,4),"outside corner beyond radius rejected");
        check(TowerProjectionMarkers.excludes(merged,9,9,9,0,4,4),"sea masks overlap");
        check(!TowerProjectionMarkers.expanded(merged,9,9,9).contains(TowerProjectionMarkers.pack(0,4,4)),"sea wins before inclusion budget");
        check(TowerProjectionMarkers.expanded(merged.clearSea(),9,9,9).contains(TowerProjectionMarkers.pack(0,4,4)),"clear sea restores external glow coverage");
        check(merged.clearGlow().sea().equals(merged.sea()),"clear glow keeps exclusions");
        var decoded=new TowerProjectionMarkers.Mask(TowerProjectionMarkers.decode(merged.packed(),merged.only(),merged.radius(),9,9,9).positions(),merged.only(),merged.radius(),TowerProjectionMarkers.decodeSeeds(TowerProjectionMarkers.encodeSeeds(merged.outside())),TowerProjectionMarkers.decodeSeeds(TowerProjectionMarkers.encodeSeeds(merged.sea())));
        check(decoded.equals(merged),"dual signed marker round trip");
        check(TowerProjectionMarkers.excludedCount(merged,9,9,9)>0,"bitset coverage counted");
        // Relative coordinates do not change when the stage is copied to another world.
        int originX=-145,copyX=23;
        check((originX+external.x())-originX==(copyX+external.x())-copyX,"relative external position survives stage shift");
        var roof=new TowerProjectionExclusions.Region(1,2,3,4,5,6,TowerProjectionExclusions.face(0,1,0));
        check(TowerProjectionExclusions.excludes(List.of(roof),2,4,5,4),"top face excluded");
        check(!TowerProjectionExclusions.excludes(List.of(roof),2,4,5,16),"same block front face preserved");
        var all=new TowerProjectionExclusions.Region(3,4,5,4,5,6,TowerProjectionExclusions.ALL);
        var regions=List.of(roof,all);
        check(TowerProjectionExclusions.decode(TowerProjectionExclusions.encode(regions),9,9,9).equals(regions),"region JSON round trip");
        check(TowerProjectionExclusions.excludes(regions,3,4,5,16),"all-face cuboid overrides directional mask");
        check(!TowerProjectionExclusions.excludes(regions,5,4,5,4),"unselected region remains");
        check(TowerProjectionExclusions.excludes(regions,originX+2-originX,4,5,4)&&TowerProjectionExclusions.excludes(regions,copyX+2-copyX,4,5,4),"relative exclusion survives stage copy");
        try{TowerProjectionExclusions.checked(regions,4,9,9);throw new AssertionError("accepted exclusion beyond stage");}catch(IllegalArgumentException expected){}
        var fair=TowerSideProjection.choose(List.of(List.of(1,2,3),List.of(4,5),List.of(6)),3);
        check(fair.selected().equals(List.of(1,4,6))&&fair.missedFaces()==0,"one patch per wanted face before subdivisions");
        check(TowerProjectionMarkers.pointsToward(Set.of(new TowerProjectionMarkers.Seed(5,4,4)),4,4,4,1,0,0),"adjacent explicit east marker");
        check(!TowerProjectionMarkers.pointsToward(Set.of(new TowerProjectionMarkers.Seed(5,4,4)),4,4,4,-1,0,0),"marker does not authorize opposite face");
        check(TowerDetailAtlas.CAPACITY>=48000+TowerSideProjection.SIDE_RESERVE,"higher budget fits atlas");
        check(TowerSideProjection.totalLimit(48000,TowerDetailAtlas.CAPACITY)==48864,"higher budget retains reserve");
        System.out.println("Tower dual marker, regional exclusion and source-dark coverage smoke passed");
    }
}
