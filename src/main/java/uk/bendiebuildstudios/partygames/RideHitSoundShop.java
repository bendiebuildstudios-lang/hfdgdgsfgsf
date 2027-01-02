package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Sound-only cosmetic. The ride evaluates/scored every hit before invoking this. */
final class RideHitSoundShop {
    private RideHitSoundShop(){}
    static List<RideShop.Product> products(){return RideHitSoundCatalog.presets().stream().map(p->new RideShop.Product(p.id(),RideShop.Category.SOUND,p.title(),p.description(),p.price(),p.red(),p.blue(),null,"")).toList();}
    static RideShop.Product product(String id){return products().stream().filter(p->p.id().equals(id)).findFirst().orElse(null);}
    static boolean selectClassic(){return RideHitSoundCatalog.CLASSIC.equals(RideShop.equipped(RideShop.Category.SOUND))||CosmeticProfile.buyRideItem(RideHitSoundCatalog.CLASSIC,"sound",0);}
    static String status(String classicStatus){var p=RideHitSoundCatalog.get(RideShop.equipped(RideShop.Category.SOUND));return p==null||p.id().equals(RideHitSoundCatalog.CLASSIC)?classicStatus:p.title()+" (Saber shop)";}
    static boolean playEquipped(int side,boolean perfect,int volume){return play(RideShop.equipped(RideShop.Category.SOUND),side,perfect,volume);}
    static boolean play(String id,int side,boolean perfect,int volume){
        var preset=RideHitSoundCatalog.get(id);if(preset==null||preset.event().isEmpty())return false;
        if(volume<=0)return true;
        try{playEvent(preset.event(),preset.pitch(),RideHitSoundCatalog.volume(preset,volume));return true;}
        catch(RuntimeException ignored){return false;}
    }
    static boolean playClassic(int side,boolean perfect,int volume){
        if(volume<=0)return false;
        float gain=Math.max(0,Math.min(100,volume))/100f;
        try{
            playEvent("entity.player.attack.sweep",side==0?1.13f:1.24f,.95f*gain);
            playEvent("ui.button.click",side==0?1.48f:1.62f,.20f*gain);
            if(perfect)playEvent("block.note_block.hat",1.7f,.18f*gain);
            return true;
        }catch(RuntimeException ignored){return false;}
    }
    private static void playEvent(String event,float pitch,float volume){
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft",event)),pitch,volume));
    }
}
