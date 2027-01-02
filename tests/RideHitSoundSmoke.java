package uk.bendiebuildstudios.partygames;
import java.util.HashSet;
import net.minecraft.client.Minecraft;
public final class RideHitSoundSmoke {
    private static void check(boolean result){if(!result)throw new AssertionError();}
    public static void main(String[] args){
        var sounds=RideHitSoundCatalog.presets();check(sounds.size()==7);
        HashSet<String> ids=new HashSet<>(),events=new HashSet<>();
        for(var p:sounds){check(ids.add(p.id())&&p.price()>=0);if(!p.event().isBlank())check(events.add(p.event())&&p.price()>0);check(Math.abs(RideHitSoundCatalog.volume(p,25)*2-RideHitSoundCatalog.volume(p,50))<.0001);check(RideHitSoundCatalog.volume(p,0)==0f);}
        check(RideHitSoundShop.products().size()==sounds.size());
        check(!RideHitSoundShop.playEquipped(0,true,50)); // classic defers to local/default
        var p=RideHitSoundCatalog.get("ride_sound_crystal");
        Minecraft.getInstance().getSoundManager().sounds.clear();
        check(RideHitSoundShop.play(p.id(),0,true,50));var a=Minecraft.getInstance().getSoundManager().sounds.get(0);
        check(RideHitSoundShop.play(p.id(),1,false,25));var b=Minecraft.getInstance().getSoundManager().sounds.get(1);
        check(a.event().id().path().equals(p.event()));check(a.pitch()==b.pitch());check(Math.abs(a.volume()-2*b.volume())<.0001);
        check(RideHitSoundShop.play(p.id(),0,true,0));check(Minecraft.getInstance().getSoundManager().sounds.size()==2);
        check(CosmeticProfile.buyRideItem(p.id(),"sound",p.price()));check(RideHitSoundShop.playEquipped(0,true,50));check(RideHitSoundShop.status("Local custom").contains(p.title()));
        check(RideHitSoundShop.selectClassic());check(!RideHitSoundShop.playEquipped(0,true,50));check(RideHitSoundShop.status("Local custom").equals("Local custom"));
        check(RideHitSoundShop.playClassic(0,true,50));check(Minecraft.getInstance().getSoundManager().sounds.size()==6);
        System.out.println("Hit sound catalog, exact preview, fixed pitch, gain, selection and classic fallback passed");
    }
}
