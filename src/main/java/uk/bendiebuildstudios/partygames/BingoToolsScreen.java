package uk.bendiebuildstudios.partygames;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class BingoToolsScreen extends Screen {
    private final PartyGamesGameState.Mode mode;
    private int page;
    private boolean selector;
    private String status="";
    BingoToolsScreen(){this(null);selector=true;}
    @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xff17152c);
        String title=selector?"SOUND PREVIEW":mode==null?"DEVELOPER  •  CREATE CODE":mode.name().replace('_',' ')+"  •  CALL PREVIEW";
        g.centeredText(font,Component.literal(title),width/2,12,0xffffd657);
        if(!status.isBlank()){
            if(mode==null)g.centeredText(font,Component.literal(status),width/2,143,0xffffffff);
            else g.centeredText(font,Component.literal(status),width/2,22,0xffffce8e);
        }
        super.extractRenderState(g,mx,my,delta);
    }
    BingoToolsScreen(PartyGamesGameState.Mode mode){
        super(Component.literal(mode==null?"Developer tools":"Sound preview"));
        this.mode=mode;
    }
    private void button(String name,int x,int y,int w,Runnable action){
        addRenderableWidget(Button.builder(Component.literal(name),b->action.run()).bounds(x,y,w,18).build());
    }
    @Override protected void init(){
        int x=width/2-140;
        button("Done",width/2-38,height-24,76,this::onClose);
        if(selector){
            int i=0;
            for(var game:PartyGamesGameState.Mode.values())if(game!=PartyGamesGameState.Mode.IMAGE_5X5){
                button(game.name().split("_")[0],x+i%3*94,40+i/3*28,90,()->net.minecraft.client.Minecraft.getInstance().gui.setScreen(new BingoToolsScreen(game)));i++;
            }
            for(var theme:PartyGamesImageTheme.Theme.values()){
                button(theme.displayName(),x+i%3*94,40+i/3*28,90,()->net.minecraft.client.Minecraft.getInstance().gui.setScreen(new PartyGamesSoundPreviewScreen(theme)));i++;
            }
            return;
        }
        if(mode==null){
            var reward=new EditBox(font,x,50,280,20,Component.literal("Reward ID"));
            var code=new EditBox(font,x,80,280,20,Component.literal("Optional code"));
            reward.setHint(Component.literal("Reward ID"));reward.setMaxLength(128);
            code.setHint(Component.literal("Code (blank for automatic)"));
            addRenderableWidget(reward);addRenderableWidget(code);
            button("Create redeem code",x,110,280,()->{
                if(PartyGamesClient.authorizedDeveloper()&&!reward.getValue().isBlank())
                    PartyRewardService.createCode(reward.getValue().trim(),code.getValue().trim(),r->status=r.text());
                reward.setValue("");
            });
            return;
        }
        int max=mode==PartyGamesGameState.Mode.BRITISH_90?90:mode==PartyGamesGameState.Mode.AMERICAN_75?75:80;
        int count=7*Math.max(1,(height-62)/21);
        page=Math.min(page,(max-1)/count);
        for(int i=0;i<count&&page*count+i<max;i++){
            int n=page*count+i+1;
            String prefix=mode==PartyGamesGameState.Mode.ARCADE_4X4?new String[]{"§c","§e","§9","§f"}[(n-1)/20]:"";
            button(prefix+n,x+i%7*40,31+i/7*21,38,()->{
                status=mode==PartyGamesGameState.Mode.ARCADE_4X4&&n==55?"Blue 55 • American voice fallback":"";
                PartyGamesAudio.playNumber(mode,n);
            });
        }
        if(page>0)button("Previous",x,height-24,76,()->{page--;rebuildWidgets();});
        if((page+1)*count<max)button("Next",x+204,height-24,76,()->{page++;rebuildWidgets();});
    }
    @Override public void removed(){if(mode!=null)PartyGamesAudio.stopNumberCall();}
}
