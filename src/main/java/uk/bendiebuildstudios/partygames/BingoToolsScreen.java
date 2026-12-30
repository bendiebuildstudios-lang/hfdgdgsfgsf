package uk.bendiebuildstudios.partygames;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class BingoToolsScreen extends Screen {
    private final PartyGamesGameState.Mode mode;
    private int page;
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
        if(mode==null){
            var reward=new EditBox(font,x,50,280,20,Component.literal("Reward ID"));
            var code=new EditBox(font,x,80,280,20,Component.literal("Optional code"));
            reward.setHint(Component.literal("Reward ID"));reward.setMaxLength(128);
            code.setHint(Component.literal("Code (blank for automatic)"));
            addRenderableWidget(reward);addRenderableWidget(code);
            button("Create redeem code",x,110,280,()->{
                if(PartyGamesClient.authorizedDeveloper()&&!reward.getValue().isBlank())
                    PartyRewardService.createCode(reward.getValue().trim(),code.getValue().trim(),r->reward.setHint(Component.literal(r.text())));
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
            button(prefix+n,x+i%7*40,31+i/7*21,38,()->PartyGamesAudio.playNumber(mode,n));
        }
        if(page>0)button("Previous",x,height-24,76,()->{page--;rebuildWidgets();});
        if((page+1)*count<max)button("Next",x+204,height-24,76,()->{page++;rebuildWidgets();});
    }
    @Override public void removed(){if(mode!=null)PartyGamesAudio.stopNumberCall();}
}
