package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Render-only humanoid launcher: six skin cuboids, no fake entity or dispatcher. */
final class GameLauncherVisual {
    static final Identifier FALLBACK=Identifier.fromNamespaceAndPath("partygames","textures/entity/npc/game_launcher.png");
    static final Identifier FONT=Identifier.fromNamespaceAndPath("partygames","textures/gui/game_launcher_font.png");
    private static final int LIGHT=15728880;
    private static final float S=1.8f/32f;
    private GameLauncherVisual(){}
    static void draw(LevelRenderContext ctx,PoseStack stack,double x,double y,double z,float yaw,Identifier skin,String name,boolean layers){
        stack.pushPose();
        try{
            stack.translate(x,y,z);stack.mulPose(Axis.YP.rotationDegrees(-yaw));stack.scale(S,S,S);
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(skin),(pose,out)->body(out,pose,false));
            if(layers)ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(skin),(pose,out)->body(out,pose,true));
        }finally{stack.popPose();}
        var camera=ctx.levelState().cameraRenderState;
        if(camera==null||camera.pos==null||camera.pos.distanceToSqr(x,y,z)>400)return;
        stack.pushPose();
        try{
            stack.translate(x,y+2.02,z);float angle=(float)Math.toDegrees(Math.atan2(camera.pos.x-x,camera.pos.z-z));
            stack.mulPose(Axis.YP.rotationDegrees(angle));
            String title=name;
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(FONT),(pose,out)->{
                label(out,pose,title,.16f,0xffffe5a2);label(out,pose,"RIGHT CLICK",.02f,0xffe8f2ff);
            });
        }finally{stack.popPose();}
    }
    static String safeLabel(String raw){
        String text=raw==null||raw.isBlank()?"PLAY":raw.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9 ._!-]","?");
        return text.length()>30?text.substring(0,29)+"?":text;
    }
    static void voteLabel(VertexConsumer out,PoseStack.Pose pose,String text,float y,int colour){label(out,pose,text,y,colour);}
    private static void label(VertexConsumer out,PoseStack.Pose pose,String text,float y,int colour){
        float cell=Math.min(.14f,1.9f/Math.max(1,text.length())),start=-cell*text.length()/2;
        for(int i=0;i<text.length();i++){
            int c=text.charAt(i);if(c==' ')continue;int glyph=c>=32&&c<=95?c-32:'?'-32;
            float u=(glyph%16)/16f,v=(glyph/16)/4f,U=u+1/16f,V=v+1/4f;
            float x=start+i*cell;
            quad(out,pose,x+.008f,y-.008f,0,x+cell+.008f,y+cell-.008f,0,u,v,U,V,0xff1a1a20);
            quad(out,pose,x,y,.005f,x+cell,y+cell,.005f,u,v,U,V,colour);
        }
    }
    private static void body(VertexConsumer out,PoseStack.Pose pose,boolean layer){
        cube(out,pose,-4,24,-4,8,8,8,layer?32:0,0,layer?.24f:0);
        cube(out,pose,-4,12,-2,8,12,4,16,layer?32:16,layer?.16f:0);
        cube(out,pose,-8,12,-2,4,12,4,40,layer?32:16,layer?.18f:0);
        cube(out,pose,4,12,-2,4,12,4,layer?48:32,48,layer?.18f:0);
        cube(out,pose,-4,0,-2,4,12,4,0,layer?32:16,layer?.15f:0);
        cube(out,pose,0,0,-2,4,12,4,layer?0:16,48,layer?.15f:0);
    }
    /** Standard 64px skin cube net: right/front/left/back, top and bottom. */
    private static void cube(VertexConsumer o,PoseStack.Pose p,int x,int y,int z,int w,int h,int d,int u,int v,float e){
        float a=x-e,b=y-e,c=z-e,A=x+w+e,B=y+h+e,C=z+d+e;
        face(o,p,a,b,C,A,b,C,A,B,C,a,B,C,u+d,v+d,w,h,0,0,1);
        face(o,p,A,b,c,a,b,c,a,B,c,A,B,c,u+2*d+w,v+d,w,h,0,0,-1);
        face(o,p,a,b,c,a,b,C,a,B,C,a,B,c,u,v+d,d,h,-1,0,0);
        face(o,p,A,b,C,A,b,c,A,B,c,A,B,C,u+d+w,v+d,d,h,1,0,0);
        face(o,p,a,B,C,A,B,C,A,B,c,a,B,c,u+d,v,w,d,0,1,0);
        face(o,p,a,b,c,A,b,c,A,b,C,a,b,C,u+d+w,v,w,d,0,-1,0);
    }
    private static void face(VertexConsumer o,PoseStack.Pose p,float ax,float ay,float az,float bx,float by,float bz,float cx,float cy,float cz,float dx,float dy,float dz,int u,int v,int w,int h,float nx,float ny,float nz){
        // Half-texel inset keeps skin seams from bleeding into adjacent UV islands.
        float l=(u+.04f)/64f,r=(u+w-.04f)/64f,t=(v+.04f)/64f,b=(v+h-.04f)/64f;
        vtx(o,p,ax,ay,az,l,b,nx,ny,nz,0xffffffff);vtx(o,p,bx,by,bz,r,b,nx,ny,nz,0xffffffff);
        vtx(o,p,cx,cy,cz,r,t,nx,ny,nz,0xffffffff);vtx(o,p,dx,dy,dz,l,t,nx,ny,nz,0xffffffff);
    }
    private static void quad(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float X,float Y,float Z,float u,float v,float U,float V,int col){
        vtx(o,p,x,y,z,u,V,0,0,1,col);vtx(o,p,X,y,z,U,V,0,0,1,col);vtx(o,p,X,Y,Z,U,v,0,0,1,col);vtx(o,p,x,Y,Z,u,v,0,0,1,col);
    }
    private static void vtx(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int colour){
        o.addVertex(p,x,y,z).setColor(colour).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,nx,ny,nz);
    }
}
