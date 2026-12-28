package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Checkers mode picker, party lobby and interactive draughts board. */
public final class PartyCheckersScreen extends Screen {
    private int selected=-1;
    private EditBox code;
    private final boolean boardAtInit;
    private final String lobbyAtInit;
    public PartyCheckersScreen(){super(Component.literal("Checkers"));boardAtInit=PartyCheckersState.active();lobbyAtInit=PartyGamesRelayClient.lobbyCode();}
    public static void open(){Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());}
    @Override protected void init(){
        int cx=width/2;
        if(!boardAtInit){
            if(!PartyGamesRelayClient.isConnected()){
                add("SINGLEPLAYER",cx-110,height/2-35,220,30,()->{PartyCheckersState.startSolo();Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());});
                add("CREATE MULTIPLAYER PARTY",cx-110,height/2+4,220,28,()->PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName()));
                code=new EditBox(font,cx-110,height/2+42,150,22,Component.literal("Party code"));code.setMaxLength(6);addRenderableWidget(code);
                add("JOIN",cx+46,height/2+42,64,22,()->PartyGamesRelayClient.joinLobby(code.getValue(),Minecraft.getInstance().getUser().getName()));
            }else{
                add("SINGLEPLAYER",cx-110,height/2-54,220,28,()->{PartyCheckersState.startSolo();Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());});
                if(PartyGamesRelayClient.isHost())add("START MULTIPLAYER CHECKERS",cx-110,height/2-16,220,30,()->{PartyCheckersState.startMultiplayer();Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());});
                add("LEAVE PARTY",cx-110,height/2+24,220,24,()->{PartyGamesRelayClient.leave();Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());});
            }
        }else{
            add("RESTART",width/2-104,height-42,88,24,()->PartyCheckersState.restart());
            add("CLOSE",width/2+16,height-42,88,24,()->{PartyCheckersState.stop();Minecraft.getInstance().gui.setScreen(null);});
        }
    }
    private void add(String label,int x,int y,int w,int h,Runnable run){addRenderableWidget(Button.builder(Component.literal(label),b->run.run()).bounds(x,y,w,h).build());}
    @Override public void tick(){super.tick();if(!boardAtInit&&(PartyCheckersState.active()||!lobbyAtInit.equals(PartyGamesRelayClient.lobbyCode())))Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        if(PartyCheckersState.active()){
            int size=Math.min(440,Math.min(width-32,height-112));int left=(width-size)/2,top=(height-size)/2-8;
            if(e.x()>=left&&e.x()<left+size&&e.y()>=top&&e.y()<top+size){
                int col=(int)((e.x()-left)*8/size),row=(int)((e.y()-top)*8/size),sq=row*8+col;
                if(selected<0){if(PartyCheckersState.canSelect(sq))selected=sq;}
                else if(selected==sq)selected=-1;
                else if(PartyCheckersState.canMove(selected,sq)){PartyCheckersState.move(selected,sq);selected=-1;}
                else selected=PartyCheckersState.canSelect(sq)?sq:-1;
                return true;
            }
        }
        return super.mouseClicked(e,dbl);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xFF10162D);int cx=width/2;
        g.centeredText(font,Component.literal("🔴  CHECKERS"),cx,18,0xFFFFD84D);
        if(!PartyCheckersState.active()){
            g.centeredText(font,Component.literal("SINGLEPLAYER OR MULTIPLAYER"),cx,height/2-82,0xFFFFFFFF);
            if(PartyGamesRelayClient.isConnected()){
                g.centeredText(font,Component.literal("PARTY CODE: "+PartyGamesRelayClient.lobbyCode()),cx,height/2+104,0xFFFFE45C);
                g.centeredText(font,Component.literal(PartyGamesRelayClient.isHost()?"You are Red • host starts":"Waiting for host to start checkers"),cx,height/2+122,0xFFFFFFFF);
                int y=height/2+148;for(var p:PartyGamesRelayClient.players()){g.centeredText(font,Component.literal(p.name()+(p.host()?" • HOST":"")),cx,y,0xFFFFFFFF);y+=15;}
            }
        }else{
            g.centeredText(font,Component.literal(PartyCheckersState.message()),cx,42,0xFFFFFFFF);
            int size=Math.min(440,Math.min(width-32,height-112));int left=(width-size)/2,top=(height-size)/2-8,cell=size/8;
            for(int row=0;row<8;row++)for(int col=0;col<8;col++){
                int sq=row*8+col,x=left+col*cell,y=top+row*cell;
                int color=((row+col)&1)==0?0xFFE9D2AE:0xFF79543D;
                if(selected==sq)color=0xFFE6C84F;
                
                g.fill(x,y,x+cell,y+cell,color);
                String piece=PartyCheckersState.pieceAt(sq);
                if(!piece.equals("."))drawCheckerPiece(g,x,y,cell,piece.equals("r")||piece.equals("R"),Character.isUpperCase(piece.charAt(0)));
            }
            g.centeredText(font,Component.literal(PartyCheckersState.multiplayer()?(PartyCheckersState.localRed()?"You are Red":"You are Black"):"You are Red • Bot is Black"),cx,top+size+8,0xFFB8C8FF);
        }
        super.extractRenderState(g,mx,my,delta);
    }
    private static void drawCheckerPiece(GuiGraphicsExtractor g,int x,int y,int cell,boolean red,boolean king){
        int cx=x+cell/2,cy=y+cell/2+1,r=Math.max(5,cell/2-4);
        int edge=0xFF171717,base=red?0xFFC83D45:0xFF20242B,light=red?0xFFFF8585:0xFF858C98;
        for(int dy=-r;dy<=r;dy++){int half=(int)Math.sqrt(r*r-dy*dy);g.fill(cx-half,cy+dy,cx+half+1,cy+dy+1,edge);}
        int inner=r-2;
        for(int dy=-inner;dy<=inner;dy++){int half=(int)Math.sqrt(inner*inner-dy*dy);g.fill(cx-half,cy+dy,cx+half+1,cy+dy+1,base);}
        for(int dy=-inner+2;dy<=-inner/2;dy++){int half=(int)Math.sqrt(Math.max(0,inner*inner-dy*dy));g.fill(cx-half+2,cy+dy,cx+half-1,cy+dy+1,light);}
        if(king){int gold=0xFFFFD84D;g.fill(cx-r/2,cy,cx+r/2+1,cy+2,gold);g.fill(cx-r/2,cy-4,cx-r/2+2,cy+1,gold);g.fill(cx-1,cy-6,cx+2,cy+1,gold);g.fill(cx+r/2-1,cy-4,cx+r/2+2,cy+1,gold);}
    }

    @Override public boolean isPauseScreen(){return false;}
}