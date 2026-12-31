package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Round-scoped cosmetic floor loot. Never creates real Minecraft entities or inventory stacks. */
final class HungerGroundLoot {
    static final int CHEST_LIFE=200,DROP_LIFE=100,POP_TICKS=12,MAX=48;
    private static final double PICKUP_RADIUS_SQ=1.44;
    private static final List<Drop> ITEMS=new ArrayList<>();
    record View(String model,int count,Vec3 origin,Vec3 floor,int age,int life){
        Vec3 renderPosition(float partial){
            double t=Math.max(0,Math.min(1,(age+partial)/(double)POP_TICKS));
            double ease=1-Math.pow(1-t,2);
            return origin.lerp(floor,ease).add(0,Math.sin(t*Math.PI)*.4+.12,0);
        }
    }
    private static final class Drop {
        final String model; final Vec3 origin,floor; final int life; final String owner;
        int count,age; boolean ownerReady;
        Drop(String model,int count,Vec3 origin,Vec3 floor,int age,int life,String owner){
            this.model=model;this.count=count;this.origin=origin;this.floor=floor;this.age=age;this.life=life;this.owner=owner;ownerReady=owner.isBlank();
        }
        View view(){return new View(model,count,origin,floor,age,life);}
    }
    private HungerGroundLoot(){}
    static void clear(){ITEMS.clear();}
    static List<View> views(){return ITEMS.stream().map(Drop::view).toList();}
    static boolean hasCapacity(){return ITEMS.size()<MAX;}
    private static Vec3 horizontal(Vec3 direction){
        Vec3 h=new Vec3(direction.x,0,direction.z);
        return h.lengthSqr()<.0001?new Vec3(1,0,0):h.normalize();
    }
    private static Vec3 floor(Vec3 origin,Vec3 offset,double fall){
        var c=Minecraft.getInstance();if(c.level==null||c.player==null)return null;
        Vec3 horizontal=origin.add(offset);
        var side=c.level.clip(new ClipContext(origin,horizontal,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,c.player));
        if(side.getType()!=HitResult.Type.MISS)horizontal=side.getLocation().subtract(offset.normalize().scale(.12));
        var hit=c.level.clip(new ClipContext(horizontal.add(0,.1,0),horizontal.add(0,-fall,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,c.player));
        if(hit.getType()==HitResult.Type.MISS)return null;
        return new Vec3(horizontal.x,hit.getLocation().y,horizontal.z);
    }
    static boolean fromChest(HungerArsenal.Model model,Vec3 chest,Vec3 opener){
        if(model==null||!hasCapacity())return false;
        Vec3 away=horizontal(chest.subtract(opener));
        Vec3 ground=floor(chest,away.scale(.8),8);
        if(ground==null)ground=floor(chest,Vec3.ZERO,8);
        // A virtual chest on a platform can still open even if its model is above an unloaded neighboring surface.
        if(ground==null)ground=chest.add(0,-.6,0);
        ITEMS.add(new Drop(model.id(),1,chest,ground,0,CHEST_LIFE,""));return true;
    }
    static boolean fromPlayer(HungerArsenal.Model model,Vec3 player,Vec3 facing,String owner){
        if(model==null||!hasCapacity())return false;
        Vec3 ground=floor(player,horizontal(facing).scale(1.7),32);
        if(ground==null)ground=floor(player,Vec3.ZERO,32);
        if(ground==null)return false; // do not lose an item when no floor can be resolved
        ITEMS.add(new Drop(model.id(),1,player,ground,0,DROP_LIFE,owner));return true;
    }
    private static double pickupDistance(Vec3 body,Vec3 floor){return body.subtract(0,1,0).distanceToSqr(floor);}
    /** Only host/solo touches inventory. Guests age the received visuals, never award loot. */
    static boolean tickHost(List<PartyMinigameState.PlayerState> players,Function<PartyMinigameState.PlayerState,Vec3> position){
        boolean changed=false;
        for(int i=ITEMS.size()-1;i>=0;i--){
            Drop d=ITEMS.get(i);
            if(++d.age>=d.life){ITEMS.remove(i);changed=true;continue;}
            if(d.age<POP_TICKS)continue;
            var model=HungerArsenal.roundModel(d.model);if(model==null){ITEMS.remove(i);changed=true;continue;}
            if(!d.ownerReady){
                var owner=players.stream().filter(p->p.id.equals(d.owner)).findFirst().orElse(null);
                Vec3 pos=owner==null?null:position.apply(owner);
                if(pos==null||pickupDistance(pos,d.floor)>2.25)d.ownerReady=true;
            }
            PartyMinigameState.PlayerState best=null;int slot=-1;double nearest=PICKUP_RADIUS_SQ;
            for(var p:players){
                if(!p.alive||p.health<=0||p.botPositionSet||p.id.equals(d.owner)&&!d.ownerReady)continue;
                Vec3 pos=position.apply(p);if(pos==null)continue;
                double distance=pickupDistance(pos,d.floor);
                if(distance>nearest)continue;
                int free=HungerRules.stackSlot(p.hotbar,p.hotbarCounts,d.model,model.maxStack());if(free<0)continue;
                if(best!=null&&distance==nearest&&p.id.compareTo(best.id)>=0)continue;
                best=p;slot=free;nearest=distance;
            }
            if(best!=null){
                int existing=d.model.equals(best.hotbar[slot])?best.hotbarCounts[slot]:0;
                int add=Math.min(d.count,model.maxStack()-existing);if(add<=0)continue;
                if(existing>0)best.hotbarCounts[slot]=existing+add;else best.put(slot,d.model,add);
                d.count-=add;changed=true;if(d.count<=0)ITEMS.remove(i);
            }
        }
        return changed;
    }
    static void tickGuest(){for(int i=ITEMS.size()-1;i>=0;i--)if(++ITEMS.get(i).age>=ITEMS.get(i).life)ITEMS.remove(i);}
    private static void vector(JsonObject j,String p,Vec3 v){j.addProperty(p+"x",v.x);j.addProperty(p+"y",v.y);j.addProperty(p+"z",v.z);}
    private static Vec3 vector(JsonObject j,String p){return new Vec3(j.get(p+"x").getAsDouble(),j.get(p+"y").getAsDouble(),j.get(p+"z").getAsDouble());}
    private static boolean valid(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)&&Math.abs(p.x)<=30000000&&Math.abs(p.z)<=30000000&&Math.abs(p.y)<=4096;}
    static JsonArray snapshot(){
        JsonArray array=new JsonArray();for(Drop d:ITEMS){
            JsonObject j=new JsonObject();j.addProperty("model",d.model);j.addProperty("count",d.count);
            vector(j,"o",d.origin);vector(j,"p",d.floor);j.addProperty("age",d.age);j.addProperty("life",d.life);array.add(j);
        }return array;
    }
    static void applySnapshot(JsonArray array){
        ITEMS.clear();if(array==null||array.size()>MAX)return;
        for(var element:array)try{
            var j=element.getAsJsonObject();String id=j.get("model").getAsString();
            var model=HungerArsenal.roundModel(id);if(model==null)continue;
            int age=j.get("age").getAsInt(),life=j.get("life").getAsInt(),count=j.get("count").getAsInt();
            Vec3 origin=vector(j,"o"),floor=vector(j,"p");
            if(!valid(origin)||!valid(floor)||count<1||count>model.maxStack()||age<0||age>=life||life!=DROP_LIFE&&life!=CHEST_LIFE)continue;
            ITEMS.add(new Drop(id,count,origin,floor,age,life,""));
        }catch(RuntimeException ignored){}
    }
}
