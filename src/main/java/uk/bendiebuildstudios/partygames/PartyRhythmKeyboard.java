package uk.bendiebuildstudios.partygames;

import java.util.ArrayDeque;
import java.util.Locale;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EquipmentSlot;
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
    private static ItemStack capturedOffhand=ItemStack.EMPTY,capturedHead=ItemStack.EMPTY;
    private static final Path KEYBOARD_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-keyboard-binding.json");
    private static String remembered="";
    private static boolean rememberedLoaded;
    private static ItemStack rememberedStack=ItemStack.EMPTY;
    private static Object rememberedWorld;
    private static long nextObserve;
    private static int savedSlot=-1;
    private static boolean session;
    private static long warningAt;
    private static int dispatched;
    private static String lastIssue="";
    private static final ArrayDeque<RhythmEngine.Note> pending=new ArrayDeque<>();
    private PartyRhythmKeyboard(){}
    private static void loadRemembered(Minecraft mc){
        if(!rememberedLoaded){rememberedLoaded=true;try{if(Files.isRegularFile(KEYBOARD_FILE)&&Files.size(KEYBOARD_FILE)<=65536)remembered=Files.readString(KEYBOARD_FILE);}catch(Exception ignored){}}
        if(rememberedWorld!=mc.level){rememberedWorld=mc.level;rememberedStack=remembered.isBlank()?ItemStack.EMPTY:HeldModel.decode(remembered,"minecraft:air");}
    }
    private static boolean namedKeyboard(ItemStack stack){
        if(stack.isEmpty())return false;String label=stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return label.contains("keyboard")||label.contains("piano");
    }
    private static boolean keyboard(Minecraft mc,ItemStack stack){
        if(namedKeyboard(stack))return true;if(stack.isEmpty())return false;loadRemembered(mc);
        return !rememberedStack.isEmpty()&&ItemStack.isSameItemSameComponents(stack,rememberedStack);
    }
    private static boolean offhandPiano(Minecraft mc,ItemStack stack){
        // User's server piano is specifically a retextured diamond axe in the off-hand.
        return keyboard(mc,stack)||stack.is(Items.DIAMOND_AXE);
    }
    private static boolean harmonica(Minecraft mc,ItemStack stack){
        if(stack.isEmpty())return false;
        return stack.is(Items.DIAMOND_SHOVEL)||stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains("harmonica");
    }
    private static ItemStack head(Minecraft mc){return mc.player.getItemBySlot(EquipmentSlot.HEAD);}
    private static void remember(Minecraft mc,ItemStack stack){
        String encoded=HeldModel.encode(stack);if(encoded.isBlank()||encoded.length()>65536||encoded.equals(remembered))return;
        remembered=encoded;rememberedLoaded=true;rememberedWorld=mc.level;rememberedStack=stack.copyWithCount(1);
        try{Files.createDirectories(KEYBOARD_FILE.getParent());Path tmp=KEYBOARD_FILE.resolveSibling(KEYBOARD_FILE.getFileName()+".tmp");Files.writeString(tmp,encoded);Files.move(tmp,KEYBOARD_FILE,StandardCopyOption.REPLACE_EXISTING);}catch(Exception ignored){}
    }
    static boolean bind(Minecraft mc,boolean explicit){
        if(session||mc.player==null||mc.level==null)return false;
        var inv=mc.player.getInventory();int selected=inv.getSelectedSlot();ItemStack held=inv.getItem(selected),off=mc.player.getOffhandItem(),hat=head(mc);
        boolean offKeyboard=offhandPiano(mc,off),headKeyboard=harmonica(mc,hat),mainKeyboard=keyboard(mc,held);
        if(!offKeyboard&&!headKeyboard&&!mainKeyboard&&!explicit)return false;
        // An equipped instrument takes precedence over the selected pitch slot.
        boolean useOff=offKeyboard||(!headKeyboard&&!mainKeyboard&&explicit&&!off.isEmpty());
        boolean useHead=!useOff&&headKeyboard;
        ItemStack anchor=useOff?off:useHead?hat:held;if(anchor.isEmpty())return false;
        ItemStack[] slots=new ItemStack[9];for(int n=0;n<9;n++)slots[n]=inv.getItem(n).copy();
        captured=slots;capturedWorld=mc.level;capturedOffhand=useOff?off.copy():ItemStack.EMPTY;capturedHead=useHead?hat.copy():ItemStack.EMPTY;
        if(explicit)remember(mc,anchor);
        return true;
    }
    private static boolean sameInstrument(ItemStack expected,ItemStack actual){
        return !actual.isEmpty()&&(ItemStack.isSameItemSameComponents(expected,actual)||(expected.getItem()==actual.getItem()&&expected.getHoverName().getString().equals(actual.getHoverName().getString())));
    }
    static boolean valid(Minecraft mc,int slot){
        if(captured==null||mc.player==null||capturedWorld!=mc.level||slot<0||slot>=9)return false;
        boolean offMode=!capturedOffhand.isEmpty(),headMode=!capturedHead.isEmpty();
        if(offMode&&!sameInstrument(capturedOffhand,mc.player.getOffhandItem()))return false;
        if(headMode&&!sameInstrument(capturedHead,head(mc)))return false;
        ItemStack actual=mc.player.getInventory().getItem(slot);
        if(captured[slot].isEmpty())return (offMode||headMode)&&actual.isEmpty();
        return !actual.isEmpty()&&(ItemStack.isSameItemSameComponents(captured[slot],actual)||((offMode||headMode)&&sameInstrument(captured[slot],actual)));
    }
    private static boolean layoutMatches(Minecraft mc){
        if(captured==null||mc.player==null||capturedWorld!=mc.level)return false;
        if(capturedOffhand.isEmpty()&&offhandPiano(mc,mc.player.getOffhandItem()))return false;
        if(!capturedOffhand.isEmpty()&&!ItemStack.isSameItemSameComponents(capturedOffhand,mc.player.getOffhandItem()))return false;
        if(capturedOffhand.isEmpty()&&capturedHead.isEmpty()&&(harmonica(mc,head(mc))||!keyboard(mc,mc.player.getMainHandItem())))return false;
        if(!capturedHead.isEmpty()&&!ItemStack.isSameItemSameComponents(capturedHead,head(mc)))return false;
        for(int i=0;i<9;i++){var actual=mc.player.getInventory().getItem(i);if(captured[i].isEmpty()? !actual.isEmpty():actual.isEmpty()||!ItemStack.isSameItemSameComponents(captured[i],actual))return false;}
        return valid(mc,mc.player.getInventory().getSelectedSlot());
    }
    static boolean ready(Minecraft mc){
        if(mc.player==null||mc.level==null)return false;
        if(session)return valid(mc,mc.player.getInventory().getSelectedSlot());
        return layoutMatches(mc)||bind(mc,false);
    }
    static void observe(Minecraft mc){
        if(session||mc.player==null||mc.level==null)return;long now=System.currentTimeMillis();
        if(now<nextObserve)return;nextObserve=now+500;
        if(offhandPiano(mc,mc.player.getOffhandItem())||harmonica(mc,head(mc))||keyboard(mc,mc.player.getMainHandItem()))ready(mc);
    }
    static void begin(Minecraft mc){session=ready(mc);savedSlot=session?mc.player.getInventory().getSelectedSlot():-1;pending.clear();warningAt=0;dispatched=0;lastIssue="";}
    static String status(Minecraft mc){boolean ok=ready(mc);return (ok?"Instrument ready: "+(!capturedOffhand.isEmpty()?"off-hand piano":!capturedHead.isEmpty()?"head harmonica":"main-hand keyboard"):"No recognized instrument")+" • "+dispatched+" vanilla note actions dispatched"+(lastIssue.isBlank()?"":" • "+lastIssue);}
    static void end(Minecraft mc){
        pending.clear();
        if(session&&savedSlot>=0&&mc.player!=null&&valid(mc,savedSlot)&&valid(mc,mc.player.getInventory().getSelectedSlot())){
            try{mc.player.getInventory().setSelectedSlot(savedSlot);syncSlot(mc);}catch(RuntimeException ignored){}
        }
        session=false;savedSlot=-1;
        if(capturedWorld!=mc.level){captured=null;capturedWorld=null;capturedOffhand=ItemStack.EMPTY;capturedHead=ItemStack.EMPTY;}
    }
    static void queue(RhythmEngine.Note n){if(session&&n!=null&&pending.size()<8)pending.add(n);}
    static void flush(Minecraft mc){
        if(!session||mc.player==null||mc.level==null||mc.gui.screen()!=null||!PartyRhythm.playing()){pending.clear();return;}
        while(!pending.isEmpty()){
            RhythmEngine.Note n=pending.removeFirst();int slot=RhythmInstrumentClicks.instrumentSlot(n.slot());
            // Require the currently selected item and the target slot to match the captured keyboard.
            // Looking into air prevents a vanilla click from mining a block or attacking another player.
            if(!valid(mc,mc.player.getInventory().getSelectedSlot())||!valid(mc,slot)||mc.hitResult==null||mc.hitResult.getType()!=HitResult.Type.MISS){
                lastIssue="Keyboard changed or crosshair blocked";warn(mc,"Keyboard not ready or crosshair is not on clear air. Keep your piano or harmonica equipped and look into empty space.");continue;
            }
            try{
                mc.player.getInventory().setSelectedSlot(slot);
                syncSlot(mc);
                var click=(KeyboardHeroClickInvoker)(Object)mc;
                // The physical instrument only uses slots 1–7. Old chart slots 8/9
                // are high G/A on slots 1/2, not invalid physical slots 8/9.
                if(RhythmInstrumentClicks.rightClick(n.slot(),n.high()))click.partyGames$keyboardRight();
                else click.partyGames$keyboardLeft();
                dispatched++;lastIssue="";
            }catch(RuntimeException ex){warn(mc,"Keyboard action unavailable. Keep your recognized piano or harmonica equipped and restart the match.");}
        }
    }
    private static void syncSlot(Minecraft mc){if(mc.gameMode!=null)((KeyboardHeroHotbarInvoker)(Object)mc.gameMode).partyGames$syncKeyboardSlot();}
    private static void warn(Minecraft mc,String message){long now=System.currentTimeMillis();if(now-warningAt>2500&&mc.player!=null){warningAt=now;mc.player.sendSystemMessage(Component.literal("§e[Keyboard Warrior] "+message));}}
}
