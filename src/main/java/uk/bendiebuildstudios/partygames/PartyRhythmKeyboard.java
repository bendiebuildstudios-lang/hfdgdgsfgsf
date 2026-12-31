package uk.bendiebuildstudios.partygames;

import java.util.ArrayDeque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import uk.bendiebuildstudios.partygames.mixin.KeyboardHeroClickInvoker;
import uk.bendiebuildstudios.partygames.mixin.KeyboardHeroHotbarInvoker;

/**
 * Opt-in server keyboard bridge. Each successful human hit queues exactly one ordinary
 * vanilla mouse action with a captured pitch slot selected. No custom packets, no
 * autonomous playback, no actions on misses or in another item context.
 */
final class PartyRhythmKeyboard {
    private static ItemStack[] captured;
    private static Object capturedWorld;
    private static int savedSlot=-1;
    private static boolean session;
    private static long warningAt;
    private static final ArrayDeque<RhythmEngine.Note> pending=new ArrayDeque<>();
    private PartyRhythmKeyboard(){}
    static boolean bind(Minecraft mc,boolean explicit){
        if(mc.player==null||mc.level==null)return false;
        var inv=mc.player.getInventory();int selected=inv.getSelectedSlot();ItemStack held=inv.getItem(selected);
        if(held.isEmpty())return false;
        String label=held.getHoverName().getString().toLowerCase(Locale.ROOT);
        if(!explicit&&!label.contains("keyboard")&&!label.contains("piano"))return false;
        ItemStack[] slots=new ItemStack[9];for(int i=0;i<9;i++)slots[i]=inv.getItem(i).copy();
        captured=slots;capturedWorld=mc.level;return true;
    }
    static boolean valid(Minecraft mc,int slot){
        if(captured==null||mc.player==null||capturedWorld!=mc.level||slot<0||slot>=9||captured[slot].isEmpty())return false;
        ItemStack actual=mc.player.getInventory().getItem(slot);
        return !actual.isEmpty()&&ItemStack.isSameItemSameComponents(captured[slot],actual);
    }
    static boolean ready(Minecraft mc){
        return mc.player!=null&&(valid(mc,mc.player.getInventory().getSelectedSlot())||bind(mc,false));
    }
    static void begin(Minecraft mc){session=ready(mc);savedSlot=session?mc.player.getInventory().getSelectedSlot():-1;pending.clear();warningAt=0;}
    static void end(Minecraft mc){
        pending.clear();
        if(session&&savedSlot>=0&&mc.player!=null&&valid(mc,savedSlot)&&valid(mc,mc.player.getInventory().getSelectedSlot())){
            try{mc.player.getInventory().setSelectedSlot(savedSlot);syncSlot(mc);}catch(RuntimeException ignored){}
        }
        session=false;savedSlot=-1;
        if(capturedWorld!=mc.level){captured=null;capturedWorld=null;}
    }
    static void queue(RhythmEngine.Note n){if(session&&n!=null&&pending.size()<8)pending.add(n);}
    static void flush(Minecraft mc){
        if(!session||mc.player==null||mc.level==null||mc.gui.screen()!=null||!PartyRhythm.playing()){pending.clear();return;}
        while(!pending.isEmpty()){
            RhythmEngine.Note n=pending.removeFirst();int slot=n.slot();
            // Require the currently selected item and the target slot to match the captured keyboard.
            // Looking into air prevents a vanilla click from mining a block or attacking another player.
            if(!valid(mc,mc.player.getInventory().getSelectedSlot())||!valid(mc,slot)||mc.hitResult==null||mc.hitResult.getType()!=HitResult.Type.MISS){
                warn(mc,"Keyboard not ready or crosshair is not on clear air. Hold your registered keyboard and look into empty space.");continue;
            }
            try{
                mc.player.getInventory().setSelectedSlot(slot);
                syncSlot(mc);
                var click=(KeyboardHeroClickInvoker)(Object)mc;
                if(n.high())click.partyGames$keyboardRight();else click.partyGames$keyboardLeft();
            }catch(RuntimeException ex){warn(mc,"Keyboard action unavailable. Use /rhythm keyboard to register the active piano again.");}
        }
    }
    private static void syncSlot(Minecraft mc){if(mc.gameMode!=null)((KeyboardHeroHotbarInvoker)(Object)mc.gameMode).partyGames$syncKeyboardSlot();}
    private static void warn(Minecraft mc,String message){long now=System.currentTimeMillis();if(now-warningAt>2500&&mc.player!=null){warningAt=now;mc.player.sendSystemMessage(Component.literal("§e[Keyboard Warrior] "+message));}}
}
