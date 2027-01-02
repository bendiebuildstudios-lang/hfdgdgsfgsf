package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

/** Client render-only sparse mask. No actual level/block/collision/packet modifications. */
public final class TowerSurveyRemovals {
    private static final boolean SODIUM=FabricLoader.getInstance().isModLoaded("sodium");
    private static final int RANGES_PER_TICK=12;
    private record Active(ClientLevel level,TowerSurveyRemovalMask mask){}
    private static volatile Active active;
    private static volatile ClientLevel sodiumReadyWorld;
    private static ClientLevel refreshWorld;
    private static final TowerSurveyRefreshQueue refresh=new TowerSurveyRefreshQueue();
    private static long tick;private static int failures;
    static{ClientChunkEvents.CHUNK_LOAD.register((level,chunk)->{
        var current=active;if(current==null||current.level()!=level)return;
        int x=chunk.getPos().getMinBlockX()>>4,z=chunk.getPos().getMinBlockZ()>>4;
        Minecraft.getInstance().execute(()->{var a=active;if(a==null||a.level()!=level||Minecraft.getInstance().level!=level)return;var ranges=TowerSurveyRefreshQueue.column(a.mask().ranges(),x,z);if(!ranges.isEmpty())queue(level,ranges,5);});
    });}
    private TowerSurveyRemovals(){}
    public static void sodiumHookReady(ClientLevel level){if(SODIUM&&level!=null&&Minecraft.getInstance().level==level)sodiumReadyWorld=level;}
    static boolean supported(ClientLevel level){return level!=null&&PartyNightShowHideArea.corridorMaskSupported()&&(!SODIUM||sodiumReadyWorld==level);}
    static TowerSurveyRemovalMask currentMask(){var a=active;return a!=null&&a.level()==Minecraft.getInstance().level?a.mask():null;}
    static boolean enabled(){var a=active;return a!=null&&a.level()==Minecraft.getInstance().level;}
    static boolean refreshing(){return !refresh.empty();}
    static boolean enable(ClientLevel level,TowerSurveyRemovalMask mask){
        if(level==null||mask==null||mask.count()==0||Minecraft.getInstance().level!=level||!supported(level))return false;
        var old=active;active=new Active(level,mask);
        var ranges=new ArrayList<>(mask.ranges());
        if(old!=null&&old.level()==level)ranges.addAll(old.mask().ranges());
        queue(level,ranges);return true;
    }
    static boolean refresh(){var a=active;if(a==null||a.level()!=Minecraft.getInstance().level)return false;queue(a.level(),a.mask().ranges());return true;}
    static void disable(){
        var old=active;active=null;
        if(old!=null&&Minecraft.getInstance().level==old.level())queue(old.level(),old.mask().ranges());
    }
    private static void queue(ClientLevel level,Collection<TowerSurveyRemovalMask.Range> ranges){queue(level,ranges,0);}
    private static void queue(ClientLevel level,Collection<TowerSurveyRemovalMask.Range> ranges,int delay){
        if(level!=Minecraft.getInstance().level)return;
        if(refreshWorld!=level){refresh.clear();refreshWorld=level;failures=0;}
        refresh.add(ranges,tick,delay);
    }
    private static void resetQueue(){refresh.clear();refreshWorld=null;failures=0;}
    private static void notice(String text){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e[Tower overlay] "+text));}
    static void tick(){
        tick++;var mc=Minecraft.getInstance();var level=mc.level;
        if(sodiumReadyWorld!=null&&sodiumReadyWorld!=level)sodiumReadyWorld=null;
        if(active!=null&&active.level()!=level)active=null;
        if(refreshWorld!=level){resetQueue();return;}
        if(refresh.empty())return;
        var p=mc.player;
        int cx=p==null?0:p.blockPosition().getX()>>4,cy=p==null?0:p.blockPosition().getY()>>4,cz=p==null?0:p.blockPosition().getZ()>>4;
        for(var range:refresh.ready(tick,cx,cy,cz,RANGES_PER_TICK)){
            int[] r=range.array();
            try{
                level.setSectionRangeDirty(r[0],r[1],r[2],r[3],r[4],r[5]);
                if(SODIUM&&!SodiumNightShowCompat.rebuild(r))throw new IllegalStateException("Sodium renderer not ready");
                refresh.done(range,tick);failures=0;
            }catch(RuntimeException|LinkageError ex){
                var old=active;if(old!=null){active=null;queue(level,old.mask().ranges(),10);notice("Renderer refresh interrupted; removal mask switched OFF and restoration retried.");}
                if(++failures>=20){resetQueue();notice("Could not refresh all old render meshes. Removal mask is OFF. Reload chunks (F3+A) or reconnect if any stale holes remain.");}
                else refresh.retry(range,tick);
                return;
            }
        }
        if(refresh.empty())resetQueue();
    }

    public static boolean candidate(ClientLevel level,BlockPos p){
        var a=active;return a!=null&&a.level()==level&&a.mask().expected(p.getX(),p.getY(),p.getZ())!=null;
    }
    public static boolean hidden(ClientLevel level,BlockPos p,BlockState state){
        return hidden(level,p.getX(),p.getY(),p.getZ(),state);
    }
    /** Called only on actual block states returned by render-region/slice/BE extractors,
     * never asks the real ClientLevel for a state from an asynchronous meshing thread. */
    public static boolean hidden(ClientLevel level,int x,int y,int z,BlockState state){
        var a=active;if(a==null||a.level()!=level||state==null||state.isAir())return false;
        String expected=a.mask().expected(x,y,z);if(expected==null)return false;
        String live=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if(!TowerSurveyStateKey.base(expected).equals(live))return false;
        return !TowerSurveyStateKey.explicit(expected)||expected.equals(TowerSurveyBlockStates.key(state));
    }
}
