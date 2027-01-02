package uk.bendiebuildstudios.partygames;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.state.level.LevelRenderState;

/** Rendering dispatch for the separate story variant. All geometry is local-only. */
final class StoryParade {
    private StoryParade(){}
    static void render(LevelRenderContext ctx,PoseStack stack,StoryParadeTimeline timeline,long ms,ParadeTimeline.Pose center){
        if(timeline==null)return;
        long finale=timeline.finaleAge(ms);
        if(finale>=0){if(center!=null)StoryParadeFinale.render(ctx,stack,center,finale);return;}
        for(var f:timeline.frames(ms)){
            if(!PartyParade.near(f.pose()))continue;
            int scene=f.index();var p=f.pose();long age=f.elapsed();
            if(scene<=8)StoryParadeOpening.render(ctx,stack,scene,p,age);
            else if(scene<=17)StoryParadeMiddleA.render(ctx,stack,scene,p,age);
            else if(scene<=26)StoryParadeMiddleB.render(ctx,stack,scene,p,age);
            else StoryParadeLate.render(ctx,stack,scene,p,age);
        }
    }
    static void extract(LevelRenderState state,StoryParadeTimeline timeline,long ms,ParadeTimeline.Pose center){
        if(timeline==null)return;
        long finale=timeline.finaleAge(ms);
        if(finale>=0){if(center!=null)StoryParadeFinale.extract(state,center,finale);return;}
        for(var f:timeline.frames(ms)){
            if(!PartyParade.near(f.pose()))continue;
            int scene=f.index();var p=f.pose();long age=f.elapsed();
            if(scene<=8)StoryParadeOpening.extract(state,scene,p,age);
            else if(scene<=17)StoryParadeMiddleA.extract(state,scene,p,age);
            else if(scene<=26)StoryParadeMiddleB.extract(state,scene,p,age);
            else StoryParadeLate.extract(state,scene,p,age);
        }
    }
}
