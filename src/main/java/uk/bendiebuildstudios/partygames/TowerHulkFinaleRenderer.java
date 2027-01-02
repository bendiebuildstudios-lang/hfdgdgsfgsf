package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Client-side render adapter: local roof geometry, one vanilla roar per session. */
final class TowerHulkFinaleRenderer {
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("partygames","textures/misc/nightshow_white.png");
    private static final int LIGHT=15728880;
    private static PartyNightShowSetup.Stage cachedStage;
    private static TowerHulkFinale.Anchor cachedAnchor;
    private static String roared="";private static SimpleSoundInstance roarSound;
    private TowerHulkFinaleRenderer(){}
    static void clear(){cachedStage=null;cachedAnchor=null;roared="";if(roarSound!=null){try{Minecraft.getInstance().getSoundManager().stop(roarSound);}catch(RuntimeException ignored){}roarSound=null;}}
    private static TowerHulkFinale.Anchor anchor(PartyNightShowSetup.Stage s){
        if(cachedStage==s&&cachedAnchor!=null)return cachedAnchor;
        var points=new ArrayList<TowerHulkFinale.Sample>(s.facade().size());
        for(var f:s.facade())points.add(new TowerHulkFinale.Sample(f.x()+.5,f.y(),f.z()+.5));
        var v=s.viewer();double nx=s.facing().dx(),nz=s.facing().dz();
        if(s.projection().angle()!=null){double r=Math.toRadians(s.projection().angle());nx=Math.sin(r);nz=-Math.cos(r);}
        cachedStage=s;
        double vx=v==null?Double.NaN:v.x(),vz=v==null?Double.NaN:v.z();
        var estimated=TowerHulkFinale.anchor(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ(),vx,vz,nx,nz,points);
        var roof=roofSamples(s,estimated);
        return cachedAnchor=roof.isEmpty()?estimated:TowerHulkFinale.anchor(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ(),vx,vz,nx,nz,roof,true);
    }
    /** Bounded read-only roof refinement, using verified edited survey geometry
     * first and only already-loaded live blocks otherwise. Never load chunks. */
    private static java.util.List<TowerHulkFinale.Sample> roofSamples(PartyNightShowSetup.Stage s,TowerHulkFinale.Anchor a){
        var level=Minecraft.getInstance().level;if(level==null)return java.util.List.of();
        var survey=TowerSurveyOverlay.projectionSource(s);
        var pos=new net.minecraft.core.BlockPos.MutableBlockPos();
        int cx=(int)Math.floor(a.x()),cz=(int)Math.floor(a.z()),top=Math.min(s.maxY(),(int)Math.floor(a.y())+3),bottom=Math.max(s.minY(),top-13);
        // Search near the top-band estimate rather than the center of the whole
        // lower hotel wing. Five or more confirmed supports avoid antenna tips.
        java.util.List<TowerHulkFinale.Sample> highest=java.util.List.of();
        for(int y=top;y>=bottom;y--){var row=new ArrayList<TowerHulkFinale.Sample>();
            for(int x=Math.max(s.minX(),cx-7);x<=Math.min(s.maxX(),cx+7);x++)for(int z=Math.max(s.minZ(),cz-7);z<=Math.min(s.maxZ(),cz+7);z++){
                int state=surface(survey,level,pos,x,y,z);
                if(state!=TowerSurveyProjectionSource.SOLID)continue;
                int above=surface(survey,level,pos,x,y+1,z);if(above!=TowerSurveyProjectionSource.AIR&&y!=s.maxY())continue;
                row.add(new TowerHulkFinale.Sample(x+.5,y,z+.5));
            }
            if(!row.isEmpty()&&highest.isEmpty())highest=java.util.List.copyOf(row);
            if(row.size()>=5)return java.util.List.copyOf(row);
        }return highest;
    }
    private static int surface(TowerSurveyProjectionSource survey,net.minecraft.client.multiplayer.ClientLevel level,net.minecraft.core.BlockPos.MutableBlockPos pos,int x,int y,int z){
        int sample=survey==null?TowerSurveyProjectionSource.LIVE:survey.surface(x,y,z);
        if(sample!=TowerSurveyProjectionSource.LIVE)return sample;
        pos.set(x,y,z);if(!level.hasChunkAt(pos))return TowerSurveyProjectionSource.UNKNOWN;
        var block=level.getBlockState(pos);
        return block.isAir()||block.is(net.minecraft.tags.BlockTags.LEAVES)||!block.getFluidState().isEmpty()?TowerSurveyProjectionSource.AIR:TowerSurveyProjectionSource.SOLID;
    }
    static void tick(String session,long age,boolean nearby){
        if(session.isBlank()||!nearby||!TowerHulkFinale.roarDue(age,session.equals(roared)))return;
        // Never replay a movie recording; a single authored vanilla roar, local
        // to the audience. Mark the cue attempted even if the sound manager fails.
        roared=session;
        try{
            roarSound=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft","entity.ravager.roar")),.66f,1f);
            Minecraft.getInstance().getSoundManager().play(roarSound);
        }catch(RuntimeException ignored){}
    }
    static void render(LevelRenderContext ctx,PoseStack stack,PartyNightShowSetup.Stage stage,long age){
        if(!TowerHulkFinale.active(age))return;var a=anchor(stage);var f=TowerHulkFinale.frame(age);
        if(f.alpha()<.015)return;
        double distance=f.away()*a.scale();
        stack.pushPose();stack.translate(a.x()-a.nx()*distance,a.y()+f.jump()*a.scale(),a.z()-a.nz()*distance);
        stack.mulPose(Axis.YP.rotationDegrees((float)(Math.toDegrees(Math.atan2(a.nx(),a.nz()))+f.yaw())));
        float scale=(float)a.scale();stack.scale(scale,scale,scale);
        int alpha=(int)Math.round(f.alpha()*255);
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->
            TowerHulkFinale.model(f,(x,y,z,w,h,d,c)->box(out,pose,(float)x,(float)y,(float)z,(float)w,(float)h,(float)d,(alpha<<24)|(c&0xffffff))));
        stack.popPose();
    }
    private static int shade(int c,float value){return (c&0xff000000)|((int)(((c>>>16)&255)*value)<<16)|((int)(((c>>>8)&255)*value)<<8)|(int)((c&255)*value);}
    private static void v(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int c){
        out.addVertex(p,x,y,z).setColor(c).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,nx,ny,nz);
    }
    private static void q(VertexConsumer out,PoseStack.Pose p,float[] a,float[] b,float[] c,float[] d,float nx,float ny,float nz,int color){
        v(out,p,a[0],a[1],a[2],0,1,nx,ny,nz,color);v(out,p,b[0],b[1],b[2],1,1,nx,ny,nz,color);
        v(out,p,c[0],c[1],c[2],1,0,nx,ny,nz,color);v(out,p,d[0],d[1],d[2],0,0,nx,ny,nz,color);
    }
    private static void box(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float w,float h,float d,int c){
        float X=x+w,Y=y+h,Z=z+d;
        float[] a={x,y,z},b={X,y,z},e={x,Y,z},f={X,Y,z},g={x,y,Z},i={X,y,Z},j={x,Y,Z},k={X,Y,Z};
        q(out,p,g,i,k,j,0,0,1,c);q(out,p,b,a,e,f,0,0,-1,shade(c,.75f));
        q(out,p,a,g,j,e,-1,0,0,shade(c,.83f));q(out,p,i,b,f,k,1,0,0,shade(c,.89f));
        q(out,p,e,j,k,f,0,1,0,c);q(out,p,a,b,i,g,0,-1,0,shade(c,.66f));
    }
}
