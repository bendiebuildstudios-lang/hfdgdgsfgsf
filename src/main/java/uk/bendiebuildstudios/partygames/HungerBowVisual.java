package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The native first-person bow pose reads these values only during virtual HG hand rendering.
 * No real inventory changes, startUsingItem calls, or server packets are made. */
public final class HungerBowVisual {
    public record Draw(LocalPlayer player,ItemStack stack,int ticks){}
    private static final ThreadLocal<Draw> DRAW=new ThreadLocal<>();
    private static long started,lastFrame;
    private HungerBowVisual(){}
    public static void begin(LocalPlayer player,ItemStack stack){
        end();var mc=Minecraft.getInstance();
        if(PartyMystery.playing()){
            started=lastFrame=0;
            int ticks=PartyMystery.bowDrawTicks();
            if(stack!=null&&stack.is(Items.BOW)&&ticks>=0)DRAW.set(new Draw(player,stack,ticks));
            return;
        }
        if(!PartyMinigameState.hungerVirtualBowActive()||stack==null||!stack.is(Items.BOW)||mc.gui.screen()!=null||!mc.options.keyUse.isDown()){
            started=lastFrame=0;return;
        }
        long now=System.nanoTime();
        if(started==0||now-lastFrame>400_000_000L)started=now;
        lastFrame=now;int ticks=(int)Math.min(20,Math.max(0,(now-started)/50_000_000L));
        DRAW.set(new Draw(player,stack,ticks));
    }
    public static Draw get(LivingEntity entity){Draw state=DRAW.get();return state!=null&&state.player()==entity?state:null;}
    public static void end(){DRAW.remove();}
}
