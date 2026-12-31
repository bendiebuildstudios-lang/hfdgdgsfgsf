package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.net.URI;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Local cross-game costume overrides. Existing per-hall/role skins remain the fallback. */
public final class CharacterWardrobe {
    record Entry(String id,String name,String group,boolean editable){}
    static final List<String> GROUPS=List.of("Parade","Villain Theatre","Bingo Callers","Pets & Battle Pass");
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-character-wardrobe.json");
    private static final LinkedHashMap<String,String> SKINS=new LinkedHashMap<>();
    private static boolean loaded;
    private static String previewId="",previewUrl="";
    private CharacterWardrobe(){}
    static String label(String id){String s=id.replace('_',' ');var words=s.split(" ");var out=new StringBuilder();for(String w:words){if(w.isBlank())continue;if(out.length()>0)out.append(' ');out.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));}return out.toString();}
    static List<Entry> entries(String group){
        var entries=new LinkedHashMap<String,Entry>();
        if(group.equals("Parade"))for(String role:PartyParade.wardrobeRoles())entries.put("parade_"+role,new Entry("parade_"+role,label(role),group,true));
        if(group.equals("Villain Theatre"))for(String role:List.of("cruella","hook","maleficent","queen"))entries.put("stage_"+role,new Entry("stage_"+role,label(role),group,true));
        if(group.equals("Bingo Callers")){
            for(String mode:List.of("british","american","arcade"))entries.put("bingo_"+mode,new Entry("bingo_"+mode,label(mode)+" Caller",group,true));
            for(var theme:PartyGamesImageTheme.Theme.values())entries.put("bingo_image_"+theme.id(),new Entry("bingo_image_"+theme.id(),theme.displayName()+" Caller",group,true));
            entries.put("bingo_snowwoman_olaf",new Entry("bingo_snowwoman_olaf","Olaf (Disney assembly)",group,true));
        }
        if(group.equals("Pets & Battle Pass")){
            entries.put("pet_deadpool_pet",new Entry("pet_deadpool_pet","Deadpool (Battle Pass)",group,true));
            for(String id:CosmeticProfile.npcPets()){
                if(id.equals("deadpool")||id.equals("deadpool_pet"))continue;
                if(id.matches("[a-z0-9_]{1,64}"))entries.put("pet_"+id,new Entry("pet_"+id,label(id),group,true));
            }
            for(String id:List.of("wolf","villager","ender_dragon","mini_bee","toy_duck","axolotl","fox","panda","turtle","parrot","enderman","bee"))
                entries.putIfAbsent("pet_"+id,new Entry("pet_"+id,label(id)+" (mob)",group,false));
        }
        return List.copyOf(entries.values());
    }
    static boolean validUrl(String url){
        if(url==null||url.isBlank()||url.length()>2048)return false;
        try{URI u=URI.create(url);return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null;}
        catch(IllegalArgumentException ignored){return false;}
    }
    private static synchronized void load(){
        if(loaded)return;loaded=true;
        try{if(!Files.isRegularFile(FILE)||Files.size(FILE)>1_048_576)return;
            JsonObject root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for(var e:root.entrySet()){if(SKINS.size()>=512)break;try{String url=e.getValue().getAsString();if(e.getKey().matches("[a-z0-9_]{1,90}")&&validUrl(url))SKINS.put(e.getKey(),url);}catch(RuntimeException ignored){}}
        }catch(Exception ignored){}
    }
    public static synchronized String skin(String id){load();return SKINS.getOrDefault(id,"");}
    static synchronized void preview(String id,String url){previewId=id;previewUrl=url;}
    static synchronized void clearPreview(){previewId=previewUrl="";}
    static synchronized String previewSkin(String id){return id.equals(previewId)?previewUrl:skin(id);}
    static boolean editable(String id){for(String group:GROUPS)if(entries(group).stream().anyMatch(e->e.editable()&&e.id().equals(id)))return true;return false;}
    static synchronized boolean save(String id,String value){
        load();String url=value==null?"":value.strip();
        if(!editable(id)||(!url.isBlank()&&!validUrl(url)))return false;
        String before=SKINS.get(id);if(url.isBlank())SKINS.remove(id);else SKINS.put(id,url);
        try{JsonObject root=new JsonObject();SKINS.forEach(root::addProperty);Files.createDirectories(FILE.getParent());Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,root.toString());try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}clearPreview();return true;}
        catch(Exception e){if(before==null)SKINS.remove(id);else SKINS.put(id,before);return false;}
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("wardrobe").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->{
            if(Minecraft.getInstance().level==null){c.getSource().sendFeedback(Component.literal("§cJoin a world to preview character skins."));return 0;}
            Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new CharacterWardrobeScreen()));return 1;
        });
    }
}
