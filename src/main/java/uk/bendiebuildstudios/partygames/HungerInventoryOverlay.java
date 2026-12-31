package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Reorder virtual HG items while chat unlocks the pointer. Vanilla inventory is untouched. */
final class HungerInventoryOverlay {
    private static int dragging=-1;
    private static Screen draggingScreen;
    private HungerInventoryOverlay(){}
    private static PartyMinigameState.PlayerState player(){
        if(!PartyMinigameState.hungerHudActive())return null;
        var p=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        return p!=null&&p.alive&&p.health>0?p:null;
    }
    static boolean visible(Screen screen){return screen instanceof ChatScreen&&player()!=null;}
    private static int x(int width){return width/2-90;}
    private static int y(int height){return Math.max(16,height-58);}
    private static int slot(Screen screen,double px,double py){
        int left=x(screen.width),top=y(screen.height);
        if(px<left||px>=left+180||py<top||py>=top+27)return -1;
        return (int)((px-left)/20);
    }
    static boolean click(Screen screen,MouseButtonEvent e){
        if(!visible(screen))return false;
        int i=slot(screen,e.x(),e.y());if(i<0)return false;
        var p=player();if(e.button()==0&&p!=null&&p.hotbarCounts[i]>0){dragging=i;draggingScreen=screen;}
        return true;
    }
    static boolean drag(Screen screen,MouseButtonEvent e,double dx,double dy){return dragging>=0&&draggingScreen==screen&&e.button()==0;}
    static boolean release(Screen screen,MouseButtonEvent e){
        if(dragging<0||draggingScreen!=screen||e.button()!=0)return false;
        int from=dragging,to=slot(screen,e.x(),e.y());dragging=-1;draggingScreen=null;
        if(visible(screen)&&to>=0&&to!=from)PartyMinigameState.swapHungerInventory(from,to);
        return true;
    }
    static void tickInput(Minecraft client){
        if(client.gui.screen()!=draggingScreen){dragging=-1;draggingScreen=null;}
        if(!PartyMinigameState.hungerInventoryControls())return;
        // Fabric START_CLIENT_TICK runs before vanilla key handling; drain Q so real inventory never drops.
        while(client.options.keyDrop.consumeClick()){
            if(client.gui.screen()==null&&player()!=null)PartyMinigameState.dropHungerInventory();
        }
    }
    static void render(GuiGraphicsExtractor g,int mouseX,int mouseY){
        var c=Minecraft.getInstance();if(!visible(c.gui.screen()))return;
        var p=player();if(p==null)return;
        int left=x(g.guiWidth()),top=y(g.guiHeight());
        g.fill(left-4,top-14,left+184,top+30,0xEF111521);
        g.centeredText(c.font,Component.literal("Drag to reorder HG items"),g.guiWidth()/2,top-11,0xFFFFD84D);
        for(int i=0;i<9;i++){
            int bx=left+i*20;
            g.fill(bx,top,bx+19,top+27,i==dragging?0xFF69B9FF:i==p.selectedSlot?0xFFFFD84D:0xFF39435A);
            g.fill(bx+1,top+1,bx+18,top+20,0xDE151923);
            var model=HungerArsenal.roundModel(p.hotbar[i]);
            if(model!=null&&i!=dragging)g.item(model.preview(),bx+1,top+2);
            if(p.hotbarCounts[i]>1&&i!=dragging){
                String count=""+p.hotbarCounts[i];int w=c.font.width(count);
                g.fill(bx+18-w-1,top+10,bx+18,top+20,0xDA10141F);
                g.centeredText(c.font,Component.literal(count),bx+17-w/2,top+11,0xFFFFFFFF);
            }
            g.centeredText(c.font,Component.literal(""+(i+1)),bx+9,top+20,0xFFB8C1D4);
        }
        if(dragging>=0&&draggingScreen==c.gui.screen()){
            var model=HungerArsenal.roundModel(p.hotbar[dragging]);if(model!=null)g.item(model.preview(),mouseX-8,mouseY-8);
        }
    }
}
