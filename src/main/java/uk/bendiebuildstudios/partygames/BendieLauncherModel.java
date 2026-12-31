package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/**
 * First-person celebration prop, rendered entirely as client geometry. The large
 * decorative face badge samples the selected, verified public Minecraft skin atlas.
 * Nothing here changes an inventory, launches an entity, or sends a packet.
 */
public final class BendieLauncherModel {
    private BendieLauncherModel(){}
    private static final int FULL_BRIGHT=15728880;
    private static final int PURPLE=0xff7136ca,BLUE=0xff4b8df2,GOLD=0xffffca55,PINK=0xfff36ba8,
        DARK=0xff29233e,CREAM=0xffffe6a1,MINT=0xff6de0cb;
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");

    public static boolean visible(AbstractClientPlayer player){
        var mc=Minecraft.getInstance();
        return player instanceof LocalPlayer&&player==mc.player&&mc.level!=null&&mc.gui.screen()==null
            &&mc.options.getCameraType().isFirstPerson()&&BendieFireworkLauncher.equipped()
            &&!PartyRhythmRide.active()&&!MemoryBuilders.active()&&!BuildGuess.active()&&!PartyMinigameState.active()
            &&!PartyRhythm.playing()&&!PartyCheckersState.active()&&!QuickDuelState.active()&&!PartyMemoryFour.active()
            &&!PartyDrawingGames.active()&&!PartyHangman.active()&&!PartyFamilyCards.active()
            &&!(PartyGamesGameState.active&&!PartyGamesGameState.won);
    }
    private static float kick(){float p=BendieFireworkLauncher.shotProgress();return Float.isFinite(p)?Math.max(0,Math.min(1,p)):0f;}
    public static float armSwing(){float p=kick();return p>0?1-p:0;}

