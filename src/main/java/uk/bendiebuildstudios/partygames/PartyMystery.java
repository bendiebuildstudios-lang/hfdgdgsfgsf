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
    private static int age;
    private static final Random DROP_RANDOM=new Random();
    private static final double DROP_SPACING_SQUARED=16.0;
    private static final MysteryBowDraw BOW_DRAW=new MysteryBowDraw();
    private static int shotAwaitTicks;
    static void resetBow(){BOW_DRAW.reset();shotAwaitTicks=0;}
    static boolean playing(){return PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.MURDER_MYSTERY&&PartyMinigameState.mysteryRoomActive();}
    static List<PartyMapEditor.Point> gold(){return List.copyOf(drops);}
    static Vec3 feet(PlayerState p){
        if(p.botPositionSet)return new Vec3(p.botX,p.botY,p.botZ);
        var e=PartyMinigameState.matchEntity(p);
        return e==null?null:e.position();
    }
    static void begin(List<PlayerState> roster,List<PartyMapEditor.Point> floor,boolean solo){
        age=0;resetBow();drops.clear();floors.clear();floors.addAll(floor);Collections.shuffle(floors);
        if(solo&&roster.size()==1){var only=roster.get(0);only.role="killer".equals(practiceRole)?"KILLER":"INNOCENT";only.score=0;return;}
        int local=roster.indexOf(PartyMinigameState.player(PartyMinigameState.localPlayerId()));
        var killer=roster.get(PartyMysteryRules.killerIndex(roster.size(),local,solo,practiceRole,new Random()));
        for(var p:roster){
            p.role=p==killer?"KILLER":"INNOCENT";p.score=0;
            if(solo&&p.id.startsWith("practice-bot")&&!p.botPositionSet&&!floor.isEmpty()){
                var spot=floors.get(0);p.botPositionSet=true;p.botX=spot.x()+.5;p.botY=spot.y()+1;p.botZ=spot.z()+.5;
            }
        }
        // First refill occurs after the mapped room is active, not before server travel.
    }
    private static void refill(int count){
        var level=Minecraft.getInstance().level;if(level==null)return;
        var candidates=MurderRoomScope.spawnFloors();
        int goal=Math.min(32,Math.max(4,count*3));
        if(candidates.isEmpty()||drops.size()>=goal)return;
        int tries=Math.min(192,candidates.size()),start=DROP_RANDOM.nextInt(candidates.size());
        for(int attempt=0;attempt<tries;attempt++){
            var f=candidates.get((start+attempt)%candidates.size());
            if(drops.contains(f))continue;
            boolean spaced=true;
            for(var old:drops){
                double dx=f.x()-old.x(),dy=f.y()-old.y(),dz=f.z()-old.z();
                if(dx*dx+dy*dy+dz*dz<DROP_SPACING_SQUARED){spaced=false;break;}
            }
            if(!spaced||!MysteryRoomFloors.walkable(level,new BlockPos(f.x(),f.y(),f.z())))continue;
            drops.add(f);
            return; // exactly one new coin per interval, including initial population.
        }
    }
    static boolean tick(List<PlayerState> roster){
        age++;int before=drops.size();boolean changed=false;
        if(age%4!=0)return before!=drops.size();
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
        if(age>=20&&(age-20)%40==0)refill(roster.size());
        return changed||before!=drops.size();
    }
    static void chime(int count){PartyGamesAudio.playMinecraftSound(count==10?"entity.player.levelup":"entity.experience_orb.pickup",1f);}
    private static boolean armed(PlayerState me){return me!=null&&me.alive&&PartyMysteryRules.armed(me.role,me.score)&&shotAwaitTicks<=0;}
    static ItemStack hand(){
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        if(!playing()||me==null||!me.alive)return ItemStack.EMPTY;
        if("KILLER".equals(me.role))return new ItemStack(Items.IRON_SWORD);
        return armed(me)?new ItemStack(Items.BOW):ItemStack.EMPTY;
    }
    /** Negative means not drawing. Only the render-scope vanilla bow mixin reads this. */
    static int bowDrawTicks(){
        var mc=Minecraft.getInstance();
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        return playing()&&armed(me)&&mc.gui.screen()==null&&mc.options.keyUse.isDown()&&BOW_DRAW.drawing()?BOW_DRAW.ticks():-1;
    }
    static void release(){
        var mc=Minecraft.getInstance();
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        if(me==null||!PartyMysteryRules.armed(me.role,me.score))shotAwaitTicks=0;
        else if(shotAwaitTicks>0)shotAwaitTicks--;
        if(BOW_DRAW.tick(mc.options.keyUse.isDown(),playing()&&mc.gui.screen()==null&&armed(me))){
            // Consume only when the authoritative round owner resolves the action.
            shotAwaitTicks=40;
            PartyGamesAudio.playMinecraftSound("entity.arrow.shoot",1f);
            PartyMinigameState.requestAction("shoot",null);
        }
    }
    static void input(boolean bow){
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        if(!playing()||me==null||!me.alive)return;
        if(bow){
            BOW_DRAW.press(armed(me)&&Minecraft.getInstance().gui.screen()==null);
            return;
        }
        // Cancel immediately and prevent the held use key from re-opening the draw.
        // No shoot request, gold deduction, or real inventory mutation happens here.
        if(BOW_DRAW.cancel())return;
        PartyMinigameState.swingVirtualWeapon();
        if("KILLER".equals(me.role))PartyMinigameState.requestAction("slash",null);
    }
    /** Fixed virtual weapon slot plus separate one-arrow ammo indicator. The real
     * nine inventory slots are never altered or read. */
    static void renderHotbar(net.minecraft.client.gui.GuiGraphicsExtractor g,Minecraft mc,PlayerState me){
        if(!playing()||me==null)return;
        int cell=20,barX=g.guiWidth()/2-90,barY=g.guiHeight()-29;
        ItemStack weapon=hand();
        for(int i=0;i<9;i++){
            int x=barX+i*cell;
            g.fill(x,barY,x+19,barY+27,i==0&&me.alive?0xFFFFD84D:0xFF39435A);
            g.fill(x+1,barY+1,x+18,barY+20,0xDE151923);
            if(i==0&&!weapon.isEmpty())g.item(weapon,x+1,barY+2);
            if(i==1&&armed(me)){
                g.item(new ItemStack(Items.ARROW),x+1,barY+2);
                g.centeredText(mc.font,net.minecraft.network.chat.Component.literal("1"),x+14,barY+12,0xFFFFFFFF);
            }
            g.centeredText(mc.font,net.minecraft.network.chat.Component.literal(i==0?"1":i==1?"•":String.valueOf(i+1)),x+9,barY+20,0xFFB8C1D4);
        }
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
