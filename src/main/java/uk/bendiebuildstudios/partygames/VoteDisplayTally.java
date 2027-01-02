package uk.bendiebuildstudios.partygames;

import java.util.*;
import com.google.gson.*;

/** Display-only aggregate vote counts. The existing host remains authoritative for game decisions. */
final class VoteDisplayTally {
    private VoteDisplayTally(){}
    static void broadcast(String kind,String game,List<String> options,Map<String,Integer> counts,int ticks){
        if(!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost()||options.isEmpty()||options.size()>128)return;
        var data=new JsonObject();data.addProperty("kind",kind);data.addProperty("game",game);data.addProperty("ticks",Math.max(0,Math.min(300,ticks)));var keys=new JsonArray();var tally=new JsonArray();
        for(String option:options){keys.add(option);tally.add(Math.max(0,Math.min(128,counts.getOrDefault(option,0))));}
        data.add("options",keys);data.add("counts",tally);PartyGamesRelayClient.sendVoteDisplayTally(data);
    }
    static void receive(JsonObject data){
        if(PartyGamesRelayClient.isHost())return;
        try{String kind=data.get("kind").getAsString(),game=data.get("game").getAsString();int ticks=data.get("ticks").getAsInt();
            var keys=data.getAsJsonArray("options");var totals=data.getAsJsonArray("counts");if(keys==null||totals==null||keys.size()!=totals.size()||keys.isEmpty()||keys.size()>128||ticks<0||ticks>300)return;
            List<String> options=new ArrayList<>();Map<String,Integer> counts=new LinkedHashMap<>();
            for(int i=0;i<keys.size();i++){String k=keys.get(i).getAsString();int n=totals.get(i).getAsInt();if(k.isBlank()||k.length()>80||counts.containsKey(k)||n<0||n>128)return;options.add(k);counts.put(k,n);}
            if(kind.equals("image"))PartyGamesImageVoteScreen.applyTallies(options,counts,ticks);
            else if(kind.equals("map"))PartyMinigameMapScreen.applyTallies(game,options,counts,ticks);
        }catch(RuntimeException ignored){}
    }
    static Map<String,Integer> count(List<String> options,Collection<String> votes){Map<String,Integer> out=new LinkedHashMap<>();for(String key:options)out.put(key,0);for(String key:votes)out.computeIfPresent(key,(k,v)->v+1);return out;}
}
