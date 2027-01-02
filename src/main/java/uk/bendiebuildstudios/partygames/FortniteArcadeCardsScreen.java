package uk.bendiebuildstudios.partygames;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class FortniteArcadeCardsScreen extends Screen{
    private static final int WHITE=0xfff5f5f5,GOLD=0xffffcf54,DARK=0xff101621,BLUE=0xff3b5684,GREEN=0xff288264,RED=0xffa13943,GRAY=0xff3d4658;
    private static final int[] COLORS={0xffba364a,0xff386fc4,0xff32885b,0xffc5a326};
    private static final String[] COLOR_NAMES={"RED","BLUE","GREEN","YELLOW"},SUITS={"♥","♦","♣","♠"};
    private final int id;private int theme,frame,handPage,botDelay,revealAge=-1,selectionType,selectionCol,selectionIndex;
    private boolean menu=true,resultCue;private String note="";
    private FortniteArcadeCardsRules.Solitaire sol;
    private FortniteArcadeCardsRules.Uno uno;
    private FortniteArcadeCardsRules.Trumps trumps;
    private int px,py,pw,ph,mx,my;
    private record Hit(int x,int y,int w,int h,Runnable action){}
    private final List<Hit> hits=new ArrayList<>();
    private FortniteArcadeCardsScreen(int id){super(Component.literal(title(id)));this.id=id;if(id==11)start(0);}
    private static String title(int id){return id==11?"Classic Solitaire":id==13?"UNO Four Player":"Top Trumps";}
    public static void open(int id){Minecraft.getInstance().gui.setScreen(new FortniteArcadeCardsScreen(id));}
    private void start(int theme){
        this.theme=theme;menu=false;note="";resultCue=false;selectionType=0;handPage=0;botDelay=20;revealAge=-1;
        if(id==11)sol=new FortniteArcadeCardsRules.Solitaire(System.nanoTime());
        else if(id==13)uno=new FortniteArcadeCardsRules.Uno(theme,System.nanoTime());
        else trumps=new FortniteArcadeCardsRules.Trumps(theme,System.nanoTime());
        FortniteArcadeAudio.play("click");
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){FortniteArcadeHub.open();}
    @Override public void tick(){
        frame++;if(menu)return;
        if(uno!=null&&uno.winner<0&&uno.turn!=0){if(--botDelay<=0){uno.botTurn();botDelay=20;FortniteArcadeAudio.play("click");}}
        if(trumps!=null&&trumps.winner<0){
            if(trumps.reveal!=null){if(++revealAge>=36){trumps.finishReveal();revealAge=-1;botDelay=22;FortniteArcadeAudio.play("impact");}}
            else if(trumps.chooser==1&&--botDelay<=0){if(trumps.choose(trumps.botStat()))revealAge=0;}
        }
        boolean done=sol!=null&&sol.won()||uno!=null&&uno.winner>=0||trumps!=null&&trumps.winner>=0;
        if(done&&!resultCue){resultCue=true;boolean won=sol!=null&&sol.won()||uno!=null&&uno.winner==0||trumps!=null&&trumps.winner==0;FortniteArcadeAudio.play(won?"win":"bad");}
    }
    private int x(int v){return px+(int)((long)v*pw/1000);}
    private int y(int v){return py+(int)((long)v*ph/620);}
    private void box(GuiGraphicsExtractor g,int a,int b,int w,int h,int c){if(w>0&&h>0)g.fill(x(a),y(b),Math.max(x(a)+1,x(a+w)),Math.max(y(b)+1,y(b+h)),c);}
    private void edge(GuiGraphicsExtractor g,int a,int b,int w,int h,int c){box(g,a,b,w,3,c);box(g,a,b+h-3,w,3,c);box(g,a,b,3,h,c);box(g,a+w-3,b,3,h,c);}
    private void center(GuiGraphicsExtractor g,String label,int a,int b,int w,int c){g.centeredText(font,Component.literal(font.plainSubstrByWidth(label,Math.max(5,x(a+w)-x(a)-3))),(x(a)+x(a+w))/2,y(b),c);}
    private void text(GuiGraphicsExtractor g,String label,int a,int b,int w,int c){g.text(font,Component.literal(font.plainSubstrByWidth(label,Math.max(5,x(a+w)-x(a)-3))),x(a)+2,y(b),c);}
    private void hit(int a,int b,int w,int h,Runnable action){hits.add(new Hit(x(a),y(b),Math.max(1,x(a+w)-x(a)),Math.max(1,y(b+h)-y(b)),action));}
    private void button(GuiGraphicsExtractor g,String label,int a,int b,int w,int h,int c,Runnable action){
        boolean hovered=mx>=x(a)&&mx<x(a+w)&&my>=y(b)&&my<y(b+h);box(g,a+2,b+3,w,h,0xff070a10);box(g,a,b,w,h,hovered?0xff7b8fae:c);edge(g,a,b,w,h,hovered?GOLD:0xffadb0b7);
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(label,Math.max(5,x(a+w)-x(a)-4))),(x(a)+x(a+w))/2,(y(b)+y(b+h)-8)/2,WHITE);hit(a,b,w,h,action);
    }
    private void disk(GuiGraphicsExtractor g,int cx,int cy,int r,int c){int st=Math.max(2,r/15);for(int i=-r;i<=r;i+=st){int ww=(int)Math.sqrt(Math.max(0,r*r-i*i));box(g,cx-ww,cy+i,2*ww+1,st,c);}}
    private void cardBack(GuiGraphicsExtractor g,int a,int b,int w,int h,int c,String label){
        box(g,a+3,b+4,w,h,0xff0a0e14);box(g,a,b,w,h,c);edge(g,a,b,w,h,WHITE);
        for(int j=5;j<h-5;j+=13)for(int i=5;i<w-5;i+=13)if(((i+j)/13)%2==0)box(g,a+i,b+j,7,7,0x55ffffff);
        box(g,a+w/7,b+h/3,w*5/7,h/3,0xff182235);center(g,label,a,b+h/2-8,w,GOLD);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        hits.clear();mx=mouseX;my=mouseY;g.fill(0,0,width,height,DARK);px=8;py=8;pw=Math.max(1,width-16);ph=Math.max(1,height-16);
        box(g,0,0,1000,620,id==11?0xff104a38:0xff192a3c);edge(g,0,0,1000,620,0xff6d7e93);
        button(g,"BACK",10,8,105,30,GRAY,FortniteArcadeHub::open);
        center(g,title(id).toUpperCase(Locale.ROOT),120,14,760,GOLD);
        if(menu){menu(g);return;}
        button(g,"RESTART",882,8,108,30,BLUE,()->start(theme));
        if(id!=11)button(g,"CHANGE DECK",750,8,125,30,GRAY,()->{menu=true;uno=null;trumps=null;});
        if(id==11)solitaire(g);else if(id==13)uno(g);else trumps(g);
    }
    private void menu(GuiGraphicsExtractor g){
        center(g,"CHOOSE DECK",80,80,840,WHITE);
        if(id==13){for(int i=0;i<9;i++){int t=i,a=68+(i%3)*294,b=119+(i/3)*145;box(g,a,b,270,124,0xff2b4059);edge(g,a,b,270,124,0xff8b9bb6);
                themeIcon(g,t,0,a+135,b+40,36);button(g,FortniteArcadeCardsRules.THEMES[t],a+15,b+84,240,31,BLUE,()->start(t));}
            button(g,"RANDOM THEME",385,567,230,34,GREEN,()->start(new Random().nextInt(9)));}
        else{
            for(int i=0;i<2;i++){int t=i,a=120+i*400;box(g,a,128,360,339,0xff344557);edge(g,a,128,360,339,GOLD);
                trumpArt(g,t,0,a+180,251,78);button(g,t==0?"MINIONS":"CARTOONS",a+25,389,310,50,GREEN,()->start(t));}
            center(g,"26 collectible cards per deck • fictional arcade ratings",60,510,880,WHITE);
        }
    }
    private String rankLabel(int c){return switch(FortniteArcadeCardsRules.rank(c)){case 1->"A";case 11->"J";case 12->"Q";case 13->"K";default->String.valueOf(FortniteArcadeCardsRules.rank(c));};}
    private void playingCard(GuiGraphicsExtractor g,int c,int a,int b,int w,int h,boolean selected){
        box(g,a+3,b+4,w,h,0xff092b23);box(g,a,b,w,h,0xfff4f0e8);edge(g,a,b,w,h,selected?GOLD:0xffb9c1c0);
        int color=FortniteArcadeCardsRules.red(c)?0xffac263b:0xff17202b;String label=rankLabel(c)+SUITS[FortniteArcadeCardsRules.suit(c)];
        text(g,label,a+4,b+8,w-8,color);
        if(h>54){center(g,SUITS[FortniteArcadeCardsRules.suit(c)],a,b+h/2-5,w,color);center(g,label,a,b+h-17,w,color);}
    }
    private boolean moveTable(int to){
        boolean ok=switch(selectionType){case 1->sol.wasteTo(to);case 2->sol.tableau(selectionCol,selectionIndex,to);case 3->sol.foundationTo(selectionCol,to);default->false;};
        if(ok){selectionType=0;note="";FortniteArcadeAudio.play("good");}return ok;
    }
    private void selectTable(int col,int card){if(selectionType!=0&&moveTable(col))return;
        if(card>=sol.faceUp[col]&&card>=0&&card<sol.columns.get(col).size()&&sol.validStack(col,card)){selectionType=2;selectionCol=col;selectionIndex=card;note="Selected "+rankLabel(sol.columns.get(col).get(card))+" — move to alternating-color descending stack.";}
        else {note="Only a King starts an empty column. Select an exposed card.";FortniteArcadeAudio.play("bad");}
    }
    private void selectFoundation(int suit){
        boolean ok=switch(selectionType){case 1->sol.wasteFoundation(suit);case 2->sol.tableauFoundation(selectionCol,selectionIndex,suit);default->false;};
        if(ok){selectionType=0;FortniteArcadeAudio.play("good");note="Foundation updated.";return;}
        if(sol.foundation[suit]>0){selectionType=3;selectionCol=suit;note="Selected foundation card.";}else note="Foundation starts with its Ace and builds upward in suit.";
    }
    private void solitaire(GuiGraphicsExtractor g){
        center(g,"MOVES "+sol.moves+" • FOUNDATIONS "+sol.foundationTotal()+"/52",170,48,660,WHITE);
        int cw=119,ch=100,top=74;
        if(sol.stock.isEmpty()){box(g,24,top,cw,ch,0xff194f40);edge(g,24,top,cw,ch,0xff72bba1);center(g,"RECYCLE",24,top+42,cw,WHITE);}
        else cardBack(g,24,top,cw,ch,BLUE,"STOCK "+sol.stock.size());
        hit(24,top,cw,ch,()->{sol.draw();selectionType=0;FortniteArcadeAudio.play("click");});
        if(sol.wasteTop()>=0){playingCard(g,sol.wasteTop(),159,top,cw,ch,selectionType==1);hit(159,top,cw,ch,()->{selectionType=1;note="Selected waste card.";});}
        else {box(g,159,top,cw,ch,0xff194f40);edge(g,159,top,cw,ch,0xff72bba1);}
        for(int i=0;i<4;i++){int suit=i,a=436+i*136;if(sol.foundation[i]>0)playingCard(g,i*13+sol.foundation[i]-1,a,top,cw,ch,selectionType==3&&selectionCol==i);else{box(g,a,top,cw,ch,0xff194f40);edge(g,a,top,cw,ch,0xff72bba1);center(g,SUITS[i]+" A",a,top+42,cw,WHITE);}hit(a,top,cw,ch,()->selectFoundation(suit));}
        int max=sol.columns.stream().mapToInt(List::size).max().orElse(1),dy=Math.max(12,Math.min(37,(406-ch)/Math.max(1,max-1)));
        for(int c=0;c<7;c++){int col=c,a=24+c*137;var stack=sol.columns.get(c);
            if(stack.isEmpty()){box(g,a,196,cw,ch,0xff194f40);edge(g,a,196,cw,ch,0xff72bba1);center(g,"K",a,238,cw,WHITE);hit(a,196,cw,ch,()->{if(!moveTable(col)){note="Empty columns accept Kings only.";FortniteArcadeAudio.play("bad");}});continue;}
            for(int i=0;i<stack.size();i++){int index=i,b=196+i*dy;boolean last=i==stack.size()-1;if(i<sol.faceUp[c])cardBack(g,a,b,cw,ch,BLUE,"");else playingCard(g,stack.get(i),a,b,cw,ch,selectionType==2&&selectionCol==c&&i>=selectionIndex);
                if(i>=sol.faceUp[c])hit(a,b,cw,last?ch:dy,()->selectTable(col,index));}
        }
        if(sol.won())center(g,"KLONDIKE COMPLETE!",20,579,960,GOLD);else center(g,note.isBlank()?"Click a card, then a destination. Build foundations A–K.":note,20,579,960,WHITE);
    }
    private void unoCard(GuiGraphicsExtractor g,int a,int b,int w,int h,int card,boolean legal){
        int c=FortniteArcadeCardsRules.unoColor(card),v=FortniteArcadeCardsRules.unoValue(card),paint=c<0?0xff22212d:COLORS[c];
        box(g,a+2,b+4,w,h,0xff081020);box(g,a,b,w,h,paint);edge(g,a,b,w,h,legal?GOLD:0xffc0c2c5);
        box(g,a+7,b+15,w-14,h-29,0xffe2d9c9);
        if(v<10){themeIcon(g,theme,v,a+w/2,b+h/2-8,Math.min(w,h)/4);}
        else if(v==90||v==91){for(int i=0;i<4;i++)box(g,a+w/4+i*w/8,b+h/3,w/8,h/4,COLORS[i]);}
        else{disk(g,a+w/2,b+h/2-8,Math.min(w,h)/5,paint);center(g,v==10?"×":v==11?"↔":"+2",a,b+h/2-16,w,WHITE);}
        center(g,FortniteArcadeCardsRules.unoName(theme,card),a+1,b+h-13,w-2,WHITE);
    }
    private void themeIcon(GuiGraphicsExtractor g,int t,int n,int cx,int cy,int r){
        int[][] palette={{0xffd73839,0xff39954c,0xffe49cb7,0xffe3d6bb,0xff54a55a,0xffb48937,0xff976341,0xff42ae68,0xfff0eeee,GOLD},{0xff63a64a,0xff50a75e,0xffba835d,0xffdedddd,0xff639b6e,0xff3de0d9,RED,0xffe5a1ac,0xff38264c,0xffb28c5b},{0xff986944,0xff796bb1,0xffe1bc38,0xffae4a42,0xffc1a244,0xffd1d1d8,0xffd7a4af,0xff8d9351,0xffbd9bd1,0xff5fa15b},{0xff23232a,0xffb63e55,0xff558bcf,0xfff1ece3,0xffa86d3c,0xffd9b94d,0xff78d5ef,0xffcf9a4c,0xffefedef,0xff70b95c}};
        int color=t<4?palette[t][n]:COLORS[Math.floorMod(n+t,4)];
        if(t==1){box(g,cx-r,cy-r,2*r,2*r,color);edge(g,cx-r,cy-r,2*r,2*r,0xff32493a);if(n==0)box(g,cx-r,cy-r,2*r,r/2,0xff82c759);else if(n==1){box(g,cx-r/2,cy-r/3,r/3,r/3,DARK);box(g,cx+r/5,cy-r/3,r/3,r/3,DARK);box(g,cx-r/4,cy+r/8,r/2,r/2,DARK);}else if(n==6){box(g,cx-r,cy-r/4,2*r,r/2,WHITE);center(g,"TNT",cx-r,cy-r/5,2*r,RED);}else center(g,FortniteArcadeCardsRules.RANK_NAMES[t][n].substring(0,1),cx-r,cy-5,2*r,DARK);return;}
        if(t==4){disk(g,cx,cy,r,color);if(n==0){disk(g,cx,cy,r-4,0xffdcb54a);for(int i=0;i<5;i++)disk(g,cx+(int)(Math.cos(i*1.26)*r*.55),cy+(int)(Math.sin(i*1.26)*r*.55),Math.max(3,r/6),RED);}else if(n==1){box(g,cx-r,cy-r/4,r*2,r/3,0xff60392b);box(g,cx-r,cy,r*2,r/5,GREEN);}else if(n==2){box(g,cx-r*2/3,cy-r/3,r*4/3,r*4/3,RED);for(int i=0;i<5;i++)box(g,cx-r/2+i*r/4,cy-r,Math.max(3,r/6),r,GOLD);}else center(g,FortniteArcadeCardsRules.RANK_NAMES[t][n].substring(0,1),cx-r,cy-4,2*r,WHITE);return;}
        if(t==6||t==8){box(g,cx-r,cy-r,2*r,2*r,color);edge(g,cx-r,cy-r,2*r,2*r,0xffecdcb0);center(g,FortniteArcadeCardsRules.RANK_NAMES[t][n].substring(0,1),cx-r,cy-4,2*r,WHITE);return;}
        if(t==2||t==5){disk(g,cx-r*3/4,cy-r*3/4,r/2,color);disk(g,cx+r*3/4,cy-r*3/4,r/2,color);}
        if(t==3&&(n==0||n==1)){disk(g,cx-r,cy-r*3/4,r/2,0xff1c1b23);disk(g,cx+r,cy-r*3/4,r/2,0xff1c1b23);}
        disk(g,cx,cy,r,color);disk(g,cx-r/3,cy-r/5,Math.max(2,r/5),WHITE);disk(g,cx+r/3,cy-r/5,Math.max(2,r/5),WHITE);
        disk(g,cx-r/3,cy-r/5,Math.max(1,r/10),DARK);disk(g,cx+r/3,cy-r/5,Math.max(1,r/10),DARK);box(g,cx-r/3,cy+r/3,r*2/3,Math.max(3,r/9),DARK);
        if(t==0&&(n==0||n==1)){box(g,cx-r,cy-r,r*2,r/3,color);box(g,cx-r*4/5,cy-r*5/4,r*8/5,r/2,color);center(g,n==0?"M":"L",cx-r,cy-r*6/5,2*r,WHITE);}
    }
    private void botHand(GuiGraphicsExtractor g,int owner,int a,int b,int w,int h){
        int count=uno.hands.get(owner).size();box(g,a,b,w,h,0xff142434);edge(g,a,b,w,h,uno.turn==owner?GOLD:0xff5b6d85);
        int show=Math.min(5,count),cw=Math.max(16,w/6),ch=Math.max(24,h-30);
        for(int i=0;i<show;i++)cardBack(g,a+6+i*Math.max(9,(w-15-cw)/Math.max(1,show-1)),b+17,cw,ch,COLORS[theme%4],"");
        center(g,"BOT "+owner+" • "+count,a,b+h-12,w,WHITE);
    }
    private void uno(GuiGraphicsExtractor g){
        box(g,105,68,790,443,0xff174b39);edge(g,105,68,790,443,0xff608a76);
        botHand(g,2,357,60,286,89);botHand(g,1,110,190,181,128);botHand(g,3,709,190,181,128);
        cardBack(g,340,186,115,143,COLORS[theme%4],"DRAW");
        hit(340,186,115,143,()->{if(uno.playerDraw())FortniteArcadeAudio.play("click");else FortniteArcadeAudio.play("bad");});
        unoCard(g,480,186,115,143,uno.top(),true);
        center(g,"ACTIVE COLOR: "+COLOR_NAMES[uno.color],340,347,320,COLORS[uno.color]);
        center(g,uno.turn==0?"YOUR TURN":"BOT "+uno.turn+" TURN",340,376,320,GOLD);
        button(g,"UNO!",112,353,174,43,RED,()->{if(uno.callUno())FortniteArcadeAudio.play("good");else FortniteArcadeAudio.play("bad");});
        button(g,"PASS DRAWN CARD",711,353,179,43,BLUE,()->{if(uno.pass())FortniteArcadeAudio.play("click");});
        var hand=uno.hands.get(0);int pageSize=9,pages=Math.max(1,(hand.size()+pageSize-1)/pageSize);handPage=Math.min(handPage,pages-1);
        int start=handPage*pageSize,count=Math.min(pageSize,hand.size()-start),cw=96,space=101;
        for(int i=0;i<count;i++){int idx=start+i,a=50+(9-count)*space/2+i*space;boolean legal=uno.turn==0&&uno.legal(0,hand.get(idx));unoCard(g,a,420,cw,133,hand.get(idx),legal);hit(a,420,cw,133,()->{if(uno.playerCard(idx))FortniteArcadeAudio.play("click");else FortniteArcadeAudio.play("bad");});}
        button(g,"<",18,562,57,35,GRAY,()->handPage=Math.max(0,handPage-1));button(g,">",925,562,57,35,GRAY,()->handPage=Math.min(pages-1,handPage+1));
        center(g,uno.message+" • "+hand.size()+" cards • "+(handPage+1)+"/"+pages,80,574,840,WHITE);
        if(uno.wildIndex>=0){
            box(g,270,155,460,236,0xff1c2538);edge(g,270,155,460,236,GOLD);center(g,"CHOOSE WILD COLOR",290,178,420,WHITE);
            for(int i=0;i<4;i++){int c=i;button(g,COLOR_NAMES[i],293+(i%2)*213,218+(i/2)*68,201,55,COLORS[i],()->{uno.choose(c);FortniteArcadeAudio.play("good");});}
        }
        if(uno.winner>=0){box(g,280,207,440,180,0xff172537);edge(g,280,207,440,180,GOLD);center(g,uno.winner==0?"UNO CHAMPION!":"BOT "+uno.winner+" WINS",300,246,400,GOLD);button(g,"PLAY AGAIN",325,297,170,50,GREEN,()->start(theme));button(g,"DECK SELECT",505,297,170,50,BLUE,()->{menu=true;uno=null;});}
    }
    private void trumpArt(GuiGraphicsExtractor g,int t,int n,int cx,int cy,int r){
        if(t==0){int yellow=0xffe9c848;disk(g,cx,cy-r/5,r,yellow);box(g,cx-r,cy-r/5,2*r,r,yellow);box(g,cx-r,cy+r/2,2*r,r/2,0xff32669e);box(g,cx-r/2,cy+r/4,r,r/2,0xff32669e);
            box(g,cx-r*6/5,cy+r/8,r/4,r/2,0xff171923);box(g,cx+r,cy+r/8,r/4,r/2,0xff171923);
            box(g,cx-r,cy-r/2,2*r,r/4,0xff33363d);
            int eyes=n%3==1?1:2;for(int j=0;j<eyes;j++){int eyeX=eyes==1?cx:cx+(j==0?-r/3:r/3);disk(g,eyeX,cy-r/3,r/3,0xff9eabb6);disk(g,eyeX,cy-r/3,r/4,WHITE);disk(g,eyeX,cy-r/3,r/9,0xff302329);}
            for(int i=0;i<n%4;i++)box(g,cx-r/2+i*r/3,cy-r*6/5,r/10,r/4,0xff29262c);
            if(n>=15){box(g,cx-r,cy+r/4,r*2,r/5,COLORS[n%4]);if(n==15||n==23){box(g,cx-r*4/5,cy-r*6/5,r*8/5,r/4,GOLD);for(int j=0;j<3;j++)box(g,cx-r*2/3+j*r/2,cy-r*3/2,r/4,r/3,GOLD);}}
            box(g,cx-r/4,cy+r/8,r/2,r/8,0xff312a29);
        }else cartoonArt(g,n,cx,cy,r);
    }
    private void cartoonArt(GuiGraphicsExtractor g,int n,int cx,int cy,int r){
        int[] colors={0xffe6c94c,0xffe797a2,0xff79b6ae,0xffbe3b3b,0xff747d8e,0xffac7149,0xff9a652e,0xffd5b48a,0xffa7b0b9,0xff282c36,0xffe4cd4d,0xffe6ce4e,0xffedce59,0xffc6dce5,0xffd2a674,0xfff3eee4,0xffd69c37,0xff6ab7de,0xffe18e48,0xfff6b68a,0xffe5c553,0xffdd80ac,0xffe4af89,0xffdbad89,0xff5c95b3,0xff936948};
        int c=colors[Math.floorMod(n,colors.length)];
        switch(n){
            case 0->{box(g,cx-r,cy-r,2*r,r*2,c);for(int i=0;i<8;i++)disk(g,cx-r*3/4+(i%4)*r/2,cy-r*3/4+(i/4)*r*3/2,Math.max(3,r/9),0xffbfa73e);box(g,cx-r,cy+r*2/3,2*r,r/3,0xffa87e52);}
            case 1->{disk(g,cx,cy+r/6,r,c);box(g,cx-r/4,cy-r*3/2,r/2,r,c);box(g,cx-r,cy+r/2,2*r,r/2,0xff79b94b);}
            case 4,17->{disk(g,cx,cy,r,c);box(g,cx-r,cy-r*5/4,r/2,r/2,c);box(g,cx+r/2,cy-r*5/4,r/2,r/2,c);}
            case 5,6,21,25->{disk(g,cx-r,cy-r*3/4,r/2,c);disk(g,cx+r,cy-r*3/4,r/2,c);disk(g,cx,cy,r,c);disk(g,cx,cy+r/3,r/2,0xffdfb59a);}
            case 8->{box(g,cx-r/2,cy-r*7/4,r/3,r,c);box(g,cx+r/6,cy-r*7/4,r/3,r,c);disk(g,cx,cy,r,c);disk(g,cx,cy+r/4,r/2,WHITE);}
            case 9->{disk(g,cx,cy,r,c);box(g,cx-r,cy+r/5,2*r,r/2,0xffe49633);}
            case 10,11,12->{disk(g,cx,cy,r,c);if(n>10)for(int i=0;i<7;i++)box(g,cx-r+i*r/3,cy-r-r/5,r/5,r/3,c);else box(g,cx-r/2,cy-r*6/5,r,r/6,0xff573c36);}
            case 13->{disk(g,cx,cy,r,0xffd7b394);for(int i=0;i<8;i++){double a=Math.PI+(i*Math.PI/7);disk(g,cx+(int)(Math.cos(a)*r),cy+(int)(Math.sin(a)*r),r/4,c);}}
            case 14,19,20->{disk(g,cx,cy,r,c);box(g,cx-r,cy-r*5/4,2*r,r/2,n==14?0xff8c6542:n==19?0xffd16f32:GOLD);if(n==20)box(g,cx-r*4/5,cy-r/3,r*8/5,r/3,DARK);}
            case 15->{disk(g,cx,cy,r,WHITE);box(g,cx-r,cy-r*5/4,r/3,r/2,WHITE);box(g,cx+r*2/3,cy-r*5/4,r/3,r/2,WHITE);disk(g,cx,cy,r*3/4,0xffe5b897);}
            case 16,18->{disk(g,cx,cy,r,c);if(n==18)box(g,cx+r/2,cy-r/5,r/2,r/2,c);else disk(g,cx,cy+r/3,r/2,0xffbf7c31);}
            case 3->{disk(g,cx,cy,r,c);disk(g,cx-r,cy+r/2,r/3,c);disk(g,cx+r,cy+r/2,r/3,c);box(g,cx-r/2,cy-r*3/2,r/4,r,c);box(g,cx+r/4,cy-r*3/2,r/4,r,c);}
            case 7,22->{disk(g,cx,cy-r/5,r,c);box(g,cx-r,cy+r/2,2*r,r/2,n==7?0xff539043:WHITE);box(g,cx-r,cy-r,r*2,r/4,n==7?0xff8b6b45:0xff674b36);}
            case 23->{box(g,cx-r*6/5,cy-r*3/4,r*12/5,r*3/2,c);disk(g,cx,cy,r,c);}
            case 24->{disk(g,cx,cy,r,c);box(g,cx+r/2,cy,r*3/4,r/4,GOLD);box(g,cx-r/3,cy-r*3/2,r/4,r/2,0xff315b8d);}
            default->{disk(g,cx,cy,r,c);if(n==2)box(g,cx-r/5,cy+r/3,r*2/5,r/2,0xff6ba299);}
        }
        if(n!=20){disk(g,cx-r/3,cy-r/5,Math.max(3,r/5),WHITE);disk(g,cx+r/3,cy-r/5,Math.max(3,r/5),WHITE);
            disk(g,cx-r/3,cy-r/5,Math.max(2,r/10),DARK);disk(g,cx+r/3,cy-r/5,Math.max(2,r/10),DARK);}
        box(g,cx-r/4,cy+r/3,r/2,Math.max(3,r/9),0xff332931);
    }
    private void trumpsPanel(GuiGraphicsExtractor g,int a,int b,int w,int h,FortniteArcadeCardsRules.TrumpCard card,boolean human,boolean reveal,int stat){
        box(g,a+5,b+5,w,h,0xff0d1523);box(g,a,b,w,h,0xffced9df);edge(g,a,b,w,h,GOLD);
        if(card==null){cardBack(g,a,b,w,h,BLUE,"HIDDEN CARD");return;}
        box(g,a+8,b+8,w-16,43,0xff20364c);center(g,card.name(),a+12,b+20,w-24,GOLD);
        box(g,a+14,b+57,w-28,128,0xff7f9eb5);trumpArt(g,theme,card.design(),a+w/2,b+116,47);
        String[] names=FortniteArcadeCardsRules.statNames(theme);
        for(int i=0;i<5;i++){
            int index=i,row=b+198+i*42;boolean selected=stat==i;int grade=card.stats()[i];
            box(g,a+12,row,w-24,34,selected?0xffc59836:0xff263d54);box(g,a+17,row+23,(w-34)*grade/100,7,selected?GOLD:0xff57a579);
            text(g,names[i],a+20,row+5,w-80,WHITE);text(g,String.valueOf(grade),a+w-51,row+5,35,WHITE);
            if(human&&!reveal&&trumps.chooser==0&&trumps.winner<0)hit(a+12,row,w-24,34,()->{if(trumps.choose(index)){revealAge=0;FortniteArcadeAudio.play("click");}});
        }
    }
    private void trumps(GuiGraphicsExtractor g){
        var reveal=trumps.reveal;boolean showing=reveal!=null;int stat=showing?reveal.stat():-1;
        var your=showing?reveal.player():trumps.human.peekFirst();var their=showing?reveal.bot():null;
        center(g,"TOP TRUMPS — "+(theme==0?"MINIONS":"CARTOONS")+" • ROUND "+(trumps.rounds+1),130,47,740,WHITE);
        trumpsPanel(g,94,78,360,421,your,true,showing,stat);trumpsPanel(g,546,78,360,421,their,false,showing,stat);
        cardBack(g,43,503,75,74,BLUE,"YOUR DECK");cardBack(g,883,503,75,74,BLUE,"BOT DECK");
        center(g,"YOUR CARDS: "+trumps.human.size(),125,520,275,WHITE);center(g,"BOT CARDS: "+trumps.bot.size(),600,520,275,WHITE);
        center(g,"TIE POT "+trumps.pot.size(),390,520,220,GOLD);
        if(showing){String outcome=reveal.winner()==-1?"TIE — CARDS STAY IN POT":reveal.winner()==0?"YOU WIN ROUND":"BOT WINS ROUND";center(g,outcome,130,553,740,GOLD);int amount=Math.min(100,revealAge*100/36);box(g,380,575,240,8,GRAY);box(g,380,575,240*amount/100,8,GOLD);}
        else center(g,trumps.chooser==0?"SELECT A STAT ROW TO COMPARE":"BOT IS CHOOSING A STAT…",130,553,740,WHITE);
        center(g,"Fictional arcade ratings • no official stat claims",130,594,740,WHITE);
        if(trumps.winner>=0){box(g,265,205,470,180,0xff162438);edge(g,265,205,470,180,GOLD);center(g,trumps.winner==0?"TOP TRUMPS CHAMPION!":trumps.winner==1?"BOT COLLECTED ALL CARDS":"STALEMATE — BOTH DECKS EMPTY",275,238,450,GOLD);
            center(g,trumps.rounds+" rounds",275,265,450,WHITE);button(g,"RESTART",305,303,181,51,GREEN,()->start(theme));button(g,"DECK SELECT",514,303,181,51,BLUE,()->{menu=true;trumps=null;});}
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){if(e.button()==0)for(int i=hits.size()-1;i>=0;i--){var h=hits.get(i);if(e.x()>=h.x&&e.x()<h.x+h.w&&e.y()>=h.y&&e.y()<h.y+h.h){hits.clear();h.action.run();return true;}}return super.mouseClicked(e,doubleClick);}
}
