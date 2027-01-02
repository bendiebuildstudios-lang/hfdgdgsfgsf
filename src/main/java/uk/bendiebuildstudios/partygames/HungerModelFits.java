package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import uk.bendiebuildstudios.partygames.CosmeticProfile.HatFit;

/** Visual-only model fits, stored independently of pet fits and damage rules. */
public final class HungerModelFits {
    private HungerModelFits(){}
    static final HatFit DEFAULT=new HatFit(0,1,0,0,0);
    static HatFit saved(String id,String kind){
        var fit=CosmeticProfile.adjustment("hg_"+kind,id);
        if(fit==null&&kind.equals("bullet")&&!id.equals("default"))fit=CosmeticProfile.adjustment("hg_bullet","default");
        return fit==null?DEFAULT:fit;
    }
    static boolean save(String id,String kind,HatFit fit){
        return PartyGamesClient.authorizedDeveloper()&&CosmeticProfile.saveAdjustment("hg_"+kind,id,fit);
    }
    static void applyBullet(PoseStack pose,String id){apply(pose,saved(id,"bullet"));}
    static void applyGun(PoseStack pose,String id){apply(pose,saved(id,"gun"));}
    private static void apply(PoseStack pose,HatFit fit){
        pose.translate(fit.x(),fit.height(),fit.z());
        pose.mulPose(Axis.ZP.rotationDegrees((float)fit.rotation()));
        float s=(float)fit.scale();pose.scale(s,s,s);
    }
    /** Returns whether a matching model transform was pushed; caller must pop. */
    public static boolean pushHeldGun(PoseStack pose){
        if(!PartyMinigameState.active()||PartyMinigameState.game()!=PartyMinigameState.Game.HUNGER_GAMES||PartyMinigameState.hungerSpectating())return false;
        String local=PartyMinigameState.localPlayerId();
        var player=PartyMinigameState.players().stream().filter(p->p.id.equals(local)).findFirst().orElse(null);
        if(player==null||!player.alive)return false;
        var model=HungerArsenal.roundModel(player.item);
        if(model==null||model.type()!=HungerArsenal.Type.GUN)return false;
        var fit=saved(model.id(),"gun");if(fit.equals(DEFAULT))return false;
        pose.pushPose();apply(pose,fit);return true;
    }
}
