package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Manual fallback for a public Minecraft username when no player is under the crosshair. */
final class BendiePortraitPicker extends Screen{
    private EditBox input;
    private Button choose;
    private boolean submitted;
    private String saved="";
    BendiePortraitPicker(){super(Component.literal("Bendie Launcher portrait"));}
    @Override protected void init(){
        int w=Math.min(264,width-22),x=(width-w)/2,y=height/2-26;
        input=new EditBox(font,x+7,y,w-14,22,Component.literal("Minecraft username"));
        input.setMaxLength(16);input.setValue(saved);addRenderableWidget(input);
        choose=Button.builder(Component.literal("SELECT FACE"),b->{
            saved=input.getValue().trim();submitted=BendieFireworkLauncher.chooseName(saved);
            var p=Minecraft.getInstance().player;
            if(submitted&&p!=null&&p.getGameProfile().name().equalsIgnoreCase(saved))Minecraft.getInstance().gui.setScreen(null);
        }).bounds(x+7,y+27,w-14,22).build();addRenderableWidget(choose);
        int half=(w-19)/2;
        addRenderableWidget(Button.builder(Component.literal("MY FACE"),b->{BendieFireworkLauncher.resetPortrait();Minecraft.getInstance().gui.setScreen(null);}).bounds(x+7,y+53,half,21).build());
        addRenderableWidget(Button.builder(Component.literal("CANCEL"),b->onClose()).bounds(x+12+half,y+53,w-19-half,21).build());
    }
    @Override public void tick(){
        super.tick();
        if(!BendieFireworkLauncher.equipped()){Minecraft.getInstance().gui.setScreen(null);return;}
        if(input!=null)saved=input.getValue();
        if(choose!=null)choose.active=!BendieFireworkLauncher.selecting()&&BendieFireworkLauncher.validName(saved.trim());
        if(submitted&&!BendieFireworkLauncher.selecting()&&BendieFireworkLauncher.selectionStatus().startsWith("Selected:"))Minecraft.getInstance().gui.setScreen(null);
    }
    @Override public void onClose(){BendieFireworkLauncher.cancelSelection();Minecraft.getInstance().gui.setScreen(null);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int w=Math.min(264,width-22),x=(width-w)/2,y=height/2-26;
        g.fill(0,0,width,height,0x991c172c);g.fill(x-2,y-50,x+w+2,y+83,0xff9876d5);
        g.fill(x,y-48,x+w,y+81,0xff30243f);
        g.centeredText(font,Component.literal("BENDIE LAUNCHER • CHOOSE FACE"),width/2,y-42,0xffffd15d);
        String current="Current: "+BendieFireworkLauncher.portraitName();
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(current,w-12)),width/2,y-27,0xfff7f0ff);
        String status=BendieFireworkLauncher.selectionStatus();
        if(status.isBlank())status="Enter a public Minecraft username";
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(status,w-12)),width/2,y-13,0xffb9a9e9);
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
}