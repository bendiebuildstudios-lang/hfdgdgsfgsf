package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

/** Transient renderer-only masking of exactly the single floor block beneath
 * orange cells. Sodium and vanilla use the existing night-show mask hooks. */
public final class LavaFloorMask {
    private LavaFloorMask(){}
    private static final boolean SODIUM=FabricLoader.getInstance().isModLoaded("sodium");
    private record Active(ClientLevel world,LavaFloorGeometry.Grid grid,NightShowHideBounds bounds){}
    private record Refresh(ClientLevel world,NightShowHideBounds bounds,int delay,int tries){}
    private static volatile Active mask;
    private static ClientLevel requestedWorld;
    private static LavaFloorGeometry.Grid requested;
    private static final ArrayList<Refresh> refreshes=new ArrayList<>();
    private static boolean warned,disabled;
    static void sync(ClientLevel world,LavaFloorGeometry.Grid grid,boolean notify){
        if(world==null||grid==null){stop();return;}
        boolean same=requestedWorld==world&&grid.equals(requested);
        if(same&&(mask!=null||disabled||!grid.aligned()||!PartyNightShowHideArea.corridorMaskSupported())){if(notify&&mask==null)warning("Lowered lava terrain masking is unavailable; lava stays at original height.");return;}
        if(!same){removeMask();requestedWorld=world;requested=grid;warned=false;disabled=false;}
        if(!grid.aligned()||!PartyNightShowHideArea.corridorMaskSupported()){
            if(notify)warning("Lowered lava rendering requires an aligned full-block floor and compatible terrain masking. Using visible original-height lava; rules unchanged.");return;
        }
        NightShowHideBounds bounds;
        try{bounds=grid.bounds();}catch(IllegalArgumentException ex){if(notify)warning("Lava surface could not be visually lowered; rules unchanged.");return;}
        Active next=new Active(world,grid,bounds);mask=next;
        boolean ready=dirty(world,bounds);
        if(!ready){mask=null;disabled=true;dirty(world,bounds);if(notify)warning("Terrain mask unavailable; lava stays visible at the original height.");}
        queue(world,bounds);
    }
    private static void warning(String msg){
        if(warned)return;warned=true;var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e[Floor Is Lava] "+msg));
    }
    private static void removeMask(){
        Active old=mask;mask=null;
        if(old!=null){dirty(old.world,old.bounds);queue(old.world,old.bounds);}
    }
    static void stop(){removeMask();requested=null;requestedWorld=null;warned=false;disabled=false;}
    static boolean lowered(ClientLevel world,LavaFloorGeometry.Grid grid){Active a=mask;return a!=null&&a.world==world&&a.grid.equals(grid);}
    /** Called only by renderer terrain hooks, including Sodium workers. */
    public static boolean hidden(ClientLevel world,int x,int y,int z){
        Active a=mask;return a!=null&&a.world==world&&a.grid.hides(x,y,z);
    }
    private static boolean dirty(ClientLevel world,NightShowHideBounds bounds){
        if(world!=Minecraft.getInstance().level)return false;
        try{int[] r=bounds.sectionsWithNeighbors();world.setSectionRangeDirty(r[0],r[1],r[2],r[3],r[4],r[5]);return !SODIUM||SodiumNightShowCompat.rebuild(r);}
        catch(RuntimeException|LinkageError ex){return false;}
    }
    private static void queue(ClientLevel world,NightShowHideBounds bounds){
        refreshes.removeIf(r->r.world==world&&r.bounds.equals(bounds));
        if(refreshes.size()>=8){Refresh oldest=refreshes.remove(0);dirty(oldest.world,oldest.bounds);}
        refreshes.add(new Refresh(world,bounds,20,0));
    }
    static void tick(){
        ClientLevel world=Minecraft.getInstance().level;
        if(requestedWorld!=null&&requestedWorld!=world){mask=null;requested=null;requestedWorld=null;warned=false;}
        for(int i=refreshes.size()-1;i>=0;i--){
            Refresh r=refreshes.get(i);
            if(r.world!=world){refreshes.remove(i);continue;}
            if(r.delay>1){refreshes.set(i,new Refresh(world,r.bounds,r.delay-1,r.tries));continue;}
            if(dirty(world,r.bounds)){refreshes.remove(i);continue;}
            Active a=mask;
            if(a!=null&&a.world==world&&a.bounds.equals(r.bounds)){
                mask=null;disabled=true;warning("Terrain refresh failed; restoring floor and using original-height lava.");
                refreshes.set(i,new Refresh(world,r.bounds,20,0));
            }else if(r.tries>=9){refreshes.remove(i);warning("Terrain mesh refresh failed. Reload chunks (F3+A) if old holes remain.");}
            else refreshes.set(i,new Refresh(world,r.bounds,20,r.tries+1));
        }
    }
}
