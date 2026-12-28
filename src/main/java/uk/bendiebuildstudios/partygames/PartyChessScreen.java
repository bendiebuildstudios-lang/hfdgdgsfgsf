package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Chess mode picker, party lobby entry, and interactive 8x8 chessboard. */
public final class PartyChessScreen extends Screen {
    private int selected=-1;
    private java.util.List<String> promotions=java.util.List.of();
    private EditBox code;
    private boolean boardAtInit;
    private String lobbyAtInit = "";
    public PartyChessScreen(){super(Component.literal("Chess"));}
    public static void open(){Minecraft.getInstance().gui.setScreen(new PartyChessScreen());}
    @Override protected void init(){
        int cx=width/2;
        boardAtInit=PartyChessState.active();
        lobbyAtInit=PartyGamesRelayClient.lobbyCode();
        if(!boardAtInit){
            if(!PartyGamesRelayClient.isConnected()){
                add("SINGLEPLAYER",cx-110,height/2-35,220,30,()->{PartyChessState.startSolo();Minecraft.getInstance().gui.setScreen(new PartyChessScreen());});
                add("CREATE MULTIPLAYER PARTY",cx-110,height/2+4,220,28,()->PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName()));
                code=new EditBox(font,cx-110,height/2+42,150,22,Component.literal("Party code"));code.setMaxLength(6);addRenderableWidget(code);
                add("JOIN",cx+46,height/2+42,64,22,()->PartyGamesRelayClient.joinLobby(code.getValue(),Minecraft.getInstance().getUser().getName()));
            }else{
                add("SINGLEPLAYER",cx-110,height/2-54,220,28,()->{PartyChessState.startSolo();Minecraft.getInstance().gui.setScreen(new PartyChessScreen());});
                if(PartyGamesRelayClient.isHost())add("START MULTIPLAYER CHESS",cx-110,height/2-16,220,30,()->{PartyChessState.startMultiplayer();Minecraft.getInstance().gui.setScreen(new PartyChessScreen());});
                add("LEAVE PARTY",cx-110,height/2+24,220,24,()->{PartyGamesRelayClient.leave();Minecraft.getInstance().gui.setScreen(new PartyChessScreen());});
            }
        }else{
            add("RESTART",width/2-150,height-42,88,24,()->{PartyChessState.restart();selected=-1;promotions=java.util.List.of();});
            if(!PartyChessState.multiplayer())add("UNDO",width/2-54,height-42,76,24,()->{PartyChessState.back();selected=-1;});
            add("CLOSE",width/2+34,height-42,88,24,()->Minecraft.getInstance().gui.setScreen(null));
            if(!promotions.isEmpty()){
                String[] labels={"QUEEN","ROOK","BISHOP","KNIGHT"};
                for(int i=0;i<promotions.size();i++){final String move=promotions.get(i);add(labels[i],width/2-150+i*76,height-74,72,22,()->{PartyChessState.choosePromotion(move);promotions=java.util.List.of();selected=-1;});}
            }
        }
    }
    private void add(String label,int x,int y,int w,int h,Runnable run){addRenderableWidget(Button.builder(Component.literal(label),b->run.run()).bounds(x,y,w,h).build());}
    @Override public void tick(){super.tick();if(!boardAtInit&&(PartyChessState.active()||!lobbyAtInit.equals(PartyGamesRelayClient.lobbyCode())))Minecraft.getInstance().gui.setScreen(new PartyChessScreen());}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        if(PartyChessState.active()&&promotions.isEmpty()){
            int size=Math.min(440,Math.min(width-32,height-112));int left=(width-size)/2,top=(height-size)/2-8;
            if(e.x()>=left&&e.x()<left+size&&e.y()>=top&&e.y()<top+size){
                int col=(int)((e.x()-left)*8/size),row=(int)((e.y()-top)*8/size);
                int sq=(7-row)*16+col;
                String piece=PartyChessState.pieceAt(sq);
                if(selected<0){if(!piece.equals(".")&&PartyChessState.canMove()&&((Character.isUpperCase(piece.charAt(0))&&PartyChessState.whiteTurn())||(Character.isLowerCase(piece.charAt(0))&&!PartyChessState.whiteTurn())))selected=sq;}
                else if(selected==sq)selected=-1;
                else if(PartyChessState.selectedCanMove(selected,sq)){
                    promotions=PartyChessState.promotions(selected,sq);
                    if(promotions.isEmpty())PartyChessState.makeMove(squareName(selected)+squareName(sq));
                    selected=-1;
                    if(!promotions.isEmpty())Minecraft.getInstance().gui.setScreen(new PartyChessScreen());
                }else{selected=!piece.equals(".")?sq:-1;}
                return true;
            }
        }
        return super.mouseClicked(e,dbl);
    }
    private String squareName(int i){return ""+(char)('a'+(i&7))+(8-(i>>4));}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xFF10162D);int cx=width/2;
        g.centeredText(font,Component.literal("♟  CHESS"),cx,18,0xFFFFD84D);
        if(!PartyChessState.active()){
            g.centeredText(font,Component.literal("SINGLEPLAYER OR MULTIPLAYER"),cx,height/2-82,0xFFFFFFFF);
            g.centeredText(font,Component.literal(PartyGamesRelayClient.status()),cx,height/2+82,0xFFB8C8FF);
            if(PartyGamesRelayClient.isConnected()){
                g.centeredText(font,Component.literal("PARTY CODE: "+PartyGamesRelayClient.lobbyCode()),cx,height/2+104,0xFFFFE45C);
                g.centeredText(font,Component.literal(PartyGamesRelayClient.isHost()?"You are host • start when ready":"Waiting for the host to start chess"),cx,height/2+122,0xFFFFFFFF);
                int y=height/2+148;for(var p:PartyGamesRelayClient.players()){g.centeredText(font,Component.literal(p.name()+(p.host()?" • HOST":"")),cx,y,0xFFFFFFFF);y+=15;}
            }
        }else{
            g.centeredText(font,Component.literal(PartyChessState.message()),cx,42,0xFFFFFFFF);
            int size=Math.min(440,Math.min(width-32,height-112));int left=(width-size)/2,top=(height-size)/2-8,cell=size/8;
            for(int row=0;row<8;row++)for(int col=0;col<8;col++){
                int sq=(7-row)*16+col,x=left+col*cell,y=top+row*cell;
                int color=((row+col)&1)==0?0xFFE9D2AE:0xFF9C704F;
                if(selected==sq)color=0xFFE6C84F;
                else if(selected>=0&&PartyChessState.selectedCanMove(selected,sq))color=0xFF6EAA75;
                g.fill(x,y,x+cell,y+cell,color);
                String piece=PartyChessState.pieceAt(sq);
                if(!piece.equals("."))g.centeredText(font,Component.literal(PartyChessState.glyph(piece)),x+cell/2,y+cell/2-8,Character.isUpperCase(piece.charAt(0))?0xFFFFFFFF:0xFF171717);
                if(col==0)g.drawString(font,Integer.toString(8-row),x+3,y+2,0xFF222222,false);
                if(row==7)g.drawString(font,Character.toString((char)('a'+col)),x+cell-9,y+cell-12,0xFF222222,false);
            }
            String turn=PartyChessState.multiplayer()?(PartyChessState.localWhite()?"You are White":"You are Black"):"You are White • Practice opponent is Black";
            g.centeredText(font,Component.literal(turn),cx,top+size+8,0xFFB8C8FF);
            if(!promotions.isEmpty())g.centeredText(font,Component.literal("Choose a promotion piece below"),cx,height-92,0xFFFFE45C);
        }
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
}
