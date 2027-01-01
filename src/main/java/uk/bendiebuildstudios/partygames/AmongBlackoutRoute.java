package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;

/** World-space elevated path rendered in camera perspective above an opaque blackout.
 * The opaque layer ensures real terrain, particles, players and fog cannot peek through.
 * All geometry is local; no server effects or block changes. */
final class AmongBlackoutRoute {
    private AmongBlackoutRoute(){}
    private static Object level;
    private static PartyMapEditor.Point target;
    private static BlockPos feet;
    private static long calculated;
    private static List<AmongLightsPath.Cell> path=List.of();
    private static final double NEAR=.18;
    private static final int YELLOW=0xFFFFD22E;

    static List<Vec3> route(Minecraft mc,PartyMapEditor.Point panel){
        if(mc.level==null||mc.player==null||panel==null)return List.of();
        BlockPos p=mc.player.blockPosition();
        long now=System.currentTimeMillis();
        if(level!=mc.level||!Objects.equals(target,panel)||!Objects.equals(feet,p)&&now-calculated>=160||now-calculated>=1200){
            level=mc.level;target=panel;feet=p;calculated=now;
            List<PartyMapEditor.Point> current=PartyMinigameState.active()?PartyMinigameState.mapArea():PartyMapEditor.activeArea();
            List<AmongLightsPath.Cell> floors=new ArrayList<>(current.size());
            for(var f:current)floors.add(new AmongLightsPath.Cell(f.x(),f.y(),f.z()));
            path=AmongLightsPath.plan(floors,new AmongLightsPath.Cell(p.getX(),p.getY()-1,p.getZ()),
                new AmongLightsPath.Cell(panel.x(),panel.y(),panel.z()),c->{
                    BlockPos b=new BlockPos(c.x(),c.y(),c.z());
                    return !mc.level.getBlockState(b).getCollisionShape(mc.level,b).isEmpty()&&
                        mc.level.getBlockState(b.above()).getCollisionShape(mc.level,b.above()).isEmpty()&&
                        mc.level.getBlockState(b.above(2)).getCollisionShape(mc.level,b.above(2)).isEmpty();
                });
        }
        Vec3 end=new Vec3(panel.x()+.5,panel.y()+1.1,panel.z()+.5);
        List<Vec3> result=new ArrayList<>();
        result.add(mc.player.position().add(0,.55,0));
        // Keep vertices elevated above recorded floor, and aligned to turns in the route.
        for(var c:path)result.add(new Vec3(c.x()+.5,c.y()+1.55,c.z()+.5));
        // Maps with no connected playable path still provide a world-space bearing, not a compass line.
        result.add(end);
        return result;
    }

