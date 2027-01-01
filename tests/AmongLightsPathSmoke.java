package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class AmongLightsPathSmoke {
 private static void check(boolean pass,String message){if(!pass)throw new AssertionError(message);}
 private static AmongLightsPath.Cell c(int x,int y,int z){return new AmongLightsPath.Cell(x,y,z);}
 public static void main(String[] args){
   List<AmongLightsPath.Cell> floor=new ArrayList<>();
   for(int x=0;x<=8;x++)for(int z=0;z<=4;z++)floor.add(c(x,0,z));
   var blocked=Set.of(c(4,0,0),c(4,0,1),c(4,0,2),c(4,0,3));
   var route=AmongLightsPath.plan(floor,c(0,0,0),c(8,0,0),v->!blocked.contains(v));
   check(!route.isEmpty()&&route.get(0).equals(c(0,0,0)),"start");
   check(route.stream().anyMatch(v->v.x()==4&&v.z()==4),"detour around wall");
   check(route.stream().noneMatch(blocked::contains),"never route through blocked columns");
   for(int i=1;i<route.size();i++){
     var a=route.get(i-1);var b=route.get(i);
     check(Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z())==1,"adjacent columns");
     check(Math.abs(a.y()-b.y())<=1,"no impossible vertical step");
   }
   var stair=List.of(c(0,0,0),c(1,1,0),c(2,2,0),c(3,2,0));
   check(AmongLightsPath.plan(stair,c(0,0,0),c(3,2,0),v->true).stream().anyMatch(v->v.y()==2),"vertical stairs");
   check(AmongLightsPath.plan(List.of(c(0,0,0)),c(0,0,0),c(20,0,0),v->true).isEmpty(),"unreachable panel");
   check(AmongLightsPath.plan(floor,c(0,0,0),c(8,0,0),v->false).isEmpty(),"no walkable origin");
   System.out.println("Among Lights route smoke passed");
 }
}