    /** Camera-relative toy geometry. Rendered beside the real vanilla skinned arm. */
    public static void render(PoseStack stack,SubmitNodeCollector collector,LocalPlayer player){
        if(!visible(player))return;
        float side=player.getMainArm()==HumanoidArm.LEFT?-1f:1f,kick=kick();
        stack.pushPose();
        // A short visual recoil/bounce only; this transform has no gameplay meaning.
        // Keep the oversized portrait inside the lower viewing quadrant at ordinary FOVs.
        stack.translate(side*.34f,-.25f+.025f*kick,-.92f+.040f*kick);
        stack.mulPose(Axis.YP.rotationDegrees(side*20f));
        stack.mulPose(Axis.XP.rotationDegrees(-3f+5f*kick));
        stack.mulPose(Axis.ZP.rotationDegrees(-side*7f));
        collector.submitCustomGeometry(stack,RenderTypes.entitySolid(WHITE),(pose,out)->body(out,pose));
        Identifier skin=BendieFireworkLauncher.portraitTexture();
        if(skin!=null)collector.submitCustomGeometry(stack,RenderTypes.entityTranslucent(skin),(pose,out)->badges(out,pose));
        stack.popPose();
    }
    private static void body(VertexConsumer out,PoseStack.Pose pose){
        // A whimsical faceted party tube, formed from decorative solid shapes.
        drum(out,pose,-.47f,.16f,.225f,new int[]{PURPLE,BLUE,PURPLE,BLUE,PURPLE,BLUE,PURPLE,BLUE});
        drum(out,pose,-.49f,-.38f,.247f,new int[]{GOLD,CREAM,GOLD,CREAM,GOLD,CREAM,GOLD,CREAM});
        drum(out,pose,-.29f,-.235f,.234f,new int[]{PINK,MINT,PINK,MINT,PINK,MINT,PINK,MINT});
        drum(out,pose,.11f,.205f,.246f,new int[]{GOLD,CREAM,GOLD,CREAM,GOLD,CREAM,GOLD,CREAM});
        // Decorative flat cap with confetti star; no mechanical firing parts.
        box(out,pose,-.155f,-.155f,-.505f,.31f,.31f,.018f,DARK);
        star(out,pose,0,0,-.528f,.104f,GOLD);
        box(out,pose,-.025f,-.025f,-.535f,.05f,.05f,.009f,CREAM);
        // Chunky rounded grip and bright band details.
        box(out,pose,-.105f,-.39f,-.005f,.21f,.24f,.19f,DARK);
        box(out,pose,-.115f,-.39f,-.015f,.23f,.045f,.21f,PINK);
        for(int i=0;i<3;i++)box(out,pose,-.112f,-.325f+i*.052f,-.018f,.224f,.024f,.216f,i%2==0?BLUE:PURPLE);
        // Raised, gold-trimmed square portrait frames on both sides and the back.
        for(float x:new float[]{-.265f,.23f}){
            box(out,pose,x,-.157f,-.215f,.035f,.314f,.314f,GOLD);
            box(out,pose,x<0?x-.010f:x+.025f,-.138f,-.197f,.018f,.276f,.278f,DARK);
        }
        box(out,pose,-.162f,-.162f,.204f,.324f,.324f,.027f,GOLD);
        box(out,pose,-.139f,-.139f,.227f,.278f,.278f,.014f,DARK);
        // Colored studs and tiny celebratory flourishes above the side badges.
        int[] studs={PINK,MINT,GOLD,CREAM};
        for(int i=0;i<4;i++){
            box(out,pose,-.087f+i*.05f,.203f,-.14f,.030f,.030f,.030f,studs[i]);
        }
    }
    /** Vanilla skin layout: base face 8..16,8..16; hat overlay 40..48,8..16. */
    private static void badges(VertexConsumer out,PoseStack.Pose pose){
        for(boolean hat:new boolean[]{false,true}){
            float u0=(hat?40:8)/64f,u1=(hat?48:16)/64f,v0=8/64f,v1=16/64f,offset=hat?.0025f:0f;
            float a=-.132f,b=.132f,z0=-.191f,z1=.073f;
            float x=-.279f-offset;
            quad(out,pose,new float[]{x,a,z0},new float[]{x,a,z1},new float[]{x,b,z1},new float[]{x,b,z0},-1,0,0,0xffffffff,u0,v0,u1,v1);
            x=.277f+offset;
            quad(out,pose,new float[]{x,a,z1},new float[]{x,a,z0},new float[]{x,b,z0},new float[]{x,b,z1},1,0,0,0xffffffff,u0,v0,u1,v1);
            float z=.244f+offset;
            quad(out,pose,new float[]{a,a,z},new float[]{b,a,z},new float[]{b,b,z},new float[]{a,b,z},0,0,1,0xffffffff,u0,v0,u1,v1);
        }
    }
    private static void drum(VertexConsumer out,PoseStack.Pose p,float z0,float z1,float r,int[] colors){
        for(int i=0;i<8;i++){
            double a=Math.PI/8+i*Math.PI/4,b=Math.PI/8+(i+1)*Math.PI/4;
            float ax=(float)Math.cos(a)*r,ay=(float)Math.sin(a)*r,bx=(float)Math.cos(b)*r,by=(float)Math.sin(b)*r;
            float nx=(float)Math.cos((a+b)/2),ny=(float)Math.sin((a+b)/2);
            solid(out,p,new float[]{ax,ay,z0},new float[]{bx,by,z0},new float[]{bx,by,z1},new float[]{ax,ay,z1},nx,ny,0,colors[i]);
            // Decorative solid ends of each faceted section, not a functioning aperture.
            solid(out,p,new float[]{0,0,z0},new float[]{0,0,z0},new float[]{bx,by,z0},new float[]{ax,ay,z0},0,0,-1,colors[i]);
            solid(out,p,new float[]{0,0,z1},new float[]{0,0,z1},new float[]{ax,ay,z1},new float[]{bx,by,z1},0,0,1,colors[i]);
        }
    }
    private static void star(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float r,int c){
        for(int i=0;i<10;i++){
            double a=-Math.PI/2+i*Math.PI/5,b=-Math.PI/2+(i+1)*Math.PI/5;
            float ra=i%2==0?r:r*.46f,rb=(i+1)%2==0?r:r*.46f;
            solid(out,p,new float[]{x,y,z},new float[]{x+(float)Math.cos(b)*rb,y+(float)Math.sin(b)*rb,z},new float[]{x+(float)Math.cos(a)*ra,y+(float)Math.sin(a)*ra,z},new float[]{x,y,z},0,0,-1,c);
        }
    }
    private static void box(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float w,float h,float d,int c){
        float X=x+w,Y=y+h,Z=z+d;
        solid(out,p,new float[]{x,y,Z},new float[]{X,y,Z},new float[]{X,Y,Z},new float[]{x,Y,Z},0,0,1,c);
        solid(out,p,new float[]{X,y,z},new float[]{x,y,z},new float[]{x,Y,z},new float[]{X,Y,z},0,0,-1,c);
        solid(out,p,new float[]{x,y,z},new float[]{x,y,Z},new float[]{x,Y,Z},new float[]{x,Y,z},-1,0,0,c);
        solid(out,p,new float[]{X,y,Z},new float[]{X,y,z},new float[]{X,Y,z},new float[]{X,Y,Z},1,0,0,c);
        solid(out,p,new float[]{x,Y,Z},new float[]{X,Y,Z},new float[]{X,Y,z},new float[]{x,Y,z},0,1,0,c);
        solid(out,p,new float[]{x,y,z},new float[]{X,y,z},new float[]{X,y,Z},new float[]{x,y,Z},0,-1,0,c);
    }
    private static void solid(VertexConsumer out,PoseStack.Pose p,float[] a,float[] b,float[] c,float[] d,float nx,float ny,float nz,int color){
        quad(out,p,a,b,c,d,nx,ny,nz,color,.5f,.5f,.5f,.5f);
    }
    private static void quad(VertexConsumer out,PoseStack.Pose p,float[] a,float[] b,float[] c,float[] d,float nx,float ny,float nz,int color,float u0,float v0,float u1,float v1){
        vertex(out,p,a,nx,ny,nz,color,u0,v1);vertex(out,p,b,nx,ny,nz,color,u1,v1);
        vertex(out,p,c,nx,ny,nz,color,u1,v0);vertex(out,p,d,nx,ny,nz,color,u0,v0);
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose p,float[] v,float nx,float ny,float nz,int color,float u,float vv){
        out.addVertex(p,v[0],v[1],v[2]).setColor(color).setUv(u,vv)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);
    }
}
