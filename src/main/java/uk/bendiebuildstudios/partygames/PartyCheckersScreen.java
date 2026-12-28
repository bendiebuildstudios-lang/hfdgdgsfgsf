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
    private boolean shopOpen;
    private String shopMessage="Choose a board and piece style.";
    private EditBox code;
    private final boolean boardAtInit;
    private final String lobbyAtInit;
    public PartyCheckersScreen(){super(Component.literal("Checkers"));boardAtInit=PartyCheckersState.active();lobbyAtInit=PartyGamesRelayClient.lobbyCode();}
    public static void open(){Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());}
    @Override protected void init(){
        int cx=width/2;
        if(!boardAtInit){
            if(shopOpen){
                add("BACK",cx-48,24,96,24,()->{shopOpen=false;clearWidgets();init();});
                addShop("CANDY PACK • 250", "checker_pack_candy", 250, cx-145, 66, 290, 26);
                addShop("GUMMY PIECES • 80", "checker_piece_gummy", 80, cx-145, 100, 140, 24);
                addShop("LOLLIPOP PIECES • 80", "checker_piece_lollipop", 80, cx+5, 100, 140, 24);
                addShop("JELLYBEAN PIECES • 80", "checker_piece_jellybean", 80, cx-145, 132, 140, 24);
                addShop("CANDY BOARD • 150", "checker_board_candy", 150, cx+5, 132, 140, 24);
                addShop("ROYAL BOARD • 150", "checker_board_royal", 150, cx-145, 164, 140, 24);
                add("CLASSIC PIECES",cx+5,164,140,24,()->{CosmeticProfile.buyOrEquip("checker_piece_classic",0);shopMessage="Classic pieces equipped.";});
                addShop("STAR PIECES • 100","checker_piece_star",100,cx-145,196,140,24);
                addShop("HEART PIECES • 100","checker_piece_heart",100,cx+5,196,140,24);
                add("CLASSIC BOARD",cx-70,228,140,24,()->{CosmeticProfile.buyOrEquip("checker_board_classic",0);shopMessage="Classic board equipped.";});
                return;
            }
            if(!PartyGamesRelayClient.isConnected()){
                add("SINGLEPLAYER",cx-110,height/2-35,220,30,()->{PartyCheckersState.startSolo();Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());});
                add("CHECKERS SHOP",cx-70,height-44,140,24,()->{shopOpen=true;clearWidgets();init();});
                add("CREATE MULTIPLAYER PARTY",cx-110,height/2+4,220,28,()->PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName()));
                code=new EditBox(font,cx-110,height/2+42,150,22,Component.literal("Party code"));code.setMaxLength(6);addRenderableWidget(code);
                add("JOIN",cx+46,height/2+42,64,22,()->PartyGamesRelayClient.joinLobby(code.getValue(),Minecraft.getInstance().getUser().getName()));
            }else{
                add("SINGLEPLAYER",cx-110,height/2-54,220,28,()->{PartyCheckersState.startSolo();Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());});
                add("CHECKERS SHOP",cx-70,height-44,140,24,()->{shopOpen=true;clearWidgets();init();});
                if(PartyGamesRelayClient.isHost())add("START MULTIPLAYER CHECKERS",cx-110,height/2-16,220,30,()->{PartyCheckersState.startMultiplayer();Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());});
                add("LEAVE PARTY",cx-110,height/2+24,220,24,()->{PartyGamesRelayClient.leave();Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());});
            }
        }else{
            add("RESTART",width/2-104,height-42,88,24,()->PartyCheckersState.restart());
            add("CLOSE",width/2+16,height-42,88,24,()->{PartyCheckersState.stop();Minecraft.getInstance().gui.setScreen(null);});
        }
    }
    private void add(String label,int x,int y,int w,int h,Runnable run){addRenderableWidget(Button.builder(Component.literal(label),b->run.run()).bounds(x,y,w,h).build());}
    private void addShop(String label,String id,int price,int x,int y,int w,int h){
        boolean owned=CosmeticProfile.isOwned(id);
        add(owned?(CosmeticProfile.isEquipped(id)?"EQUIPPED":"EQUIP"):label+"  •  "+price+" BG",x,y,w,h,()->{
            boolean ok=CosmeticProfile.buyOrEquip(id,price);
            shopMessage=ok?(owned?"Equipped!":"Purchased and equipped!"):"Not enough Bingold.";
            clearWidgets();init();
        });
    }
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
            if(shopOpen){
                g.fill(cx-170,42,cx+170,266,0xEE151B2A);g.fill(cx-170,42,cx+170,46,0xFFFFD84D);
                g.centeredText(font,Component.literal("CHECKERS SHOP"),cx,52,0xFFFFD84D);
                g.centeredText(font,Component.literal("BINGOLD: "+CosmeticProfile.bingold()),cx,68,0xFFFFFFFF);
                g.centeredText(font,Component.literal(shopMessage),cx,248,0xFFB8C8FF);
            }else g.centeredText(font,Component.literal("SINGLEPLAYER OR MULTIPLAYER"),cx,height/2-82,0xFFFFFFFF);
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
                boolean localHalf=PartyCheckersState.localRed()?row>=4:row<4;
                String boardStyle=localHalf?CosmeticProfile.equippedCheckerBoard():"checker_board_classic";
                int light=boardStyle.equals("checker_board_candy")?0xFFFFC6E6:boardStyle.equals("checker_board_royal")?0xFFE8D18C:0xFFE9D2AE;
                int dark=boardStyle.equals("checker_board_candy")?0xFF4A6BD9:boardStyle.equals("checker_board_royal")?0xFF263C72:0xFF79543D;
                int color=((row+col)&1)==0?light:dark;
                if(selected==sq)color=0xFFE6C84F;
                
                g.fill(x,y,x+cell,y+cell,color);
                String piece=PartyCheckersState.pieceAt(sq);
                if(!piece.equals(".")){
                    boolean red=piece.equals("r")||piece.equals("R");
                    boolean localPiece=red==PartyCheckersState.localRed();
                    String style=localPiece?CosmeticProfile.equippedCheckerPiece():switch(Math.floorMod(sq,5)){
                        case 0->"checker_piece_gummy";case 1->"checker_piece_lollipop";case 2->"checker_piece_jellybean";
                        case 3->"checker_piece_star";default->"checker_piece_heart";};
                    drawCheckerPiece(g,x,y,cell,red,Character.isUpperCase(piece.charAt(0)),style);
                }
            }
            g.centeredText(font,Component.literal(PartyCheckersState.multiplayer()?(PartyCheckersState.localRed()?"You are Red":"You are Black"):"You are Red • Bot is Black"),cx,top+size+8,0xFFB8C8FF);
        }
        super.extractRenderState(g,mx,my,delta);
    }
    private static void drawCheckerPiece(GuiGraphicsExtractor g,int x,int y,int cell,boolean red,boolean king,String style){
        int cx=x+cell/2,cy=y+cell/2+1,r=Math.max(5,cell/2-4);
        int edge=0xFF171717;
        int base=style.equals("checker_piece_gummy")?(red?0xFFFF6B9B:0xFF5CD6E8)
            :style.equals("checker_piece_lollipop")?(red?0xFFFFB347:0xFF7B8CFF)
            :style.equals("checker_piece_jellybean")?(red?0xFFFF4E5D:0xFF4A4A55)
            :style.equals("checker_piece_star")?(red?0xFFB44DCE:0xFF3C78D8)
            :style.equals("checker_piece_heart")?(red?0xFFE83E68:0xFF36A6B7)
            :(red?0xFFC83D45:0xFF20242B);
        int light=style.equals("checker_piece_gummy")?0xFFFFFFFF:style.equals("checker_piece_lollipop")?0xFFFFF0A8:(red?0xFFFF8585:0xFF858C98);
        for(int dy=-r;dy<=r;dy++){int half=(int)Math.sqrt(r*r-dy*dy);g.fill(cx-half,cy+dy,cx+half+1,cy+dy+1,edge);}
        int inner=r-2;
        for(int dy=-inner;dy<=inner;dy++){int half=(int)Math.sqrt(inner*inner-dy*dy);g.fill(cx-half,cy+dy,cx+half+1,cy+dy+1,base);}
        for(int dy=-inner+2;dy<=-inner/2;dy++){int half=(int)Math.sqrt(Math.max(0,inner*inner-dy*dy));g.fill(cx-half+2,cy+dy,cx+half-1,cy+dy+1,light);}
        if(style.equals("checker_piece_lollipop"))g.fill(cx-1,cy+3,cx+2,cy+r+3,0xFFE7D8B1);
        if(style.equals("checker_piece_star")){
            int mark=0xFFFFE56B;g.fill(cx-2,cy-r/2,cx+3,cy+r/2+1,mark);g.fill(cx-r/2,cy-2,cx+r/2+1,cy+3,mark);
            g.fill(cx-r/3,cy-r/3,cx+r/3+1,cy+r/3+1,mark);
        }
        if(style.equals("checker_piece_heart")){
            int mark=0xFFFFD6E2;g.fill(cx-r/2,cy-r/3,cx,cy+2,mark);g.fill(cx,cy-r/3,cx+r/2+1,cy+2,mark);
            g.fill(cx-r/3,cy+1,cx+r/3+1,cy+r/2,mark);g.fill(cx-2,cy+r/3,cx+3,cy+r-1,mark);
        }
        if(king){int gold=0xFFFFD84D;g.fill(cx-r/2,cy,cx+r/2+1,cy+2,gold);g.fill(cx-r/2,cy-4,cx-r/2+2,cy+1,gold);g.fill(cx-1,cy-6,cx+2,cy+1,gold);g.fill(cx+r/2-1,cy-4,cx+r/2+2,cy+1,gold);}
    }

    @Override public boolean isPauseScreen(){return false;}
}