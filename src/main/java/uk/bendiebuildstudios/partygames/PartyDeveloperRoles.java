package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Public role list, verified on the relay. Only the immutable owner UUID may manage roles. */
public final class PartyDeveloperRoles {
    private static final String OWNER="fc07f665-4187-42de-bcc9-fa13eef49145";
    private static final String ENDPOINT="https://minecraft-party-games-relay.justthisproductions.workers.dev/api/developers";
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static volatile Map<String,String> roles=Map.of(OWNER,"CodeBendie");
    private static volatile long lastVerified;
    private static boolean busy;
    private static long nextPoll;
    private PartyDeveloperRoles(){}
    private static String normalized(String uuid){try{return UUID.fromString(uuid).toString();}catch(Exception ex){return "";}}
    private static String localUuid(){
        try{return Minecraft.getInstance().getUser().getProfileId().toString();}catch(RuntimeException ex){return "";}
    }
    public static boolean isOwner(){return OWNER.equals(normalized(localUuid()));}
    public static boolean isDeveloperUuid(String uuid){
        String id=normalized(uuid);
        return OWNER.equals(id)||(System.currentTimeMillis()-lastVerified<120_000&&roles.containsKey(id));
    }
    public static boolean localDeveloper(){return isDeveloperUuid(localUuid());}
    private static void feedback(String text){var player=Minecraft.getInstance().player;if(player!=null)player.sendSystemMessage(Component.literal("§e[Developer] "+text));}
    private static boolean accept(JsonObject json){
        if(!json.has("developers")||!json.get("developers").isJsonArray())return false;
        var array=json.getAsJsonArray("developers");if(array.size()>51)return false;
        Map<String,String> parsed=new TreeMap<>();parsed.put(OWNER,"CodeBendie");
        for(var element:array){
            if(!element.isJsonObject())return false;
            var role=element.getAsJsonObject();
            String uuid=normalized(role.get("uuid").getAsString()),name=role.get("username").getAsString();
            if(uuid.isBlank()||!name.matches("[A-Za-z0-9_]{3,16}"))return false;
            parsed.put(uuid,name);
        }
        roles=Map.copyOf(parsed);lastVerified=System.currentTimeMillis();return true;
    }
    private static void poll(){
        if(busy)return;
        busy=true;nextPoll=System.currentTimeMillis()+20_000;
        var c=Minecraft.getInstance();
        HTTP.sendAsync(HttpRequest.newBuilder(URI.create(ENDPOINT)).timeout(Duration.ofSeconds(12)).GET().build(),HttpResponse.BodyHandlers.ofString())
            .whenComplete((response,error)->c.execute(()->{
                busy=false;
                if(error==null&&response!=null&&response.statusCode()==200&&response.body().length()<20_000){
                    try{accept(JsonParser.parseString(response.body()).getAsJsonObject());}catch(RuntimeException ignored){}
                }
            }));
    }
    public static void tick(){
        var c=Minecraft.getInstance();if(c.player==null||c.level==null)return;
        if(!busy&&System.currentTimeMillis()>=nextPoll)poll();
        if(localDeveloper())PartyGamesRelayClient.verifyDeveloperIdentity();
        else if(CosmeticProfile.developerMode()){CosmeticProfile.setDeveloperUnlocks(false);feedback("Developer access ended. Regular player save restored.");}
    }
    public static int list(FabricClientCommandSource source){
        if(!localDeveloper())return 0;
        source.sendFeedback(Component.literal("§6Verified developer accounts:"));
        for(var role:new TreeMap<>(roles).entrySet())
            source.sendFeedback(Component.literal("§e"+role.getValue()+(role.getKey().equals(OWNER)?" • OWNER":" • DEVELOPER")));
        if(System.currentTimeMillis()-lastVerified>=120_000){source.sendFeedback(Component.literal("§7Waiting for live role list."));nextPoll=0;poll();}
        return 1;
    }
    public static int manage(String action,String target,FabricClientCommandSource source){
        if(!isOwner()){source.sendFeedback(Component.literal("§cOnly the verified owner can manage developer access."));return 0;}
        if(!target.matches("[A-Za-z0-9_]{3,16}")&&!target.matches("[a-fA-F0-9-]{36}")){
            source.sendFeedback(Component.literal("§cEnter a Minecraft username."));return 0;
        }
        JsonObject body=new JsonObject();body.addProperty("action",action);body.addProperty("target",target);
        var client=Minecraft.getInstance();
        PartyRewardService.authorizedRequest("/api/admin/developers",body).whenComplete((response,error)->client.execute(()->{
            if(error!=null||response==null){feedback("Could not verify account or reach relay.");return;}
            try{
                var result=JsonParser.parseString(response.body()).getAsJsonObject();
                if(response.statusCode()==200&&accept(result)){feedback((action.equals("grant")?"Granted":"Revoked")+" developer access for "+target+".");nextPoll=0;}
                else feedback(result.has("error")?result.get("error").getAsString():"Developer update failed.");
            }catch(RuntimeException ex){feedback("Developer update could not be confirmed.");}
        }));
        return 1;
    }
}
