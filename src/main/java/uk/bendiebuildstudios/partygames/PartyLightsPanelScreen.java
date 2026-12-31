package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Read-only view of a shared host circuit; clicking sends one toggle, never a replacement mask. */
final class PartyLightsPanelScreen extends Screen {
    private final int panelRound,cycle;
    private final Button[] switches=new Button[AmongLightsCircuit.SWITCH_COUNT];
    private int left,top,panelWidth,panelHeight,column;
    PartyLightsPanelScreen(int panelRound,int cycle){super(Component.literal("Lights repair panel"));this.panelRound=panelRound;this.cycle=cycle;}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        clearWidgets();
        panelWidth=Math.max(100,Math.min(304,width-12));panelHeight=140;
        left=(width-panelWidth)/2;top=(height-panelHeight)/2;column=(panelWidth-20)/AmongLightsCircuit.SWITCH_COUNT;
        for(int i=0;i<switches.length;i++){
            final int index=i;
            switches[i]=Button.builder(Component.literal("OFF"),b->PartyMinigameState.toggleLightsSwitch(panelRound,cycle,index))
                .bounds(left+10+i*column+2,top+104,Math.max(10,column-4),20).build();
            addRenderableWidget(switches[i]);
        }
        updateSwitches();
    }
    private void updateSwitches(){
        int mask=PartyMinigameState.lightsPanelMask();
        for(int i=0;i<switches.length;i++)
            if(switches[i]!=null)switches[i].setMessage(Component.literal((mask&(1<<i))!=0?"ON":"OFF"));
    }
    @Override public void tick(){
        if(!PartyMinigameState.canUseLightsPanel(panelRound,cycle)){
            if(Minecraft.getInstance().gui.screen()==this)onClose();
            return;
        }
        updateSwitches();
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        g.fill(left,top,left+panelWidth,top+panelHeight,0xff202832);
        g.fill(left+3,top+3,left+panelWidth-3,top+panelHeight-3,0xff38424d);
        g.fill(left+6,top+6,left+panelWidth-6,top+28,0xff182028);
        g.centeredText(font,Component.literal("LIGHTS REPAIR"),width/2,top+12,0xfff3d879);
        g.centeredText(font,Component.literal("Set all five switches ON"),width/2,top+34,0xffe7eff6);
        int mask=PartyMinigameState.lightsPanelMask();
        for(int i=0;i<switches.length;i++){
            int cx=left+10+i*column+column/2;
            boolean on=(mask&(1<<i))!=0;
            g.fill(cx-9,top+51,cx+9,top+94,0xff131a21);
            g.fill(cx-5,top+55,cx+5,top+61,on?0xff64ff81:0xffe13e40);
            int knob=on?top+69:top+83;
            g.fill(cx-8,knob,cx+8,knob+8,0xff82919c);
            g.fill(cx-6,knob,cx+6,knob+3,0xffe6edf3);
        }
        super.extractRenderState(g,mouseX,mouseY,delta);
    }
}
