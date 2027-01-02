package uk.bendiebuildstudios.partygames;

import java.nio.file.*;
import java.util.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.Rotations;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

/** Local, renderer-only costume stand. Never adds an entity to the actual level. */
final class SmallWorldDolls {
    static final int LIMIT=48;
    record Pose(double x,double y,double z,double scale,double angle,double beat,double nod,int seed,int shirt,int skirt,String role,boolean raised,boolean seated,boolean marching){}
    private record Stand(ArmorStand entity,boolean head){}
    private static final Map<String,Stand> STANDS=new HashMap<>();
    private static final Properties HEADS=new Properties();
    private static final Map<String,ItemStack> HEAD_STACKS=new HashMap<>();
    private static boolean loaded;
    private static ClientLevel level;
    private static Set<String> visible=Set.of();
    private SmallWorldDolls(){}
    private static Path path(){return FabricLoader.getInstance().getConfigDir().resolve("partygames-smallworld-heads.properties");}
    private static synchronized void load(){if(loaded)return;loaded=true;try{if(Files.isRegularFile(path()))try(var in=Files.newInputStream(path())){HEADS.load(in);}}catch(Exception ignored){}}
    private static synchronized String model(String role){load();return HEADS.getProperty(role,HEADS.getProperty("default",""));}
    static ItemStack headStack(String role){return HEAD_STACKS.computeIfAbsent(role,k->HeldModel.decode(model(k),"minecraft:air"));}
    private static List<String> roles(){List<String> out=new ArrayList<>();out.add("default");for(var t:SmallWorldPath.Theme.values())out.add(t.name().toLowerCase(Locale.ROOT));return out;}
    private static synchronized boolean change(String role,String model){
        load();String old=HEADS.getProperty(role);if(model.isBlank())HEADS.remove(role);else HEADS.setProperty(role,model);
        try{Path p=path();Files.createDirectories(p.getParent());Path tmp=p.resolveSibling(p.getFileName()+".tmp");try(var out=Files.newOutputStream(tmp)){HEADS.store(out,"Local Small World doll head item snapshots");}try{Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING);}return true;}
        catch(Exception ex){if(old==null)HEADS.remove(role);else HEADS.setProperty(role,old);return false;}
    }
    private static int edit(FabricClientCommandSource src,String role,boolean clear){
        String key=role.toLowerCase(Locale.ROOT);
        if(!roles().contains(key)){src.sendFeedback(Component.literal("Unknown head role. Use /smallworld head to see the valid scene names."));return 0;}
        if(PartySmallWorld.active()){src.sendFeedback(Component.literal("Stop Small World before editing its costumes."));return 0;}
        var mc=Minecraft.getInstance();String encoded="";
        if(!clear){if(mc.player==null||mc.player.getMainHandItem().isEmpty()){src.sendFeedback(Component.literal("Hold your custom Minecraft head/model first."));return 0;}encoded=HeldModel.encode(mc.player.getMainHandItem());if(encoded.isBlank()){src.sendFeedback(Component.literal("Could not capture that item; hold a player head or resource-pack head model."));return 0;}}
        boolean saved=change(key,encoded);if(saved)clear();
        src.sendFeedback(Component.literal(saved?(clear?"Restored the inherited/default doll head for ":"Saved your held head model for ")+key+". It applies next ride.":"Could not save the model."));return saved?1:0;
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("head").executes(c->{c.getSource().sendFeedback(Component.literal("Hold a custom head, then /smallworld head <role>. /smallworld head clear <role> restores the inherited/default face. Roles: "+String.join(", ",roles())));return 1;})
            .then(ClientCommands.literal("clear").then(ClientCommands.argument("role",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(roles(),b)).executes(c->edit(c.getSource(),StringArgumentType.getString(c,"role"),true))))
            .then(ClientCommands.argument("role",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(roles(),b)).executes(c->edit(c.getSource(),StringArgumentType.getString(c,"role"),false)));
    }
    private static ItemStack dye(ItemStack item,int color){item.set(DataComponents.DYED_COLOR,new DyedItemColor(color&0xffffff));return item;}
    static void begin(ClientLevel world){if(level!=world){clear();level=world;}visible=new HashSet<>();}
    static void end(){STANDS.keySet().retainAll(visible);}
    static void clear(){STANDS.clear();HEAD_STACKS.clear();level=null;visible=Set.of();}
    /** Returns null if no native body was submitted, false for a generated face,
     * or true when a saved custom head is worn by this actual armor stand. */
    static Boolean extract(LevelRenderState state,String key,SmallWorldPath.Node node,Pose p){
        var mc=Minecraft.getInstance();if(mc.level==null||visible.size()>=LIMIT||!visible.add(key))return null;
        try{
            Stand old=STANDS.get(key);
            if(old==null){
                @SuppressWarnings("unchecked")
                EntityType<ArmorStand> type=(EntityType<ArmorStand>)(EntityType<?>)net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft","armor_stand")).orElseThrow().value();
                ArmorStand stand=new ArmorStand(type,mc.level);
                stand.setId(-510000-Math.floorMod(key.hashCode(),100000));stand.setInvisible(true);stand.setNoGravity(true);
                stand.setItemSlot(EquipmentSlot.CHEST,dye(new ItemStack(Items.LEATHER_CHESTPLATE),p.shirt));
                stand.setItemSlot(EquipmentSlot.LEGS,dye(new ItemStack(Items.LEATHER_LEGGINGS),p.skirt));
                stand.setItemSlot(EquipmentSlot.FEET,dye(new ItemStack(Items.LEATHER_BOOTS),0xff5b4d61));
                ItemStack head=headStack(p.role);if(!head.isEmpty())stand.setItemSlot(EquipmentSlot.HEAD,head.copy());
                old=new Stand(stand,!head.isEmpty());STANDS.put(key,old);
            }
            ArmorStand stand=old.entity;
            var scale=stand.getAttribute(Attributes.SCALE);if(scale==null)return null;
            scale.setBaseValue(Math.max(.0625,.53*p.scale));
            double theta=-Math.atan2(node.nz(),node.nx()),c=Math.cos(theta),s=Math.sin(theta);
            double x=node.x()+c*p.x+s*p.z,y=node.y()+p.y-(p.seated?.23*p.scale:0),z=node.z()-s*p.x+c*p.z;
            float yaw=(float)(180+Math.toDegrees(p.angle-theta));stand.setPos(x,y,z);stand.setYRot(yaw);stand.yBodyRot=yaw;stand.setYHeadRot(yaw);
            float beat=(float)p.beat,arm=p.raised?-58f:-12f,stride=p.marching?beat*25:beat*5;
            stand.setHeadPose(new Rotations((float)(p.nod*110),beat*11,0));
            stand.setLeftArmPose(new Rotations(arm+beat*24,0,-12));stand.setRightArmPose(new Rotations(arm-beat*24,0,12));
            stand.setLeftLegPose(new Rotations(p.seated?-68:stride,0,-3));stand.setRightLegPose(new Rotations(p.seated?-68:-stride,0,3));
            var render=mc.getEntityRenderDispatcher().extractEntity(stand,1f);render.x=x;render.y=y;render.z=z;render.lightCoords=15728880;render.nameTag=null;state.entityRenderStates.add(render);return old.head;
        }catch(RuntimeException ex){return null;}
    }
}
