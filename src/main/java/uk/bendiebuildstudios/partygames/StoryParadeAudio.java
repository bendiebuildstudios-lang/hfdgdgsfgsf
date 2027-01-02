package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Local-only mix using owner-provided installed clips and ordinary game effects.
 * No network requests, forced player movement, or replacement of original audio. */
final class StoryParadeAudio {
    private static final Map<Integer,Cue> MOVING=new HashMap<>();
    private static final Map<String,Cue> EFFECTS=new HashMap<>();
    private static final Set<String> FIRED=new HashSet<>();
    private static Cue background;
    private StoryParadeAudio(){}
    private static boolean available(String id){
        return Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("partygames","sounds/"+id+".ogg")).isPresent();
    }
    private static String installed(int scene){
        String direct=String.format(Locale.ROOT,"events/story_parade_%02d",scene+1);
        if(available(direct))return direct;
        // Reuse only specifically matching clips already provided with the existing parade.
        String existing=switch(scene){case 0->"events/parade_woody_music";case 4->"events/parade_float_02";case 9->"events/parade_float_06";case 15,18,21,27,32->"events/parade_float_03";case 19->"events/parade_float_05";case 25->"events/parade_float_07";case 29->"events/parade_heroes6";default->"";};
        return !existing.isBlank()&&available(existing)?existing:"";
    }
    static void stop(){
        var sm=Minecraft.getInstance().getSoundManager();
        for(var c:MOVING.values())try{sm.stop(c);}catch(RuntimeException ignored){}
        for(var c:EFFECTS.values())try{sm.stop(c);}catch(RuntimeException ignored){}
        if(background!=null){try{sm.stop(background);}catch(RuntimeException ignored){}background=null;}
        MOVING.clear();EFFECTS.clear();FIRED.clear();
    }
    private static final class Cue extends AbstractTickableSoundInstance {
        Cue(String ns,String id,ParadeTimeline.Pose p,boolean loop,boolean global){
            super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(ns,id)),(loop||id.equals("events/story_finale_rain")||id.equals("events/story_parade_finale")||id.equals("events/parade_clubhouse_spell")||id.equals("events/parade_finale"))?SoundSource.MUSIC:SoundSource.PLAYERS,RandomSource.create());
            looping=loop;delay=0;relative=global;attenuation=SoundInstance.Attenuation.NONE;pitch=1;set(p,global?.45f:.8f);
        }
        void set(ParadeTimeline.Pose p,float gain){if(p!=null){x=p.x();y=p.y()+1;z=p.z();}volume=Math.max(0,Math.min(1,gain));}
        @Override public void tick(){if(!PartyParade.active())stop();}
    }
    private record Audible(StoryParadeTimeline.SceneFrame frame,double distance,String id){}
    static void tick(StoryParadeTimeline timeline,long ms,ParadeTimeline.Pose center){
        if(timeline==null||ms<0)return;
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        var sm=mc.getSoundManager();
        long age=timeline.finaleAge(ms);
        if(age>=0){
            for(var c:MOVING.values())try{sm.stop(c);}catch(RuntimeException ignored){}MOVING.clear();
            if(background!=null){try{sm.stop(background);}catch(RuntimeException ignored){}background=null;}
            // Optional owner-installed finale recording; do not invent or download music.
            effect(age,0,"finale","events/story_parade_finale",center,false);
            finaleEffect(age,8_000,"magic","block.enchantment_table.use",center);
            effect(age,8_000,"mickeyspell","events/parade_clubhouse_spell",center,false);
            finaleEffect(age,15_000,"drone","block.beacon.ambient",center);
            finaleEffect(age,24_000,"arrival","entity.ender_dragon.growl",center);
            finaleEffect(age,34_000,"beam","entity.guardian.attack",center);
            finaleEffect(age,45_000,"shield","block.beacon.activate",center);
            finaleEffect(age,70_000,"button","block.stone_button.click_on",center);
            finaleEffect(age,74_000,"ruin","entity.generic.explode",center);
            finaleEffect(age,84_000,"rain","weather.rain",center);
            finaleEffect(age,96_000,"rift","block.portal.travel",center);
            finaleEffect(age,104_000,"rocket","entity.firework_rocket.launch",center);
            finaleEffect(age,124_000,"bubble","block.bubble_column.upwards_inside",center);
            finaleEffect(age,136_000,"grow","block.enchantment_table.use",center);
            finaleEffect(age,152_000,"rewind","block.portal.travel",center);
            finaleEffect(age,174_000,"snap","entity.firework_rocket.twinkle",center);
            finaleEffect(age,184_000,"fireworks","entity.firework_rocket.blast",center);
            effect(age,184_000,"endmusic","events/parade_finale",center,false);
            finaleEffect(age,204_000,"bow","block.beacon.deactivate",center);
            return;
        }
        var audible=new ArrayList<Audible>();
        for(var f:timeline.frames(ms)){
            double d=Math.sqrt(mc.player.distanceToSqr(f.pose().x(),f.pose().y()+1,f.pose().z()));
            if(d>36)continue;String id=installed(f.index());
            if(!id.isBlank())audible.add(new Audible(f,d,id));
            // Non-musical game effects, issued once per group at its entrance cue.
            String nativeFx=switch(f.index()){
                case 0->"entity.horse.ambient";case 2->"entity.firework_rocket.blast";case 4->"entity.boat.paddle_water";case 8,13,29->"block.enchantment_table.use";case 9->"entity.player.attack.knockback";case 14,24->"entity.phantom.flap";case 15,18,32->"entity.guardian.attack";case 20->"block.iron_door.open";case 23->"block.note_block.hat";case 26,33->"entity.ender_dragon.growl";case 27->"entity.iron_golem.attack";default->"";};
            if(!nativeFx.isBlank()){
                long k=Math.max(0,f.elapsed()/8000);
                effect(f.elapsed(),k*8000+1800,"group_"+f.index()+"_"+k,nativeFx,f.pose(),true);
            }
        }
        if(available("events/parade")){
            if(background==null){try{background=new Cue("partygames","events/parade",null,true,true);background.set(null,.25f);sm.play(background);}catch(RuntimeException ignored){background=null;}}
            else background.set(null,audible.isEmpty()?.29f:.12f);
        }
        audible.sort(Comparator.comparingDouble(Audible::distance).thenComparingInt(a->a.frame.index()));
        Set<Integer> keep=new HashSet<>();Set<String> used=new HashSet<>();
        for(var a:audible){
            if(keep.size()>=2)break;
            if(!used.add(a.id()))continue;
            int index=a.frame.index();keep.add(index);float gain=(float)(.76*Math.max(0,1-a.distance/40));
            var c=MOVING.get(index);
            if(c==null){try{c=new Cue("partygames",a.id(),a.frame.pose(),true,false);c.set(a.frame.pose(),gain);MOVING.put(index,c);sm.play(c);}catch(RuntimeException ignored){}}
            else c.set(a.frame.pose(),gain);
        }
        for(var it=MOVING.entrySet().iterator();it.hasNext();){var e=it.next();if(!keep.contains(e.getKey())){try{sm.stop(e.getValue());}catch(RuntimeException ignored){}it.remove();}}
        // Expired one-shots are discarded, but FIRED remembers the cue for this session.
        EFFECTS.entrySet().removeIf(e->!sm.isActive(e.getValue())&&FIRED.contains(e.getKey()));
    }
    private static void finaleEffect(long age,long when,String key,String fallback,ParadeTimeline.Pose p){
        String id="events/story_finale_"+key;boolean installed=available(id);effect(age,when,key,installed?id:fallback,p,!installed);
    }
    private static void effect(long age,long when,String key,String id,ParadeTimeline.Pose pose,boolean vanilla){
        if(age<when||age-when>1800||FIRED.contains(key)||pose==null||!vanilla&&!available(id))return;
        var mc=Minecraft.getInstance();if(mc.player==null||mc.player.distanceToSqr(pose.x(),pose.y(),pose.z())>96*96)return;
        FIRED.add(key);
        try{
            var c=new Cue(vanilla?"minecraft":"partygames",id,pose,false,false);
            EFFECTS.put(key,c);mc.getSoundManager().play(c);
        }catch(RuntimeException ignored){}
    }
}
