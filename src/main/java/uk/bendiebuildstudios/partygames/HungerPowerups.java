package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** HG/BR effect bridge. Body scale is render-only; flight uses already-granted vanilla permission. */
final class HungerPowerups {
    private static LocalPlayer flightPlayer;
    private static Object flightLevel;
    private static boolean ghostFlight;
    private HungerPowerups(){}
    static boolean isPowerup(HungerArsenal.Type type){
        return type==HungerArsenal.Type.MUSHROOM||type==HungerArsenal.Type.MINI_MUSHROOM||type==HungerArsenal.Type.JETPACK;
    }
    static boolean activate(PartyMinigameState.PlayerState p,HungerArsenal.Model model){
        switch(model.type()){
            case MUSHROOM -> p.powerups.big(model.effectTicks(),model.shield());
            case MINI_MUSHROOM -> p.powerups.mini();
            case JETPACK -> {
                if(p.id.equals(PartyMinigameState.localPlayerId())&&!permittedFlight())return false;
                p.powerups.jetpack(model.effectTicks());
            }
            default -> {return false;}
        }
        return true;
    }
    static boolean permittedFlight(){
        var c=Minecraft.getInstance();return c.player!=null&&c.level!=null&&c.player.getAbilities().mayfly;
    }
    /** Local uses actual permission/flying/ground, not a countdown. Remote
     * clients cannot expose the flying abilities flag; host pauses only on
     * observed ground, and charges unknown/unloaded remote for safety. */
    static boolean burnsFuel(PartyMinigameState.PlayerState p){
        if(p.botPositionSet||p.id.startsWith("practice-bot"))return false;
        var entity=PartyMinigameState.matchEntity(p);
        if(p.id.equals(PartyMinigameState.localPlayerId())){
            var local=Minecraft.getInstance().player;
            return local!=null&&permittedFlight()&&local.getAbilities().flying&&!local.onGround();
        }
        return entity==null||!entity.onGround();
    }
    /** Jetpack keeps normal permitted flight controls; landing never causes
     * another automatic takeoff. Ghost mode preserves its previous behavior. */
    static void tickFlight(Minecraft c,boolean fuelActive){tickFlight(c,fuelActive,false);}
    static void tickFlight(Minecraft c,boolean fuelActive,boolean ghostActive){
        var player=c.player;
        boolean allowed=fuelActive||ghostActive;
        boolean same=flightPlayer!=null&&player==flightPlayer&&c.level==flightLevel;
        if(flightPlayer!=null&&(!same||!allowed||!permittedFlight()||ghostFlight!=ghostActive)){
            if(same&&!allowed){
                player.getAbilities().flying=false;
                if(player.getAbilities().mayfly)player.onUpdateAbilities();
            }
            flightPlayer=null;flightLevel=null;ghostFlight=false;
        }
        if(allowed&&permittedFlight()&&flightPlayer==null){
            flightPlayer=player;flightLevel=c.level;ghostFlight=ghostActive;
            // Preserve the original first activation of permitted flight. The
            // tracked player is not re-enabled on ordinary landing; vanilla
            // double-jump resumes while fuel remains.
            if(!player.getAbilities().flying){player.getAbilities().flying=true;player.onUpdateAbilities();}
        }
    }
    static void write(PartyMinigameState.PlayerState p,JsonObject item){
        var s=p.powerups;
        item.addProperty("powerMode",s.mode());item.addProperty("powerTicks",s.ticks());
        item.addProperty("powerShield",s.shieldPerSecond());item.addProperty("powerShieldClock",s.shieldClock());
        item.addProperty("jetpackTicks",s.jetpackTicks());item.addProperty("jetpackGeneration",s.jetpackGeneration());
    }
    static void read(PartyMinigameState.PlayerState p,JsonObject item,HungerPowerupTimers previous){
        p.powerups.load(number(item,"powerMode"),number(item,"powerTicks"),number(item,"powerShield"),number(item,"powerShieldClock"),number(item,"jetpackTicks"));
        p.powerups.reconcileJetpack(number(item,"jetpackGeneration"),previous);
        if(!p.alive||p.hungerKnocked)p.powerups.clear();
    }
    private static int number(JsonObject item,String key){try{return item.has(key)?item.get(key).getAsInt():0;}catch(RuntimeException ignored){return 0;}}
}
