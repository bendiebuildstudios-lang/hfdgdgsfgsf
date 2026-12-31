package uk.bendiebuildstudios.partygames;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Four lightweight, isolated party challenges with one shared visual board. */
public final class QuickDuelScreen extends Screen {
    private record Button(int x,int y,int w,int h,Runnable action){}
    private final ArrayList<Button> buttons=new ArrayList<>();
    private QuickDuelUi.Board board;
    private int page;
    public QuickDuelScreen(){super(Component.literal("Party Quick Duels"));QuickDuelPopout.disableForFull();}
    public static void open(QuickDuelState.Game game){
        if(game!=null){if(!PartyTabletopPolicy.allow(PartyTabletopPolicy.id(game)))return;SharedPartyGame.selectForOpen(PartyTabletopPolicy.id(game));QuickDuelState.openGame(game);}
        open();
    }
    public static void open(){Minecraft.getInstance().gui.setScreen(new QuickDuelScreen());}
    private QuickDuelState.Game game(){
        var incoming=QuickDuelState.incomingGame();
        if(!QuickDuelState.hasMatch()&&incoming!=null&&!QuickDuelState.incomingInviter().isBlank())return incoming;
        var selected=QuickDuelState.game();return selected==null?QuickDuelState.Game.CONNECT_FOUR:selected;
    }
    private void text(GuiGraphicsExtractor g,String text,int y,int colour){QuickDuelUi.label(g,text,4,y,width-8,colour);}
    private void button(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,boolean active,int mx,int my,Runnable action){
        QuickDuelUi.stone(g,text,x,y,w,h,active,QuickDuelUi.hit(mx,my,x,y,w,h));buttons.add(new Button(x,y,w,h,action));
    }
    private List<PartyGamesRelayClient.Player> peers(){
        if(!PartyGamesRelayClient.hasPartyMembership())return List.of();
        String me=PartyGamesRelayClient.playerId();return PartyGamesRelayClient.players().stream().filter(p->!p.id().isBlank()&&!p.id().equals(me)).toList();
    }
    private String memberName(String id){
        var roster=PartyGamesRelayClient.players();
        for(int i=0;i<roster.size();i++){var p=roster.get(i);if(p.id().equals(id)){String name=SharedPartyGame.memberName(p);return name.isBlank()||name.equalsIgnoreCase("Player")?"Party member "+(i+1):name;}}
        return "Party member";
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();board=null;var game=game();
        g.fill(0,0,width,height,0xff12151f);
        int tile=Math.max(18,Math.min(44,width/12));
        for(int y=0;y<height;y+=tile)for(int x=0;x<width;x+=tile)
            g.fill(x,y,Math.min(width,x+tile),Math.min(height,y+tile),((x/tile+y/tile)&1)==0?0xff262b38:0xff1b1e2a);
        g.fill(0,0,width,43,0xff111723);g.fill(0,41,width,43,QuickDuelUi.GOLD);
        text(g,QuickDuelUi.title(game),10,QuickDuelUi.GOLD);text(g,QuickDuelUi.instructions(game),25,QuickDuelUi.WHITE);
        if(QuickDuelState.hasMatch())drawMatch(g,game,mx,my);else drawPicker(g,game,mx,my);
        super.extractRenderState(g,mx,my,delta);
        PartyBoardResults.screen(g,"duel");
    }
    private void drawMatch(GuiGraphicsExtractor g,QuickDuelState.Game game,int mx,int my){
        text(g,QuickDuelUi.scores(),48,QuickDuelUi.WHITE);
        text(g,QuickDuelState.status(),61,QuickDuelState.active()?0xffffd66b:0xff9cf0af);
        int top=78,bottom=height-43;
        board=QuickDuelUi.layout(game,8,top,Math.max(8,width-16),Math.max(8,bottom-top));
        QuickDuelUi.draw(g,board,mx,my);
        int w=Math.max(30,Math.min(112,(width-24)/3)),x=width/2-(3*w+8)/2,y=height-31;
        String restart=QuickDuelState.multiplayer()?(QuickDuelState.localRestartVoted()?"VOTED ":"REMATCH ")+QuickDuelState.restartVotes()+"/2":"RESTART";
        button(g,restart,x,y,w,22,QuickDuelState.localRestartVoted(),mx,my,QuickDuelState::restart);
        button(g,"POPOUT",x+w+4,y,w,22,false,mx,my,QuickDuelPopout::open);
        button(g,"CLOSE MATCH",x+2*(w+4),y,w,22,false,mx,my,()->{QuickDuelState.stop();});
    }
    private void drawPicker(GuiGraphicsExtractor g,QuickDuelState.Game game,int mx,int my){
        int wide=Math.max(80,Math.min(320,width-24)),x=(width-wide)/2;
        String incoming=QuickDuelState.incomingInviter(),outgoing=QuickDuelState.outgoingTarget();
        if(!incoming.isBlank()){
            text(g,memberName(incoming)+" challenged you!",height/2-29,QuickDuelUi.GOLD);
            text(g,"Accept to start a private match",height/2-15,QuickDuelUi.WHITE);
            int half=(wide-6)/2;
            button(g,"ACCEPT",x,height/2+4,half,25,true,mx,my,QuickDuelState::acceptInvite);
            button(g,"DECLINE",x+half+6,height/2+4,half,25,false,mx,my,QuickDuelState::declineInvite);
        }else if(!outgoing.isBlank()){
            text(g,"Waiting for "+memberName(outgoing),height/2-26,QuickDuelUi.GOLD);
            text(g,"Your opponent can accept or decline.",height/2-11,QuickDuelUi.WHITE);
            button(g,"CANCEL INVITATION",x,height/2+7,wide,25,false,mx,my,QuickDuelState::cancelInvite);
        }else{
            button(g,"PLAY SOLO VS BOT",x,49,wide,24,true,mx,my,()->QuickDuelState.startSolo(game));
            text(g,"PARTY • CHALLENGE ONE PLAYER",80,QuickDuelUi.GOLD);
            List<PartyGamesRelayClient.Player> peers=peers();
            if(!PartyGamesRelayClient.hasPartyMembership()){
                text(g,"Join or create the shared party first.",94,QuickDuelUi.WHITE);
                button(g,"OPEN SHARED PARTY",x,108,wide,24,false,mx,my,()->SharedPartyGame.openFor(PartyTabletopPolicy.id(game())));
            }else if(peers.isEmpty()){
                text(g,"Invite someone to your party first.",94,QuickDuelUi.WHITE);
                button(g,"OPEN SHARED PARTY",x,108,wide,24,false,mx,my,()->SharedPartyGame.openFor(PartyTabletopPolicy.id(game())));
            }else{
                int rowH=29,start=94,end=height-57,per=Math.max(1,(end-start)/rowH),pages=Math.max(1,(peers.size()+per-1)/per);
                page=Math.max(0,Math.min(page,pages-1));
                for(int i=0;i<per&&page*per+i<peers.size();i++){
                    var peer=peers.get(page*per+i);int y=start+i*rowH;
                    if(y+25>height-33)break;
                    button(g,"      INVITE "+memberName(peer.id()),x,y,wide,25,false,mx,my,()->QuickDuelState.invite(game,peer.id()));
                    PartyGamesMenuScreen.drawPlayerHead(g,peer,x+3,y);
                }
                if(pages>1){int by=height-53;
                    button(g,"←",x,by,44,17,false,mx,my,()->page=Math.max(0,page-1));
                    button(g,"→",x+wide-44,by,44,17,false,mx,my,()->page=Math.min(pages-1,page+1));
                    QuickDuelUi.label(g,(page+1)+" / "+pages,x+47,by+4,wide-94,QuickDuelUi.WHITE);
                }
            }
        }
        String status=QuickDuelState.inviteStatus();
        if(status!=null&&!status.isBlank()&&(!incoming.isBlank()||!outgoing.isBlank()))text(g,status,height-57,QuickDuelUi.GOLD);
        button(g,"BACK TO PARTY GAMES",(width-Math.min(190,wide))/2,height-27,Math.min(190,wide),20,false,mx,my,()->Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen()));
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        if(e.button()!=0)return super.mouseClicked(e,dbl);
        for(int i=buttons.size()-1;i>=0;i--){var b=buttons.get(i);if(QuickDuelUi.hit(e.x(),e.y(),b.x(),b.y(),b.w(),b.h())){buttons.clear();b.action().run();return true;}}
        if(board!=null&&QuickDuelUi.hit(e.x(),e.y(),board.x(),board.y(),board.width(),board.height())){QuickDuelUi.play(board,e.x(),e.y());return true;}
        return super.mouseClicked(e,dbl);
    }
    @Override public boolean isPauseScreen(){return false;}
}
