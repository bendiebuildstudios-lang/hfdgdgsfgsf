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
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Public catalogue polling and developer-authenticated, revision-checked publishing. */
public final class PartyCatalogueSync {
    private static final String BASE="https://minecraft-party-games-relay.justthisproductions.workers.dev";
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static boolean busy,ready,conflict,forcePull,forcePublish;
    private static long nextPoll,nextPublish,remoteRevision=-1;
    private static String status="Waiting for catalogue connection.";
    private PartyCatalogueSync(){}
    private static void feedback(String msg){
        status=msg;
        var client=Minecraft.getInstance();
        if(client.player!=null)client.player.sendSystemMessage(Component.literal("§e[Cosmetics] "+msg));
    }
    public static String status(){return status+" Local revision "+CosmeticProfile.catalogRevision()+(remoteRevision<0?"":", published revision "+remoteRevision);}
    public static void refresh(){
        if(!PartyGamesClient.authorizedDeveloper())return;
        forcePull=true;forcePublish=false;nextPoll=0;
        feedback("Downloading the published catalogue. Unpublished catalogue edits will be replaced.");
    }
    public static void publishNow(){
        if(!PartyGamesClient.authorizedDeveloper())return;
        forcePublish=true;forcePull=false;nextPoll=0;nextPublish=0;
        feedback("Publishing your current cosmetic catalogue after checking the live revision.");
    }
    public static void tick(){
        var c=Minecraft.getInstance();
        if(c.player==null||c.level==null||busy)return;
        boolean dev=PartyGamesClient.authorizedDeveloper();
        long now=System.currentTimeMillis();
        if(!ready||forcePull||forcePublish||now>=nextPoll){
            if(now<nextPoll&&!forcePull&&!forcePublish)return;
            poll(dev);return;
        }
        if(dev&&!conflict&&CosmeticProfile.catalogDirty()&&now>=nextPublish)publish(CosmeticProfile.catalogRevision());
    }
    private static void poll(boolean developer){
        var client=Minecraft.getInstance();
        busy=true;nextPoll=System.currentTimeMillis()+30_000;
        boolean pull=forcePull,publish=forcePublish;
        forcePull=false;forcePublish=false;
        long requested=(!ready||pull||publish)?-1:CosmeticProfile.catalogRevision();
        var request=HttpRequest.newBuilder(URI.create(BASE+"/api/catalog?rev="+requested))
            .timeout(Duration.ofSeconds(15)).GET().build();
        HTTP.sendAsync(request,HttpResponse.BodyHandlers.ofString()).whenComplete((response,error)->client.execute(()->{
            busy=false;
            if(error!=null||response==null||response.statusCode()!=200){
                status="Catalogue relay unavailable. Keeping the last saved catalogue.";
                if(pull||publish)feedback(status);return;
            }
            try{
                if(response.body().length()>1_100_000)throw new IllegalArgumentException("Catalogue too large");
                var json=JsonParser.parseString(response.body()).getAsJsonObject();
                long revision=json.get("revision").getAsLong();if(revision<0)throw new IllegalArgumentException("Invalid revision");
                long local=CosmeticProfile.catalogRevision();
                remoteRevision=revision;ready=true;
                Map<String,String> entries=null;
                if(json.has("entries")&&json.get("entries").isJsonObject()){
                    entries=new TreeMap<>();
                    for(var entry:json.getAsJsonObject("entries").entrySet()){
                        if(!entry.getValue().isJsonPrimitive()||!entry.getValue().getAsJsonPrimitive().isString())throw new IllegalArgumentException("Invalid entry");
                        String value=entry.getValue().getAsString();
                        if(!CosmeticProfile.validSharedCatalogEntry(entry.getKey(),value))throw new IllegalArgumentException("Invalid entry");
                        entries.put(entry.getKey(),value);
                    }
                }
                if(publish&&developer){conflict=false;publish(revision);return;}
                if(!pull&&revision<local){status="Older remote catalogue ignored; keeping the last verified revision.";if(developer&&!conflict){conflict=true;feedback(status);}return;}
                if(developer&&!pull&&revision!=local&&CosmeticProfile.catalogDirty()){
                    if(!conflict)feedback("Catalogue changed elsewhere. Use /bmap cosmetics catalog pull to load it or catalog publish to replace it with your current draft.");
                    conflict=true;return;
                }
                // First rollout: the developer's existing local catalogue becomes the initial published snapshot.
                if(developer&&!pull&&revision==0&&local==0&&!CosmeticProfile.sharedCatalogSnapshot().isEmpty()){
                    conflict=false;publish(0);return;
                }
                if(entries!=null&&(pull||revision!=local)){
                    if(!CosmeticProfile.applySharedCatalog(revision,entries,!developer))throw new IllegalStateException("Could not save catalogue");
                    conflict=false;
                    status="Catalogue updated to revision "+revision+".";
                    if(pull||revision>local)feedback(status);
                    if(client.gui.screen() instanceof PartyGamesMenuScreen screen)screen.catalogueChanged();
                }else if(revision==local)conflict=false;
                status="Catalogue in sync (revision "+revision+").";
            }catch(RuntimeException e){status="Could not validate the catalogue; last saved version retained.";if(pull||publish)feedback(status);}
        }));
    }
    private static void publish(long base){
        if(!PartyGamesClient.authorizedDeveloper()||busy)return;
        Map<String,String> entries=CosmeticProfile.sharedCatalogSnapshot();
        JsonObject payload=new JsonObject(),values=new JsonObject();
        entries.forEach(values::addProperty);payload.add("entries",values);payload.addProperty("baseRevision",base);
        if(payload.toString().length()>1_000_000){feedback("Catalogue too large to publish.");nextPublish=System.currentTimeMillis()+30_000;return;}
        busy=true;nextPublish=System.currentTimeMillis()+5_000;
        var c=Minecraft.getInstance();
        PartyRewardService.authorizedRequest("/api/admin/catalog",payload).whenComplete((response,error)->c.execute(()->{
            busy=false;
            if(error!=null||response==null){status="Catalogue update pending; could not verify developer account or reach relay.";nextPublish=System.currentTimeMillis()+30_000;return;}
            try{
                var json=JsonParser.parseString(response.body()).getAsJsonObject();
                if(response.statusCode()==409){remoteRevision=json.get("revision").getAsLong();conflict=true;
                    feedback("Catalogue conflict; use /bmap cosmetics catalog pull or catalog publish.");return;}
                if(response.statusCode()!=200){status="Catalogue publish rejected ("+response.statusCode()+").";nextPublish=System.currentTimeMillis()+30_000;return;}
                long revision=json.get("revision").getAsLong();
                if(!CosmeticProfile.acknowledgeSharedCatalog(revision,entries))throw new IllegalStateException("Local save failed");
                remoteRevision=revision;conflict=false;feedback("Published catalogue revision "+revision+". Other players will receive it automatically.");
            }catch(RuntimeException e){status="Could not confirm publish; checking again.";ready=false;nextPoll=0;}
        }));
    }
}
