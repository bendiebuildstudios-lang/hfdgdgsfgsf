package uk.bendiebuildstudios.partygames;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Manual, session-local tab-roster scan using only ImagineFun's ordinary shard commands.
 * Cached profiles are suggestions, never proof of party membership or presence.
 */
final class NetworkPlayerScanner {
    static record Profile(String name,UUID uuid,String shard,long lastSeen,boolean live){}
    private record Tab(String name,UUID uuid){}
    private record Snapshot(List<Tab> entries,long at,boolean verified){}
    private static final long MIN_WAIT=3_000,STABLE=2_000,TIMEOUT=14_000,FIRST_UNKNOWN=8_000,REFRESH=1_000,TTL=30*60_000;
    private static final int MAX_SHARDS=9, MAX_TAB=1000, PAGE=36;
    private static final Pattern SHARD=Pattern.compile("d[1-9]");
    private static final Pattern IF_HOST=Pattern.compile("(?:[a-z0-9-]+\\.)*imaginefun\\.net",Pattern.CASE_INSENSITIVE);
    private static final List<String> configured=new ArrayList<>(List.of("d1","d2","d3"));
    private static final Map<String,Snapshot> snapshots=new LinkedHashMap<>();
    private static String current="",server="",pending="";
    private static List<String> plan=List.of();
    private static int index;
    private static long sentAt,stableSince,lastRefresh,connectionMissingAt;
    private static boolean running,internalSend,seenTransition,confirmed;
    private static List<Tab> before=List.of(),last=List.of();
    private static Object beforeWorld,beforeConnection,knownWorld;
    private NetworkPlayerScanner(){}

    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("playerscan")
            .executes(c->start(c.getSource()))
            .then(ClientCommands.literal("stop").executes(c->stop(c.getSource())))
            .then(ClientCommands.literal("list").executes(c->list(c.getSource(),1))
                .then(ClientCommands.argument("page",IntegerArgumentType.integer(1,1000)).executes(c->list(c.getSource(),IntegerArgumentType.getInteger(c,"page")))))
            .then(ClientCommands.literal("add").then(ClientCommands.argument("shard",StringArgumentType.word())
                .executes(c->configure(c.getSource(),StringArgumentType.getString(c,"shard"),true))))
            .then(ClientCommands.literal("remove").then(ClientCommands.argument("shard",StringArgumentType.word())
                .executes(c->configure(c.getSource(),StringArgumentType.getString(c,"shard"),false))));
    }
    private static int say(FabricClientCommandSource s,String message,boolean ok){
        s.sendFeedback(Component.literal((ok?"§a":"§e")+message));return ok?1:0;
    }
    private static void notice(String msg,boolean ok){
        Minecraft m=Minecraft.getInstance();
        if(m.player!=null)m.player.sendSystemMessage(Component.literal((ok?"§a":"§e")+msg));
    }
    static boolean imagineFunHost(String raw){
        if(raw==null)return false;
        String host=raw.trim().toLowerCase(Locale.ROOT);
        int colon=host.indexOf(':');
        if(colon>=0){
            if(!host.substring(colon+1).matches("[0-9]{1,5}"))return false;
            host=host.substring(0,colon);
        }
        if(host.endsWith("."))host=host.substring(0,host.length()-1);
        return IF_HOST.matcher(host).matches();
    }
    private static String address(Minecraft m){
        try{
            var data=m.getCurrentServer();
            return data!=null&&imagineFunHost(data.ip)?data.ip.toLowerCase(Locale.ROOT):"";
        }catch(RuntimeException ignored){return "";}
    }
    private static boolean busy(){
        return (PartyGamesGameState.active&&!PartyGamesGameState.won)||PartyMinigameState.active()
            ||PartyCheckersState.active()||QuickDuelState.active()||MemoryBuilders.active()||BuildGuess.active()
            ||PartyDrawingGames.active()||PartyHangman.active()||PartyFamilyCards.active()
            ||PartyRhythm.active()||PartyRhythmRide.active()||PartyParade.active()||PartyNightShow.active()
            ||PartyStageShow.active()||PartyMemoryFour.active();
    }
    private static List<Tab> tab(Minecraft m){
        var connection=m.getConnection();
        if(connection==null)return List.of();
        Map<UUID,Tab> dedup=new LinkedHashMap<>();
        for(var info:connection.getOnlinePlayers()){
            var p=info.getProfile();
            if(p==null||p.id()==null||p.name()==null||!p.name().matches("[A-Za-z0-9_]{1,16}"))continue;
            dedup.putIfAbsent(p.id(),new Tab(p.name(),p.id()));
            if(dedup.size()>=MAX_TAB)break;
        }
        return List.copyOf(dedup.values());
    }
    /** Normal player churn should not stall a scan, while a large replacement signals a proxy switch. */
    private static int differing(List<Tab> a,List<Tab> b){
        Set<UUID> ids=new HashSet<>();for(Tab t:a)ids.add(t.uuid());
        int changes=0;for(Tab t:b)if(!ids.remove(t.uuid()))changes++;
        return changes+ids.size();
    }
    static boolean stableRosterChange(int differences,int largerCount){
        return differences<=Math.max(2,(int)Math.ceil(largerCount*.08));
    }
    static boolean substantialRosterChange(int differences,int largerCount){
        return differences>=Math.max(3,(int)Math.ceil(largerCount*.38));
    }
    private static boolean similar(List<Tab> a,List<Tab> b){
        return stableRosterChange(differing(a,b),Math.max(a.size(),b.size()));
    }
    private static boolean substantial(List<Tab> a,List<Tab> b){
        return substantialRosterChange(differing(a,b),Math.max(a.size(),b.size()));
    }
    private static int configure(FabricClientCommandSource s,String name,boolean add){
        if(running||!pending.isBlank())return say(s,"Wait for the current switch or use /playerscan stop.",false);
        String n=name.toLowerCase(Locale.ROOT);
        if(!SHARD.matcher(n).matches())return say(s,"Use shard names d1 through d9.",false);
        if(add){
            if(configured.contains(n))return say(s,n+" is already configured.",true);
            if(configured.size()>=MAX_SHARDS)return say(s,"The scan is limited to nine shards.",false);
            configured.add(n);configured.sort(String::compareTo);
        }else{
            if(configured.size()<=1)return say(s,"Keep at least one shard configured.",false);
            configured.remove(n);snapshots.remove(n);if(current.equals(n))current="";
        }
        return say(s,"Scan order: "+String.join(", ",configured),true);
    }
    private static int start(FabricClientCommandSource source){
        Minecraft m=Minecraft.getInstance();
        String addr=address(m);
        if(addr.isEmpty()||m.level==null||m.player==null||m.getConnection()==null)
            return say(source,"Connect to ImagineFun before scanning.",false);
        if(busy())return say(source,"Finish the active game/show before scanning shards.",false);
        if(running||!pending.isBlank())return say(source,"A shard scan or switch is already in progress. /playerscan stop cancels remaining visits.",false);
        if(!server.equals(addr))resetServer(addr);
        plan=List.copyOf(configured);index=0;running=true;
        notice("Player scan: visiting "+String.join(", ",plan)+". You'll remain on the final shard. Use /playerscan stop to cancel remaining visits.",true);
        next(m,System.currentTimeMillis());
        return 1;
    }
    private static int stop(FabricClientCommandSource source){
        boolean was=running||!pending.isBlank();
        abort();
        return say(source,was?"Scan stopped. Any already-issued server switch may still finish; no further commands will be sent.":"No scan or switch is running.",true);
    }
    private static void abort(){
        running=false;plan=List.of();index=0;pending="";before=List.of();last=List.of();
        beforeWorld=null;beforeConnection=null;stableSince=0;seenTransition=false;confirmed=false;
    }
    private static void resetServer(String addr){
        abort();server=addr;current="";snapshots.clear();lastRefresh=0;knownWorld=null;connectionMissingAt=0;
    }
    private static void next(Minecraft m,long now){
        if(!running)return;
        if(index>=plan.size()){
            running=false;plan=List.of();index=0;
            notice("Player scan complete. "+cachedProfiles().size()+" unique current/last-seen names. /playerscan list",true);
            return;
        }
        if(busy()||m.player==null||m.level==null||m.getConnection()==null){
            abort();notice("Player scan stopped because the world or game state changed.",false);return;
        }
        String target=plan.get(index);
        boolean knownAlreadyHere=target.equals(current)&&!current.isBlank();
        beginPending(m,target,now);
        if(knownAlreadyHere)confirmed=true;
        internalSend=true;
        try{m.player.connection.sendCommand(target);}
        catch(RuntimeException e){abort();notice("Unable to request the next shard. Scan stopped.",false);}
        finally{internalSend=false;}
    }
    private static void beginPending(Minecraft m,String target,long now){
        pending=target;sentAt=now;before=tab(m);last=before;beforeWorld=m.level;
        beforeConnection=m.getConnection();stableSince=now;seenTransition=false;confirmed=false;
        current="";
    }
    /** Hook only actual outgoing command text; tracking manual switches never initiates an automatic scan. */
    static void observeCommand(String raw){
        if(internalSend||raw==null)return;
        String cmd=raw.strip().toLowerCase(Locale.ROOT);
        if(cmd.startsWith("/"))cmd=cmd.substring(1);
        if(!SHARD.matcher(cmd).matches())return;
        Minecraft m=Minecraft.getInstance();
        String addr=address(m);
        if(addr.isBlank()||m.level==null||m.player==null||m.getConnection()==null)return;
        if(!server.equals(addr))resetServer(addr);
        if(running){abort();notice("Manual shard switch: remaining scan visits cancelled.",false);}
        if(cmd.equals(current))return;
        beginPending(m,cmd,System.currentTimeMillis());
    }
    /** Hook server/system messages only, never player chat. Explicit confirmation handles already-on-shard replies. */
    static void observeSystemMessage(Component message){
        if(pending.isBlank()||message==null)return;
        String text=message.getString().toLowerCase(Locale.ROOT);
        if(text.length()>500)return;
        boolean mentions=Pattern.compile("(?<![a-z0-9])"+pending+"(?![a-z0-9])").matcher(text).find();
        if(!mentions)return;
        if(text.contains("already connected")||text.contains("already on")||text.contains("now connected")||text.contains("connected to")||text.contains("now on"))confirmed=true;
        if(text.contains("failed to connect")||text.contains("could not connect")||text.contains("server is full")||text.contains("cannot connect")){
            abort();notice("Shard switch failed. Scan stopped; previous snapshots retained.",false);
        }
    }
    static void tick(Minecraft m){
        long now=System.currentTimeMillis();
        String addr=address(m);
        if(m.getConnection()==null){
            if(!server.isBlank())resetServer("");
            return;
        }
        if(addr.isBlank()){
            if(connectionMissingAt==0)connectionMissingAt=now;
            if(now-connectionMissingAt>1500&&!server.isBlank()){
                boolean was=running;resetServer("");
                if(was)notice("Player scan stopped after disconnecting.",false);
            }
            return;
        }
        connectionMissingAt=0;
        if(!server.equals(addr)){resetServer(addr);}
        if(running&&busy()){abort();notice("Player scan stopped because a game or show started.",false);return;}
        if(!pending.isBlank()){
            if(now-sentAt>TIMEOUT){
                abort();notice("Shard did not finish switching in time. Remaining visits cancelled.",false);return;
            }
            if(m.level==null||m.player==null)return;
            List<Tab> roster=tab(m);
            if(roster.isEmpty()){stableSince=now;last=roster;return;}
            if(m.level!=beforeWorld||m.getConnection()!=beforeConnection||substantial(before,roster))seenTransition=true;
            if(last.isEmpty()||!similar(last,roster))stableSince=now;
            last=roster;
            boolean settled=now-sentAt>=MIN_WAIT&&now-stableSince>=STABLE;
            if(settled&&(seenTransition||confirmed)){
                String arrived=pending;
                snapshots.put(arrived,new Snapshot(roster,now,true));
                current=arrived;knownWorld=m.level;lastRefresh=now;pending="";
                notice("Scanned "+arrived+": "+roster.size()+" visible players.",true);
                if(running){index++;next(m,now);}
            }else if(running&&index==0&&settled&&now-sentAt>=FIRST_UNKNOWN){
                // Starting on the requested shard can produce no proxy/world change. Preserve this tab
                // snapshot without pretending its shard is confirmed; later visits still occur normally.
                snapshots.put("?start",new Snapshot(roster,now,false));
                notice("First shard was not explicitly confirmed; saved the current tab as unverified, continuing.",false);
                current="";pending="";index++;next(m,now);
            }
            return;
        }
        snapshots.entrySet().removeIf(e->!e.getKey().equals(current)&&now-e.getValue().at()>TTL);
        if(!current.isBlank()&&now-lastRefresh>=REFRESH&&m.level!=null&&m.player!=null){
            List<Tab> roster=tab(m);Snapshot old=snapshots.get(current);
            if(!roster.isEmpty()){
                // An unobserved proxy transfer must not silently pollute a recorded shard.
                if(knownWorld!=null&&knownWorld!=m.level&&old!=null&&substantial(old.entries(),roster)){
                    current="";knownWorld=null;
                }else{
                    snapshots.put(current,new Snapshot(roster,now,true));knownWorld=m.level;
                }
            }
            lastRefresh=now;
        }
    }
    /** Current tab and last-seen scan snapshots, deduplicated; only current tab has live=true. */
    static List<Profile> cachedProfiles(){
        Minecraft m=Minecraft.getInstance();long now=System.currentTimeMillis();
        Map<UUID,Profile> result=new LinkedHashMap<>();Set<String> names=new HashSet<>();
        for(Tab t:tab(m)){
            String key=t.name().toLowerCase(Locale.ROOT);
            if(names.add(key))result.put(t.uuid(),new Profile(t.name(),t.uuid(),current,now,true));
        }
        if(address(m).isBlank()||!server.equals(address(m)))return sorted(result);
        List<Map.Entry<String,Snapshot>> ordered=new ArrayList<>(snapshots.entrySet());
        ordered.sort(Comparator.comparingLong((Map.Entry<String,Snapshot> e)->e.getValue().at()).reversed());
        for(var e:ordered){
            Snapshot s=e.getValue();if(now-s.at()>TTL)continue;
            for(Tab t:s.entries()){
                String key=t.name().toLowerCase(Locale.ROOT);
                if(result.containsKey(t.uuid())||!names.add(key))continue;
                result.put(t.uuid(),new Profile(t.name(),t.uuid(),e.getKey(),s.at(),false));
            }
        }
        return sorted(result);
    }
    private static List<Profile> sorted(Map<UUID,Profile> entries){
        return entries.values().stream().sorted(Comparator.comparing(Profile::name,String.CASE_INSENSITIVE_ORDER)).toList();
    }
    static List<String> cachedNames(){return cachedProfiles().stream().map(Profile::name).toList();}
    private static int list(FabricClientCommandSource source,int page){
        if(address(Minecraft.getInstance()).isBlank())return say(source,"The scan cache is available only while connected to ImagineFun.",false);
        List<Profile> all=cachedProfiles();
        int pages=Math.max(1,(all.size()+PAGE-1)/PAGE);page=Math.max(1,Math.min(pages,page));
        source.sendFeedback(Component.literal("§6Player scan §f"+all.size()+" unique names | page "+page+"/"+pages+" | "+(running?"scanning "+pending:"current "+(current.isBlank()?"unknown":current))));
        for(var e:snapshots.entrySet()){
            if(e.getKey().equals(current))continue;
            long minutes=Math.max(0,(System.currentTimeMillis()-e.getValue().at())/60_000);
            source.sendFeedback(Component.literal("§7"+(e.getValue().verified()?e.getKey():"Unverified starting tab")+": "+e.getValue().entries().size()+" last seen "+minutes+"m ago"));
        }
        int start=(page-1)*PAGE,end=Math.min(start+PAGE,all.size());
        for(int i=start;i<end;i+=4){
            List<String> row=new ArrayList<>();
            for(int j=i;j<Math.min(i+4,end);j++){
                Profile p=all.get(j);
                row.add(p.name()+(p.live()?" §a[live]§f":" §7["+("?start".equals(p.shard())?"unverified":p.shard())+" last seen]§f"));
            }
            source.sendFeedback(Component.literal("§f"+String.join("  ",row)));
        }
        if(pages>1)source.sendFeedback(Component.literal("§7/playerscan list <page>"));
        return 1;
    }
}