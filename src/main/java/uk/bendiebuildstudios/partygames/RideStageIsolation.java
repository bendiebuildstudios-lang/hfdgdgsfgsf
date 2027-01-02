package uk.bendiebuildstudios.partygames;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.player.Player;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Transient, fixed-seat visual stage. Never intercepts level state, collision or packets. */
public final class RideStageIsolation {
    private static final boolean SODIUM=FabricLoader.getInstance().isModLoaded("sodium");
    private record Stage(ClientLevel world,double x,double y,double z,float yaw,double sin,double cos,List<NightShowHideBounds> bounds){
        boolean contains(double px,double py,double pz,double margin){
            double dx=px-x,dz=pz-z,dy=py-y;
            double side=dx*cos+dz*sin,forward=-dx*sin+dz*cos;
            return Math.abs(side)<=34+margin&&dy>=-5-margin&&dy<=20+margin&&forward>=-7-margin&&forward<=68+margin;
        }
    }
    private static volatile Stage stage,mask;
    private record Refresh(ClientLevel world,NightShowHideBounds bounds,int delay,int tries){}
    private static final java.util.ArrayList<Refresh> refreshes=new java.util.ArrayList<>();
    private static boolean warned,disabled;
    private static final java.util.Set<EntityRenderState> hiddenStates=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    
    private RideStageIsolation(){}
    private static Stage make(ClientLevel world,double x,double y,double z,float yaw){
        double angle=Math.toRadians(yaw),sin=Math.sin(angle),cos=Math.cos(angle);
        // Wide ocean and island routes use ±32. Split height into two bounded
        // dirty ranges so even a diagonal seat stays under the existing per-range cap.
        double minX=x,maxX=x,minZ=z,maxZ=z;
        for(double side:new double[]{-35,35})for(double forward:new double[]{-8,69}){
            double X=x+side*cos-forward*sin,Z=z+side*sin+forward*cos;
            minX=Math.min(minX,X);maxX=Math.max(maxX,X);minZ=Math.min(minZ,Z);maxZ=Math.max(maxZ,Z);
        }
        int loX=(int)Math.floor(minX),hiX=(int)Math.floor(maxX),loZ=(int)Math.floor(minZ),hiZ=(int)Math.floor(maxZ);
        int split=(int)Math.floor(y+7);
        var low=new NightShowHideBounds(loX,(int)Math.floor(y-6),loZ,hiX,split,hiZ);
        var high=new NightShowHideBounds(loX,split+1,loZ,hiX,(int)Math.ceil(y+21),hiZ);
        return new Stage(world,x,y,z,yaw,sin,cos,List.of(low,high));
    }
    static void sync(ClientLevel world,double x,double y,double z,float yaw){
        Stage old=stage;
        if(old==null||old.world()!=world||old.x()!=x||old.y()!=y||old.z()!=z||old.yaw()!=yaw){
            stop();if(world==null||Minecraft.getInstance().level!=world)return;
            try{stage=make(world,x,y,z,yaw);}catch(IllegalArgumentException ex){return;}
            warned=false;disabled=false;
        }
        if(mask==null&&!disabled&&PartyNightShowHideArea.corridorMaskSupported()){
            Stage next=stage;mask=next;
            boolean ready=true;
            for(var range:next.bounds())ready=dirty(next.world(),range)&&ready;
            if(!ready){mask=null;disabled=true;}
            for(var range:next.bounds())queue(next.world(),range);
        }
        if(mask==null&&!warned){
            warned=true;var p=Minecraft.getInstance().player;
            if(p!=null)p.sendSystemMessage(Component.literal("§e[Rhythm Ride] Terrain masking is unavailable or not ready in this renderer. Other world entities are hidden in the virtual stage; walls may remain."));
        }
    }
    static void stop(){
        Stage old=mask;stage=null;mask=null;warned=false;disabled=false;hiddenStates.clear();
        if(old!=null&&Minecraft.getInstance().level==old.world()){
            for(var range:old.bounds()){dirty(old.world(),range);queue(old.world(),range);}
        }
    }
    private static boolean dirty(ClientLevel world,NightShowHideBounds bounds){
        if(world!=Minecraft.getInstance().level)return false;
        try{int[] r=bounds.sectionsWithNeighbors();world.setSectionRangeDirty(r[0],r[1],r[2],r[3],r[4],r[5]);return !SODIUM||SodiumNightShowCompat.rebuild(r);}
        catch(RuntimeException|LinkageError ex){return false;}
    }
    private static void queue(ClientLevel world,NightShowHideBounds bounds){
        refreshes.removeIf(r->r.world()==world&&r.bounds().equals(bounds));
        if(refreshes.size()>=8){Refresh oldest=refreshes.remove(0);dirty(oldest.world(),oldest.bounds());}
        refreshes.add(new Refresh(world,bounds,20,0));
    }
    static void tick(){
        var world=Minecraft.getInstance().level;
        if(stage!=null&&stage.world()!=world){stage=null;mask=null;warned=false;disabled=false;}
        var restore=new java.util.ArrayList<NightShowHideBounds>();
        for(int i=refreshes.size()-1;i>=0;i--){
            Refresh r=refreshes.get(i);
            if(r.world()!=world){refreshes.remove(i);continue;}
            if(r.delay()>1){refreshes.set(i,new Refresh(world,r.bounds(),r.delay()-1,r.tries()));continue;}
            if(dirty(world,r.bounds())){refreshes.remove(i);continue;}
            Stage active=mask;
            if(active!=null&&active.world()==world&&active.bounds().contains(r.bounds())){
                mask=null;disabled=true;
                refreshes.set(i,new Refresh(world,r.bounds(),20,0));
                for(var other:active.bounds())if(!other.equals(r.bounds())){
                    dirty(world,other);
                    // Requeue after this tick without mutating the list we are iterating.
                    restore.add(other);
                }
                var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e[Rhythm Ride] Terrain refresh interrupted; visual mask switched off. Restoring real terrain."));
            }else if(r.tries()>=9){
                refreshes.remove(i);var p=Minecraft.getInstance().player;
                if(p!=null)p.sendSystemMessage(Component.literal("§e[Rhythm Ride] Terrain mesh refresh failed. Reload chunks (F3+A) if old holes remain."));
            }else refreshes.set(i,new Refresh(world,r.bounds(),20,r.tries()+1));
        }
        for(var range:restore)queue(world,range);
    }
    /** Only from async render slice/region methods. Center + block margin covers intersecting cubes. */
    public static boolean hidden(ClientLevel world,int x,int y,int z){
        Stage s=mask;return s!=null&&s.world()==world&&s.contains(x+.5,y+.5,z+.5,.94);
    }
    /** Actual world entities only: virtual mannequins and models are never registered.
     * A small footprint allowance catches displays or mobs crossing the stage edge. */
    public static boolean hidesEntity(Entity entity){
        Stage s=stage;var mc=Minecraft.getInstance();
        if(s==null||s.world()!=mc.level||mc.player==null||entity==mc.player||entity.level()!=s.world()
                ||entity==mc.getCameraEntity()||s.world().getEntity(entity.getId())!=entity)return false;
        var b=entity.getBoundingBox();
        double centerX=(b.minX+b.maxX)*.5,centerY=(b.minY+b.maxY)*.5,centerZ=(b.minZ+b.maxZ)*.5;
        double rx=(b.maxX-b.minX)*.5,ry=(b.maxY-b.minY)*.5,rz=(b.maxZ-b.minZ)*.5;
        double dx=centerX-s.x(),dz=centerZ-s.z(),dy=centerY-s.y();
        double side=dx*s.cos()+dz*s.sin(),forward=-dx*s.sin()+dz*s.cos();
        double sideRadius=Math.abs(s.cos())*rx+Math.abs(s.sin())*rz;
        double forwardRadius=Math.abs(s.sin())*rx+Math.abs(s.cos())*rz;
        return Math.abs(side)<=34+sideRadius&&dy>=-5-ry&&dy<=20+ry&&forward>=-7-forwardRadius&&forward<=68+forwardRadius;
    }
    public static boolean hidesPlayer(Player player){return hidesEntity(player);}
    public static void rememberRenderState(Entity entity,EntityRenderState state){if(state!=null){if(hidesEntity(entity))hiddenStates.add(state);else hiddenStates.remove(state);}}
    public static boolean hidesRenderState(EntityRenderState state){return stage!=null&&hiddenStates.contains(state);}
}
