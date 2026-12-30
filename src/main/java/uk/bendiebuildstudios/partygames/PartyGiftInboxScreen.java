package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A presentation inbox: receipt-safe grants are saved before any animation plays. */
public final class PartyGiftInboxScreen extends Screen {
    private final Screen parent;
    private CosmeticProfile.GiftNotice gift;
    private long openedAt;
    private boolean revealed;
    private String status="";
    private Button openButton;
    private static final long REVEAL_MS=1500;
    private static final int[] CONFETTI={0xFFFFC955,0xFFFF5AAD,0xFF75E1D0,0xFFA48AFF,0xFFFFFFFF};
    public PartyGiftInboxScreen(Screen parent){super(Component.literal("Your gifts"));this.parent=parent;}
    @Override protected void init(){
        clearWidgets();
        var pending=CosmeticProfile.pendingGifts();
        if(gift==null||pending.stream().noneMatch(entry->entry.receipt().equals(gift.receipt()))){
            gift=pending.isEmpty()?null:pending.get(0);openedAt=0;revealed=false;
        }
        int cx=width/2;
        if(gift!=null){
            PartyRewardService.markGiftOffered(gift.receipt());
            openButton=Button.builder(Component.literal(revealed?"DONE":openedAt==0?"OPEN PRESENT":"OPENING…"),b->{
                if(revealed){
                    if(!CosmeticProfile.dismissGift(gift.receipt())){status="Could not save. Try again.";return;}
                    gift=null;openedAt=0;revealed=false;status="";init();
                }else if(openedAt==0){
                    openedAt=System.currentTimeMillis();b.setMessage(Component.literal("OPENING…"));b.active=false;PartyGiftArt.chime(false);
                }
            }).bounds(cx-78,height-56,156,23).build();
            openButton.active=openedAt==0||revealed;addRenderableWidget(openButton);
        }
        addRenderableWidget(Button.builder(Component.literal("BACK"),b->onClose()).bounds(cx-58,height-27,116,19).build());
    }
    @Override public void tick(){
        super.tick();
        if(CosmeticProfile.developerMode()){onClose();return;}
        if(gift!=null&&openedAt>0&&!revealed&&System.currentTimeMillis()-openedAt>=REVEAL_MS){
            revealed=true;openButton.active=true;openButton.setMessage(Component.literal("DONE"));PartyGiftArt.chime(true);
        }
    }
    private void title(GuiGraphicsExtractor g,String text,int y,int colour){
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,width-28))),width/2,y,colour);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int cx=width/2,cy=height/2,panel=Math.min(width-16,420),left=cx-panel/2;
        g.fill(0,0,width,height,0xF318122C);
        g.fill(left,8,left+panel,height-8,0xFF2D2047);
        g.fill(left,8,left+panel,11,0xFFF265B5);
        for(int i=0;i<16;i++){
            int x=left+5+Math.floorMod(i*67,Math.max(1,panel-10)),y=15+Math.floorMod(i*37,Math.max(1,height-30));
            if((System.currentTimeMillis()/300+i)%3==0)g.fill(x,y,x+2,y+2,0xFF725383);
        }
        title(g,"YOUR GIFT INBOX",20,0xFFFFD16A);
        if(gift==null){
            title(g,"No unopened gifts",cy-10,0xFFFFFFFF);
        }else{
            title(g,"From "+gift.sender(),36,0xFFFFFFFF);
            long elapsed=openedAt==0?0:Math.max(0,System.currentTimeMillis()-openedAt);
            int size=Math.max(36,Math.min(108,height-140));
            if(!revealed){
                double t=elapsed/(double)REVEAL_MS;
                int shake=openedAt==0?0:(int)(Math.sin(elapsed*.048)*Math.min(8,2+t*7));
                int lift=openedAt==0?0:Math.max(0,(int)((t-.72)*size*2));
                PartyGiftArt.present(g,cx-size/2+shake,cy-size/2+3,size,lift);
                title(g,"A surprise is waiting for you!",height-72,0xFFFF9DD9);
            }else{
                int spinSize=Math.min(size,Math.max(24,(int)(size*Math.min(1,(elapsed-REVEAL_MS+300)/300.0))));
                PartyGiftArt.preview(g,gift.reward(),cx,cy-5,spinSize);
                title(g,PartyGiftCatalog.label(gift.reward()),height-80,0xFFFFD16A);
                title(g,"Added to your account",height-68,0xFFFFFFFF);
                double t=Math.min(1,(elapsed-REVEAL_MS)/1800.0);
                if(t<1)for(int i=0;i<42;i++){
                    double angle=i*2.399963,spread=12+t*(36+i%9*5);
                    int x=cx+(int)(Math.cos(angle)*spread);
                    int y=cy-6+(int)(Math.sin(angle)*spread*.65+t*t*20);
                    int colour=CONFETTI[i%CONFETTI.length];
                    g.fill(x,y,x+3+i%2,y+3,colour);
                }
            }
            if(!status.isBlank())title(g,status,height-43,0xFFFF7777);
        }
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
