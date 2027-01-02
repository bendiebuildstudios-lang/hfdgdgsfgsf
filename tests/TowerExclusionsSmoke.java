package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class TowerExclusionsSmoke{
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 public static void main(String[] args){
  var roof=new TowerProjectionExclusions.Region(10,5,10,25,5,25,TowerProjectionExclusions.face(0,1,0));
  var all=new TowerProjectionExclusions.Region(30,0,10,35,8,15,TowerProjectionExclusions.ALL);
  var mask=List.of(roof,all);
  check(TowerProjectionExclusions.excludes(mask,15,5,20,TowerProjectionExclusions.face(0,1,0)),"roof suppressed");
  check(!TowerProjectionExclusions.excludes(mask,15,5,20,TowerProjectionExclusions.face(0,0,1)),"audience-facing side remains");
  check(TowerProjectionExclusions.excludes(mask,31,2,11,TowerProjectionExclusions.face(1,0,0)),"all-face region");
  check(!TowerProjectionExclusions.excludes(mask,31,9,11,TowerProjectionExclusions.face(0,1,0)),"outside height remains");
  check(!TowerProjectionExclusions.excludes(List.of(),15,5,20,4),"empty mask keeps old projection");
  check(TowerProjectionExclusions.decode(TowerProjectionExclusions.encode(mask),50,40,50).equals(mask),"portable relative mask round trip");
  boolean rejected=false;try{TowerProjectionExclusions.checked(mask,32,40,50);}catch(IllegalArgumentException e){rejected=true;}check(rejected,"reject outside stage");
  System.out.println("Tower exclusion regions, distinct face mask and persistence passed");
 }
}