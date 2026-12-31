package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Account-verified redeem codes and developer gifts. Secrets never go in the JAR. */
public final class PartyRewardService {
    private static final String BASE="https://minecraft-party-games-relay.justthisproductions.workers.dev";
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final SecureRandom RANDOM=new SecureRandom();
    private static boolean polling,redeeming;
    private static long nextPoll,noticeUntil,nextInboxCheck;
    private static String notice="",autoOfferedReceipt="";
    private PartyRewardService(){}
    public record Result(int status,String text){}
    public static boolean busy(){return redeeming;}
    static void markGiftOffered(String receipt){autoOfferedReceipt=receipt;}
    private static HttpRequest post(String url,JsonObject data,String token){
        var b=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).header("Content-Type","application/json");
        if(token!=null)b.header("Authorization","Bearer "+token);
        return b.POST(HttpRequest.BodyPublishers.ofString(data.toString())).build();
    }
    static CompletableFuture<JsonObject> verifiedProof(){
        var user=Minecraft.getInstance().getUser();String uuid=user.getProfileId().toString(),name=user.getName();
        byte[] bytes=new byte[20];RANDOM.nextBytes(bytes);String proof=HexFormat.of().formatHex(bytes);
        JsonObject join=new JsonObject();
        join.addProperty("accessToken",user.getAccessToken());
        join.addProperty("selectedProfile",uuid.replace("-",""));
        join.addProperty("serverId",proof);
        // Only Mojang receives the Minecraft access token; the relay receives the challenge.
        return HTTP.sendAsync(post("https://sessionserver.mojang.com/session/minecraft/join",join,null),HttpResponse.BodyHandlers.ofString())
            .thenApply(verified->{
                if(verified.statusCode()!=204)throw new IllegalStateException("Minecraft session verification failed");
                JsonObject body=new JsonObject();body.addProperty("uuid",uuid);body.addProperty("username",name);body.addProperty("proof",proof);return body;
            });
    }
    static CompletableFuture<HttpResponse<String>> authorizedRequest(String endpoint,JsonObject body){
        return verifiedProof().thenCompose(proof->{
            for(var entry:proof.entrySet())body.add(entry.getKey(),entry.getValue());
            return HTTP.sendAsync(post(BASE+endpoint,body,null),HttpResponse.BodyHandlers.ofString());
        });
    }
    static CompletableFuture<HttpResponse<String>> partyPresence(JsonObject body,String ticket){
        if(ticket==null||ticket.isBlank())return authorizedRequest("/api/party/presence",body);
        body.addProperty("uuid",Minecraft.getInstance().getUser().getProfileId().toString());
        body.addProperty("ticket",ticket);
        return HTTP.sendAsync(post(BASE+"/api/party/presence",body,null),HttpResponse.BodyHandlers.ofString());
    }
    public static void redeem(String code,Consumer<Result> callback){
        if(redeeming||CosmeticProfile.developerMode()){callback.accept(new Result(403,"Switch to your regular save to redeem codes."));return;}
        redeeming=true;
        JsonObject body=new JsonObject();body.addProperty("code",code);
        authorizedRequest("/api/redeem",body).whenComplete((response,error)->Minecraft.getInstance().execute(()->{
            redeeming=false;
            if(error!=null||response==null){callback.accept(new Result(503,"Could not verify your Minecraft account or reach the reward service."));return;}
            int status=response.statusCode();
            try{
                if(status==200){
                    var json=JsonParser.parseString(response.body()).getAsJsonObject();
                    String reward=json.has("reward")?json.get("reward").getAsString():"bingold:"+json.get("amount").getAsInt();
                    String receipt=json.has("receipt")&&!json.get("receipt").isJsonNull()?json.get("receipt").getAsString():"legacy-code-"+code;
                    if(!CosmeticProfile.applyRewardReceipt(receipt,reward)){callback.accept(new Result(503,"Reward is pending; switch to your regular save to receive it."));return;}
                    if(json.has("receipt"))ack(receipt);
                    callback.accept(new Result(200,"Success! "+label(reward)));
                }else callback.accept(new Result(status,status==409?"You have already redeemed this code.":status==400?"That code is invalid.":status==403?"Minecraft account verification required.":"Reward service unavailable."));
            }catch(RuntimeException e){callback.accept(new Result(503,"Could not read reward response."));}
        }));
    }
    private static void ack(String receipt){
        JsonObject body=new JsonObject();body.addProperty("receipt",receipt);
        authorizedRequest("/api/rewards/ack",body).exceptionally(error->null);
    }
    public static void tick(){
        var c=Minecraft.getInstance();
        long now=System.currentTimeMillis();
        if(c.player==null||c.level==null||CosmeticProfile.developerMode()){autoOfferedReceipt="";return;}
        // Wait for a safe moment rather than taking over an active round or another screen.
        if(now>=nextInboxCheck){
            nextInboxCheck=now+500;
            if(c.gui.screen()==null&&!PartyGamesGameState.active&&!PartyMinigameState.active()){
                var gifts=CosmeticProfile.pendingGifts();
                if(!gifts.isEmpty()&&!gifts.get(0).receipt().equals(autoOfferedReceipt)){
                    autoOfferedReceipt=gifts.get(0).receipt();c.gui.setScreen(new PartyGiftInboxScreen(null));
                }
            }
        }
        if(polling||now<nextPoll)return;
        nextPoll=now+60_000;polling=true;
        authorizedRequest("/api/rewards",new JsonObject()).whenComplete((response,error)->c.execute(()->{
            polling=false;
            if(error!=null||response==null||response.statusCode()!=200||CosmeticProfile.developerMode())return;
            try{
                var rewards=JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("rewards");
                for(var entry:rewards){
                    var item=entry.getAsJsonObject();String receipt=item.get("receipt").getAsString(),reward=item.get("reward").getAsString();
                    boolean already=CosmeticProfile.hasRewardReceipt(receipt);
                    boolean gift=item.has("gift")&&item.get("gift").getAsBoolean();
                    String sender=item.has("sender")&&!item.get("sender").isJsonNull()?item.get("sender").getAsString():"Party Games";
                    if(!sender.matches("[A-Za-z0-9_]{3,16}"))sender="Party Games";
                    if(!already&&gift&&item.has("hat")&&item.get("hat").isJsonObject()){
                        var hat=item.getAsJsonObject("hat");
                        if(!reward.equals(hat.get("id").getAsString())||!CosmeticProfile.importGiftHat(reward,hat.get("name").getAsString(),
                                hat.get("item").getAsString(),hat.get("model").getAsString()))continue;
                    }
                    if(CosmeticProfile.applyRewardReceipt(receipt,reward,gift?sender:null)){
                        if(!already){
                            notice=gift?"GIFT FROM "+sender+": "+PartyGiftCatalog.label(reward):"REWARD RECEIVED: "+label(reward);
                            noticeUntil=System.currentTimeMillis()+6500;
                            if(gift&&c.player!=null){
                                c.player.sendSystemMessage(Component.literal("§dGift from §f"+sender+"§d: §6"+PartyGiftCatalog.label(reward)+"§7 — open it in the Shop gift inbox."));
                                PartyGamesAudio.playTutorialDing();
                            }
                        }
                        ack(receipt);
                    }
                }
            }catch(RuntimeException ignored){}
        }));
    }
    private static String label(String reward){return reward.startsWith("bingold:")?"+"+reward.substring(8)+" Bingold":reward.replace("crate:","").replace('_',' ');}
    private static boolean allowed(Consumer<Result> callback,boolean code){
        if(code?!PartyDeveloperRoles.localDeveloper():!PartyDeveloperRoles.isOwner()){callback.accept(new Result(403,code?"Verified developer access required to create codes.":"Verified owner access required to send gifts."));return false;}
        if(CosmeticProfile.anyPlunderActive()){callback.accept(new Result(403,"Wait until Plunder expires before creating codes or gifting."));return false;}
        return true;
    }
    private static void adminRequest(String endpoint,JsonObject body,Consumer<Result> callback){
        if(!allowed(callback,endpoint.equals("/api/admin/code")))return;
        authorizedRequest(endpoint,body).whenComplete((response,error)->Minecraft.getInstance().execute(()->{
            if(error!=null||response==null){callback.accept(new Result(503,"Reward service unavailable."));return;}
            try{
                var json=JsonParser.parseString(response.body()).getAsJsonObject();
                if(response.statusCode()==201)callback.accept(new Result(201,json.has("code")?"Created one-use-per-player code: "+json.get("code").getAsString():"Gift sent!"));
                else callback.accept(new Result(response.statusCode(),json.has("error")?json.get("error").getAsString():"Request failed."));
            }catch(RuntimeException e){callback.accept(new Result(response.statusCode(),"Please deploy the updated reward relay first."));}
        }));
    }
    public static void createCode(String reward,String code,Consumer<Result> callback){
        JsonObject body=new JsonObject();body.addProperty("reward",reward);body.addProperty("code",code);adminRequest("/api/admin/code",body,callback);
    }
    public static void gift(String player,String reward,Consumer<Result> callback){
        if(!allowed(callback,false))return;
        var connection=Minecraft.getInstance().getConnection();
        UUID uuid=null;
        try{uuid=UUID.fromString(player);}catch(IllegalArgumentException ignored){}
        if(uuid==null&&connection!=null)uuid=connection.getOnlinePlayers().stream().map(info->info.getProfile()).filter(profile->profile.name().equalsIgnoreCase(player)).map(profile->profile.id()).findFirst().orElse(null);
        if(uuid==null){callback.accept(new Result(400,"Choose an online player name or their Minecraft UUID."));return;}
        JsonObject body=new JsonObject();body.addProperty("reward",reward);body.addProperty("recipientUuid",uuid.toString());
        var hat=CosmeticProfile.customHat(reward);
        if(hat!=null){
            if(hat.model().length()>32768){callback.accept(new Result(400,"This hat model is too large to send."));return;}
            JsonObject model=new JsonObject();
            model.addProperty("id",hat.id());model.addProperty("name",hat.name());model.addProperty("item",hat.itemId());model.addProperty("model",hat.model());
            body.add("hat",model);
            // A new route fails safely on an older relay instead of silently losing the model.
            adminRequest("/api/admin/gift-v2",body,callback);
        }else adminRequest("/api/admin/gift",body,callback);
    }
    public static void render(GuiGraphicsExtractor g){
        long left=noticeUntil-System.currentTimeMillis();if(left<=0)return;
        var font=Minecraft.getInstance().font;int center=g.guiWidth()/2;
        int y=(int)(35-Math.max(0,Math.max(left-6000,500-left))/500.0*50);
        int w=Math.min(g.guiWidth()-10,Math.max(180,font.width(notice)+25));
        g.fill(center-w/2,y,center+w/2,y+30,0xEF35224F);
        g.fill(center-w/2,y,center+w/2,y+3,0xFFFFD84D);
        g.centeredText(font,Component.literal(notice),center,y+12,0xFFFFE9A1);
    }
}
