package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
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
    private String shopMessage="";
    private int shopPage,shopMouseX,shopMouseY,packVariant,shopWheelPages=1,shopWheelRight;
    private boolean shopConfirm;
    private record ShopAction(int x,int y,int w,int h,Runnable action){}
    private final java.util.ArrayList<ShopAction> shopActions=new java.util.ArrayList<>();
    private record StoneButton(String label,int x,int y,int w,int h){}
    private final java.util.ArrayList<StoneButton> stoneButtons=new java.util.ArrayList<>();
    private record PiecePreview(String id,String label,int x,int y,int w,int h){}
    private final java.util.ArrayList<PiecePreview> piecePreviews=new java.util.ArrayList<>();
    private static final net.minecraft.resources.Identifier STONE=net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft","textures/block/stone.png");
    private String selectedPreviewId="";
    private Button restartButton;
    private final boolean boardAtInit;
    private final String lobbyAtInit;

    public PartyCheckersScreen(){super(Component.literal("Checkers"));boardAtInit=PartyCheckersState.hasMatch();lobbyAtInit=PartyGamesRelayClient.lobbyCode();if(boardAtInit)selected=PartyCheckersPopout.takeSelection();}
    public static void open(){
        if(!PartyTabletopPolicy.allow("checkers"))return;
        if(!PartyCheckersState.hasMatch()&&(!PartyCheckersState.incomingInviter().isBlank()||!PartyCheckersState.outgoingTarget().isBlank()))openInvitations();
        else Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());
    }
    public static void openInvitations(){if(PartyTabletopPolicy.allow("checkers"))Minecraft.getInstance().gui.setScreen(new PartyCheckersInviteScreen());}

    @Override protected void init(){
        stoneButtons.clear();piecePreviews.clear();shopActions.clear();restartButton=null;
        PartyCheckersState.setLocalStyles(CosmeticProfile.equippedCheckerBoard(),CosmeticProfile.equippedCheckerPiece());
        int cx=width/2;
        if(shopOpen||inventoryOpen)return; // preview catalogue has its own hit zones
        if(!boardAtInit){
            int menuW=Math.min(220,width-24),footW=Math.min(133,(width-24)/2);
            add("SINGLEPLAYER",cx-menuW/2,height/2-48,menuW,28,()->{
                PartyCheckersState.startSolo();
                Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());
            });
            add("PARTY 1V1 • INVITE PLAYER",cx-menuW/2,height/2-12,menuW,28,PartyCheckersScreen::openInvitations);
            add("BACK TO PARTY GAMES",cx-menuW/2,height/2+24,menuW,24,PartyGamesMenuScreen::openTabletopGames);
            add("CHECKERS SHOP",cx-footW-4,height-44,footW,24,()->{shopOpen=true;shopPage=0;selectedPreviewId="";shopConfirm=false;shopMessage="";clearWidgets();init();});
            add("INVENTORY",cx+4,height-44,footW,24,()->{inventoryOpen=true;shopPage=0;selectedPreviewId="";shopConfirm=false;shopMessage="";clearWidgets();init();});
        }else{
            int buttonW=Math.max(30,Math.min(105,(width-26)/4)),left=cx-(4*buttonW+12)/2;
            restartButton=add("RESTART",left,height-42,buttonW,24,()->{PartyCheckersState.restart();selected=-1;});
            add("INVENTORY",left+buttonW+4,height-42,buttonW,24,()->{inventoryOpen=true;shopPage=0;selectedPreviewId="";shopConfirm=false;shopMessage="";clearWidgets();init();});
            add("POPOUT",left+2*(buttonW+4),height-42,buttonW,24,()->PartyCheckersPopout.open(selected));
            add("CLOSE",left+3*(buttonW+4),height-42,buttonW,24,()->{PartyCheckersState.stop();Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());});
        }
    }

    private Button add(String label,int x,int y,int w,int h,Runnable run){
        Button button=Button.builder(Component.literal(label),b->run.run()).bounds(x,y,w,h).build();
        addRenderableWidget(button);
        stoneButtons.add(new StoneButton(label,x,y,w,h));
        return button;
    }
    private String restartLabel(){
        return PartyCheckersState.multiplayer()
            ? (PartyCheckersState.localRestartVoted()?"VOTED":"RESTART")+" "+PartyCheckersState.restartVotes()+"/2"
            : "RESTART";
    }
    private void addPiecePreview(String id,String label,int index){
        if(!CosmeticProfile.isOwned(id))return;
        int w=Math.min(140,(width-28)/2),h=Math.max(34,Math.min(48,(height-116)/3)),x=width/2+(index%2==0?-w-5:5),y=100+(index/2)*(h+4);
        addRenderableWidget(Button.builder(Component.literal(label+" PIECES"),button->{CosmeticProfile.buyOrEquip(id,0);PartyCheckersState.setLocalStyles(CosmeticProfile.equippedCheckerBoard(),CosmeticProfile.equippedCheckerPiece());clearWidgets();init();}).bounds(x,y,w,h).build());
        piecePreviews.add(new PiecePreview(id,label,x,y,w,h));
    }
    private void addOwned(String id,String label,int x,int y){
        if(!CosmeticProfile.isOwned(id))return;
        add(label+(CosmeticProfile.isEquipped(id)?" • EQUIPPED":""),x,y,140,24,()->{
            CosmeticProfile.buyOrEquip(id,0);PartyCheckersState.setLocalStyles(CosmeticProfile.equippedCheckerBoard(),CosmeticProfile.equippedCheckerPiece());clearWidgets();init();
        });
    }

    @Override public void tick(){
        super.tick();
        PartyCheckersState.setLocalStyles(CosmeticProfile.equippedCheckerBoard(),CosmeticProfile.equippedCheckerPiece());
        if(restartButton!=null)restartButton.setMessage(Component.literal(restartLabel()));
        if(boardAtInit!=PartyCheckersState.hasMatch()||(!boardAtInit&&!lobbyAtInit.equals(PartyGamesRelayClient.lobbyCode())))
            Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen());
    }

    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0&&(shopOpen||inventoryOpen)&&shopWheelPages>1&&!shopConfirm&&mx<shopWheelRight){int next=MenuWheel.page(shopPage,shopWheelPages,sy);if(next!=shopPage){shopPage=next;selectPreview("");shopActions.clear();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        if(shopOpen||inventoryOpen){
            if(e.button()!=0)return false;
            for(int i=shopActions.size()-1;i>=0;i--){var a=shopActions.get(i);if(e.x()>=a.x()&&e.x()<a.x()+a.w()&&e.y()>=a.y()&&e.y()<a.y()+a.h()){shopActions.clear();shopWheelPages=1;a.action().run();return true;}}
            return true;
        }
        if(PartyCheckersState.active()&&!inventoryOpen){
            int size=boardSize();int left=(width-size)/2,top=(height-size)/2-8;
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
        if(shopOpen||inventoryOpen){drawCheckersShop(g,mx,my);return;}
        int cx=width/2;
        checkerBackdrop(g);
        g.fill(0,0,width,34,0xff101521);g.fill(0,33,width,35,0xffd8b073);
        g.centeredText(font,Component.literal("C H E C K E R S"),cx,18,0xFFFFD84D);
        if(!PartyCheckersState.hasMatch()&&!inventoryOpen){
            if(shopOpen){drawCheckersShop(g,mx,my);return;}
            else g.centeredText(font,Component.literal(PartyCheckersState.message().equals("Red to move")?"CHOOSE YOUR TABLE":PartyCheckersState.message()),cx,height/2-82,0xFFFFFFFF);
            if(!shopOpen)g.centeredText(font,Component.literal("SOLO OR INVITE AN ONLINE PLAYER"),cx,height/2-62,0xFFFFE45C);
        }else if(inventoryOpen){
            g.fill(cx-170,42,cx+170,266,0xEE151B2A);g.fill(cx-170,42,cx+170,46,0xFFFFD84D);
            g.centeredText(font,Component.literal("CHECKERS INVENTORY"),cx,52,0xFFFFD84D);
            g.centeredText(font,Component.literal(inventoryCategory==Category.PIECES?"OWNED PIECE STYLES":"OWNED BOARD COLOURS"),cx,88,0xFFFFFFFF);
            if(inventoryCategory==Category.BOARDS)g.centeredText(font,Component.literal("Select an owned item to equip it."),cx,232,0xFFB8C8FF);
        }else{
            g.centeredText(font,Component.literal(PartyCheckersState.message()),cx,42,0xFFFFFFFF);
            int size=boardSize();int left=(width-size)/2,top=(height-size)/2-8,cell=size/8;
            g.fill(left-5,top-5,left+size+5,top+size+5,0xffc3996a);
            g.fill(left-3,top-3,left+size+3,top+size+3,0xff231e29);
            g.centeredText(font,Component.literal("RED  "+PartyCheckersState.count(true)),52,13,0xffff8484);
            g.centeredText(font,Component.literal("BLACK  "+PartyCheckersState.count(false)),width-52,13,0xffdddded);
            var motion=PartyCheckersState.botMotion();
            for(int row=0;row<8;row++)for(int col=0;col<8;col++){
                int sq=PartyCheckersState.localRed()?row*8+col:63-row*8-col,x=left+col*cell,y=top+row*cell;
                // The board is oriented so the local player always has the bottom half.
                String boardStyle=row>=4?PartyCheckersState.localBoard():PartyCheckersState.opponentBoard();
                int light=CheckerCatalog.boardColor(boardStyle,true);
                int dark=CheckerCatalog.boardColor(boardStyle,false);
                int color=((row+col)&1)==0?light:dark;
                if(PartyCheckersState.recentOpponent(sq))color=0xffb48b62;
                if(selected==sq||PartyCheckersState.chain()==sq)color=0xffefbf55;
                g.fill(x,y,x+cell,y+cell,color);
                String piece=PartyCheckersState.pieceAt(sq);
                if(!piece.equals(".")&&(motion==null||sq!=motion.from())){
                    boolean red=piece.equals("r")||piece.equals("R");
                    drawCheckerPiece(g,x,y,cell,red,Character.isUpperCase(piece.charAt(0)),PartyCheckersState.pieceStyle(red));
                }
            }
            if(motion!=null){
                int from=PartyCheckersState.localRed()?motion.from():63-motion.from();
                int to=PartyCheckersState.localRed()?motion.to():63-motion.to();
                double t=motion.progress();
                int px=left+(int)Math.round((from%8+(to%8-from%8)*t)*cell);
                int py=top+(int)Math.round((from/8+(to/8-from/8)*t)*cell);
                char p=motion.piece();
                drawCheckerPiece(g,px,py,cell,p=='r'||p=='R',Character.isUpperCase(p),PartyCheckersState.pieceStyle(p=='r'||p=='R'));
            }
            drawCaptureTray(g,left,top,size,cell,true);
            drawCaptureTray(g,left,top,size,cell,false);
            g.centeredText(font,Component.literal(PartyCheckersState.multiplayer()?(PartyCheckersState.localRed()?"You are Red":"You are Black"):"You are Red • Bot is Black"),cx,top+size+8,0xFFB8C8FF);
        }
        super.extractRenderState(g,mx,my,delta);
        for(var button:stoneButtons){
            boolean hover=mx>=button.x()&&mx<button.x()+button.w()&&my>=button.y()&&my<button.y()+button.h();
            stoneKey(g,button.label().equals("RESTART")?restartLabel():button.label(),button.x(),button.y(),button.w(),button.h(),button.label().equals("RESTART")&&PartyCheckersState.localRestartVoted(),hover);
        }
        for(var preview:piecePreviews){
            int x=preview.x(),y=preview.y(),w=preview.w(),h=preview.h(),cell=Math.min(h-12,Math.min(w/3,32));boolean equipped=CosmeticProfile.isEquipped(preview.id());
            stoneKey(g,"",x,y,w,h,equipped,mx>=x&&mx<x+w&&my>=y&&my<y+h);
            drawCheckerPiece(g,x+w/2-cell,y,cell,true,false,preview.id());drawCheckerPiece(g,x+w/2,y,cell,false,false,preview.id());
            g.centeredText(font,Component.literal(preview.label()+(equipped?" ✓":"")),x+w/2,y+h-10,equipped?0xffffdf70:0xffffffff);
        }
        PartyBoardResults.screen(g,"checkers");
    }

    private int boardSize(){
        return Math.max(8,Math.min(480,Math.min(width-108,height-128))/8*8);
    }
    /** Locally captured enemy pieces sit to the right of the near half;
        opponent captures sit left of the far half. Both stay outside the board. */
    private void drawCaptureTray(GuiGraphicsExtractor g,int left,int top,int size,int cell,boolean own){
        boolean capturerRed=own?PartyCheckersState.localRed():!PartyCheckersState.localRed();
        String pieces=PartyCheckersState.capturedPieces(capturerRed);
        int margin=Math.max(1,left-7),trayW=Math.max(1,Math.min(64,margin-4));
        int x=own?left+size+7:left-trayW-7;
        int icon=Math.max(5,Math.min(24,Math.min(cell,trayW/2)));
        int cols=Math.max(1,Math.min(2,trayW/icon));
        int rows=Math.max(1,(pieces.length()+cols-1)/cols);
        int trayH=12+rows*icon;
        int y=own?top+size-trayH:top;
        // At small GUI scales use extra room but never cover the title or controls.
        y=Math.max(54,y);
        g.fill(x-2,y-2,x+trayW+2,y+trayH+2,0xbb17171c);
        g.centeredText(font,Component.literal((own?"YOU ":"THEM ")+pieces.length()),x+trayW/2,y+1,0xffffffff);
        for(int i=0;i<pieces.length();i++){
            char p=pieces.charAt(i);boolean red=p=='r'||p=='R';
            drawCheckerPiece(g,x+(trayW-cols*icon)/2+i%cols*icon,y+12+i/cols*icon,icon,red,Character.isUpperCase(p),PartyCheckersState.pieceStyle(red));
        }
    }

    private java.util.List<CheckerCatalog.Offer> catalogueOffers(){
        Category category=inventoryOpen?inventoryCategory:shopCategory;
        var kind=CheckerCatalog.Kind.valueOf(category.name());
        return CheckerCatalog.offers(kind).stream().filter(offer->{
            if(inventoryOpen)return CosmeticProfile.isOwned(offer.id());
            if(offer.price()==0||CosmeticProfile.isOwned(offer.id()))return false;
            var pack=CheckerCatalog.pack(offer.id());
            return pack==null||pack.contents().stream().anyMatch(id->!CosmeticProfile.isOwned(id));
        }).toList();
    }
    private static final int SHOP_GOLD=0xffffcf58,SHOP_INK=0xff19162e,SHOP_WHITE=0xffffffff;
    private void shopPad(GuiGraphicsExtractor g,int x,int y,int w,int h,int colour){
        if(w<6||h<6){g.fill(x,y,x+Math.max(1,w),y+Math.max(1,h),colour);return;}
        g.fill(x+3,y,x+w-3,y+h,colour);g.fill(x,y+3,x+3,y+h-3,colour);g.fill(x+w-3,y+3,x+w,y+h-3,colour);
    }
    private void shopText(GuiGraphicsExtractor g,String text,int x,int y,int color){g.centeredText(font,Component.literal(text),x,y,color);}
    private void shopKey(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,boolean active,Runnable action){
        boolean hover=shopMouseX>=x&&shopMouseX<x+w&&shopMouseY>=y&&shopMouseY<y+h;
        stoneKey(g,text,x,y,w,h,active,hover);
        shopActions.add(new ShopAction(x,y,w,h,action));
    }
    private void checkerBackdrop(GuiGraphicsExtractor g){
        g.fill(0,0,width,height,0xff111111);
        int cell=Math.max(18,Math.min(44,width/12));
        for(int y=0;y<height;y+=cell)for(int x=0;x<width;x+=cell){
            int colour=((x/cell+y/cell)&1)==0?0xffdbdbd8:0xff141416;
            g.fill(x,y,Math.min(width,x+cell),Math.min(height,y+cell),colour);
        }
        // Keep the monochrome motif visible without overpowering the board, text or coloured shop cards.
        g.fill(0,0,width,height,0xa9111116);
    }
    private void stoneKey(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,boolean active,boolean hover){
        if(w<=0||h<=0)return;
        g.fill(x,y+2,x+w,y+h+2,0xff101012);
        g.fill(x,y,x+w,y+h,active?SHOP_GOLD:hover?0xffe2e2e2:0xff777777);
        if(w>4&&h>4){
            g.blit(STONE,x+2,y+2,x+w-2,y+h-2,0,1,0,1);
            g.fill(x+2,y+2,x+w-2,y+h-2,hover?0x10000000:0x55000000);
        }
        shopText(g,font.plainSubstrByWidth(text,Math.max(1,w-6)),x+w/2,y+(h-8)/2,SHOP_WHITE);
    }
    private int remainingValue(CheckerCatalog.Pack pack){
        int cost=0;
        for(String id:pack.contents())if(!CosmeticProfile.isOwned(id)){
            var item=CheckerCatalog.offer(id);cost+=CosmeticProfile.shopPrice(id,item.price());
        }
        return cost;
    }
    private int shopCost(CheckerCatalog.Offer offer){
        if(CosmeticProfile.plunderSecondsRemaining()>0)return 0;
        int price=CosmeticProfile.shopPrice(offer.id(),offer.price());
        var pack=CheckerCatalog.pack(offer.id());
        return pack==null?price:Math.min(price,(remainingValue(pack)*84+99)/100);
    }
    private void selectPreview(String id){selectedPreviewId=id;packVariant=0;shopConfirm=false;shopMessage="";}
    private String previewBoard(CheckerCatalog.Offer offer){
        var pack=CheckerCatalog.pack(offer.id());
        if(pack!=null)return pack.boards().get(packVariant%pack.boards().size());
        return offer.kind()==CheckerCatalog.Kind.BOARDS?offer.id():CosmeticProfile.equippedCheckerBoard();
    }
    private String previewPiece(CheckerCatalog.Offer offer){
        var pack=CheckerCatalog.pack(offer.id());
        if(pack!=null)return pack.pieces().get(packVariant%pack.pieces().size());
        return offer.kind()==CheckerCatalog.Kind.PIECES?offer.id():CosmeticProfile.equippedCheckerPiece();
    }
    private void shopArt(GuiGraphicsExtractor g,CheckerCatalog.Offer item,int cx,int cy,int size){
        size=Math.max(10,size);
        var pack=CheckerCatalog.pack(item.id());
        if(item.kind()==CheckerCatalog.Kind.BOARDS){
            int cell=Math.max(2,size/4);drawBoardSwatch(g,cx-cell*2,cy-cell*2,cell,item.id());
        }else if(pack!=null){
            int boardCell=Math.max(2,size/5),side=boardCell*4;
            drawBoardSwatch(g,cx-side/2,cy-side/2,boardCell,pack.boards().getFirst());
            drawCheckerPiece(g,cx-boardCell*2,cy-boardCell,boardCell*2,true,false,pack.pieces().getFirst());
            drawCheckerPiece(g,cx,cy-boardCell,boardCell*2,false,true,pack.pieces().getFirst());
        }else{
            int cell=Math.max(8,size/2);
            drawCheckerPiece(g,cx-cell,cy-cell/2,cell,true,false,item.id());
            drawCheckerPiece(g,cx,cy-cell/2,cell,false,true,item.id());
        }
    }
    /** Full actual 8x8 game preview. Both team variants plus kings use the match renderer. */
    private void previewMatch(GuiGraphicsExtractor g,int cx,int cy,int limit,String board,String piece){
        int cell=Math.max(2,limit/8),size=cell*8,left=cx-size/2,top=cy-size/2;
        g.fill(left-3,top-3,left+size+3,top+size+3,0xffd3ac67);
        g.fill(left-1,top-1,left+size+1,top+size+1,0xff25212c);
        for(int row=0;row<8;row++)for(int col=0;col<8;col++){
            int x=left+col*cell,y=top+row*cell;
            g.fill(x,y,x+cell,y+cell,CheckerCatalog.boardColor(board,((row+col)&1)==0));
            if(((row+col)&1)==1&&(row==1||row==6||row==2&&col==1||row==5&&col==2))
                drawCheckerPiece(g,x,y,cell,row>=4,(row==1&&col==2)||(row==6&&col==5),piece);
        }
    }
    private void drawCheckersShop(GuiGraphicsExtractor g,int mx,int my){
        shopActions.clear();shopMouseX=mx;shopMouseY=my;checkerBackdrop(g);
        int accent=PassArt.palette[CosmeticProfile.tint(false)];
        g.fill(0,0,width,35,0xff16132b);g.fill(0,34,width,36,accent);
        shopKey(g,"BACK",7,6,50,21,false,()->{shopOpen=false;inventoryOpen=false;selectPreview("");clearWidgets();init();});
        shopText(g,inventoryOpen?"CHECKERS LOCKER":"CHECKERS SHOP",width/2,13,SHOP_WHITE);
        shopText(g,"◆ "+CosmeticProfile.bingold(),width-43,13,SHOP_GOLD);
        int tabs=inventoryOpen?2:3,tw=Math.max(10,(width-16)/tabs);
        for(int i=0;i<tabs;i++){
            Category cat=Category.values()[i];boolean active=(inventoryOpen?inventoryCategory:shopCategory)==cat;
            shopKey(g,cat.name(),8+i*tw,41,tw-3,20,active,()->{if(inventoryOpen)inventoryCategory=cat;else shopCategory=cat;shopPage=0;selectPreview("");});
        }
        var stock=catalogueOffers();
        int top=67,bottom=height-31,previewW=Math.max(96,(width-24)*44/100),previewX=width-previewW-8;
        int gridX=8,gridW=previewX-gridX-6,gridH=Math.max(38,bottom-top);
        int cols=Math.max(1,Math.min(3,gridW/77)),rows=Math.max(1,Math.min(3,gridH/58)),per=cols*rows;
        int pages=Math.max(1,(stock.size()+per-1)/per);shopPage=Math.clamp(shopPage,0,pages-1);shopWheelPages=pages;shopWheelRight=gridX+gridW;
        var chosen=stock.stream().filter(o->o.id().equals(selectedPreviewId)).findFirst().orElse(null);
        if(chosen==null&&!stock.isEmpty()){chosen=stock.get(shopPage*per);selectedPreviewId=chosen.id();packVariant=0;shopConfirm=false;}
        int cardW=Math.max(4,gridW/cols-4),cardH=Math.max(26,gridH/rows-4);
        for(int i=0;i<per&&shopPage*per+i<stock.size();i++){
            var item=stock.get(shopPage*per+i);int cx=gridX+i%cols*(gridW/cols),cy=top+i/cols*(gridH/rows);
            boolean selected=item.id().equals(selectedPreviewId),equipped=inventoryOpen&&CosmeticProfile.isEquipped(item.id());
            shopPad(g,cx,cy,cardW,cardH,selected?SHOP_GOLD:0xff5c5d72);
            shopPad(g,cx+2,cy+2,cardW-4,cardH-4,item.kind()==CheckerCatalog.Kind.PACKS?0xff51365f:0xff29283f);
            shopArt(g,item,cx+cardW/2,cy+Math.max(8,(cardH-23)/2),Math.max(10,Math.min(cardW-12,cardH-24)));
            g.fill(cx+3,cy+cardH-21,cx+cardW-3,cy+cardH-3,0xea161327);
            shopText(g,font.plainSubstrByWidth(item.name().replace(" Pieces","").replace(" Board","").replace(" Pack",""),Math.max(1,cardW-8)),cx+cardW/2,cy+cardH-20,SHOP_WHITE);
            shopText(g,inventoryOpen?(equipped?"EQUIPPED":"OWNED"):"◆ "+shopCost(item),cx+cardW/2,cy+cardH-11,SHOP_GOLD);
            shopActions.add(new ShopAction(cx,cy,cardW,cardH,()->selectPreview(item.id())));
        }
        if(stock.isEmpty())shopText(g,inventoryOpen?"Nothing owned yet":"All collected!",gridX+gridW/2,top+gridH/2,SHOP_WHITE);
        if(pages>1){
            shopKey(g,"◀",gridX,height-25,23,20,false,()->{shopPage=Math.max(0,shopPage-1);selectPreview("");});
            shopText(g,(shopPage+1)+"/"+pages,gridX+gridW/2,height-19,SHOP_WHITE);
            shopKey(g,"▶",gridX+gridW-23,height-25,23,20,false,()->{shopPage=Math.min(pages-1,shopPage+1);selectPreview("");});
        }
        int px=previewX,pw=previewW,center=px+pw/2;
        shopPad(g,px,top,pw,Math.max(36,height-top-6),0xff7f779b);
        shopPad(g,px+2,top+2,pw-4,Math.max(32,height-top-10),0xff171628);
        if(chosen==null){shopText(g,"SELECT AN ITEM",center,top+10,SHOP_GOLD);return;}
        final CheckerCatalog.Offer item=chosen;
        var pack=CheckerCatalog.pack(item.id());
        shopText(g,font.plainSubstrByWidth(item.name().toUpperCase(java.util.Locale.ROOT),pw-12),center,top+8,SHOP_GOLD);
        int buttonY=height-29,detailsY=buttonY-15;
        int artTop=top+22,artBottom=pack==null?detailsY-7:detailsY-35;
        int art=Math.max(32,Math.min(pw-20,artBottom-artTop));
        previewMatch(g,center,artTop+(artBottom-artTop)/2,art,previewBoard(item),previewPiece(item));
        if(pack!=null){
            int styles=Math.max(pack.boards().size(),pack.pieces().size());
            String content=pack.boards().size()+" boards + "+pack.pieces().size()+" sets";
            if(pack.boards().size()==1)content="1 board + "+pack.pieces().size()+" sets";
            shopText(g,font.plainSubstrByWidth(content,pw-8),center,detailsY-13,SHOP_WHITE);
            if(styles>1)shopKey(g,"STYLE "+(packVariant%styles+1)+"/"+styles+" ▶",px+6,detailsY-31,pw-12,16,false,()->packVariant=(packVariant+1)%styles);
        }
        int price=inventoryOpen?0:shopCost(item);
        if(shopConfirm&&!inventoryOpen){
            shopText(g,"Confirm • ◆ "+price,center,detailsY,SHOP_GOLD);
            int hw=(pw-13)/2;
            shopKey(g,"BUY",px+5,buttonY,hw,21,true,()->{
                int current=shopCost(item);
                if(current>CosmeticProfile.bingold()){shopMessage="Not enough Bingold";shopConfirm=false;return;}
                boolean ok=CosmeticProfile.buyOrEquip(item.id(),current);
                if(ok){PartyCheckersState.setLocalStyles(CosmeticProfile.equippedCheckerBoard(),CosmeticProfile.equippedCheckerPiece());selectPreview("");shopMessage="Purchased "+item.name();}
                else{shopConfirm=false;shopMessage="Purchase failed";}
            });
            shopKey(g,"CANCEL",px+8+hw,buttonY,pw-13-hw,21,false,()->shopConfirm=false);
        }else{
            String description=inventoryOpen?(CosmeticProfile.isEquipped(item.id())?"Currently equipped":"Preview before equipping")
                :pack!=null&&remainingValue(pack)>price?"SAVE ◆ "+(remainingValue(pack)-price):"Preview before buying";
            if(!shopMessage.isBlank())description=shopMessage;
            shopText(g,font.plainSubstrByWidth(description,pw-10),center,detailsY,SHOP_WHITE);
            boolean equipped=inventoryOpen&&CosmeticProfile.isEquipped(item.id());
            shopKey(g,inventoryOpen?(equipped?"EQUIPPED":"EQUIP"):price>CosmeticProfile.bingold()?"NEED ◆ "+price:"BUY ◆ "+price,
                px+5,buttonY,pw-10,21,!equipped,()->{
                    if(inventoryOpen){if(CosmeticProfile.isOwned(item.id())&&CosmeticProfile.buyOrEquip(item.id(),0))PartyCheckersState.setLocalStyles(CosmeticProfile.equippedCheckerBoard(),CosmeticProfile.equippedCheckerPiece());}
                    else if(price<=CosmeticProfile.bingold())shopConfirm=true;
                    else shopMessage="Not enough Bingold";
                });
        }
    }
    private void drawBoardSwatch(GuiGraphicsExtractor g,int left,int top,int cell,String style){
        int light=CheckerCatalog.boardColor(style,true),dark=CheckerCatalog.boardColor(style,false);
        for(int row=0;row<4;row++)for(int col=0;col<4;col++)
            g.fill(left+col*cell,top+row*cell,left+(col+1)*cell,top+(row+1)*cell,((row+col)&1)==0?light:dark);
    }

    private static final net.minecraft.resources.Identifier PIECE_ART=net.minecraft.resources.Identifier.fromNamespaceAndPath("partygames","textures/gui/checkers/pieces.png");
    private static final net.minecraft.resources.Identifier NEW_PIECE_ART=net.minecraft.resources.Identifier.fromNamespaceAndPath("partygames","textures/gui/checkers/new-pieces.png");
    static void drawCheckerPiece(GuiGraphicsExtractor g,int x,int y,int cell,boolean red,boolean king,String style){
        if(cell<4)return;
        int icon=CheckerCatalog.art(style);
        if(icon>=0){
            int inset=Math.max(1,cell/12),size=Math.max(1,cell-2*inset);
            int left=x+(cell-size)/2,top=y+(cell-size)/2;
            int team=red?0:1;
            // Atlas contains two colour variants of five transparent illustrated emojis.
            // Sample slightly inside each tile to avoid adjacent icon bleed.
            g.blit(CheckerCatalog.newArt(icon)?NEW_PIECE_ART:PIECE_ART,left,top,left+size,top+size,
                CheckerCatalog.u0(icon),CheckerCatalog.u1(icon),CheckerCatalog.v0(icon,red),CheckerCatalog.v1(icon,red));
            if(king&&cell>=8){
                int w=Math.max(5,cell/3),h=Math.max(4,w*2/3),bx=x+cell-w-1,by=y+cell-h-1;
                g.fill(bx-1,by-1,bx+w+1,by+h+1,0xff281d2b);
                int gold=0xffffd84d;
                g.fill(bx,by+h-2,bx+w,by+h,gold);
                g.fill(bx,by,bx+Math.max(1,w/4),by+h,gold);
                g.fill(bx+w/2-1,by,bx+w/2+1,by+h,gold);
                g.fill(bx+w-Math.max(1,w/4),by,bx+w,by+h,gold);
            }
            return;
        }
        int cx=x+cell/2,cy=y+cell/2+1,r=Math.max(1,cell/2-3);
        int edge=0xFF171717;
        int base=style.equals("checker_piece_gummy")?(red?0xFFFF6B9B:0xFF5CD6E8)
            :style.equals("checker_piece_lollipop")?(red?0xFFFFB347:0xFF7B8CFF)
            :style.equals("checker_piece_jellybean")?(red?0xFFFF4E5D:0xFF4A4A55)
            :style.equals("checker_piece_star")?(red?0xFFB44DCE:0xFF3C78D8)
            :style.equals("checker_piece_heart")?(red?0xFFE83E68:0xFF36A6B7)
            :(red?0xFFC83D45:0xFF20242B);
        int light=style.equals("checker_piece_gummy")?0xFFFFFFFF:style.equals("checker_piece_lollipop")?0xFFFFF0A8:(red?0xFFFF8585:0xFF858C98);
        for(int dy=-r;dy<=r;dy++){int half=(int)Math.sqrt(r*r-dy*dy);g.fill(cx-half,cy+dy,cx+half+1,cy+dy+1,edge);}
        int inner=Math.max(0,r-2);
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
