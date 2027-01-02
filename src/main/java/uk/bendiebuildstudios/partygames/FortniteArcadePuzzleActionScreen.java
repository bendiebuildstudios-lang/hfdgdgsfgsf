package uk.bendiebuildstudios.partygames;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Aim/shoot, peg physics, rope physics and themed match-three: four independent arcade puzzle screens. */
public final class FortniteArcadePuzzleActionScreen extends Screen {
    private static final int W=360,H=204;
    private static final int GOLD=0xffffd65f,WHITE=0xfff7f7ff,DARK=0xff172438,DIM=0xffa8c1d5;
    private static final int[] COLORS={0xffec5363,0xfff7c84b,0xff49bad1,0xff7dc751,0xffb474d9,0xffef9761};
    private final int game;private final Random rng=new Random();
    private FortniteArcadePuzzleActionModel.Marble marble;
    private FortniteArcadePuzzleActionModel.Peggle peg;
    private FortniteArcadePuzzleActionModel.Rope rope;
    private FortniteArcadePuzzleActionModel.Candy candy;
    private float scale=1,ox,oy;
    private FortniteArcadePuzzleActionScreen(int id){super(Component.literal("Fortnite Arcade"));game=id;reset();}
    public static void open(int id){if(id==50||id==51||id==53||id==54)Minecraft.getInstance().gui.setScreen(new FortniteArcadePuzzleActionScreen(id));else FortniteArcadeHub.open();}
    private void reset(){if(game==50)marble=new FortniteArcadePuzzleActionModel.Marble(rng);if(game==51)peg=new FortniteArcadePuzzleActionModel.Peggle(rng);if(game==53)rope=new FortniteArcadePuzzleActionModel.Rope(rng);if(game==54)candy=new FortniteArcadePuzzleActionModel.Candy(rng);}
    private void restartLevel(){if(game==50)marble.setup();if(game==51)peg.setup();if(game==53)rope.setup();if(game==54)candy.setup();}
    private boolean won(){return switch(game){case 50->marble.won;case 51->peg.won;case 53->rope.won;default->candy.won;};}
    private boolean lost(){return switch(game){case 50->marble.lost;case 51->peg.lost;case 53->rope.lost;default->candy.lost;};}
    private void next(){if(!won()){restartLevel();return;}if(game==50)marble.nextLevel();if(game==51)peg.nextLevel();if(game==53)rope.nextLevel();if(game==54)candy.nextLevel();}
    @Override public void onClose(){FortniteArcadeHub.open();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        super.tick();String cue="";
        if(game==50){marble.tick();cue=marble.cue;}
        if(game==51){peg.tick();cue=peg.cue;}
        if(game==53){rope.tick();cue=rope.cue;}
        if(game==54){candy.tick();cue=candy.cue;candy.cue="";}
        if(!cue.isBlank())FortniteArcadeAudio.play(cue);
    }
    private void layout(){scale=Math.max(.15f,Math.min(width/(float)W,height/(float)H));ox=(width-W*scale)/2;oy=(height-H*scale)/2;}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()!=0)return super.mouseClicked(e,twice);layout();double x=(e.x()-ox)/scale,y=(e.y()-oy)/scale;
        if(x>=5&&x<=52&&y>=4&&y<=19){onClose();return true;}
        if(x>=306&&x<=355&&y>=4&&y<=19){restartLevel();FortniteArcadeAudio.play("click");return true;}
        if((won()||lost())&&y>=126&&y<=146&&x>=116&&x<=244){next();return true;}
        if(game==54&&x>=252&&x<352&&y>=26&&y<42){candy.theme=(candy.theme+1)%4;FortniteArcadeAudio.play("click");return true;}
        if(won()||lost())return true;
        if(game==50&&x>=10&&x<350&&y>=43&&y<=191){if(marble.shoot(x-10,y-43))FortniteArcadeAudio.play("click");return true;}
        if(game==51&&x>=10&&x<350&&y>=43&&y<=191){if(peg.fire(x-10,y-43))FortniteArcadeAudio.play("click");return true;}
        if(game==53&&x>=10&&x<350&&y>=43&&y<=191){if(rope.cutAt(x-10,y-43))FortniteArcadeAudio.play("click");return true;}
        if(game==54&&x>=112&&x<248&&y>=46&&y<182){int p=(int)((y-46)/17)*8+(int)((x-112)/17);candy.click(p);return true;}
        return super.mouseClicked(e,twice);
    }
    private void txt(GuiGraphicsExtractor g,String s,int x,int y,int c){g.centeredText(font,Component.literal(s),x,y,c);}
    private void box(GuiGraphicsExtractor g,double x,double y,double w,double h,int c){
        int a=(int)Math.round(x),b=(int)Math.round(y),r=(int)Math.round(x+w),t=(int)Math.round(y+h);g.fill(a,b,Math.max(a+1,r),Math.max(b+1,t),c);
    }
    private void disc(GuiGraphicsExtractor g,double x,double y,double r,int color){for(int dy=-(int)Math.ceil(r);dy<=r;dy++){double n=r*r-dy*dy;if(n<0)continue;int dx=(int)Math.ceil(Math.sqrt(n));box(g,x-dx,y+dy,2*dx+1,1,color);}}
    private void line(GuiGraphicsExtractor g,double x,double y,double x2,double y2,double width,int c){
        int n=Math.max(1,(int)(Math.hypot(x2-x,y2-y)/2));for(int i=0;i<=n;i++){double q=i/(double)n;disc(g,x+(x2-x)*q,y+(y2-y)*q,width,c);}
    }
    private void button(GuiGraphicsExtractor g,String s,int x,int y,int w,int h){box(g,x,y,w,h,0xff394a65);box(g,x,y,w,1,GOLD);txt(g,s,x+w/2,y+(h-8)/2,WHITE);}
    private String titleText(){return switch(game){case 50->"MARBLE FROG";case 51->"PEGGLE";case 53->"CUT THE ROPE";default->"CANDY CRUSH";};}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        layout();g.fill(0,0,width,height,0xff111725);g.pose().pushMatrix();
        try{
            g.pose().translate(ox,oy);g.pose().scale(scale,scale);box(g,0,0,W,H,0xff192132);box(g,0,0,W,23,0xff28354c);box(g,0,22,W,1,GOLD);
            txt(g,titleText(),180,7,GOLD);button(g,"‹ BACK",5,4,47,15);button(g,"RETRY",306,4,49,15);
            double px=(mx-ox)/scale,py=(my-oy)/scale;
            if(game==50)drawMarble(g,px,py);if(game==51)drawPeg(g,px,py);if(game==53)drawRope(g);if(game==54)drawCandy(g);
            if(won()||lost()){box(g,91,70,178,84,0xe91a263a);box(g,91,70,178,2,won()?0xff56dfbc:0xffff6f87);txt(g,won()?"LEVEL COMPLETE!":"TRY AGAIN",180,87,WHITE);
                String sub=game==53?"Stars "+rope.score+"/3":game==50?"Score "+marble.score:game==51?"Score "+peg.score:"Score "+candy.score+(won()?"  •  "+Math.min(3,1+candy.score/candy.target()-1)+"★":"");
                txt(g,sub,180,106,GOLD);button(g,won()?"NEXT LEVEL":"RETRY LEVEL",116,126,128,20);}
        }finally{g.pose().popMatrix();}
        super.extractRenderState(g,mx,my,delta);
    }
    private void drawMarble(GuiGraphicsExtractor g,double mx,double my){
        txt(g,"LEVEL "+marble.level+" • SCORE "+marble.score+" • CHAIN "+marble.chain.size(),180,28,WHITE);box(g,10,43,340,148,0xff459e9c);
        for(int i=0;i<8;i++){double x=20+(i*71)%320,y=52+(i*37)%128;disc(g,x,y,6,0xff4cbe82);line(g,x-3,y+2,x+3,y-2,.7,0xff2c8060);}
        for(int i=1;i<marble.path.size();i++){var a=marble.path.get(i-1);var b=marble.path.get(i);line(g,10+a.x(),43+a.y(),10+b.x(),43+b.y(),6,0xff265c5a);line(g,10+a.x(),43+a.y(),10+b.x(),43+b.y(),.8,0xffa9d3a1);}
        var end=marble.path.get(marble.path.size()-1);disc(g,10+end.x(),43+end.y(),8,0xff263d4a);
        for(int i=marble.chain.size()-1;i>=0;i--)if(marble.head-i*FortniteArcadePuzzleActionModel.Marble.SPACING>=0){var p=marble.ball(i);disc(g,10+p.x(),43+p.y(),5.2,0xff2d3d44);disc(g,10+p.x(),43+p.y(),4.3,COLORS[marble.chain.get(i)]);disc(g,8+p.x(),41+p.y(),1.1,WHITE);}
        disc(g,180,118,13,0xff3aab6c);disc(g,173,109,5,0xffb9dc91);disc(g,187,109,5,0xffb9dc91);disc(g,173,109,2,0xff203346);disc(g,187,109,2,0xff203346);
        if(!marble.flying){double d=Math.max(1,Math.hypot(mx-180,my-118));line(g,180,118,180+(mx-180)/d*20,118+(my-118)/d*20,.6,WHITE);disc(g,180,118,5,COLORS[marble.next]);}
        else{disc(g,10+marble.px,43+marble.py,4.8,COLORS[marble.shot]);}
        txt(g,"CLICK A MARBLE • MATCH 3+",180,195,DIM);
    }
    private void drawPeg(GuiGraphicsExtractor g,double mx,double my){
        txt(g,"LEVEL "+peg.level+" • SCORE "+peg.score+" • BALLS "+peg.balls+" • ORANGE "+peg.orange,180,28,WHITE);
        box(g,10,43,340,148,0xff243253);for(int i=0;i<13;i++)box(g,18+i*25,43,1,148,0xff2b3b61);
        for(var p:peg.pegs){disc(g,10+p.x,43+p.y,4.3,0xff12253e);disc(g,10+p.x,43+p.y,3.4,p.orange?0xffff913f:0xff59c5ed);}
        for(var s:peg.sparks)txt(g,"+"+s.score(),(int)s.x()+10,(int)s.y()+43-5,GOLD);
        box(g,10+peg.pot-21,183,42,7,peg.flash>0?0xffff74ad:0xff67d6bd);box(g,10+peg.pot-20,182,3,6,WHITE);box(g,10+peg.pot+17,182,3,6,WHITE);
        if(peg.flying)disc(g,10+peg.x,43+peg.y,3.2,WHITE);else{
            disc(g,180,48,5,WHITE);double dx=mx-180,dy=Math.max(12,my-48),d=Math.max(1,Math.hypot(dx,dy));line(g,180,48,180+dx/d*28,48+dy/d*28,.5,GOLD);}
        txt(g,"CLICK TO AIM & SHOOT • CLEAR ORANGE PEGS",180,195,DIM);
    }
    private void drawRope(GuiGraphicsExtractor g){
        txt(g,"LEVEL "+rope.level+"/50 • STARS "+rope.score+"/3",180,28,WHITE);box(g,10,43,340,148,0xff8cd2e6);box(g,10,178,340,13,0xff69b969);
        for(int i=0;i<2;i++){disc(g,10+rope.ax[i],43+rope.ay[i],3.5,0xff585e71);if(rope.attached[i])line(g,10+rope.ax[i],43+rope.ay[i],10+rope.x,43+rope.y,1.5,0xff885a38);}
        for(int i=0;i<3;i++)if(rope.stars[i])txt(g,"★",(int)rope.star[i].x()+10,(int)rope.star[i].y()+39,0xffdca020);
        disc(g,10+rope.x,43+rope.y,7.5,0xffed5972);disc(g,10+rope.x,43+rope.y,4.3,WHITE);disc(g,10+rope.x,43+rope.y,2,0xffed5972);
        double cx=10+rope.mouthX,cy=176;disc(g,cx,cy,16,0xff4eae62);
        for(int side:new int[]{-1,1}){double ex=cx+side*7;disc(g,ex,cy-8,5,WHITE);double move=Math.clamp((10+rope.x-ex)*.09,-2,2);disc(g,ex+move,cy-8,2.1,0xff243447);}
        if(!rope.attached[0]&&!rope.attached[1]){box(g,cx-10,cy-1,20,9,0xffb13844);for(int i=0;i<4;i++)box(g,cx-8+i*4,cy-1,2,3,WHITE);}else line(g,cx-5,cy+2,cx+5,cy+2,1.1,0xff284f3c);
        txt(g,"CLICK A ROPE TO CUT • FEED THE MONSTER",180,195,DIM);
    }
    private static final String[][] SYMBOLS={{"●","◆","▲","■","✚","★"},{"APPLE","PEAR","LEMON","BERRY","GRAPE","PEACH"},{"CAKE","MINT","GUM","DONUT","CHOC","POP"},{"PIZZA","TACO","ROLL","SOUP","FRIES","RICE"}};
    private void drawCandy(GuiGraphicsExtractor g){
        txt(g,"LEVEL "+candy.level+" • MOVES "+candy.moves,117,28,WHITE);button(g,new String[]{"COLOURS","FRUIT","SWEETS","FOOD"}[candy.theme]+" ›",252,26,100,16);
        box(g,112,46,136,136,0xff392f57);
        for(int i=0;i<64;i++){int x=112+i%8*17,y=46+i/8*17;if(candy.holes[i]){box(g,x,y,17,17,0xff181d2e);continue;}
            box(g,x,y,16,16,0xff645981);int color=candy.colors[i];if(color<0)continue;boolean marked=candy.marked.contains(i);double size=marked?Math.max(1,candy.flash*1.2):6;
            if(candy.theme==0||marked)disc(g,x+8,y+8,size,COLORS[color]);else candyIcon(g,x+8,y+8,candy.theme,color);
            if(candy.special[i]>0&&!marked)txt(g,new String[]{"","—","|","+","✹"}[candy.special[i]],x+8,y+4,WHITE);
            if(candy.selected==i){box(g,x,y,16,1,GOLD);box(g,x,y+15,16,1,GOLD);box(g,x,y,1,16,GOLD);box(g,x+15,y,1,16,GOLD);}
        }
        txt(g,"SCORE",56,61,DIM);txt(g,Integer.toString(candy.score),56,75,WHITE);txt(g,"TARGET",56,96,DIM);txt(g,Integer.toString(candy.target()),56,110,GOLD);
        int stars=candy.score>=candy.target()*1.7?3:candy.score>=candy.target()*1.3?2:candy.score>=candy.target()?1:0;
        txt(g,"★".repeat(stars)+"☆".repeat(3-stars),56,132,GOLD);
        txt(g,"4 = LINE",300,72,DIM);txt(g,"T/L = CROSS",300,87,DIM);txt(g,"5 = AREA",300,102,DIM);txt(g,"SWAP POWERUPS",300,117,DIM);
        txt(g,"CLICK TWO ADJACENT TILES TO SWAP",180,195,DIM);
    }
    private void candyIcon(GuiGraphicsExtractor g,int x,int y,int theme,int kind){
        if(theme==1)switch(kind){
            case 0->{disc(g,x-2,y,4,0xffe44b54);disc(g,x+2,y,4,0xffe44b54);box(g,x,y-6,1,3,0xff5d9341);}
            case 1->{disc(g,x,y+2,5,0xffa6cd4e);disc(g,x,y-3,3,0xffa6cd4e);box(g,x,y-7,1,2,0xff725239);}
            case 2->{box(g,x-4,y-2,8,5,0xffefcf3e);disc(g,x-4,y,2,0xffefcf3e);disc(g,x+4,y,2,0xffefcf3e);}
            case 3->{disc(g,x,y-1,5,0xffef6379);box(g,x-3,y-6,6,2,0xff67ac57);box(g,x-2,y+4,4,1,0xffef6379);}
            case 4->{for(int j=0;j<3;j++)for(int i=0;i<3-j;i++)disc(g,x+(i-(2-j)/2.0)*3.8,y-3+j*3.5,2.3,0xffa266d3);box(g,x,y-7,1,2,0xff6ba54e);}
            default->{disc(g,x,y,5.5,0xffef995d);box(g,x,y-5,1,10,0xffd97c57);}
        }
        else if(theme==2)switch(kind){
            case 0->{box(g,x-5,y-1,10,7,0xffbb825b);box(g,x-6,y-3,12,3,0xfff9d5ea);disc(g,x,y-4,3,0xfff9d5ea);disc(g,x,y-6,1,0xffdd5268);}
            case 1->{disc(g,x,y,5,0xffb5f3df);line(g,x-3,y-3,x+3,y+3,.8,0xff66c9b2);}
            case 2->{box(g,x-4,y-4,8,8,0xffa46bdb);disc(g,x-5,y,2,0xffefd6ff);disc(g,x+5,y,2,0xffefd6ff);}
            case 3->{disc(g,x,y,5.5,0xffb77b47);disc(g,x,y,4.5,0xffe987b7);disc(g,x,y,2.0,0xff645981);box(g,x-3,y-3,2,1,WHITE);}
            case 4->{box(g,x-5,y-6,10,12,0xff74472f);for(int j=0;j<3;j++)for(int i=0;i<2;i++)box(g,x-4+i*5,y-5+j*4,4,3,0xffa76d45);}
            default->{disc(g,x,y-2,4.8,0xffec7f57);box(g,x-1,y+2,2,5,0xffd9b88f);}
        }
        else switch(kind){
            case 0->{for(int row=0;row<5;row++)box(g,x-5+row,y-5+row*2,10-row*2,2,row==0?0xff9c6238:0xfff7ce64);disc(g,x-2,y-2,1.4,0xffd7474e);disc(g,x+1,y,1.4,0xffd7474e);}
            case 1->{disc(g,x,y,5.5,0xffe5bd59);box(g,x-4,y-4,8,3,0xff83b74a);box(g,x-4,y-1,8,2,0xffa45e3d);box(g,x-5,y+1,10,4,0xffe5bd59);}
            case 2->{box(g,x-5,y-4,10,8,0xfff0e4c7);box(g,x-5,y-1,10,3,0xff38563f);box(g,x-4,y-5,8,2,0xffe79873);}
            case 3->{disc(g,x,y,5.4,0xffeee5c9);disc(g,x,y-1,4,0xffc96a44);box(g,x+2,y-6,1,7,0xff8e8d84);}
            case 4->{box(g,x-4,y-1,8,7,0xffd74647);for(int i=0;i<4;i++)box(g,x-4+i*2,y-6+(i%2),1,7,0xfff3ca4e);}
            default->{disc(g,x,y+2,5,0xffe3e8ea);box(g,x-4,y-2,8,3,WHITE);box(g,x-3,y-3,2,1,WHITE);box(g,x+1,y-4,2,1,WHITE);}
        }
    }
}