    private record Camera(Vec3 eye,Vec3 forward,Vec3 right,Vec3 up,double focal,int w,int h){
        Vec3 view(Vec3 v){Vec3 p=v.subtract(eye);return new Vec3(p.dot(right),p.dot(up),p.dot(forward));}
        Screen project(Vec3 p){return new Screen(w*.5+p.x*focal/p.z,h*.5-p.y*focal/p.z,p.z);}
    }
    private record Screen(double x,double y,double z){}
    private static Camera camera(Minecraft mc,int w,int h){
        double yaw=Math.toRadians(mc.player.getYRot()),pitch=Math.toRadians(mc.player.getXRot());
        Vec3 f=new Vec3(-Math.sin(yaw)*Math.cos(pitch),-Math.sin(pitch),Math.cos(yaw)*Math.cos(pitch));
        Vec3 right=new Vec3(-Math.cos(yaw),0,-Math.sin(yaw));
        Vec3 up=right.cross(f);
        // Vertical FOV and world-space eye/yaw/pitch: no fixed screen direction arrow.
        double focal=h*.5/Math.tan(Math.toRadians(mc.options.fov().get()*0.5));
        return new Camera(mc.player.getEyePosition(1f),f,right,up,focal,w,h);
    }
    private static boolean draw(GuiGraphicsExtractor g,Camera c,Vec3 a,Vec3 b){
        Vec3 v=c.view(a),u=c.view(b);
        if(v.z<NEAR&&u.z<NEAR)return false;
        if(v.z<NEAR)v=v.lerp(u,(NEAR-v.z)/(u.z-v.z));
        if(u.z<NEAR)u=u.lerp(v,(NEAR-u.z)/(v.z-u.z));
        Screen p=c.project(v),q=c.project(u);
        double dx=q.x-p.x,dy=q.y-p.y;
        // Liang-Barsky screen clipping bounds work per segment; never rasterize giant offscreen lines.
        double[] bound={0,1};
        if(!clip(-dx,p.x,bound)||!clip(dx,c.w-p.x,bound)||!clip(-dy,p.y,bound)||!clip(dy,c.h-p.y,bound))return false;
        double from=bound[0],to=bound[1],length=Math.hypot(dx,dy)*(to-from);
        int steps=Math.max(1,Math.min(500,(int)Math.ceil(length/1.6)));
        for(int i=0;i<=steps;i++){
            double t=from+(to-from)*i/steps;
            int x=(int)Math.round(p.x+dx*t),y=(int)Math.round(p.y+dy*t);
            double invDepth=(1-t)/p.z+t/q.z;
            int r=Math.max(1,Math.min(5,(int)Math.round(c.focal*.028*invDepth)));
            g.fill(x-r,y-r,x+r+1,y+r+1,YELLOW);
        }
        return true;
    }
    private static boolean clip(double p,double q,double[] t){
        if(Math.abs(p)<1e-9)return q>=0;
        double r=q/p;
        if(p<0){if(r>t[1])return false;t[0]=Math.max(t[0],r);}
        else{if(r<t[0])return false;t[1]=Math.min(t[1],r);}
        return true;
    }
    static void hud(GuiGraphicsExtractor g,Minecraft mc,PartyMapEditor.Point panel){
        if(!PartyMinigameState.localLightsBlindness())return;
        int w=g.guiWidth(),h=g.guiHeight();
        g.fill(0,0,w,h,0xFF000000);
        if(mc.player==null||panel==null)return;
        Camera camera=camera(mc,w,h);
        List<Vec3> points=route(mc,panel);boolean visible=false;
        // Draw from destination toward player so nearer glowing route segments cover farther ones.
        for(int i=Math.min(points.size()-1,90);i>0;i--)visible|=draw(g,camera,points.get(i-1),points.get(i));
        if(!visible&&points.size()>1){
            Vec3 next=camera.view(points.get(1));
            // Only an edge tick when the nearest world vertex is behind/off-camera.
            // It helps the player turn toward the route in total darkness without a 2-D compass line.
            int x=next.x<0?5:w-6,y=Math.max(10,Math.min(h-10,h/2));
            g.fill(x-2,y-7,x+3,y+8,YELLOW);
        }
        if(mc.player.distanceToSqr(panel.x()+.5,panel.y()+.5,panel.z()+.5)<=25){
            int mask=PartyMinigameState.lightsPanelMask();int i=0;
            for(BlockPos p:AmongLightsLevers.linked(mc,panel)){
                Vec3 v=camera.view(new Vec3(p.getX()+.5,p.getY()+.5,p.getZ()+.5));
                if(v.z>NEAR){Screen s=camera.project(v);
                    int x=(int)Math.round(s.x),y=(int)Math.round(s.y),col=(mask&(1<<i))!=0?0xff65ff80:0xffff524b;
                    if(x>=0&&x<w&&y>=0&&y<h){g.fill(x-4,y-4,x+5,y+5,col);g.fill(x-1,y-1,x+2,y+2,0xff000000);}
                }i++;
            }
            g.fill(w/2-1,h/2-5,w/2+2,h/2+6,YELLOW);
            g.fill(w/2-5,h/2-1,w/2+6,h/2+2,YELLOW);
        }
        g.centeredText(mc.font,Component.literal("LIGHTS OUT"),w/2,15,0xffffda65);
    }
}
