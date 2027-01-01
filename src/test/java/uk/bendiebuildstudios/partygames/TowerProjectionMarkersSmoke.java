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
        System.out.println("Tower marker mask and source-dark coverage smoke passed");
    }
}
