package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Developer-only gifting dialog; rewards come from the developer service, not Plunder. */
public final class PartyGiftScreen extends Screen {
    private final Screen parent;
    private EditBox player,reward;
    private String status="";
    public PartyGiftScreen(Screen parent){super(Component.literal("Send gift"));this.parent=parent;}
    @Override protected void init(){
        int w=Math.min(260,width-30),x=(width-w)/2,y=height/2-45;
        player=new EditBox(font,x,y,w,20,Component.literal("Player"));player.setMaxLength(36);addRenderableWidget(player);
        reward=new EditBox(font,x,y+42,w,20,Component.literal("Reward"));reward.setMaxLength(90);addRenderableWidget(reward);
        addRenderableWidget(Button.builder(Component.literal("SEND GIFT"),b->{
            status="Sending...";
            PartyRewardService.gift(player.getValue().trim(),reward.getValue().trim(),r->status=r.text());
        }).bounds(x,y+73,w,22).build());
        addRenderableWidget(Button.builder(Component.literal("BACK"),b->onClose()).bounds(x,y+99,w,20).build());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        g.fill(0,0,width,height,0xEF141A29);
        int y=height/2-45;g.centeredText(font,Component.literal("SEND A GIFT"),width/2,y-38,0xFFFFD84D);
        g.centeredText(font,Component.literal("Online player name or UUID"),width/2,y-14,0xFFFFFFFF);
        g.centeredText(font,Component.literal("Reward ID (e.g. bingold:500 or crate:crate_rare)"),width/2,y+28,0xFFFFFFFF);
        g.centeredText(font,Component.literal(status),width/2,y+125,0xFFFFD84D);
        super.extractRenderState(g,mouseX,mouseY,delta);
    }
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(parent);}
}
