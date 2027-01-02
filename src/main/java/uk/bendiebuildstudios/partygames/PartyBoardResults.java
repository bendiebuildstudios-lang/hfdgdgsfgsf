package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
/** Local end-of-match presentation for the shared physical and screen board games. */
final class PartyBoardResults {
    private PartyBoardResults(){}
    private static String checkersSeen="",duelSeen="";
    private static Object world;
    private static long started;
    private static String title="",detail="",kind="";
    private static boolean winner;
    private static String memoryScore="",soundDuelKey="",soundCheckersKey="";
    private static int[] lastCells=new int[0],lastVisible=new int[0];
    private static String lastCheckersBoard="";private static int lastPairs;
    private static int color;
    private static String localName(Minecraft mc){return mc.player==null?"You":mc.player.getName().getString();}
    private static String peerName(String id){return PartyExperienceRelay.players().stream().filter(p->p.id().equals(id)).map(p->p.name()).findFirst().orElse("Opponent");}
    private static void show(String game,boolean draw,boolean won,String description){
        kind=game;memoryScore="";title=draw?"DRAW":won?"YOU WIN!":"YOU LOSE";detail=description;winner=won&&!draw;
        color=draw?0xffffd36b:won?0xff88f2ad:0xffffadad;started=System.currentTimeMillis();
        if(winner)PartyGamesClient.triggerBingoFireworks();
    }
    static void tick(Minecraft mc){
        if(mc.level!=world){world=mc.level;checkersSeen=duelSeen=soundDuelKey=soundCheckersKey="";started=0;}
        if(mc.level==null||mc.player==null)return;
        updateSounds();
        if(!PartyCheckersState.hasMatch()||PartyCheckersState.active()){checkersSeen="";if(kind.equals("checkers")&&started>0)started=0;}
        else{
            String key=PartyCheckersState.matchId(),msg=PartyCheckersState.message();boolean draw=msg.startsWith("Draw"),red=msg.equals("Red wins!"),black=msg.equals("Black wins!");
            if(!key.equals(checkersSeen)&&(draw||red||black)){
                checkersSeen=key;boolean won=!draw&&red==PartyCheckersState.localRed();
                String name=won?localName(mc):PartyCheckersState.multiplayer()?peerName(PartyCheckersState.tablePeer()):"Bot";
                show("checkers",draw,won,draw?(msg.contains("blocked")?"Neither player can move":"Match drawn"):name+" wins Checkers!");
            }
        }
        if(!QuickDuelState.hasMatch()||QuickDuelState.active()){duelSeen="";if(kind.equals("duel")&&started>0)started=0;}
        else{
            String key=QuickDuelState.matchId();
            if(!key.equals(duelSeen)){
                duelSeen=key;int side=QuickDuelState.winner();boolean draw=side<0,won=side==QuickDuelState.localSide();
                String name=won?localName(mc):QuickDuelState.multiplayer()?peerName(QuickDuelState.tablePeer()):"Bot";
                show("duel",draw,won,draw?"Match drawn":name+" wins "+QuickDuelUi.title(QuickDuelState.game())+"!");
                memoryScore=QuickDuelState.game()==QuickDuelState.Game.MEMORY_MATCH?pairScore():"";
            }
        }
    }
    private static String pairScore(){int side=QuickDuelState.localSide();return "Your pairs: "+QuickDuelState.score(side)+"  •  Other: "+QuickDuelState.score(1-side);}
    private static void updateSounds(){
        if(!PartyCheckersState.hasMatch())soundCheckersKey="";
        else{
            String id=PartyCheckersState.matchId();StringBuilder b=new StringBuilder(64);for(int i=0;i<64;i++)b.append(PartyCheckersState.pieceAt(i));String next=b.toString();
            if(id.equals(soundCheckersKey)&&!next.equals(lastCheckersBoard))PartyGamesAudio.playMinecraftSound("block.wood.place",.86f);
            soundCheckersKey=id;lastCheckersBoard=next;
        }
        if(!QuickDuelState.hasMatch()){soundDuelKey="";return;}
        String id=QuickDuelState.matchId();int size=QuickDuelState.rows()*QuickDuelState.columns();
        int[] cells=new int[size],visible=new int[size];for(int i=0;i<size;i++){cells[i]=QuickDuelState.cell(i);visible[i]=QuickDuelState.imageAt(i);}
        int pairs=QuickDuelState.score(0)+QuickDuelState.score(1);
        if(id.equals(soundDuelKey)&&lastCells.length==size){
            if(QuickDuelState.game()==QuickDuelState.Game.MEMORY_MATCH){
                boolean flip=false,hide=false;for(int i=0;i<size;i++){flip|=visible[i]>=0&&lastVisible[i]<0;hide|=visible[i]<0&&lastVisible[i]>=0;}
                if(flip)PartyGamesAudio.playMinecraftSound("item.book.page_turn",1.1f);
                if(pairs>lastPairs)PartyGamesAudio.playMinecraftSound("entity.experience_orb.pickup",1.2f);
                else if(hide)PartyGamesAudio.playMinecraftSound("block.note_block.hat",.8f);
            }else if(!java.util.Arrays.equals(cells,lastCells))PartyGamesAudio.playMinecraftSound("block.wood.place",QuickDuelState.game()==QuickDuelState.Game.CONNECT_FOUR?1.1f:.9f);
        }
        soundDuelKey=id;lastCells=cells;lastVisible=visible;lastPairs=pairs;
    }
    static void hud(GuiGraphicsExtractor g){
        var screen=Minecraft.getInstance().gui.screen();if(screen!=null&&!(screen instanceof ChatScreen))return;
        if(PartyBoardTables.memoryTableVisible()&&QuickDuelState.active()&&QuickDuelState.game()==QuickDuelState.Game.MEMORY_MATCH){
            var f=Minecraft.getInstance().font;String text=pairScore();int cx=g.guiWidth()/2,half=f.width(text)/2+9;
            g.fill(cx-half,8,cx+half,23,0xdc171d2a);g.centeredText(f,Component.literal(text),cx,12,0xfff5d76b);
        }
        if(kind.equals("duel")&&QuickDuelPopout.usesRpsPresentation())return;
        draw(g);
    }
    static void screen(GuiGraphicsExtractor g,String game){if(kind.equals(game))draw(g);}
    private static void draw(GuiGraphicsExtractor g){
        long age=System.currentTimeMillis()-started;if(started==0||age<0||age>6200)return;
        var f=Minecraft.getInstance().font;int w=g.guiWidth(),h=g.guiHeight(),cx=w/2,cy=h/2;
        int box=Math.min(w-12,Math.max(170,Math.min(300,f.width(detail)+30)));if(box<=0)return;
        g.fill(cx-box/2,cy-36,cx+box/2,cy+36,0xf01a2130);g.fill(cx-box/2,cy-36,cx+box/2,cy-33,color);g.fill(cx-box/2,cy+33,cx+box/2,cy+36,color);
        var pose=g.pose();float scale=Math.max(1,Math.min(2.6f,(box-18f)/Math.max(1,f.width(title))));pose.pushMatrix();
        try{pose.translate((float)cx,cy-20f);pose.scale(scale);g.centeredText(f,Component.literal(title),0,0,color);}finally{pose.popMatrix();}
        g.centeredText(f,Component.literal(f.plainSubstrByWidth(detail,box-10)),cx,cy+12,0xfff3f6ff);
        g.centeredText(f,Component.literal(memoryScore.isBlank()?"Rematch when ready":memoryScore),cx,cy+23,0xffa8b6d6);
        if(winner&&age<4400){int[] colours={0xfff5d76b,0xff70e9b3,0xff78b8ff,0xffff91ae};for(int i=0;i<20;i++){double angle=i*Math.PI*2/20;double progress=(age+i*47)%1200/1200.0;int x=cx+(int)(Math.cos(angle)*box*.55*progress),y=cy+(int)(Math.sin(angle)*70*progress);g.fill(x,y,x+2,y+2,colours[i%4]);}}
    }
}
