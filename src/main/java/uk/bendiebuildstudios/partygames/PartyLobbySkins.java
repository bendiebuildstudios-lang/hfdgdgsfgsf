package uk.bendiebuildstudios.partygames;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;

/** Resolves real account textures when a server party member isn't in the tab list.
 * Network and texture loading are asynchronous; the caches are used on the client thread.
 */
final class PartyLobbySkins {
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final Map<String,Resolved> CACHE=new LinkedHashMap<>(32,.75f,true);
    private static final Map<String,Long> RETRY=new LinkedHashMap<>();
    private static final Set<String> PENDING=new HashSet<>();
    private record Resolved(UUID uuid,PlayerSkin skin){}
    private record AccountProfile(GameProfile profile,boolean signedTexture){}
    record Portrait(String name,UUID uuid,PlayerSkin skin,String status){boolean ready(){return skin!=null&&"ready".equals(status);}}
    private static String key(String name){return name.toLowerCase(Locale.ROOT);}
    private static void trim(Map<?,?> map){while(map.size()>128)map.remove(map.keySet().iterator().next());}
    static UUID uuid(PartyServerLobby.Member member){
        if(member.local())return member.uuid();
        var cached=CACHE.get(key(member.name()));
        return cached!=null?cached.uuid():member.uuid();
    }
    static UUID previewId(PartyServerLobby.Member member){
        UUID id=uuid(member);
        return id!=null?id:UUID.nameUUIDFromBytes(("party:"+key(member.name())).getBytes(StandardCharsets.UTF_8));
    }
    private static boolean custom(PlayerSkin skin,UUID id){
        var texture=skin.body().texturePath();
        return !texture.equals(DefaultPlayerSkin.get(id).body().texturePath())&&
            !texture.toString().startsWith("minecraft:textures/entity/player/");
    }
    static PlayerSkin skin(PartyServerLobby.Member member){
        var mc=Minecraft.getInstance();
        if(member.local()&&mc.player!=null)return mc.player.getSkin();
        UUID id=previewId(member);
        PlayerSkin live=null;
        // Keep the real in-world or tab skin if the server has already loaded it.
        if(mc.level!=null){
            for(var player:mc.level.players())if(player.getGameProfile().name().equalsIgnoreCase(member.name())){
                live=player.getSkin();
                if(custom(live,player.getUUID()))return live;
                break;
            }
        }
        if(mc.getConnection()!=null){
            var info=member.uuid()==null?null:mc.getConnection().getPlayerInfo(member.uuid());
            if(info==null)info=mc.getConnection().getOnlinePlayers().stream()
                .filter(p->p.getProfile().name().equalsIgnoreCase(member.name())).findFirst().orElse(null);
            if(info!=null){
                live=info.getSkin();
                if(custom(live,info.getProfile().id()))return live;
            }
        }
        var cached=CACHE.get(key(member.name()));
        if(cached!=null&&cached.skin()!=null)return cached.skin();
        request(member.name());
        return live!=null?live:DefaultPlayerSkin.get(id);
    }
    /** Explicit public-name selection. Never substitutes an unverified preview/default skin. */
    static Portrait portrait(String input){
        String name=input==null?"":input.trim();
        if(!name.matches("[A-Za-z0-9_]{1,16}"))return new Portrait(name,null,null,"invalid");
        var mc=Minecraft.getInstance();String k=key(name);
        if(mc.player!=null&&mc.player.getGameProfile().name().equalsIgnoreCase(name))
            return new Portrait(mc.player.getGameProfile().name(),mc.player.getUUID(),mc.player.getSkin(),"ready");
        if(mc.level!=null)for(var player:mc.level.players())if(player.getGameProfile().name().equalsIgnoreCase(name)){
            var skin=player.getSkin();if(custom(skin,player.getUUID()))return new Portrait(player.getGameProfile().name(),player.getUUID(),skin,"ready");
            break;
        }
        if(mc.getConnection()!=null){
            var info=mc.getConnection().getOnlinePlayers().stream().filter(p->p.getProfile().name().equalsIgnoreCase(name)).findFirst().orElse(null);
            if(info!=null){var skin=info.getSkin();if(custom(skin,info.getProfile().id()))return new Portrait(info.getProfile().name(),info.getProfile().id(),skin,"ready");}
        }
        var cached=CACHE.get(k);
        if(cached!=null&&cached.skin()!=null)return new Portrait(name,cached.uuid(),cached.skin(),"ready");
        long now=System.currentTimeMillis();
        if(RETRY.getOrDefault(k,0L)>now)return new Portrait(name,cached==null?null:cached.uuid(),null,"unavailable");
        request(name);
        return new Portrait(name,cached==null?null:cached.uuid(),null,"pending");
    }
    private static java.util.concurrent.CompletableFuture<JsonObject> json(String url){
        var req=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
            .header("Accept","application/json").GET().build();
        return HTTP.sendAsync(req,HttpResponse.BodyHandlers.ofString()).thenApply(r->{
            if(r.statusCode()!=200||r.body().length()>65536)throw new IllegalStateException("Profile unavailable");
            return JsonParser.parseString(r.body()).getAsJsonObject();
        });
    }
    private static UUID parseId(String id){
        if(!id.matches("[0-9a-fA-F]{32}"))throw new IllegalArgumentException("Invalid profile ID");
        return UUID.fromString(id.substring(0,8)+"-"+id.substring(8,12)+"-"+id.substring(12,16)+"-"+id.substring(16,20)+"-"+id.substring(20));
    }
    private static AccountProfile signedProfile(JsonObject identity,JsonObject session,String requested){
        var id=parseId(identity.get("id").getAsString());
        String name=identity.get("name").getAsString();
        if(!name.equalsIgnoreCase(requested)||!parseId(session.get("id").getAsString()).equals(id))
            throw new IllegalArgumentException("Profile mismatch");
        if(session.has("properties"))for(var element:session.getAsJsonArray("properties")){
            var property=element.getAsJsonObject();
            if(!"textures".equals(property.get("name").getAsString())||!property.has("signature"))continue;
            var textures=new Property("textures",property.get("value").getAsString(),property.get("signature").getAsString());
            return new AccountProfile(new GameProfile(id,name,new PropertyMap(ImmutableMultimap.of("textures",textures))),true);
        }
        // Accounts without a custom skin still have an official default model.
        return new AccountProfile(new GameProfile(id,name),false);
    }
    private static void failed(String key){
        PENDING.remove(key);RETRY.put(key,System.currentTimeMillis()+60000);trim(RETRY);
    }
    private static void request(String name){
        String key=key(name);
        if(!name.matches("[A-Za-z0-9_]{1,16}")||PENDING.size()>=3||PENDING.contains(key)||
            RETRY.getOrDefault(key,0L)>System.currentTimeMillis())return;
        PENDING.add(key);
        var mc=Minecraft.getInstance();
        // Send only the public username to Minecraft's profile service, never
        // the server address, party roster, credentials, or access token.
        json("https://api.mojang.com/users/profiles/minecraft/"+name).thenCompose(identity->{
            String raw=identity.get("id").getAsString();parseId(raw);
            return json("https://sessionserver.mojang.com/session/minecraft/profile/"+raw+"?unsigned=false")
                .thenApply(session->signedProfile(identity,session,name));
        }).whenComplete((account,error)->mc.execute(()->{
            if(error!=null||account==null){failed(key);return;}
            var profile=account.profile();
            if(!account.signedTexture()){CACHE.put(key,new Resolved(profile.id(),DefaultPlayerSkin.get(profile.id())));trim(CACHE);PENDING.remove(key);RETRY.remove(key);return;}
            CACHE.put(key,new Resolved(profile.id(),null));trim(CACHE);
            try{
                mc.getSkinManager().get(profile).whenComplete((result,skinError)->mc.execute(()->{
                    if(skinError!=null||result==null||result.isEmpty()){failed(key);return;}
                    CACHE.put(key,new Resolved(profile.id(),result.get()));trim(CACHE);
                    PENDING.remove(key);RETRY.remove(key);
                }));
            }catch(RuntimeException ignored){failed(key);}
        }));
    }
    private PartyLobbySkins(){}
}
