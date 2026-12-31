package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.*;
import uk.bendiebuildstudios.partygames.PartyMinigameState.PlayerState;

/** Virtual drops and weapons. Only the round owner resolves pickups and hit tests. */
final class PartyMystery {
    private static final List<PartyMapEditor.Point> floors=new ArrayList<>();
    private static final Set<PartyMapEditor.Point> drops=new LinkedHashSet<>();
    static String practiceRole="random";
    private static int cursor,age;
    private static boolean held;
    private static int drawTicks;
    static boolean playing(){return PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.MURDER_MYSTERY;}
    static List<PartyMapEditor.Point> gold(){return List.copyOf(drops);}
    static Vec3 feet(PlayerState p){
        if(p.botPositionSet)return new Vec3(p.botX,p.botY,p.botZ);
        var e=PartyMinigameState.matchEntity(p);
        return e==null?null:e.position();
    }
    static void begin(List<PlayerState> roster,List<PartyMapEditor.Point> floor,boolean solo){
        cursor=age=drawTicks=0;held=false;drops.clear();floors.clear();floors.addAll(floor);Collections.shuffle(floors);
        int local=roster.indexOf(PartyMinigameState.player(PartyMinigameState.localPlayerId()));
        var killer=roster.get(PartyMysteryRules.killerIndex(roster.size(),local,solo,practiceRole,new Random()));
        for(var p:roster){
            p.role=p==killer?"KILLER":"INNOCENT";p.score=0;
            if(solo&&p.id.startsWith("practice-bot")&&!p.botPositionSet&&!floor.isEmpty()){
                var spot=floors.get(0);p.botPositionSet=true;p.botX=spot.x()+.5;p.botY=spot.y()+1;p.botZ=spot.z()+.5;
            }
        }
        refill(roster.size(),40);
    }
    private static void refill(int count,int limit){
        var level=Minecraft.getInstance().level;if(level==null)return;
        int goal=Math.min(40,Math.max(12,count*4)),tries=Math.min(256,floors.size());
        while(tries-->0&&drops.size()<goal&&limit>0){
            var f=floors.get(cursor++%floors.size());
            BlockPos pos=new BlockPos(f.x(),f.y(),f.z());
            if(level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()||
                !level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty()||
                !level.getBlockState(pos.above(2)).getCollisionShape(level,pos.above(2)).isEmpty())continue;
            if(drops.add(f))limit--;
        }
    }
    static boolean tick(List<PlayerState> roster){
        age++;if(age%4!=0)return false;
        int before=drops.size();boolean changed=false;
        for(var p:roster){
            if(!p.alive||p.botPositionSet||p.score>=PartyMysteryRules.PRICE||!"INNOCENT".equals(p.role))continue;
            Vec3 v=feet(p);if(v==null)continue;
            var it=drops.iterator();
            while(it.hasNext()&&p.score<PartyMysteryRules.PRICE){
                var f=it.next();
                if(v.distanceToSqr(f.x()+.5,f.y()+1,f.z()+.5)<1.35){
                    it.remove();p.score++;changed=true;
                    if(p.id.equals(PartyMinigameState.localPlayerId()))chime(p.score);
                }
            }
        }
        if(age%40==0)refill(roster.size(),3);
        return changed||before!=drops.size();
    }
    static void chime(int count){PartyGamesAudio.playMinecraftSound(count==10?"entity.player.levelup":"entity.experience_orb.pickup",1f);}
    static ItemStack hand(){
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        if(me==null||!me.alive)return ItemStack.EMPTY;
        if("KILLER".equals(me.role))return new ItemStack(Items.IRON_SWORD);
        return PartyMysteryRules.armed(me.role,me.score)?new ItemStack(Items.BOW):ItemStack.EMPTY;
    }
    static void release(){
        if(!held)return;
        if(Minecraft.getInstance().options.keyUse.isDown()){drawTicks=Math.min(20,drawTicks+1);return;}
        held=false;
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        if(drawTicks>=3&&me!=null&&me.alive&&PartyMysteryRules.armed(me.role,me.score)){
            PartyGamesAudio.playMinecraftSound("entity.arrow.shoot",1f);
            PartyMinigameState.requestAction("shoot",null);
        }
        drawTicks=0;
    }
    static void input(boolean bow){
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        if(me==null||!me.alive)return;
        if(bow){
            if(held||!PartyMysteryRules.armed(me.role,me.score))return;held=true;drawTicks=0;return;
        }else{
            if(!held)PartyMinigameState.swingVirtualWeapon();
            if(!"KILLER".equals(me.role))return;
        }
        PartyMinigameState.requestAction(bow?"shoot":"slash",null);
    }
    static void attack(PlayerState actor,String action,List<PlayerState> roster){
        boolean bow=action.equals("shoot");
        if(bow){
            if(!PartyMysteryRules.armed(actor.role,actor.score))return;
            actor.score=0;
        }else if(!action.equals("slash")||!"KILLER".equals(actor.role)||actor.weaponCooldown>0)return;
        var shooter=PartyMinigameState.matchEntity(actor);var world=Minecraft.getInstance().level;
        if(shooter==null||world==null)return;
        var eye=shooter.getEyePosition(1f);var dir=shooter.getLookAngle();
        Vec3 end=eye.add(dir.scale(bow?64:3.3));
        var wall=world.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,shooter));
        if(wall.getType()!=HitResult.Type.MISS)end=wall.getLocation();
        PlayerState hit=null;
        for(var p:roster){
            if(!p.alive||p==actor)continue;
            var pos=feet(p);if(pos==null)continue;
            var box=new AABB(pos.x-.38,pos.y,pos.z-.38,pos.x+.38,pos.y+1.9,pos.z+.38);
            var intercept=box.clip(eye,end);
            if(intercept.isPresent()){end=intercept.get();hit=p;}
        }
        if(bow){actor.hitX=end.x;actor.hitY=end.y;actor.hitZ=end.z;actor.hitSerial++;actor.shotTime=System.currentTimeMillis();}
        if(!PartyMysteryRules.lethal(bow,hit==null?null:hit.role))return;
        var point=feet(hit);if(point==null)return;
        hit.alive=false;hit.deadBody=true;hit.deadX=point.x;hit.deadY=point.y;hit.deadZ=point.z;
        actor.eliminations++;actor.weaponCooldown=20;
    }
    static void write(JsonObject out){
        JsonArray coins=new JsonArray();
        for(var f:drops){JsonArray xyz=new JsonArray();xyz.add(f.x());xyz.add(f.y());xyz.add(f.z());coins.add(xyz);}
        out.add("gold",coins);
    }
    static void read(JsonObject in){
        drops.clear();if(!in.has("gold"))return;
        for(var c:in.getAsJsonArray("gold")){
            var xyz=c.getAsJsonArray();if(drops.size()>=40)break;
            drops.add(new PartyMapEditor.Point(xyz.get(0).getAsInt(),xyz.get(1).getAsInt(),xyz.get(2).getAsInt()));
        }
    }
}
