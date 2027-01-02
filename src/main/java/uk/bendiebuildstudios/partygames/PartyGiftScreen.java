package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Developer gift composer: player search, live previews and explicit final confirmation. */
public final class PartyGiftScreen extends Screen {
    private enum Step { PLAYER, REWARD, CONFIRM, SENT }
    private record Recipient(String name,String uuid,String status) {}
    private record GiftCard(String id,int x,int y,int w,int h) {}
    private final Screen parent;
    private Step step=Step.PLAYER;
    private Recipient recipient;
    private String reward="",query="",status="",amount="500",manual="";
    private boolean sending;
    private int playerPage,rewardPage,category,panelW,left,rows,playerPages=1,rewardPages=1;
    private EditBox input;
    private Button previous,next,selectUuid,sendButton;
    private final List<Button> playerButtons=new ArrayList<>();
    private final List<Recipient> visiblePlayers=new ArrayList<>();
    private final List<GiftCard> cards=new ArrayList<>();
    private static final int WHITE=0xFFFFFFFF,GOLD=0xFFFFD16A,PINK=0xFFFF92D5;

    public PartyGiftScreen(Screen parent){this(parent,"");}
    public PartyGiftScreen(Screen parent,String reward){
        super(Component.literal("Send a gift"));this.parent=parent;
        if(PartyGiftCatalog.valid(reward))this.reward=reward;
    }
    private Button add(String label,int x,int y,int w,int h,Runnable action){
        Button b=Button.builder(Component.literal(label),ignored->action.run()).bounds(x,y,Math.max(1,w),h).build();
        addRenderableWidget(b);return b;
    }
    private void rememberInput(){
        if(input==null)return;
        if(step==Step.PLAYER)query=input.getValue();
        else if(step==Step.REWARD&&category==4)amount=input.getValue();
        else if(step==Step.REWARD&&category==5)manual=input.getValue();
    }
    private void go(Step nextStep){
        rememberInput();input=null;step=nextStep;status="";init();
    }
    private void chooseRecipient(Recipient value){
        recipient=value;go(reward.isBlank()?Step.REWARD:Step.CONFIRM);
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0&&PartyGamesClient.authorizedDeveloper()&&step==Step.PLAYER){int n=MenuWheel.page(playerPage,playerPages,sy);if(n!=playerPage){playerPage=n;updatePlayers();}return true;}if(sy!=0&&PartyGamesClient.authorizedDeveloper()&&step==Step.REWARD&&category<4){int n=MenuWheel.page(rewardPage,rewardPages,sy);if(n!=rewardPage){rewardPage=n;init();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
    @Override protected void init(){
        rememberInput();clearWidgets();input=null;playerButtons.clear();visiblePlayers.clear();cards.clear();
        previous=next=selectUuid=sendButton=null;
        panelW=Math.min(500,width-16);left=(width-panelW)/2;
        int inner=panelW-20,cx=width/2;
        if(!PartyGamesClient.authorizedDeveloper()){
            add("Back",cx-60,height-28,120,20,this::onClose);return;
        }
        switch(step){
            case PLAYER -> {
                input=new EditBox(font,left+10,45,inner,20,Component.literal("Search player name or UUID"));
                input.setMaxLength(36);input.setValue(query);addRenderableWidget(input);
                rows=Math.max(1,(height-132)/29);
                for(int i=0;i<rows;i++){
                    final int index=i;
                    playerButtons.add(add("",left+42,72+i*29,inner-32,25,()->{
                        if(index<visiblePlayers.size())chooseRecipient(visiblePlayers.get(index));
                    }));
                }
                previous=add("◀",left+10,height-56,38,18,()->{playerPage--;updatePlayers();});
                next=add("▶",left+panelW-48,height-56,38,18,()->{playerPage++;updatePlayers();});
                selectUuid=add("Use UUID",cx-47,height-29,94,20,()->{
                    try{UUID id=UUID.fromString(input.getValue().trim());chooseRecipient(new Recipient("Offline player",id.toString(),"Entered UUID"));}
                    catch(IllegalArgumentException ignored){}
                });
                add("Back",left+10,height-29,78,20,this::onClose);
                updatePlayers();
            }
            case REWARD -> {
                int tabs=PartyGiftCatalog.TABS.length,tw=inner/tabs;
                for(int i=0;i<tabs;i++){
                    final int tab=i;
                    String label=panelW<400?new String[]{"Pets","Hats","Crates","Keys","Gold","Other"}[i]:PartyGiftCatalog.TABS[i];
                    Button b=add(label,left+10+i*tw,43,tw-2,20,()->{
                        rememberInput();category=tab;rewardPage=0;input=null;init();
                    });
                    b.active=i!=category;
                }
                if(category>=4){
                    if(category==4){
                        int sw=inner/4;
                        int[] amounts={250,500,1000,5000};
                        for(int i=0;i<amounts.length;i++){int n=amounts[i];add(Integer.toString(n),left+10+i*sw,75,sw-2,20,()->input.setValue(Integer.toString(n)));}
                    }
                    input=new EditBox(font,left+10,category==4?105:82,inner,20,Component.literal(category==4?"Amount of Bingold":"Reward ID"));
                    input.setMaxLength(category==4?7:90);input.setValue(category==4?amount:manual);addRenderableWidget(input);
                    add("Review gift",cx-70,height-56,140,20,()->{
                        String value=input.getValue().trim();
                        String id=category==4?"bingold:"+value:value;
                        if(!PartyGiftCatalog.valid(id)){status=category==4?"Enter 1–1,000,000 Bingold.":"Enter a valid reward ID.";return;}
                        reward=id;go(Step.CONFIRM);
                    });
                }else{
                    var rewards=PartyGiftCatalog.items(category);
                    int cols=panelW>=420?4:3;
                    int available=Math.max(50,height-132),gridRows=Math.max(1,Math.min(2,available/68));
                    int per=cols*gridRows,cellW=inner/cols,cellH=Math.min(92,available/gridRows);
                    rewardPages=Math.max(1,(rewards.size()+per-1)/per);
                    rewardPage=Math.max(0,Math.min(rewardPage,rewardPages-1));
                    for(int i=0;i<per&&rewardPage*per+i<rewards.size();i++){
                        String id=rewards.get(rewardPage*per+i);
                        int x=left+10+i%cols*cellW,y=70+i/cols*cellH;
                        cards.add(new GiftCard(id,x,y,cellW-4,cellH-5));
                        add("",x,y,cellW-4,cellH-5,()->{reward=id;go(Step.CONFIRM);});
                    }
                    previous=add("◀",left+10,height-56,42,18,()->{rewardPage--;init();});
                    next=add("▶",left+panelW-52,height-56,42,18,()->{rewardPage++;init();});
                    previous.active=rewardPage>0;next.active=rewardPage+1<rewardPages;
                }
                add("Change player",left+10,height-29,Math.min(116,inner/2),20,()->go(Step.PLAYER));
                add("Back to shop",left+panelW-10-Math.min(116,inner/2),height-29,Math.min(116,inner/2),20,this::onClose);
            }
            case CONFIRM -> {
                add("Back",left+10,height-57,54,23,this::onClose).active=!sending;
                sendButton=add(sending?"Sending…":"SEND • "+price()+" Bingold",left+68,height-57,inner-58,23,this::send);
                sendButton.active=!sending;
                Button a=add("Change player",left+10,height-29,inner/2-3,20,()->go(Step.PLAYER));a.active=!sending;
                Button b=add("Change gift",cx+3,height-29,inner/2-3,20,()->go(Step.REWARD));b.active=!sending;
            }
            case SENT -> {
                add("Send another",left+10,height-29,inner/2-3,20,()->{recipient=null;reward="";query="";go(Step.PLAYER);});
                add("Back to shop",cx+3,height-29,inner/2-3,20,this::onClose);
            }
        }
    }
    private void updatePlayers(){
        if(input==null||step!=Step.PLAYER)return;
        String current=input.getValue();
        if(!current.equals(query)){query=current;playerPage=0;}
        String term=query.trim().toLowerCase(Locale.ROOT);
        List<Recipient> all=new ArrayList<>();
        for(var profile:NetworkPlayerScanner.cachedProfiles()){
            if(profile.name().toLowerCase(Locale.ROOT).contains(term)||profile.uuid().toString().contains(term)){
                String label=profile.live()?"":(profile.shard().equals("?start")?"Last seen":"Last seen "+profile.shard());
                all.add(new Recipient(profile.name(),profile.uuid().toString(),label));
            }
        }
        all.sort(Comparator.comparing(Recipient::name,String.CASE_INSENSITIVE_ORDER));
        playerPages=Math.max(1,(all.size()+rows-1)/rows);playerPage=Math.max(0,Math.min(playerPage,playerPages-1));
        visiblePlayers.clear();
        for(int i=playerPage*rows;i<Math.min(all.size(),(playerPage+1)*rows);i++)visiblePlayers.add(all.get(i));
        for(int i=0;i<playerButtons.size();i++){
            Button b=playerButtons.get(i);b.visible=i<visiblePlayers.size();b.active=b.visible;
            if(b.visible)b.setMessage(Component.literal(font.plainSubstrByWidth((visiblePlayers.get(i).status().isEmpty()?"":"[Last seen] ")+visiblePlayers.get(i).name(),panelW-66)));
        }
        previous.active=playerPage>0;next.active=playerPage+1<playerPages;
        try{selectUuid.active=UUID.fromString(query.trim()).toString().equalsIgnoreCase(query.trim());}
        catch(IllegalArgumentException e){selectUuid.active=false;}
    }
    @Override public void tick(){super.tick();if(step==Step.PLAYER&&PartyGamesClient.authorizedDeveloper())updatePlayers();}
    private int price(){
        if(CosmeticProfile.developerMode()&&PartyGamesClient.authorizedDeveloper())return 0;
        if(reward.startsWith("bingold:"))return Integer.parseInt(reward.substring(8));
        String id=reward.replace("crate:","");
        int amount=switch(id){
            case "crate_key"->750;
            case "crate_companion","accessory_hat"->2500;
            case "crate_rare","slime"->6500;
            case "crate_mythic"->15000;
            case "wolf","accessory_scarf"->3500;
            case "toy_duck"->4000;
            case "mini_bee"->4500;
            case "villager","accessory_halo"->8500;
            case "enderman"->12000;
            case "ender_dragon","deadpool_pet"->35000;
            case "fox"->7500;
            case "axolotl","accessory_wings"->9000;
            case "panda"->10500;
            case "turtle"->8000;
            case "parrot"->9500;
            case "accessory_crown"->11000;
            case "accessory_glasses"->3000;
            case "accessory_bow"->2800;
            default->5000;
        };
        return Math.max(1,CosmeticProfile.shopPrice(id,amount));
    }
    private void send(){
        if(sending||recipient==null||!PartyGiftCatalog.valid(reward))return;
        int cost=price();
        if(cost>0&&!CosmeticProfile.chargeGift(cost)){status="Insufficient Bingold or could not save.";return;}
        sending=true;status="Sending securely…";init();
        PartyRewardService.gift(recipient.uuid(),reward,result->{
            sending=false;status=result.text();
            if(result.status()==201){step=Step.SENT;PartyGiftArt.chime(true);}
            else {if(cost>0)CosmeticProfile.addBingold(cost);PartyGamesAudio.playInvalidBingo();}
            if(Minecraft.getInstance().gui.screen()==this)init();
        });
    }
    private void head(GuiGraphicsExtractor g,Recipient p,int x,int y){
        PartyGamesMenuScreen.drawPlayerHead(g,new PartyGamesRelayClient.Player(p.uuid(),p.name(),false,p.uuid()),x,y);
    }
    private void centered(GuiGraphicsExtractor g,String value,int y,int colour){
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(value,Math.max(1,panelW-14))),width/2,y,colour);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xF512142B);g.fill(left,6,left+panelW,height-6,0xFF29203F);
        g.fill(left,6,left+panelW,9,0xFFE95BAC);g.fill(left,30,left+panelW,32,0xFF514365);
        PartyGiftArt.present(g,left+10,14,18,0);
        centered(g,switch(step){case PLAYER->"SEND GIFT • CHOOSE PLAYER";case REWARD->"CHOOSE A GIFT";case CONFIRM->"REVIEW YOUR GIFT";case SENT->"GIFT SENT!";},15,GOLD);
        if(!PartyGamesClient.authorizedDeveloper()){
            centered(g,"Developer access is required.",height/2,WHITE);super.extractRenderState(g,mx,my,delta);return;
        }
        if(step==Step.PLAYER){
            if(visiblePlayers.isEmpty())centered(g,"No matching current/last-seen players. Enter a UUID or /playerscan.",80,WHITE);
            for(int i=0;i<visiblePlayers.size();i++)head(g,visiblePlayers.get(i),left+12,72+i*29);
            centered(g,"Page "+playerPagePlus()+" / "+playerPages,height-51,WHITE);
        }else if(step==Step.REWARD){
            if(category==4)centered(g,"Amount: 1–1,000,000 Bingold",128,GOLD);
            if(category==5)centered(g,"Advanced reward ID (e.g. particle_hearts)",110,WHITE);
            if(category<4)centered(g,"Page "+(rewardPage+1)+" / "+rewardPages,height-51,WHITE);
            if(!status.isBlank())centered(g,status,height-40,PINK);
        }else if(step==Step.CONFIRM||step==Step.SENT){
            int cx=width/2,detailY=44;
            if(recipient!=null){head(g,recipient,cx-12,detailY);centered(g,recipient.name()+(recipient.status().isEmpty()?"":" • "+recipient.status()),detailY+28,WHITE);}
            int size=Math.max(24,Math.min(75,height-173));int midY=detailY+42+size/2;
            PartyGiftArt.preview(g,reward,cx,midY,size);
            centered(g,PartyGiftCatalog.label(reward),midY+size/2+8,GOLD);
            if(step==Step.SENT)centered(g,status.isBlank()?"Gift queued for delivery.":status,height-56,PINK);
            else if(!status.isBlank())centered(g,status,height-70,PINK);
        }
        super.extractRenderState(g,mx,my,delta);
        if(step==Step.REWARD&&category<4)for(GiftCard card:cards){
            int x=card.x(),y=card.y(),w=card.w(),h=card.h();
            boolean hover=mx>=x&&mx<x+w&&my>=y&&my<y+h;
            g.fill(x+2,y+2,x+w-2,y+h-2,hover?0xFF754070:0xFF49365E);
            g.fill(x+2,y+2,x+w-2,y+4,hover?GOLD:0xFFD66BB1);
            int size=Math.max(12,Math.min(w-12,h-28));
            PartyGiftArt.preview(g,card.id(),x+w/2,y+5+size/2,size);
            g.fill(x+3,y+h-17,x+w-3,y+h-3,0xFF261B3B);
            g.centeredText(font,Component.literal(font.plainSubstrByWidth(PartyGiftCatalog.label(card.id()),w-8)),x+w/2,y+h-14,WHITE);
        }
    }
    private int playerPagePlus(){return playerPage+1;}
    @Override public void onClose(){if(!sending)Minecraft.getInstance().gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
