package uk.bendiebuildstudios.partygames;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Marks only the extracted, negative-ID parade avatars for a friendly wave.
 * Real player/entity render states are never registered. */
public final class ParadeGuestWave {
    public record Motion(float weight,float phase,boolean right,int avatarId){}
    private static final Map<AvatarRenderState,Motion> MARKED=new IdentityHashMap<>(), PREVIOUS=new IdentityHashMap<>();
    private ParadeGuestWave(){}
    static synchronized void beginFrame(){PREVIOUS.clear();PREVIOUS.putAll(MARKED);MARKED.clear();}
    static synchronized void clear(){MARKED.clear();PREVIOUS.clear();}
    static synchronized void mark(AvatarRenderState avatar,ParadeGuestInteraction.Pose p){
        if(avatar.id>=0||p.wave()<=0||MARKED.size()>=ParadeGuestInteraction.MAX_WAVES)return;
        MARKED.put(avatar,new Motion(p.wave(),p.wavePhase(),p.rightArm(),avatar.id));
    }
    public static synchronized Motion get(AvatarRenderState avatar){
        if(avatar.id>=0)return null;Motion m=MARKED.get(avatar);if(m==null)m=PREVIOUS.get(avatar);return m!=null&&m.avatarId()==avatar.id?m:null;
    }
}
