package uk.bendiebuildstudios.partygames;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;

/** Transient, fixed-seat visual stage. Never intercepts level state, collision or packets. */
public final class RideStageIsolation {
    private static final boolean SODIUM=FabricLoader.getInstance().isModLoaded("sodium");
    private record Stage(ClientLevel world,double x,double y,double z,float yaw,double sin,double cos,NightShowHideBounds bounds){
        boolean contains(double px,double py,double pz,double margin){
            double dx=px-x,dz=pz-z,dy=py-y;
            double side=dx*cos+dz*sin,forward=-dx*sin+dz*cos;
            return Math.abs(side)<=22+margin&&dy>=-5-margin&&dy<=20+margin&&forward>=-7-margin&&forward<=68+margin;
        }
    }
    private static volatile Stage stage,mask;
    private record Refresh(ClientLevel world,NightShowHideBounds bounds,int delay,int tries){}
    private static final java.util.ArrayList<Refresh> refreshes=new java.util.ArrayList<>();
    private static boolean warned,disabled;
    
    private RideStageIsolation(){}
    private static Stage make(ClientLevel world,double x,double y,double z,float yaw){
        double angle=Math.toRadians(yaw),sin=Math.sin(angle),cos=Math.cos(angle);
        double minX=x,maxX=x,minZ=z,maxZ=z;
        for(double side:new double[]{-23,23})for(double forward:new double[]{-8,69}){
            double X=x+side*cos-forward*sin,Z=z+side*sin+forward*cos;
            minX=Math.min(minX,X);maxX=Math.max(maxX,X);minZ=Math.min(minZ,Z);maxZ=Math.max(maxZ,Z);
        }
        return new Stage(world,x,y,z,yaw,sin,cos,new NightShowHideBounds((int)Math.floor(minX),(int)Math.floor(y-6),(int)Math.floor(minZ),(int)Math.floor(maxX),(int)Math.ceil(y+21),(int)Math.floor(maxZ)));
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
            if(!dirty(next.world(),next.bounds())){mask=null;disabled=true;queue(next.world(),next.bounds());}
            else queue(next.world(),next.bounds());
        }
        if(mask==null&&!warned){
            warned=true;var p=Minecraft.getInstance().player;
            if(p!=null)p.sendSystemMessage(Component.literal("§e[Rhythm Ride] Terrain masking is unavailable or not ready in this renderer. Other players are hidden in the virtual stage; walls may remain."));
        }
    }
    static void stop(){
        Stage old=mask;stage=null;mask=null;warned=false;disabled=false;
        if(old!=null&&Minecraft.getInstance().level==old.world()){
            dirty(old.world(),old.bounds());queue(old.world(),old.bounds());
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
        for(int i=refreshes.size()-1;i>=0;i--){
            Refresh r=refreshes.get(i);
            if(r.world()!=world){refreshes.remove(i);continue;}
            if(r.delay()>1){refreshes.set(i,new Refresh(world,r.bounds(),r.delay()-1,r.tries()));continue;}
            if(dirty(world,r.bounds())){refreshes.remove(i);continue;}
            Stage active=mask;
            if(active!=null&&active.world()==world&&active.bounds().equals(r.bounds())){
                mask=null;disabled=true;
                refreshes.set(i,new Refresh(world,r.bounds(),20,0));
                var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e[Rhythm Ride] Terrain refresh interrupted; visual mask switched off. Restoring real terrain."));
            }else if(r.tries()>=9){
                refreshes.remove(i);var p=Minecraft.getInstance().player;
                if(p!=null)p.sendSystemMessage(Component.literal("§e[Rhythm Ride] Terrain mesh refresh failed. Reload chunks (F3+A) if old holes remain."));
            }else refreshes.set(i,new Refresh(world,r.bounds(),20,r.tries()+1));
        }
    }
    /** Only from async render slice/region methods. Center + block margin covers intersecting cubes. */
    public static boolean hidden(ClientLevel world,int x,int y,int z){
        Stage s=mask;return s!=null&&s.world()==world&&s.bounds().contains(x,y,z)&&s.contains(x+.5,y+.5,z+.5,.94);
    }
    /** Rendering only, including armor/name/pet attachments; does not change player state. */
    public static boolean hidesPlayer(Player player){
        Stage s=stage;var mc=Minecraft.getInstance();
        return s!=null&&s.world()==mc.level&&mc.player!=null&&player!=mc.player&&player.level()==s.world()
            &&s.contains(player.getX(),player.getY()+1,player.getZ(),1);
    }
}
