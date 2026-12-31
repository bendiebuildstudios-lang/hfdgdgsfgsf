package uk.bendiebuildstudios.partygames;

import java.nio.file.*;
import java.util.*;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Local, per-Minecraft-account counters. Public only through the existing profile sharing switch. */
final class PartyProfileStats {
    static final String[] GAMES={"HUNGER_GAMES","AMONG_US","HIDE_AND_SEEK","HOT_POTATO","MURDER_MYSTERY","ROCK_PAPER_SCISSORS","CHECKERS","MEMORY_BUILDERS","BUILD_GUESS"};
    record Stats(int played,int wins,int kills){}
    private static final Map<String,Stats> totals=new LinkedHashMap<>();
    private static final Set<String> recorded=new LinkedHashSet<>();
    private static String account="";
    private static Path file;
    private static boolean checkersActive;
    private static String checkersKey;
    private static boolean checkersRed;
    private static int bounded(int n){return Math.max(0,Math.min(100000000,n));}
    private static void load(){
        String next=Minecraft.getInstance().getUser().getProfileId().toString();
        if(next.equals(account))return; account=next;
        totals.clear();recorded.clear();checkersActive=false;checkersKey=null;
        file=FabricLoader.getInstance().getConfigDir().resolve("party-profile-stats-"+account+".properties");
        Properties p=new Properties();
        try(var in=Files.newInputStream(file)){p.load(in);}catch(Exception ignored){}
        for(String game:GAMES)try{
            String[] v=p.getProperty(game,"0,0,0").split(",");
            int played=bounded(Integer.parseInt(v[0]));
            totals.put(game,new Stats(played,Math.min(played,bounded(Integer.parseInt(v[1]))),bounded(Integer.parseInt(v[2]))));
        }catch(RuntimeException ignored){}
        for(String id:p.getProperty("recorded","").split(","))if(!id.isBlank())recorded.add(id);
    }
    static synchronized Stats get(String game){load();return totals.getOrDefault(game,new Stats(0,0,0));}
    static synchronized void record(String game,String match,boolean win,int kills){
        if(!Arrays.asList(GAMES).contains(game)||match==null||!match.matches("[A-Za-z0-9:_-]{1,128}"))return;
        load();
        String key=game+":"+match;if(!recorded.add(key))return;
        while(recorded.size()>1024)recorded.remove(recorded.iterator().next());
        Stats old=get(game);
        totals.put(game,new Stats(bounded(old.played()+1),bounded(old.wins()+(win?1:0)),bounded(old.kills()+(game.equals("HUNGER_GAMES")?bounded(kills):0))));
        Properties p=new Properties();totals.forEach((k,v)->p.setProperty(k,v.played()+","+v.wins()+","+v.kills()));
        p.setProperty("recorded",String.join(",",recorded));
        try{
            Files.createDirectories(file.getParent());
            Path tmp=file.resolveSibling(file.getFileName()+".tmp");
            try(var out=Files.newOutputStream(tmp)){p.store(out,"Party Games local profile");}
            try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ignored){}
    }
    static synchronized JsonObject encode(){
        load();JsonObject out=new JsonObject();
        for(String game:GAMES){Stats s=get(game);JsonObject j=new JsonObject();
            j.addProperty("played",s.played());j.addProperty("wins",s.wins());if(game.equals("HUNGER_GAMES"))j.addProperty("kills",s.kills());
            out.add(game,j);
        }return out;
    }
    static Map<String,Stats> decode(JsonObject out){
        Map<String,Stats> result=new LinkedHashMap<>();if(out==null)return result;
        for(String game:GAMES)try{
            JsonObject j=out.getAsJsonObject(game);int p=bounded(j.get("played").getAsInt());
            result.put(game,new Stats(p,Math.min(p,bounded(j.get("wins").getAsInt())),game.equals("HUNGER_GAMES")?bounded(j.get("kills").getAsInt()):0));
        }catch(RuntimeException ignored){}
        return Map.copyOf(result);
    }
    /** Observe completed human checkers matches, without coupling the standalone rules harness to Minecraft. */
    static synchronized void tickCheckers(){
        load();boolean playing=PartyCheckersState.active()&&PartyCheckersState.profileParticipant()&&PartyGamesRelayClient.isConnected();
        if(playing&&!checkersActive){checkersKey=UUID.randomUUID().toString();checkersRed=PartyCheckersState.localRed();}
        if(!playing&&checkersActive&&checkersKey!=null&&PartyCheckersState.profileParticipant()&&PartyGamesRelayClient.isConnected()){
            String result=PartyCheckersState.message();
            if(result.equals("Red wins!")||result.equals("Black wins!")||result.startsWith("Draw •"))
                record("CHECKERS",checkersKey,result.equals(checkersRed?"Red wins!":"Black wins!"),0);
        }
        checkersActive=playing;
    }
}
