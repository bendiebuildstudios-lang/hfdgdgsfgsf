package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Checkers mode picker, cosmetic shop, owned-item inventory and interactive board. */
public final class PartyCheckersScreen extends Screen {
    private enum Category { PIECES, BOARDS, PACKS }
    private int selected=-1;
    private boolean shopOpen;
    private boolean inventoryOpen;
    private Category shopCategory=Category.PIECES;
    private Category inventoryCategory=Category.PIECES;
    private String shopMessage="Choose a style to preview it, then click again to buy.";
    private String selectedPreviewId="";
    private EditBox code;
    private final boolean boardAtInit;
    private final String lobbyAtInit;

    public PartyCheckersScreen(){super(Component.literal("Checkers"));boardAtInit=PartyCheckersState.active();lobbyAtInit=PartyGamesRelayClient.lobbyCode();}
    public static void open(){Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());}

    @Override protected void init(){
        int cx=width/2;
        if(!boardAtInit){
            if(shopOpen){
                add("BACK",cx-48,24,96,24,()->{shopOpen=false;selectedPreviewId="";clearWidgets();init();});
                add("PIECES",cx-150,58,96,22,()->{shopCategory=Category.PIECES;selectedPreviewId="";clearWidgets();init();});
                add("BOARDS",cx-48,58,96,22,()->{shopCategory=Category.BOARDS;selectedPreviewId="";clearWidgets();init();});
                add("PACKS",cx+54,58,96,22,()->{shopCategory=Category.PACKS;selectedPreviewId="";clearWidgets();init();});
                if(shopCategory==Category.PACKS){
                    if(!CosmeticProfile.isOwned("checker_pack_candy"))
                        addShop("CANDY PACK • SAVE 140 BG + BONUS BOARD","checker_pack_candy",250,cx-145,100,290,28);
                }else if(shopCategory==Category.PIECES){
                    addShop("GUMMY PIECES","checker_piece_gummy",80,cx-145,96,140,24);
                    addShop("LOLLIPOP PIECES","checker_piece_lollipop",80,cx+5,96,140,24);
                    addShop("JELLYBEAN PIECES","checker_piece_jellybean",80,cx-145,128,140,24);
                    addShop("STAR PIECES","checker_piece_star",100,cx+5,128,140,24);
                    addShop("HEART PIECES","checker_piece_heart",100,cx-145,160,140,24);
                }else{
                    addShop("CANDY BOARD","checker_board_candy",150,cx-145,96,140,24);
                    addShop("ROYAL BOARD","checker_board_royal",150,cx+5,96,140,24);
                }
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
        }else if(inventoryOpen){
            add("BACK",cx-48,24,96,24,()->{inventoryOpen=false;clearWidgets();init();});
            add("PIECES",cx-100,60,96,22,()->{inventoryCategory=Category.PIECES;clearWidgets();init();});
            add("BOARDS",cx+4,60,96,22,()->{inventoryCategory=Category.BOARDS;clearWidgets();init();});
            if(inventoryCategory==Category.PIECES){
                addOwned("checker_piece_classic","CLASSIC PIECES",cx-145,100);
                addOwned("checker_piece_gummy","GUMMY PIECES",cx+5,100);
                addOwned("checker_piece_lollipop","LOLLIPOP PIECES",cx-145,132);
                addOwned("checker_piece_jellybean","JELLYBEAN PIECES",cx+5,132);
                addOwned("checker_piece_star","STAR PIECES",cx-145,164);
                addOwned("checker_piece_heart","HEART PIECES",cx+5,164);
            }else{
                addOwned("checker_board_classic","CLASSIC BOARD",cx-145,100);
                addOwned("checker_board_candy","CANDY BOARD",cx+5,100);
                addOwned("checker_board_royal","ROYAL BOARD",cx-145,132);
            }
        }else{
            add("RESTART",width/2-156,height-42,88,24,()->PartyCheckersState.restart());
            add("INVENTORY",width/2-44,height-42,88,24,()->{inventoryOpen=true;clearWidgets();init();});
            add("CLOSE",width/2+68,height-42,88,24,()->{PartyCheckersState.stop();Minecraft.getInstance().gui.setScreen(null);});
        }
    }

    private void add(String label,int x,int y,int w,int h,Runnable run){
        addRenderableWidget(Button.builder(Component.literal(label),b->run.run()).bounds(x,y,w,h).build());
    }
    private void addShop(String label,String id,int price,int x,int y,int w,int h){
        if(CosmeticProfile.isOwned(id))return;
        String action=(id.equals(selectedPreviewId)?"BUY ":"PREVIEW ")+label+" • "+price+" BG";
        add(action,x,y,w,h,()->{
            if(!id.equals(selectedPreviewId)){
                selectedPreviewId=id;
                shopMessage="Preview selected • click the item again to buy.";
            }else{
                boolean ok=CosmeticProfile.buyOrEquip(id,price);
                shopMessage=ok?"Selection updated.":"Not enough Bingold.";
                if(ok)selectedPreviewId="";
            }
            clearWidgets();init();
        });
    }
    private void addOwned(String id,String label,int x,int y){
        if(!CosmeticProfile.isOwned(id))return;
        add(label+(CosmeticProfile.isEquipped(id)?" • EQUIPPED":""),x,y,140,24,()->{
            CosmeticProfile.buyOrEquip(id,0);clearWidgets();init();
        });
    }

    @Override public void tick(){
        super.tick();
        if(boardAtInit!=PartyCheckersState.active()||(!boardAtInit&&!lobbyAtInit.equals(PartyGamesRelayClient.lobbyCode())))
            Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());
    }

    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        if(PartyCheckersState.active()&&!inventoryOpen){
            int size=Math.min(480,Math.min(width-32,height-128))/8*8;int left=(width-size)/2,top=(height-size)/2-8;
            if(e.x()>=left&&e.x()<left+size&&e.y()>=top&&e.y()<top+size){
                int col=(int)((e.x()-left)*8/size),row=(int)((e.y()-top)*8/size),sq=PartyCheckersState.localRed()?row*8+col:63-row*8-col;
                if(selected<0){if(PartyCheckersState.canSelect(sq))selected=sq;}
                else if(selected==sq)selected=-1;
                else if(PartyCheckersState.canMove(selected,sq)){PartyCheckersState.move(selected,sq);selected=PartyCheckersState.chain();}
                else selected=PartyCheckersState.canSelect(sq)?sq:-1;
                return true;
            }
        }
        return super.mouseClicked(e,dbl);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int cx=width/2;
        g.fill(0,0,width,height,0xff101725);
        for(int i=0;i<height;i+=12)g.fill(0,i,width,i+12,((12+36*i/height)<<24)|0x49869f);
        g.fill(0,0,width,34,0xff101521);g.fill(0,33,width,35,0xffd8b073);
        g.centeredText(font,Component.literal("C H E C K E R S"),cx,18,0xFFFFD84D);
        if(!PartyCheckersState.active()){
            if(shopOpen){
                g.fill(cx-170,42,cx+170,266,0xEE151B2A);g.fill(cx-170,42,cx+170,46,0xFFFFD84D);
                g.centeredText(font,Component.literal("CHECKERS SHOP"),cx,52,0xFFFFD84D);
                g.centeredText(font,Component.literal("BINGOLD: "+CosmeticProfile.bingold()),cx,68,0xFFFFFFFF);
                drawShopPreview(g,cx);
                g.centeredText(font,Component.literal(shopMessage),cx,248,0xFFB8C8FF);
            }else g.centeredText(font,Component.literal(PartyCheckersState.message().equals("Red to move")?"CHOOSE YOUR TABLE":PartyCheckersState.message()),cx,height/2-82,0xFFFFFFFF);
            if(!shopOpen&&PartyGamesRelayClient.isConnected()){
                g.centeredText(font,Component.literal("PARTY CODE: "+PartyGamesRelayClient.lobbyCode()),cx,height/2+104,0xFFFFE45C);
                g.centeredText(font,Component.literal(PartyGamesRelayClient.isHost()?"You are Red • host starts":"Waiting for host to start checkers"),cx,height/2+122,0xFFFFFFFF);
                int y=height/2+148;for(var p:PartyGamesRelayClient.players()){g.centeredText(font,Component.literal(p.name()+(p.host()?" • HOST":"")),cx,y,0xFFFFFFFF);y+=15;}
            }
        }else if(inventoryOpen){
            g.fill(cx-170,42,cx+170,266,0xEE151B2A);g.fill(cx-170,42,cx+170,46,0xFFFFD84D);
            g.centeredText(font,Component.literal("CHECKERS INVENTORY"),cx,52,0xFFFFD84D);
            g.centeredText(font,Component.literal(inventoryCategory==Category.PIECES?"OWNED PIECE STYLES":"OWNED BOARD COLOURS"),cx,88,0xFFFFFFFF);
            g.centeredText(font,Component.literal("Select an owned item to equip it."),cx,232,0xFFB8C8FF);
        }else{
            g.centeredText(font,Component.literal(PartyCheckersState.message()),cx,42,0xFFFFFFFF);
            int size=Math.min(480,Math.min(width-32,height-128))/8*8;int left=(width-size)/2,top=(height-size)/2-8,cell=size/8;
            g.fill(left-5,top-5,left+size+5,top+size+5,0xffc3996a);
            g.fill(left-3,top-3,left+size+3,top+size+3,0xff231e29);
            g.centeredText(font,Component.literal("RED  "+PartyCheckersState.count(true)),52,13,0xffff8484);
            g.centeredText(font,Component.literal("BLACK  "+PartyCheckersState.count(false)),width-52,13,0xffdddded);
            var motion=PartyCheckersState.botMotion();
            for(int row=0;row<8;row++)for(int col=0;col<8;col++){
                int sq=PartyCheckersState.localRed()?row*8+col:63-row*8-col,x=left+col*cell,y=top+row*cell;
                String boardStyle=CosmeticProfile.equippedCheckerBoard();
                int light=boardStyle.equals("checker_board_candy")?0xFFFFC6E6:boardStyle.equals("checker_board_royal")?0xFFE8D18C:0xFFE9D2AE;
                int dark=boardStyle.equals("checker_board_candy")?0xFF4A6BD9:boardStyle.equals("checker_board_royal")?0xFF263C72:0xFF79543D;
                int color=((row+col)&1)==0?light:dark;
                if(PartyCheckersState.recentOpponent(sq))color=0xffb48b62;
                if(selected==sq||PartyCheckersState.chain()==sq)color=0xffefbf55;
                g.fill(x,y,x+cell,y+cell,color);
                String piece=PartyCheckersState.pieceAt(sq);
                if(!piece.equals(".")&&(motion==null||sq!=motion.from())){
                    boolean red=piece.equals("r")||piece.equals("R");
                    drawCheckerPiece(g,x,y,cell,red,Character.isUpperCase(piece.charAt(0)),CosmeticProfile.equippedCheckerPiece());
                }
            }
            if(motion!=null){
                int from=PartyCheckersState.localRed()?motion.from():63-motion.from();
                int to=PartyCheckersState.localRed()?motion.to():63-motion.to();
                double t=motion.progress();
                int px=left+(int)Math.round((from%8+(to%8-from%8)*t)*cell);
                int py=top+(int)Math.round((from/8+(to/8-from/8)*t)*cell);
                char p=motion.piece();
                drawCheckerPiece(g,px,py,cell,p=='r'||p=='R',Character.isUpperCase(p),CosmeticProfile.equippedCheckerPiece());
            }
            g.centeredText(font,Component.literal(PartyCheckersState.multiplayer()?(PartyCheckersState.localRed()?"You are Red":"You are Black"):"You are Red • Bot is Black"),cx,top+size+8,0xFFB8C8FF);
        }
        super.extractRenderState(g,mx,my,delta);
    }

    private void drawShopPreview(GuiGraphicsExtractor g,int cx){
        if(selectedPreviewId.isBlank())return;
        if(selectedPreviewId.startsWith("checker_piece_")){
            drawCheckerPiece(g,cx-22,176,44,true,false,selectedPreviewId);
            g.centeredText(font,Component.literal("PIECE STYLE PREVIEW"),cx,226,0xFFFFD45A);
        }else if(selectedPreviewId.startsWith("checker_board_")){
            drawBoardSwatch(g,cx-36,164,18,selectedPreviewId);
            g.centeredText(font,Component.literal("BOARD COLOUR PREVIEW"),cx,240,0xFFFFD45A);
        }else if(selectedPreviewId.equals("checker_pack_candy")){
            drawCheckerPiece(g,cx-66,176,38,true,false,"checker_piece_gummy");
            drawCheckerPiece(g,cx-19,176,38,true,false,"checker_piece_lollipop");
            drawCheckerPiece(g,cx+28,176,38,true,false,"checker_piece_jellybean");
            g.centeredText(font,Component.literal("3 PIECE STYLES + CANDY BOARD"),cx,226,0xFFFFD45A);
        }else if(shopCategory==Category.PACKS){
            g.centeredText(font,Component.literal("PACK REWARDS PREVIEW"),cx,204,0xFFFFD45A);
        }
    }
    private void drawBoardSwatch(GuiGraphicsExtractor g,int left,int top,int cell,String style){
        boolean candy=style.equals("checker_board_candy"),royal=style.equals("checker_board_royal");
        int light=candy?0xFFFFC6E6:royal?0xFFE8D18C:0xFFE9D2AE;
        int dark=candy?0xFF4A6BD9:royal?0xFF263C72:0xFF79543D;
        for(int row=0;row<4;row++)for(int col=0;col<4;col++)
            g.fill(left+col*cell,top+row*cell,left+(col+1)*cell,top+(row+1)*cell,((row+col)&1)==0?light:dark);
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
