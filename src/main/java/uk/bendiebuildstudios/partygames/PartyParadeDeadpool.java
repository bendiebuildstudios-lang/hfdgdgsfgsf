package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import static uk.bendiebuildstudios.partygames.ParadeDeadpoolDance.*;

/** Articulated geometric character on the existing float podium, entirely
 * visual. Joint rotations are submitted together as one mesh. */
final class PartyParadeDeadpool {
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final int RED=0xffb92840,BRIGHT=0xffe84355,BLACK=0xff24242f,SILVER=0xffbfc4cc,EYES=0xfffaf5ef;
    private static final V X=new V(1,0,0),Y=new V(0,1,0),Z=new V(0,0,1);
    private record Part(V center,V x,V y,V z,int color){}
    private PartyParadeDeadpool(){}
    private static void cub(List<Part> out,V center,double w,double h,double d,int color){out.add(new Part(center,X.mul(w*.5),Y.mul(h*.5),Z.mul(d*.5),color));}
    private static void link(List<Part> out,V a,V b,double w,double d,int color){
        V v=b.sub(a);if(v.len()<.001)return;V y=v.unit(),x=y.cross(Z);if(x.len()<.01)x=y.cross(X);x=x.unit();V z=x.cross(y).unit();
        out.add(new Part(a.add(b).mul(.5),x.mul(w*.5),v.mul(.5),z.mul(d*.5),color));
    }
    static void render(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose floatPose,long age){
        if(!PartyParade.near(floatPose))return;
        Frame f=sample(age);var parts=new ArrayList<Part>(40);
        V hips=new V(0,f.hips(),0),neck=new V(f.lean(),f.hips()+.72,0);
        link(parts,hips,neck,.69,.43,RED);
        cub(parts,hips.add(new V(0,.04,.015)),.73,.15,.46,BLACK);
        cub(parts,hips.add(new V(0,.06,.255)),.17,.11,.04,SILVER);
        for(int side:new int[]{-1,1}){
            V shoulder=neck.add(new V(side*.44,-.12,0));
            cub(parts,shoulder.add(new V(-side*.06,-.06,.19)),.17,.25,.08,BLACK);
            V hand=(side<0?f.leftHand():f.rightHand());
            Limb arm=solve(shoulder,hand,new V(side*.9,-.15,-.25),.36,.37);
            link(parts,arm.joint(),arm.bend(),.25,.27,RED);cub(parts,arm.bend(),.21,.21,.23,BLACK);
            link(parts,arm.bend(),arm.end(),.24,.26,BLACK);cub(parts,arm.end(),.24,.19,.23,BRIGHT);
            if(side>0&&f.fingers()>.12){double q=f.fingers();cub(parts,arm.end().add(new V(.015,.085+.04*q,.12)),.19,.065,.16,BRIGHT);cub(parts,arm.end().add(new V(.015,-.045-.03*q,.12)),.19,.06,.15,BLACK);}
            V hip=hips.add(new V(side*.19,-.015,0));V foot=(side<0?f.leftFoot():f.rightFoot());
            Limb leg=solve(hip,foot,new V(0,.05,1),.43,.43);
            link(parts,leg.joint(),leg.bend(),.29,.32,RED);cub(parts,leg.bend(),.27,.19,.27,BLACK);
            link(parts,leg.bend(),leg.end(),.27,.31,RED);cub(parts,leg.end().add(new V(0,.01,.045)),.30,.14,.42,BLACK);
        }
        V head=neck.add(new V(0,.26,0));
        cub(parts,head,.61,.58,.57,BRIGHT);
        for(int side:new int[]{-1,1}){
            cub(parts,head.add(new V(side*.174,-.035,.291)),.235,.32,.045,BLACK);
            cub(parts,head.add(new V(side*.172,.025,.321)),.164,.072,.026,EYES);
        }
        var p=floatPose.local(f.x(),1.56,.15);
        stack.pushPose();try{
            stack.translate(p.x(),p.y(),p.z());stack.mulPose(Axis.YP.rotationDegrees((float)(-p.yaw()-f.yaw())));
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(WHITE),(pose,out)->{for(Part part:parts)box(out,pose,part);});
        }finally{stack.popPose();}
    }
    private static void box(VertexConsumer out,PoseStack.Pose pose,Part b){
        V c=b.center,x=b.x,y=b.y,z=b.z;
        V a=c.sub(x).sub(y).sub(z),d=c.sub(x).add(y).sub(z),e=c.sub(x).sub(y).add(z),h=c.sub(x).add(y).add(z);
        V f=c.add(x).sub(y).add(z),g=c.add(x).add(y).add(z),bb=c.add(x).sub(y).sub(z),cc=c.add(x).add(y).sub(z);
        face(out,pose,e,f,g,h,z.unit(),b.color);face(out,pose,bb,a,d,cc,z.unit().mul(-1),b.color);
        face(out,pose,a,e,h,d,x.unit().mul(-1),b.color);face(out,pose,f,bb,cc,g,x.unit(),b.color);
        face(out,pose,h,g,cc,d,y.unit(),b.color);face(out,pose,a,bb,f,e,y.unit().mul(-1),b.color);
    }
    private static void face(VertexConsumer out,PoseStack.Pose pose,V a,V b,V c,V d,V n,int col){
        vertex(out,pose,a,0,1,n,col);vertex(out,pose,b,1,1,n,col);vertex(out,pose,c,1,0,n,col);vertex(out,pose,d,0,0,n,col);
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose pose,V v,float u,float t,V n,int color){
        out.addVertex(pose,(float)v.x(),(float)v.y(),(float)v.z()).setColor(color).setUv(u,t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(pose,(float)n.x(),(float)n.y(),(float)n.z());
    }
}
