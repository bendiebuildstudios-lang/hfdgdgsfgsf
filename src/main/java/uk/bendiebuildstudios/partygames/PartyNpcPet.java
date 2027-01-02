package uk.bendiebuildstudios.partygames;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelType;

/** Real vanilla humanoid model with a configurable user-supplied skin, not a second animal. */
public final class PartyNpcPet extends PartySkinPlayer {
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final Map<String,PlayerSkin> SKINS=new ConcurrentHashMap<>();
    private static final Set<String> PENDING=ConcurrentHashMap.newKeySet();
    private static final Map<String,Long> RETRY_AT=new ConcurrentHashMap<>();
    private final String pet;
    /** Optional attraction-specific asset; the configured wardrobe URL still wins. */
    private final Identifier rideDefault;
    public PartyNpcPet(ClientLevel level,String pet){this(level,pet,null);}
    PartyNpcPet(ClientLevel level,String pet,Identifier rideDefault){
        super(level,new GameProfile(UUID.nameUUIDFromBytes(("party-pet:"+pet).getBytes(java.nio.charset.StandardCharsets.UTF_8)),pet.length()>16?pet.substring(0,16):pet));
        this.pet=pet;this.rideDefault=rideDefault;
    }
    private String callerHatModel=null;
    /** Only these untracked display entities are equipped; never touch a real player inventory. */
    void syncCallerHat(){
        String model=pet.equals("snowwoman_olaf")?PartyBingoNpc.snowwomanHat():pet.startsWith("caller_")?PartyBingoNpc.callerHat():PartyBingoNpc.screenHat();
        if(java.util.Objects.equals(model,callerHatModel))return;
        var stack=model.isBlank()?net.minecraft.world.item.ItemStack.EMPTY:HeldModel.decode(model,"");
        if(!model.isBlank()&&stack.isEmpty())return; // Retry when the registry is ready.
        setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,stack);
        callerHatModel=model;
    }
    /** Ride display must never substitute an arbitrary default player while a wardrobe skin loads. */
    boolean hasResolvedRideSkin(){
        if(pet==null||!pet.startsWith("wardrobe_parade_"))return false;
        if(rideDefault!=null&&Minecraft.getInstance().getResourceManager().getResource(rideDefault).isPresent())return true;
        String role=pet.substring("wardrobe_parade_".length());
        if(!role.matches("[a-z0-9_]{1,64}"))return false;
        var texture=Identifier.fromNamespaceAndPath("partygames","textures/entity/parade/"+role+".png");
        if(Minecraft.getInstance().getResourceManager().getResource(texture).isPresent())return true;
        try{String url=skinSource();if(url==null||url.isBlank())return false;getSkin();return SKINS.containsKey(url);}catch(RuntimeException ignored){return false;}
    }
    private String skinSource(){
        if(pet.startsWith("wardrobe_preview_"))return CharacterWardrobe.previewSkin(pet.substring("wardrobe_preview_".length()));
        if(pet.startsWith("wardrobe_"))return CharacterWardrobe.skin(pet.substring("wardrobe_".length()));
        if(pet.equals("screen_host")||pet.equals("tutorial_british")){
            String selected=PartyBingoNpc.screenSkin();
            if(!selected.isBlank())return selected;
            if(PartyGamesGameState.mode==PartyGamesGameState.Mode.BRITISH_90)return BRITISH;
            if(PartyGamesGameState.mode==PartyGamesGameState.Mode.IMAGE_5X5&&PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.FORTNITE)return FORTNITE;
            return "";
        }
        if(pet.equals("snowwoman_olaf")){
            String override=CharacterWardrobe.skin("bingo_snowwoman_olaf");
            return override==null||override.isBlank()?PartyDisneySnowWoman.olafSkinUrl():override;
        }
        if(pet.startsWith("caller_")){
            String configured=PartyBingoNpc.callerSkin();
            if(!configured.isBlank())return configured;
            return "";
        }
        if(pet.startsWith("launcher_"))return GameLaunchers.skinSource(pet.substring(9));
        // A wardrobe override changes only an already humanoid cosmetic's skin,
        // never the original catalog entry, equipment, unlocks, or species/animations.
        if(CosmeticProfile.isNpcPet(pet)){
            String key=pet.equals("deadpool")?"deadpool_pet":pet;
            String override=CharacterWardrobe.skin("pet_"+key);
            if(override!=null&&!override.isBlank())return override;
        }
        String value=CosmeticProfile.npcSkin(pet);
        return pet.equals("deadpool_pet")&&value.isBlank()?CosmeticProfile.npcSkin("deadpool"):value;
    }
    private static final String BRITISH="https://cdn.discordapp.com/attachments/1031835444226310196/1587937607562825940/aed9b4f551dec7c1.png?ex=6b36c1a4&is=6b357024&hm=ff998bfc6f24dc9cbaf745db95f8c6e2784562b0cda5f7987da38813540bff37&";
    private static final String FORTNITE="https://cdn.discordapp.com/attachments/1031835444226310196/1587939750877204542/jonesythefirst.png?ex=6b36c3a3&is=6b357223&hm=19d25281dd951a62a12ce7ab0da3a057d13426fb5155b10f1bea4be7648e609f&";
    private static final Identifier DEADPOOL_TEXTURE=Identifier.fromNamespaceAndPath("partygames","textures/entity/npc/deadpool.png");
    private static final PlayerSkin DEADPOOL_SKIN=PlayerSkin.insecure(new ClientAsset.Texture(){
        public Identifier id(){return DEADPOOL_TEXTURE;}
        public Identifier texturePath(){return DEADPOOL_TEXTURE;}
    },null,null,PlayerModelType.WIDE);
    private static final Identifier OLAF_TEXTURE=Identifier.fromNamespaceAndPath("partygames","textures/entity/npc/olaf.png");
    private static final PlayerSkin OLAF_SKIN=PlayerSkin.insecure(new ClientAsset.Texture(){public Identifier id(){return OLAF_TEXTURE;} public Identifier texturePath(){return OLAF_TEXTURE;}},null,null,PlayerModelType.WIDE);
    private PlayerSkin fallbackSkin(){
        if("snowwoman_olaf".equals(pet))return OLAF_SKIN;
        if(rideDefault!=null&&Minecraft.getInstance().getResourceManager().getResource(rideDefault).isPresent()){
            Identifier texture=rideDefault;return PlayerSkin.insecure(new ClientAsset.Texture(){public Identifier id(){return texture;}public Identifier texturePath(){return texture;}},null,null,PlayerModelType.WIDE);
        }
        String role=pet.startsWith("wardrobe_preview_")?pet.substring("wardrobe_preview_".length()):pet.startsWith("wardrobe_")?pet.substring("wardrobe_".length()):"";
        if(role.equals("bingo_snowwoman_olaf"))return OLAF_SKIN;
        if(role.equals("pet_deadpool_pet"))return DEADPOOL_SKIN;
        if(role.startsWith("stage_")||role.startsWith("parade_")){
            String folder=role.startsWith("stage_")?"stage":"parade",name=role.substring(folder.length()+1);
            if(name.matches("[a-z0-9_]{1,64}")){
                Identifier texture=Identifier.fromNamespaceAndPath("partygames","textures/entity/"+folder+"/"+name+".png");
                if(Minecraft.getInstance().getResourceManager().getResource(texture).isPresent())return PlayerSkin.insecure(new ClientAsset.Texture(){public Identifier id(){return texture;}public Identifier texturePath(){return texture;}},null,null,PlayerModelType.WIDE);
            }
        }
        return "deadpool_pet".equals(pet)?DEADPOOL_SKIN:net.minecraft.client.resources.DefaultPlayerSkin.get(getUUID());
    }
    private static java.nio.file.Path skinCache(String url){
        String key=UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/npc-skins/"+key+".png");
    }
    private static void installSkin(String url,NativeImage img,String label){
        try{
            Minecraft.getInstance().execute(()->{
                DynamicTexture texture=null;
                try{
                    Identifier id=Identifier.fromNamespaceAndPath("partygames","npcskins/"+UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                    texture=new DynamicTexture(()->"Party NPC "+label,img);
                    Minecraft.getInstance().getTextureManager().register(id,texture);
                    ClientAsset.Texture skin=new ClientAsset.Texture(){
                        public Identifier id(){return id;}
                        public Identifier texturePath(){return id;}
                    };
                    SKINS.put(url,PlayerSkin.insecure(skin,null,null,PlayerModelType.WIDE));
                }catch(RuntimeException ignored){
                    if(texture==null)img.close();else texture.close();
                }
            });
        }catch(RuntimeException stopped){img.close();}
    }
    @Override public PlayerSkin getSkin(){
        if(pet==null)return super.getSkin();
        final String url;
        try{url=skinSource();}catch(RuntimeException invalidConfig){return fallbackSkin();}
        if(url==null||url.isBlank())return fallbackSkin();
        PlayerSkin cached=SKINS.get(url);
        if(cached!=null)return cached;
        requestSkin(url,pet,Integer.MAX_VALUE);
        return fallbackSkin();
    }
    /** Game launchers reuse the same validated cached texture without constructing any entity. */
    static Identifier launcherTexture(String url){
        if(url==null||url.isBlank())return null;
        PlayerSkin cached=SKINS.get(url);
        if(cached!=null)return cached.body().texturePath();
        requestSkin(url,"Game Launcher",3);
        return null;
    }
    private static void requestSkin(String url,String label,int pendingLimit){
        if(PENDING.size()<pendingLimit&&System.currentTimeMillis()>=RETRY_AT.getOrDefault(url,0L)&&PENDING.add(url)){
            RETRY_AT.put(url,System.currentTimeMillis()+30_000L);
            java.util.concurrent.CompletableFuture.runAsync(()->{
                try{
                    // Persist validated user-supplied skins so a signed URL expiring after a restart does not turn the NPC into Alex.
                    var path=skinCache(url);
                    if(java.nio.file.Files.isRegularFile(path)&&java.nio.file.Files.size(path)<=262144) {
                        try(var input=java.nio.file.Files.newInputStream(path)){
                            var cachedImage=NativeImage.read(input);
                            if(cachedImage.getWidth()==64&&cachedImage.getHeight()==64){installSkin(url,cachedImage,label);return;}
                            cachedImage.close();
                        }catch(Exception ignored){}
                    }
                    URI uri=URI.create(url);
                    if(uri.getHost()==null||!("https".equalsIgnoreCase(uri.getScheme())||"http".equalsIgnoreCase(uri.getScheme())))return;
                    var response=HTTP.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(12)).GET().build(),HttpResponse.BodyHandlers.ofInputStream());
                    try(var input=response.body()){
                        if(response.statusCode()!=200)return;
                        byte[] bytes=input.readNBytes(262145);
                        if(bytes.length>262144)return;
                        var img=NativeImage.read(new java.io.ByteArrayInputStream(bytes));
                        if(img.getWidth()!=64||img.getHeight()!=64){img.close();return;}
                        try{
                            java.nio.file.Files.createDirectories(path.getParent());
                            java.nio.file.Files.write(path,bytes);
                        }catch(java.io.IOException ignored){}
                        installSkin(url,img,label);
                    }
                }catch(Exception ignored){}finally{PENDING.remove(url);}
            });
        }
    }
}
