package uk.bendiebuildstudios.partygames;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Local game feedback: generic distinct in-game effects, no music or external audio. */
final class FortniteArcadeAudio {
    private static final Map<String,Long> LAST=new HashMap<>();
    private FortniteArcadeAudio(){}
    static void play(String cue){
        if(cue==null)return;long now=System.currentTimeMillis();long min=cue.startsWith("pac_")?95:cue.equals("impact")?45:65;
        if(now-LAST.getOrDefault(cue,0L)<min)return;LAST.put(cue,now);
        switch(cue){
            case "good"->sound("block.note_block.pling",1.42f,.55f);
            case "bad"->sound("block.note_block.bass",.72f,.62f);
            case "win"->{sound("entity.player.levelup",1.25f,.52f);sound("block.amethyst_block.chime",1.50f,.28f);}
            case "jump"->sound("entity.slime.jump_small",1.24f,.47f);
            case "impact"->sound("entity.player.attack.strong",1.37f,.38f);
            case "honk"->sound("block.note_block.didgeridoo",1.30f,.68f);
            case "horror"->{sound("entity.warden.sonic_boom",1.2f,.68f);sound("entity.ghast.scream",.72f,.52f);}
            case "static"->sound("block.fire.extinguish",1.7f,.25f);
            case "ambience"->sound("ambient.cave",.80f,.13f);
            case "simon0"->sound("block.note_block.pling",.7f,.45f);
            case "simon1"->sound("block.note_block.pling",.92f,.45f);
            case "simon2"->sound("block.note_block.pling",1.2f,.45f);
            case "simon3"->sound("block.note_block.pling",1.55f,.45f);
            case "bop0"->sound("block.note_block.bass",1.1f,.55f);
            case "bop1"->sound("block.note_block.hat",1.35f,.55f);
            case "bop2"->sound("block.note_block.snare",1.15f,.55f);
            case "bop3"->sound("block.note_block.xylophone",.82f,.55f);
            case "bop4"->sound("block.note_block.bell",1.5f,.55f);
            case "pac_move"->sound("entity.slime.squish_small",1.68f,.20f);
            case "pac_cherry"->sound("entity.experience_orb.pickup",1.72f,.48f);
            case "pac_power"->sound("block.note_block.hat",.86f,.25f);
            default->sound("ui.button.click",1.15f,.36f);
        }
    }
    private static void sound(String path,float pitch,float volume){try{
        var event=SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft",path));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event,pitch,volume));
    }catch(RuntimeException ignored){}}
}
