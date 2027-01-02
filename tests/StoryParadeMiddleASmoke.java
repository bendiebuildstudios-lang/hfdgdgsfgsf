package uk.bendiebuildstudios.partygames;
import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.state.level.LevelRenderState;
public final class StoryParadeMiddleASmoke {
 static void need(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 public static void main(String[] args){
   var p=new ParadeTimeline.Pose(18,64,-9,35);
   var ctx=new LevelRenderContext();var stack=new PoseStack();var state=new LevelRenderState();
   int max=0;
   for(int scene=9;scene<=17;scene++){
     Set<List<PartyParade.Box>> samples=new HashSet<>();
     for(int age=0;age<30000;age+=173){
       var b=StoryParadeMiddleA.geometry(scene,age);max=Math.max(max,b.size());
       need(!b.isEmpty()&&b.size()<500,"bounded stage geometry "+scene+" "+b.size());
       for(var q:b){need(q.x2()>q.x1()&&q.y2()>q.y1()&&q.z2()>q.z1(),"solid positive box");
          need(Float.isFinite(q.x1())&&Float.isFinite(q.y1())&&Float.isFinite(q.z1())&&Math.abs(q.x1())<8&&Math.abs(q.z1())<8&&q.y1()>-.8&&q.y2()<9,"world-local visual bounds");}
       samples.add(b);
       StoryParadeMiddleA.render(ctx,stack,scene,p,age);
       need(PartyParade.last.equals(b),"actual render dispatch");
     }
     need(samples.size()>14,"all units animated "+scene);
   }
   for(long offset:new long[]{0,14000,28000}){
      need(StoryParadeMiddleA.deadpoolPose(offset+500).dancing(),"dance");
      var thrown=StoryParadeMiddleA.deadpoolPose(offset+6700);
      need(thrown.throwing()&&thrown.y()>1.7,"clear throw arc");
      need(!StoryParadeMiddleA.deadpoolPose(offset+9300).dancing(),"street chase");
      need(StoryParadeMiddleA.deadpoolPose(offset+12500).climbing(),"reboard");
      need(StoryParadeMiddleA.deadpoolPose(offset+13600).dancing(),"dance restarts");
   }
   StoryParadeMiddleA.render(ctx,stack,9,p,0);int before=PartyParadeDeadpool.calls;
   StoryParadeMiddleA.render(ctx,stack,9,p,7000);need(PartyParadeDeadpool.calls==before,"no duplicate dancing actor when thrown");
   StoryParadeMiddleA.render(ctx,stack,9,p,14000);need(PartyParadeDeadpool.calls==before+1,"real existing articulated dance called again");
   PartyParade.actors.clear();StoryParadeMiddleA.extract(state,10,p,300);need(PartyParade.actors.size()==6,"six distinct backup dancers");
   StoryParadeMiddleA.extract(state,11,p,500);need(PartyParade.actors.contains("story_middle_miguel:miguel"),"actual native Miguel");
   var golden=StoryParadeMiddleA.geometry(13,1000);need(golden.stream().anyMatch(q->q.color()==0xffffcb49&&q.z1()>4.5)&&golden.stream().anyMatch(q->q.color()==0xffffcb49&&q.z1()<-1.9),"long braid joins actual float");
   for(int scene:new int[]{14,15})need(StoryParadeMiddleA.geometry(scene,2000).stream().allMatch(q->q.y1()>2),"actual airborne figures");
   need(StoryParadeMiddleA.geometry(17,0).size()==22&&StoryParadeMiddleA.geometry(17,1500).size()>22,"grin survives cat flash");
   System.out.println("Story parade middle 9–17: actual dispatch, loop, route-local actors, animation bounds; max="+max);
 }
}
