package uk.bendiebuildstudios.partygames;

import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Temporary client key lease. We never write game options, and release the
 * exact original bindings before the game ends, changes world or opens a GUI. */
final class RhythmControlLease {
    private record Change(KeyMapping mapping,InputConstants.Key original,InputConstants.Key leased){}
    private static final List<Change> CHANGES=new ArrayList<>();
    private static boolean active;
    private static final int[] ALTERNATES={
        GLFW.GLFW_KEY_G,GLFW.GLFW_KEY_H,GLFW.GLFW_KEY_V,GLFW.GLFW_KEY_B,
        GLFW.GLFW_KEY_N,GLFW.GLFW_KEY_M,GLFW.GLFW_KEY_P,GLFW.GLFW_KEY_U,
        GLFW.GLFW_KEY_I,GLFW.GLFW_KEY_O,GLFW.GLFW_KEY_Y,GLFW.GLFW_KEY_PAGE_UP,
        GLFW.GLFW_KEY_PAGE_DOWN,GLFW.GLFW_KEY_HOME,GLFW.GLFW_KEY_END
    };
    private RhythmControlLease(){}
    static void begin(Minecraft mc){
        if(active||mc==null||mc.options==null)return;
        active=true;
        Set<String> used=new HashSet<>();
        for(KeyMapping mapping:mc.options.keyMappings)used.add(mapping.saveString());
        for(KeyMapping mapping:mc.options.keyMappings){
            var original=InputConstants.getKey(mapping.saveString());
            if(original.getType()!=InputConstants.Type.KEYSYM||RhythmKeyInput.letterLane(original.getValue())<0)continue;
            InputConstants.Key alternate=null;
            for(int code:ALTERNATES){
                var candidate=InputConstants.Type.KEYSYM.getOrCreate(code);
                if(!used.contains(candidate.getName())){alternate=candidate;break;}
            }
            if(alternate==null)continue; // the event interceptor still protects the note key.
            clear(mapping);mapping.setKey(alternate);CHANGES.add(new Change(mapping,original,alternate));
            used.add(alternate.getName());
        }
        KeyMapping.resetMapping();
    }
    static void end(){
        if(!active)return;
        for(Change change:CHANGES){
            clear(change.mapping());
            if(change.mapping().saveString().equals(change.leased().getName()))change.mapping().setKey(change.original());
        }
        CHANGES.clear();active=false;KeyMapping.resetMapping();
    }
    static void clear(KeyMapping mapping){mapping.setDown(false);while(mapping.consumeClick()){}}
}
