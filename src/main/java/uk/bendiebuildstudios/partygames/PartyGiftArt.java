package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Original pixel-art present and existing in-game cosmetic previews. */
final class PartyGiftArt {
    private PartyGiftArt(){}
    static void present(GuiGraphicsExtractor g,int x,int y,int size,int lidLift){
        int u=Math.max(1,size/12),w=u*12,h=u*10;
        int mid=x+w/2;
        g.fill(x+u,y+u*4,x+w-u,y+h,0xFF9A2F91);
        g.fill(x+u*2,y+u*5,x+w-u*2,y+h-u,0xFFE9509B);
        g.fill(x+u*2,y+h-u*2,x+w-u*2,y+h-u,0xFFBA347F);
        g.fill(mid-u,y+u*4,mid+u,y+h,0xFFFFD16A);
        int ly=y+u*2-lidLift;
        g.fill(x,ly,x+w,ly+u*3,0xFFB946B0);
        g.fill(x+u,ly,x+w-u,ly+u,0xFFFF8CCA);
        g.fill(mid-u,ly,mid+u,ly+u*3,0xFFFFE18A);
        g.fill(mid-u*3,ly-u*2,mid-u,ly,0xFFFFC64C);
        g.fill(mid+u,ly-u*2,mid+u*3,ly,0xFFFFC64C);
        g.fill(mid-u,ly-u,mid+u,ly+u,0xFFFFE9A8);
    }
    static void preview(GuiGraphicsExtractor g,String id,int cx,int cy,int size){
        PartyGamesMenuScreen.drawGiftPreview(g,id,cx,cy,size);
    }
    static void chime(boolean reveal){
        try{
            var sound=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft",
                reveal?"ui.toast.challenge_complete":"block.note_block.chime"));
            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound,1f,1f));
        }catch(RuntimeException ignored){}
    }
}
