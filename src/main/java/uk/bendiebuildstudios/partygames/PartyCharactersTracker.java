package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Read-only client render tracking. No entity flags, names, effects or scoreboard are mutated. */
public final class PartyCharactersTracker {
    private static final int LOOKUP_WINDOW_TICKS=240;
    private static final Set<String> characterNames=new HashSet<>();
    private static Map<UUID,String> listed=Map.of();
    private static int lookupTicksRemaining;
    private static String manualTargetName="";
    private static UUID manualTargetId;
    private static Object connection;

    private PartyCharactersTracker(){}
    public static boolean validTargetName(String name){return !CharacterTrackingRules.account(name).isEmpty();}

    public static synchronized boolean toggleManualTarget(Player player){
        return player!=null&&toggleManualTarget(player.getGameProfile().name());
    }

    public static synchronized boolean toggleManualTarget(String name){
        String normalized=CharacterTrackingRules.account(name);
        if(normalized.isEmpty())return false;
        if(manualTargetName.equals(normalized)){clearManualTarget();return false;}
        manualTargetName=normalized;manualTargetId=null;
        refreshListed(Minecraft.getInstance());pinManual();
        PartyGamesWorldRenderer.setFindPlayerTarget(name.trim());
        PartyGamesWorldRenderer.setFindPlayerLineEnabled(false);
        return true;
    }

    public static synchronized boolean hasManualTarget(){return !manualTargetName.isEmpty();}
    public static synchronized void clearManualTarget(){
        manualTargetName="";manualTargetId=null;
        PartyGamesWorldRenderer.setFindPlayerTarget("");
        PartyGamesWorldRenderer.setFindPlayerLineEnabled(false);
    }
    /** Cancel both sources, including a not-yet-completed /characters lookup. */
    public static synchronized void clearAll(){
        clearManualTarget();characterNames.clear();lookupTicksRemaining=0;listed=Map.of();
    }

    public static synchronized void beginLookup(){
        characterNames.clear();lookupTicksRemaining=LOOKUP_WINDOW_TICKS;
        refreshListed(Minecraft.getInstance());
    }
    public static synchronized void acceptServerMessage(String message){
        if(lookupTicksRemaining<=0)return;
        characterNames.addAll(CharacterTrackingRules.characters(message));
    }

    private static void refreshListed(Minecraft client){
        var c=client.getConnection();if(c==null){listed=Map.of();return;}
        var next=new HashMap<UUID,String>();
        // Listed tab entries, not the full PlayerInfo map: servers often keep invisible
        // NPC skin profiles in the latter without actually listing them in the tab UI.
        for(var entry:c.getListedOnlinePlayers()){
            var profile=entry.getProfile();String name=CharacterTrackingRules.account(profile.name());
            if(profile.id()!=null&&!name.isEmpty())next.put(profile.id(),name);
        }
        listed=Map.copyOf(next);
    }
    private static void pinManual(){
        if(manualTargetId==null&&!manualTargetName.isEmpty()){
            var matches=listed.entrySet().stream().filter(e->manualTargetName.equals(e.getValue())).map(Map.Entry::getKey).limit(2).toList();
            if(matches.size()==1)manualTargetId=matches.getFirst();
        }
    }
    public static synchronized void tick(Minecraft client){
        var now=client.getConnection();
        if(now==null){if(connection!=null||hasManualTarget()||lookupTicksRemaining>0||!characterNames.isEmpty())clearAll();connection=null;return;}
        if(connection!=null&&connection!=now){clearAll();}
        connection=now;
        if(lookupTicksRemaining>0)lookupTicksRemaining--;
        if(hasManualTarget()||lookupTicksRemaining>0||!characterNames.isEmpty()){refreshListed(client);pinManual();}
        else listed=Map.of();
    }

    /** Player objects created only to render an NPC/pet head never live in level.players(). */
    private static boolean realLoadedPlayer(Player player){
        var client=Minecraft.getInstance();
        return player!=null&&player!=client.player&&client.level!=null&&client.level.players().stream().anyMatch(p->p==player);
    }
    private static boolean manualMatch(Player player){
        return player!=null&&CharacterTrackingRules.manual(player.getUUID(),player.getGameProfile().name(),manualTargetName,manualTargetId,listed);
    }
    private static boolean characterMatch(Player player){
        return player!=null&&CharacterTrackingRules.character(player.getUUID(),player.getGameProfile().name(),characterNames,listed);
    }
    public static synchronized boolean isManualTarget(Player player){return manualMatch(player)&&realLoadedPlayer(player);}
    public static synchronized boolean isTracked(Player player){
        if(manualTargetName.isEmpty()&&characterNames.isEmpty())return false;
        return (manualMatch(player)||characterMatch(player))&&realLoadedPlayer(player);
    }
    public static synchronized boolean isCharacterGlowTarget(Player player){
        return !manualMatch(player)&&characterMatch(player)&&realLoadedPlayer(player);
    }
    public static synchronized boolean hasCharacterGlowTargets(){return !characterNames.isEmpty();}
}
