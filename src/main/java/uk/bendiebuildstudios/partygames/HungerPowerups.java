package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** HG/BR effect bridge. Body scale is render-only; flight uses already-granted vanilla permission. */
final class HungerPowerups {
    private static LocalPlayer flightPlayer;
    private static Object flightLevel;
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
    /** Starts permitted vanilla flight once, allows normal controls during fuel, always stops at effect/round end. */
    static void tickFlight(Minecraft c,boolean fuelActive){
        var player=c.player;
        boolean same=flightPlayer!=null&&player==flightPlayer&&c.level==flightLevel;
        if(flightPlayer!=null&&(!same||!fuelActive||!permittedFlight())){
            if(same){
                // The match's flight guard may already have cleared flying.
                // Still send the permitted vanilla state update once when fuel ends.
                player.getAbilities().flying=false;
                if(player.getAbilities().mayfly)player.onUpdateAbilities();
            }
            flightPlayer=null;flightLevel=null;
        }
        if(fuelActive&&permittedFlight()&&flightPlayer==null){
            flightPlayer=player;flightLevel=c.level;
            if(!player.getAbilities().flying){player.getAbilities().flying=true;player.onUpdateAbilities();}
        }
    }
    static void write(PartyMinigameState.PlayerState p,JsonObject item){
        var s=p.powerups;
        item.addProperty("powerMode",s.mode());item.addProperty("powerTicks",s.ticks());
        item.addProperty("powerShield",s.shieldPerSecond());item.addProperty("powerShieldClock",s.shieldClock());
        item.addProperty("jetpackTicks",s.jetpackTicks());
    }
    static void read(PartyMinigameState.PlayerState p,JsonObject item){
        p.powerups.load(number(item,"powerMode"),number(item,"powerTicks"),number(item,"powerShield"),number(item,"powerShieldClock"),number(item,"jetpackTicks"));
        if(!p.alive)p.powerups.clear();
    }
    private static int number(JsonObject item,String key){try{return item.has(key)?item.get(key).getAsInt():0;}catch(RuntimeException ignored){return 0;}}
}
