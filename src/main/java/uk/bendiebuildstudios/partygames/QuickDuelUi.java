package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Shared, read-only painting and exact click geometry for full and compact duel boards. */
final class QuickDuelUi {
    static final int INK=0xff111723,GOLD=0xffffd66b,WHITE=0xfff5f4fb;
    static final Identifier STONE=Identifier.fromNamespaceAndPath("minecraft","textures/block/stone.png");
    private QuickDuelUi(){}
    static String title(QuickDuelState.Game game){return switch(game){
        case CONNECT_FOUR->"CONNECT FOUR";case TIC_TAC_TOE->"TIC TAC TOE";
        case ROCK_PAPER_SCISSORS->"ROCK PAPER SCISSORS";case MEMORY_MATCH->"MEMORY MATCH";
    };}
    static String instructions(QuickDuelState.Game game){return switch(game){
        case CONNECT_FOUR->"Drop a disc • connect four in a row";
        case TIC_TAC_TOE->"Place X or O • make three in a row";
        case ROCK_PAPER_SCISSORS->"First to three wins • draws do not score";
        case MEMORY_MATCH->"Flip two Bingo pictures • find matching pairs";
    };}
    static void label(GuiGraphicsExtractor g,String s,int x,int y,int w,int colour){
        if(w<3)return;var f=Minecraft.getInstance().font;
        g.centeredText(f,Component.literal(f.plainSubstrByWidth(s,Math.max(1,w-2))),x+w/2,y,colour);
    }
    static void stone(GuiGraphicsExtractor g,String label,int x,int y,int w,int h,boolean active,boolean hovered){
        if(w<2||h<2)return;
        g.fill(x,y+2,x+w,y+h+2,0xff101012);g.fill(x,y,x+w,y+h,active?GOLD:hovered?0xfff0f0f0:0xff777777);
        if(w>4&&h>4){g.blit(STONE,x+2,y+2,x+w-2,y+h-2,0,1,0,1);g.fill(x+2,y+2,x+w-2,y+h-2,hovered?0x10000000:0x55000000);}
        label(g,label,x+2,y+(h-8)/2,w-4,WHITE);
    }
    static boolean hit(double mx,double my,int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    record Board(int x,int y,int width,int height,int cell,QuickDuelState.Game game,int rows,int cols){
        int right(){return x+width;}int bottom(){return y+height;}
        int action(double px,double py){
            if(!hit(px,py,x,y,width,height))return -1;
            if(game==QuickDuelState.Game.ROCK_PAPER_SCISSORS){
                // Top summary is not a choice; only the three illustrated lower cards are actionable.
                if(py<y+height/3)return -1;
                return Math.min(2,(int)((px-x)*3/width));
            }
            int col=(int)((px-x)/cell),row=(int)((py-y)/cell);
            return row>=0&&row<rows&&col>=0&&col<cols?row*cols+col:-1;
        }
    }
    static Board layout(QuickDuelState.Game game,int left,int top,int availableW,int availableH){
        if(game==QuickDuelState.Game.ROCK_PAPER_SCISSORS){
            int w=Math.max(6,Math.min(420,availableW)),h=Math.max(6,Math.min(170,availableH));
            return new Board(left+(availableW-w)/2,top+(availableH-h)/2,w,h,0,game,1,3);
        }
        int rows=switch(game){case CONNECT_FOUR->6;case TIC_TAC_TOE->3;case MEMORY_MATCH->4;default->1;};
        int cols=game==QuickDuelState.Game.CONNECT_FOUR?7:rows;
        int cell=Math.max(1,Math.min(68,Math.min(availableW/cols,availableH/rows)));
        return new Board(left+(availableW-cell*cols)/2,top+(availableH-cell*rows)/2,cell*cols,cell*rows,cell,game,rows,cols);
    }
    static void play(Board b,double px,double py){
        int n=b.action(px,py);if(n<0||!QuickDuelState.active()||!QuickDuelState.canAct())return;
        if(b.game()==QuickDuelState.Game.ROCK_PAPER_SCISSORS)QuickDuelState.choose(n);else QuickDuelState.move(n);
    }
    private static int sideColour(int side){return side==0?0xffed6666:0xffffd24c;}
    private static void circle(GuiGraphicsExtractor g,int cx,int cy,int radius,int colour){
        if(radius<1)return;int step=Math.max(1,radius/8);
        for(int y=-radius;y<=radius;y+=step){int dx=(int)Math.sqrt(Math.max(0,radius*radius-y*y));g.fill(cx-dx,cy+y,cx+dx+1,cy+Math.min(radius+1,y+step),colour);}
    }
    private static void cross(GuiGraphicsExtractor g,int x,int y,int cell,int colour){
        int margin=Math.max(2,cell/5),span=Math.max(1,cell-2*margin),t=Math.max(1,cell/10);
        for(int i=0;i<span;i+=Math.max(1,t/2)){
            int j=Math.min(span-1,i);g.fill(x+margin+j,y+margin+j,x+margin+j+t,y+margin+j+t,colour);
            g.fill(x+margin+span-1-j,y+margin+j,x+margin+span-1-j+t,y+margin+j+t,colour);
        }
    }
    static ItemStack rpsItem(int choice){return new ItemStack(switch(choice){case 0->Items.COBBLESTONE;case 1->Items.PAPER;default->Items.SHEARS;});}
    static String choiceName(int n){return switch(n){case 0->"ROCK";case 1->"PAPER";case 2->"SCISSORS";default->"—";};}
    private static void icon(GuiGraphicsExtractor g,ItemStack stack,int cx,int cy,int size){
        if(size<5)return;
        g.pose().pushMatrix();try{g.pose().translate(cx-size/2f,cy-size/2f);g.pose().scale(size/16f,size/16f);g.item(stack,0,0);}finally{g.pose().popMatrix();}
    }
    private static void memory(GuiGraphicsExtractor g,int n,int x,int y,int c,int hover){
        int image=QuickDuelState.imageAt(n);boolean matched=QuickDuelState.matched(n);
        int border=matched?0xff68d98d:image>=0?GOLD:n==hover&&QuickDuelState.canAct()?0xffd8d9eb:0xff7363ac;
        g.fill(x+1,y+1,x+c-1,y+c-1,border);g.fill(x+3,y+3,x+c-3,y+c-3,image>=0?0xff26243d:0xff433875);
        if(image>=0){
            int ord=image/1000,num=image%1000;var themes=PartyGamesImageTheme.Theme.values();
            if(ord>=0&&ord<themes.length&&num>0&&num<=themes[ord].imageCount()&&c>10){
                if(ParkItems.hasPicture(themes[ord],num))ParkItems.drawTheme(g,themes[ord],num,x+4,y+4,x+c-4,y+c-4,0,1,0,1);
                else label(g,themes[ord].imageName(num),x+3,y+c/2-4,c-6,GOLD);
            }else label(g,"?",x+2,y+c/2-4,c-4,GOLD);
            if(matched){g.fill(x+3,y+3,x+c-3,y+6,0xff68d98d);}
        }else label(g,"?",x+2,y+c/2-4,c-4,GOLD);
    }
    private static void winningStroke(GuiGraphicsExtractor g,BoardWinningLine.Segment line,int cell){
        if(line==null||line.length()<1)return;
        int outer=Math.max(2,(int)Math.round(cell*.095)),inner=Math.max(1,(int)Math.round(cell*.05));
        int length=Math.max(1,(int)Math.round(line.length()));
        var pose=g.pose();pose.pushMatrix();
        try {
            pose.translate((float)line.x1(),(float)line.y1());
            pose.rotate((float)Math.atan2(line.y2()-line.y1(),line.x2()-line.x1()));
            g.fill(0,-outer,length,outer,0xff14362e);
            g.fill(0,-inner,length,inner,0xffe8ffdf);
        } finally {pose.popMatrix();}
    }
    static void draw(GuiGraphicsExtractor g,Board b,int mx,int my){
        int x=b.x(),y=b.y(),w=b.width(),h=b.height(),c=b.cell();
        g.fill(x-3,y-3,x+w+3,y+h+3,0xffc69c5d);g.fill(x-1,y-1,x+w+1,y+h+1,INK);
        int hover=b.action(mx,my);
        if(b.game()==QuickDuelState.Game.ROCK_PAPER_SCISSORS){
            int top=h/3,half=w/2,local=QuickDuelState.localSide(),other=1-local;
            int lc=QuickDuelState.choice(local),oc=QuickDuelPopout.revealConcealed()?-1:QuickDuelState.choice(other);
            g.fill(x,y,x+w,y+top,0xff242b3c);
            label(g,"YOU: "+(lc<0?(QuickDuelState.locked(local)?"LOCKED":"CHOOSE"):choiceName(lc)),x,y+Math.max(1,top/2-4),half,0xfff6d86c);
            label(g,"THEM: "+(oc<0?(QuickDuelState.locked(other)?"LOCKED":"WAITING"):choiceName(oc)),x+half,y+Math.max(1,top/2-4),w-half,WHITE);
            for(int n=0;n<3;n++){
                int left=x+n*w/3,right=x+(n+1)*w/3,cw=right-left;
                int border=lc==n?GOLD:n==hover&&QuickDuelState.canAct()?0xffc4d9f7:0xff68768e;
                g.fill(left+1,y+top+1,right-1,y+h-1,border);g.fill(left+3,y+top+3,right-3,y+h-3,0xff202c41);
                int art=Math.max(4,Math.min(48,Math.min(cw-10,h-top-18)));
                icon(g,rpsItem(n),left+cw/2,y+top+(h-top-10)/2,art);
                label(g,choiceName(n),left+2,y+h-12,cw-4,WHITE);
            }return;
        }
        boolean[] winning=new boolean[b.rows()*b.cols()];
        int[] winningLine=new int[0];
        if((b.game()==QuickDuelState.Game.CONNECT_FOUR||b.game()==QuickDuelState.Game.TIC_TAC_TOE)&&!QuickDuelState.active()&&QuickDuelState.winner()>=0){
            int[] cells=new int[b.rows()*b.cols()];for(int i=0;i<cells.length;i++)cells[i]=QuickDuelState.cell(i);
            winningLine=BoardWinningLine.find(cells,b.rows(),b.cols(),b.game()==QuickDuelState.Game.CONNECT_FOUR?4:3,QuickDuelState.winner()+1);
            if(b.game()==QuickDuelState.Game.CONNECT_FOUR&&(System.currentTimeMillis()/420)%2==0)for(int i:winningLine)winning[i]=true;
        }
        for(int row=0;row<b.rows();row++)for(int col=0;col<b.cols();col++){
            int n=row*b.cols()+col,px=x+col*c,py=y+row*c;
            if(c<5){
                // At extreme GUI scale, a flat per-cell swatch is still a valid and
                // exact click target; avoid drawing oversized circles or inverted margins.
                int colour;
                if(b.game()==QuickDuelState.Game.MEMORY_MATCH)colour=QuickDuelState.matched(n)?0xff68d98d:QuickDuelState.imageAt(n)>=0?GOLD:0xff7363ac;
                else {int value=QuickDuelState.cell(n);colour=value==0?0xff304f93:sideColour(value-1);if(winning[n])colour=GOLD;}
                g.fill(px,py,px+c,py+c,colour);continue;
            }
            if(b.game()==QuickDuelState.Game.MEMORY_MATCH){memory(g,n,px,py,c,hover);continue;}
            int value=QuickDuelState.cell(n);
            if(b.game()==QuickDuelState.Game.CONNECT_FOUR){
                boolean over=hover>=0&&hover%b.cols()==col&&QuickDuelState.canAct();
                g.fill(px,py,px+c,py+c,over?0xff5d88ca:0xff304f93);
                int r=Math.max(1,c/2-2);circle(g,px+c/2,py+c/2,r+1,0xff18305d);circle(g,px+c/2,py+c/2,r,value==0?0xff101d31:sideColour(value-1));
                if(value>0&&r>4)circle(g,px+c/2,py+c/2,Math.max(1,r-3),value==1?0xffc74a52:0xffe1a624);
                if(winning[n]){circle(g,px+c/2,py+c/2,r+1,0xfffff0ab);circle(g,px+c/2,py+c/2,Math.max(1,r-2),sideColour(value-1));}
            }else{
                int bg=n==hover&&QuickDuelState.canAct()?0xff527089:0xff25384d;
                g.fill(px+1,py+1,px+c-1,py+c-1,bg);
                if(value==1)cross(g,px,py,c,sideColour(0));
                else if(value==2){int r=Math.max(2,c/2-c/6);circle(g,px+c/2,py+c/2,r,sideColour(1));circle(g,px+c/2,py+c/2,Math.max(1,r-Math.max(2,c/8)),bg);}
            }
        }
        winningStroke(g,BoardWinningLine.segment(winningLine,b.cols(),x,y,c,c,c*.23),c);
    }
    static String scores(){
        int a=QuickDuelState.score(0),b=QuickDuelState.score(1);
        if(QuickDuelState.game()==QuickDuelState.Game.ROCK_PAPER_SCISSORS){int s=QuickDuelState.localSide();return "You "+QuickDuelState.score(s)+"/"+QuickDuelState.RPS_WIN_TARGET+"  •  "+QuickDuelState.score(1-s)+"/"+QuickDuelState.RPS_WIN_TARGET+" "+QuickDuelState.playerName(1-s);}
        return QuickDuelState.game()==QuickDuelState.Game.MEMORY_MATCH||QuickDuelState.game()==QuickDuelState.Game.ROCK_PAPER_SCISSORS
            ?QuickDuelState.playerName(0)+" "+a+"  •  "+b+" "+QuickDuelState.playerName(1)
            :QuickDuelState.playerName(0)+"  vs  "+QuickDuelState.playerName(1);
    }
}
