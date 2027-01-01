package uk.bendiebuildstudios.partygames;

import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.GuardianRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.phys.Vec3;

/** Render-only guardian, beam and finale avatars; never added to the server or client level. */
final class MemoryBuilderShow {
    private static final int LIGHT=15728880;
    private static final Set<String> BEAMS=new HashSet<>(),BLASTS=new HashSet<>();
    private static String session="",avatarKey="";
    private static boolean celebration,impact;
    private static ClientLevel level;
    private static Guardian guardian;
    private static PartySkinPlayer winner;
    private MemoryBuilderShow(){}
    record Flying(Vec3 pos,String texture,float rotationX,float rotationY,float halfSize){}
    static void reset(){
        session="";avatarKey="";BEAMS.clear();BLASTS.clear();celebration=false;impact=false;guardian=null;winner=null;level=null;
    }
    static void tick(MemoryBuilders.GuardianFrame frame){
        var mc=Minecraft.getInstance();if(frame==null||mc.level==null)return;
        if(!session.equals(frame.session())){reset();session=frame.session();}
        if(frame.target()!=null&&frame.effectAge()>=0){
            String key=frame.round()+":"+frame.effectPlot();
            if(BEAMS.add(key))PartyGamesAudio.playMinecraftSound("entity.elder_guardian.curse",1f);
            if(frame.effectAge()>=MemoryBuilderShowRules.BEAM&&BLASTS.add(key)){
                PartyGamesAudio.playMinecraftSound("entity.generic.explode",.85f);
                burst(mc.level,frame.target(),false,Objects.hash(frame.session(),frame.round(),frame.effectPlot()));
            }
        }
        if(frame.champion()!=null&&frame.finaleAge()>=0){
            if(!celebration){
                celebration=true;PartyGamesAudio.playMinecraftSound("entity.firework_rocket.large_blast",1f);
                burst(mc.level,frame.champion().start().add(0,3,0),true,frame.session().hashCode());
            }
            if(frame.finaleAge()>=MemoryBuilderShowRules.IMPACT&&!impact){
                impact=true;PartyGamesAudio.playMinecraftSound("entity.guardian.death",1f);
                PartyGamesAudio.playMinecraftSound("entity.firework_rocket.large_blast",1.1f);
                burst(mc.level,frame.home(),true,frame.session().hashCode()^0x5e5d);
            }
        }
    }
    private static void burst(ClientLevel world,Vec3 pos,boolean fireworks,long seed){
        world.addParticle(ParticleTypes.EXPLOSION_EMITTER,pos.x,pos.y,pos.z,0,0,0);
        Random r=new Random(seed);
        for(int i=0;i<(fireworks?68:38);i++){
            double angle=r.nextDouble()*Math.PI*2,range=.35+r.nextDouble()*1.6;
            world.addParticle(fireworks?ParticleTypes.FIREWORK:ParticleTypes.CLOUD,pos.x+Math.cos(angle)*range,pos.y+r.nextDouble()*1.2,pos.z+Math.sin(angle)*range,
                Math.cos(angle)*(.05+r.nextDouble()*.17),.08+r.nextDouble()*.22,Math.sin(angle)*(.05+r.nextDouble()*.17));
        }
    }
    static List<Flying> flying(MemoryBuilders.GuardianFrame frame){
        if(frame==null||frame.target()==null||frame.effectAge()<MemoryBuilderShowRules.BEAM)return List.of();
        double t=(frame.effectAge()-MemoryBuilderShowRules.BEAM)/20d;
        if(t<0||t>(MemoryBuilderShowRules.SLOT-MemoryBuilderShowRules.BEAM)/20d)return List.of();
        List<Flying> out=new ArrayList<>();
        var blocks=frame.shattered();
        int stride=Math.max(1,(blocks.size()+109)/110);
        for(int i=0;i<blocks.size();i+=stride){
            var block=blocks.get(i);BlockPos pos=block.pos();
            Random r=new Random(Objects.hash(frame.session(),frame.round(),frame.effectPlot(),pos.asLong()));
            double px=pos.getX()+.5,pz=pos.getZ()+.5,py=pos.getY()+.12;
            double dx=px-frame.target().x,dz=pz-frame.target().z;
            double len=Math.hypot(dx,dz),angle=r.nextDouble()*Math.PI*2;
            double vx=(len<.05?Math.cos(angle):dx/len)*(.9+r.nextDouble()*3.0)+(r.nextDouble()-.5);
            double vz=(len<.05?Math.sin(angle):dz/len)*(.9+r.nextDouble()*3.0)+(r.nextDouble()-.5);
            double vy=2.7+r.nextDouble()*3.4;
            double ny=py+vy*t-3.0*t*t;
            float scale=(float)(.48*(1.0-MemoryBuilderShowRules.clamp(t/1.65)*.65));
            out.add(new Flying(new Vec3(px+vx*t,ny,pz+vz*t),block.texture(),(float)(r.nextDouble()*240*t),(float)(r.nextDouble()*360*t),scale));
        }
        return List.copyOf(out);
    }
    private static Guardian newGuardian(ClientLevel level){
        var holder=BuiltInRegistries.ENTITY_TYPE.get(Identifier.fromNamespaceAndPath("minecraft","guardian")).orElseThrow().value();
        @SuppressWarnings("unchecked") var type=(EntityType<? extends Guardian>)(EntityType<?>)holder;
        Guardian g=new Guardian(type,level);g.setId(-86401);return g;
    }
    private static PartySkinPlayer newWinner(ClientLevel level,MemoryBuilders.ChampionView c){
        Minecraft mc=Minecraft.getInstance();UUID id=c.skin();
        var profile=level.players().stream().filter(p->p.getUUID().equals(id)).map(p->p.getGameProfile()).findFirst().orElse(null);
        if(profile==null&&mc.getConnection()!=null)profile=mc.getConnection().getOnlinePlayers().stream().filter(p->p.getProfile().id().equals(id)).map(p->p.getProfile()).findFirst().orElse(null);
        if(profile==null){
            String name=c.name().replaceAll("[^A-Za-z0-9_]","_");if(name.isBlank())name="Builder";if(name.length()>16)name=name.substring(0,16);
            profile=new com.mojang.authlib.GameProfile(id,name);
        }
        var npc=new PartySkinPlayer(level,profile);npc.setId(-86402);return npc;
    }
    private static float yaw(Vec3 from,Vec3 to){return (float)Math.toDegrees(Math.atan2(-(to.x-from.x),to.z-from.z));}
    static void extract(LevelRenderState states,MemoryBuilders.GuardianFrame frame){
        var mc=Minecraft.getInstance();if(frame==null||mc.level==null)return;
        if(level!=mc.level){guardian=null;winner=null;avatarKey="";level=mc.level;}
        Vec3 home=frame.home();
        int finale=frame.finaleAge();var champion=frame.champion();
        Vec3 guardianPos=home.add(0,.16*Math.sin(mc.level.getGameTime()*.11),0);
        Vec3 push=new Vec3(1,0,0);
        if(champion!=null){
            var offset=home.subtract(champion.start());double flat=Math.hypot(offset.x,offset.z);
            if(flat>.01)push=new Vec3(offset.x/flat,0,offset.z/flat);
            if(finale>=MemoryBuilderShowRules.IMPACT){
                double recoil=MemoryBuilderShowRules.recoilProgress(finale);
                guardianPos=guardianPos.add(push.scale(recoil*11)).add(0,recoil*2.8-recoil*recoil*12.5,0);
            }
        }
        try{
            if(champion==null||finale<MemoryBuilderShowRules.IMPACT+35){
                if(guardian==null)guardian=newGuardian(mc.level);
                var look=frame.target()!=null?frame.target():champion!=null?champion.start():mc.player!=null?mc.player.getEyePosition(1f):home.add(0,0,1);
                guardian.setPos(guardianPos.x,guardianPos.y,guardianPos.z);
                float y=yaw(guardianPos,look);
                guardian.setYRot(y);guardian.setYHeadRot(y);guardian.yBodyRot=y;
                guardian.setXRot(champion!=null&&finale>=MemoryBuilderShowRules.IMPACT?35f:0f);
                var raw=mc.getEntityRenderDispatcher().extractEntity(guardian,1f);
                raw.x=guardianPos.x;raw.y=guardianPos.y;raw.z=guardianPos.z;raw.lightCoords=LIGHT;
                if(raw instanceof GuardianRenderState g){
                    float scale=1.75f;g.scale*=scale;g.tailAnimation=(float)(mc.level.getGameTime()*.17);g.spikesAnimation=frame.target()!=null?1f:.72f;
                    Vec3 eye=guardian.getEyePosition(1f);g.eyePosition=new Vec3(guardianPos.x,guardianPos.y+(eye.y-guardianPos.y)*scale,guardianPos.z);
                    g.lookAtPosition=look;g.lookDirection=look.subtract(g.eyePosition).normalize();
                    // Native GuardianRenderer supplies the original vanilla beam, no physical attack or target entity.
                    if(frame.target()!=null&&frame.effectAge()<MemoryBuilderShowRules.BEAM){
                        g.attackTargetPosition=frame.target();g.attackTime=frame.effectAge();g.attackScale=(float)Math.min(1,(frame.effectAge()+1)/(double)MemoryBuilderShowRules.BEAM);
                    }else{g.attackTargetPosition=null;g.attackTime=0;g.attackScale=0;}
                }
                states.entityRenderStates.add(raw);
            }
        }catch(RuntimeException ignored){}
        if(champion==null||finale<0)return;
        try{
            String key=frame.session()+":"+champion.skin();
            if(winner==null||!avatarKey.equals(key)){winner=newWinner(mc.level,champion);avatarKey=key;}
            Vec3 impactPoint=home.add(0,-.95,0).subtract(push.scale(.65));
            double t=MemoryBuilderShowRules.tackleProgress(finale);
            Vec3 place=champion.start().lerp(impactPoint,t).add(0,Math.sin(Math.PI*t)*2.2,0);
            if(finale>=MemoryBuilderShowRules.IMPACT){
                double coast=MemoryBuilderShowRules.smooth((finale-MemoryBuilderShowRules.IMPACT)/22d);
                place=impactPoint.add(push.scale(coast*3.0)).add(0,-coast*2.0,0);
            }
            boolean tackle=finale>=34&&finale<MemoryBuilderShowRules.IMPACT+13;
            float facing=yaw(champion.start(),home);
            winner.setPos(place.x,place.y,place.z);
            winner.setPose(tackle?Pose.SWIMMING:Pose.STANDING);
            winner.setYRot(facing);winner.setYHeadRot(facing);winner.yBodyRot=facing;
            winner.setXRot(tackle?-18f:4f);
            winner.attackAnim=tackle?(float)Math.max(0,Math.sin(Math.PI*MemoryBuilderShowRules.clamp((finale-34)/37d))):0f;
            var render=mc.getEntityRenderDispatcher().extractEntity(winner,1f);
            render.x=place.x;render.y=place.y;render.z=place.z;render.lightCoords=LIGHT;
            if(render instanceof LivingEntityRenderState living){living.scale*=3.4f;living.walkAnimationPos=finale*.43f;living.walkAnimationSpeed=finale<MemoryBuilderShowRules.IMPACT?.8f:0;}
            render.nameTag=Component.literal(champion.name()+" WINS!").withColor(0xFFD84D);render.nameTagAttachment=new Vec3(0,7.3,0);
            states.entityRenderStates.add(render);
        }catch(RuntimeException ignored){}
    }
}
