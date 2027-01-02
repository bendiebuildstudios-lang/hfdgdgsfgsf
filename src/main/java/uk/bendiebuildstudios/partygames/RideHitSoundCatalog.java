package uk.bendiebuildstudios.partygames;

import java.util.List;

/** Curated short vanilla interaction effects; no music or external samples. */
final class RideHitSoundCatalog {
    static final String CLASSIC="ride_sound_classic";
    record Preset(String id,String title,String description,int price,int red,int blue,String event,float pitch,float gain){}
    private static final List<Preset> PRESETS=List.of(
        new Preset(CLASSIC,"Classic / Local","Original sweep or your imported local hit sound",0,0xffff4868,0xff52caff,"",1f,1f),
        new Preset("ride_sound_softclick","Soft Click","A crisp quiet button tap",80,0xff96a7c0,0xff77c9e7,"ui.button.click",1.18f,.72f),
        new Preset("ride_sound_woodsnap","Wood Snap","A short dry wooden knock",100,0xffbb8757,0xffe0b277,"block.wood.hit",1.20f,.86f),
        new Preset("ride_sound_crystal","Crystal Tap","A clean bright amethyst chime",150,0xffb9a1ed,0xff78d8fb,"block.amethyst_block.hit",1.35f,.85f),
        new Preset("ride_sound_pixelping","Pixel Ping","A digital arcade beep",180,0xff81a5f3,0xff68f1d8,"block.note_block.bit",1.35f,.75f),
        new Preset("ride_sound_pop","Bubble Pop","A soft springy pop",120,0xfff98fc1,0xff8ce9b3,"block.slime_block.hit",1.45f,.86f),
        new Preset("ride_sound_reward","Reward Ding","A quick satisfying collectible ping",200,0xffffc35f,0xffb9ed84,"entity.experience_orb.pickup",1.15f,.60f)
    );
    private RideHitSoundCatalog(){}
    static List<Preset> presets(){return PRESETS;}
    static Preset get(String id){return PRESETS.stream().filter(p->p.id().equals(id)).findFirst().orElse(null);}
    static float volume(Preset p,int volume){return p.gain()*Math.max(0,Math.min(100,volume))/100f;}
}
