package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Timed arcade games ported from the supplied Verse game rules; each screen owns its state. */
final class FortniteArcadeActionScreen extends Screen {
    private static final int INK=0xff071124,WHITE=0xfff4faff,CYAN=0xff48ecff,PINK=0xffff4d99,GREEN=0xff6bf55b,RED=0xffff465c,GOLD=0xffffd05c;
    private static final Map<Integer,Integer> BEST=new HashMap<>();
    private final int id;private final Random random=new Random();
    private boolean started,over,won;private int score,bot,lives=3,combo,bestCombo,lines;
    private long last=System.nanoTime(),now,until,stepAt,actionAt,keyRepeat;private int oldKeys;
    private double scale=1,ox,oy,mx,my;private String message="";
    private final ArrayDeque<Integer> snake=new ArrayDeque<>();private int direction=1,pending=1,food;
    private double ballX,ballY,vx,vy,paddle,opponent;private long serve;
    private final double[] x=new double[6],y=new double[6],speed=new double[6];private final int[] type=new int[6];private final boolean[] passed=new boolean[6];
    private int phase,swaps,swapA,swapB,ballCup,pick=-1;private long phaseAt;
    private final int[] cups={0,1,2};
    private final ArrayList<Floor> floors=new ArrayList<>();private record Floor(double x,double w){}
    private double towerX,towerW,towerY,towerV,birdX,birdY,planeX,planeY;private int birdState,planeState;private long sceneryAt;private boolean dropping;
    private double slashX,slashY;private long slashUntil;private int slashColor;
    private final int[][] board=new int[20][10];private int tet,tetRot,tetX,tetY;
    private static final int[][] TET={{1,5,9,13},{1,2,5,6},{1,4,5,6},{0,4,5,6},{2,4,5,6},{1,2,4,5},{0,1,5,6}};
    private static final int[] TET_COLOR={CYAN,GOLD,0xffb66aff,0xff548aff,0xfff79a39,GREEN,RED};
    static void open(int id){Minecraft.getInstance().gui.setScreen(new FortniteArcadeActionScreen(id));}
    private FortniteArcadeActionScreen(int id){super(Component.literal(title(id)));this.id=id;reset();}
    private static String title(int id){return switch(id){case 1->"SNAKE";case 5->"NEON PONG";case 7->"FLAPPY BIRD";case 18->"METEOR DEFENSE";case 27->"REACTION TAP";case 32->"THREE CUP SHELL";case 34->"QUICK DRAW";case 37->"TOWER STACKER 2";case 45->"FRUIT SLICE";case 46->"TETRIS";case 48->"TOWER STACKER";default->"ARCADE";};}
    private static String instructions(int id){return switch(id){case 1->"WASD / ARROWS — STEER, EAT, DON'T HIT THE WALL";case 5->"W/S / UP/DOWN OR CLICK COURT — FIRST TO 5";case 7->"CLICK / SPACE TO FLAP BETWEEN THE PIPES";case 18->"CLICK THE METEOR'S GRID CELL — DESTROY 20";case 27->"WAIT FOR GREEN — CLICK / SPACE — FIRST TO 3";case 32->"WATCH THE BALL, FOLLOW THE CUP, GET 3 CORRECT";case 34->"WAIT FOR FIRE — DON'T FALL FOR THE FAKE — FIRST TO 5";case 37,48->"CLICK / SPACE TO DROP A FLOOR — ALIGN THE BUILDING";case 45->"CLICK FRUIT — KEEP YOUR COMBO, NEVER SLICE BOMBS";case 46->"A/D MOVE • S DOWN • W HARD DROP • SPACE ROTATE";default->"";};}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){FortniteArcadeHub.open();}
    private static double clamp(double n,double a,double b){return Math.max(a,Math.min(b,n));}
    private int rand(int a,int b){return a+random.nextInt(b-a+1);}
    private void sound(String cue){FortniteArcadeAudio.play(cue);}
    private void reset(){
        started=over=won=false;score=bot=combo=bestCombo=lines=0;lives=3;message="";now=0;last=System.nanoTime();until=stepAt=actionAt=keyRepeat=phaseAt=serve=0;phase=swaps=0;pick=-1;oldKeys=0;slashUntil=0;
        snake.clear();snake.add(210);snake.add(209);snake.add(208);snake.add(207);direction=pending=1;newFood();
        paddle=opponent=180;resetBall(true);ballY=250;
        Arrays.fill(x,0);Arrays.fill(y,0);Arrays.fill(speed,0);Arrays.fill(type,0);Arrays.fill(passed,false);vy=0;
        if(id==7){ballY=250;for(int i=0;i<3;i++){x[i]=520+300*i;y[i]=new int[]{240,315,205}[i];}}
        if(id==18)for(int i=0;i<4;i++)meteor(i,620+160*i);
        floors.clear();floors.add(new Floor(300,300));towerX=20;towerW=300;towerY=55;towerV=id==37?12:10;dropping=false;birdState=planeState=0;sceneryAt=0;
        for(int[] row:board)Arrays.fill(row,0);if(id==46)spawnTet();
    }
    private void start(){if(started)return;started=true;sound("click");stepAt=now;
        if(id==27||id==34)reactionWait();
        if(id==32)shellRound();
        if(id==45)actionAt=now+520;
        if(id==5){resetBall(true);serve=now+500;}
    }
    private void finish(boolean win,String reason){over=true;won=win;message=reason;BEST.merge(id,score,Math::max);sound(win?"win":"bad");}
    private void newFood(){if(snake.size()>=400){food=-1;return;}int n=rand(0,399);while(snake.contains(n))n=(n+1)%400;food=n;}
    private void snakeStep(){direction=pending;int h=snake.peekFirst(),r=h/20,c=h%20;int nr=r+(direction==0?-1:direction==2?1:0),nc=c+(direction==1?1:direction==3?-1:0);
        if(nr<0||nr>=20||nc<0||nc>=20){finish(false,"Wall collision");return;}int n=nr*20+nc;boolean grows=n==food;
        if(!grows)snake.removeLast();if(snake.contains(n)){finish(false,"You hit your tail");return;}snake.addFirst(n);
        if(grows){score++;sound("good");newFood();if(food<0)finish(true,"Entire board filled!");}
    }
    private void aimSnake(int d){if(Math.abs(d-direction)!=2)pending=d;}
    private void resetBall(boolean right){ballX=400;ballY=240;vx=right?16:-16;vy=random.nextBoolean()?9:-9;}
    private void pongStep(){
        if(now<serve)return;
        int roll=rand(1,100);double delta=ballY-(opponent+60);if(roll>16)opponent+=Math.signum(delta)*7;else if(roll<=5)opponent-=Math.signum(delta)*5;opponent=clamp(opponent,0,360);
        double nx=ballX+vx,ny=ballY+vy;if(ny<12||ny>468){ny=clamp(ny,12,468);vy=-vy;sound("impact");}
        if(nx<=22&&vx<0){if(ny>=paddle&&ny<=paddle+120){nx=25;vx=16;sound("impact");}else{bot++;sound("bad");if(bot>=5){finish(false,"Bot reached five first");return;}resetBall(true);serve=now+550;return;}}
        else if(nx>=778&&vx>0){if(ny>=opponent&&ny<=opponent+120){nx=775;vx=-16;sound("impact");}else{score++;sound("good");if(score>=5){finish(true,"You reached five first!");return;}resetBall(false);serve=now+550;return;}}
        ballX=nx;ballY=ny;
    }
    private void flap(){vy=-11;sound("jump");}
    private void flappyStep(){vy++;ballY+=vy;for(int i=0;i<3;i++){x[i]-=7;if(x[i]<-90){double max=Math.max(x[0],Math.max(x[1],x[2]));x[i]=max+300;y[i]=rand(150,375);score++;sound("good");}else if(x[i]<=185&&x[i]+76>=120&&(ballY-18<y[i]-82||ballY+18>y[i]+82)){finish(false,"Pipe collision");return;}}if(ballY<20||ballY>495)finish(false,"Bird crashed");}
    private void meteor(int i,double at){x[i]=at;y[i]=rand(0,3);speed[i]=rand(9,20)+(score>=15?4:score>=8?2:0);}
    private void meteorStep(){for(int i=0;i<4;i++){x[i]-=speed[i];if(x[i]<20){lives--;meteor(i,rand(720,1080));sound("bad");if(lives<=0){finish(false,"Three meteors breached the defense");return;}}}}
    private void meteorClick(double px,double py){int col=(int)(px/175),row=(int)(py/120);if(col<0||col>3||row<0||row>3)return;for(int i=0;i<4;i++)if(x[i]<700&&(int)y[i]==row&&Math.min(3,(int)(x[i]/175))==col){score++;sound("impact");meteor(i,rand(740,1100));if(score>=20)finish(true,"All twenty meteors destroyed!");return;}sound("click");}
    private void reactionWait(){phase=0;message="WAIT...";until=now+rand(id==34?700:1000,id==34?2500:3000);phaseAt=now;}
    private void reactionStep(){
        if(now<until)return;int total=score+bot;
        if(phase==0){if(id==34&&random.nextInt(100)<Math.min(45,20+total*3)){phase=1;message="DON'T SHOOT!";until=now+rand(420,780);return;}reactionGo();}
        else if(phase==1){phase=4;message="WAIT...";until=now+rand(350,1150);}
        else if(phase==4)reactionGo();
        else if(phase==2)reactionPoint(false,"BOT REACTED IN "+(until-phaseAt)+" ms");
        else if(phase==3)reactionWait();
    }
    private void reactionGo(){phase=2;message=id==34?"FIRE!":"GO!";phaseAt=now;int total=score+bot;int low=Math.max(6,17-total),high=Math.max(low+8,50-total*3);until=now+(id==27?rand(24,58):rand(low,high))*10L;sound("click");}
    private void reactionClick(){if(phase==3)return;if(phase==2&&now<until)reactionPoint(true,"YOU REACTED IN "+(now-phaseAt)+" ms");else reactionPoint(false,phase==1?"FALSE SIGNAL — TOO EARLY":"TOO EARLY");}
    private void reactionPoint(boolean player,String reason){if(player)score++;else bot++;message=reason;sound(player?"good":"bad");int target=id==27?3:5;if(score>=target||bot>=target){finish(player,reason);return;}phase=3;until=now+(id==27?750:2350);}
    private void shellRound(){for(int i=0;i<3;i++)cups[i]=i;ballCup=rand(0,2);pick=-1;phase=0;phaseAt=now;until=now+950;swaps=0;message="WATCH THE BALL";}
    private void shellSwap(){swapA=rand(0,2);swapB=(swapA+rand(1,2))%3;phase=2;phaseAt=now;until=now+400;message="FOLLOW THE CUP";}
    private void shellStep(){if(now<until||phase==3)return;if(phase==0){phase=1;until=now+350;message="GET READY";}else if(phase==1)shellSwap();else if(phase==2){int tmp=cups[swapA];cups[swapA]=cups[swapB];cups[swapB]=tmp;if(++swaps>=6){phase=3;message="CHOOSE A CUP";}else{phase=1;until=now+100;}}else if(phase==4){if(score>=3)finish(true,"Three correct cups!");else shellRound();}}
    private void shellPick(int i){if(phase!=3)return;pick=i;boolean correct=cups[i]==ballCup;if(correct)score++;message=correct?"CORRECT!":"EMPTY — TRY AGAIN";sound(correct?"good":"bad");phase=4;until=now+900;}
    private void towerStep(){
        if(dropping){towerY+=28;if(towerY>=landY()){towerY=landY();placeFloor();}return;}
        towerX+=towerV;double max=820-towerW;if(towerX>=max||towerX<=20){towerX=clamp(towerX,20,max);towerV=-towerV;}
    }
    private double landY(){return 520-Math.min(9,floors.size())*50;}
    private void towerDrop(){if(dropping)return;sound("click");if(id==37){dropping=true;towerY=55;}else placeFloor();}
    private void placeFloor(){Floor prev=floors.get(floors.size()-1);double left=Math.max(prev.x,towerX),right=Math.min(prev.x+prev.w,towerX+towerW);if(right-left<=0){finish(false,"Floor missed the tower");return;}towerW=right-left;floors.add(new Floor(left,towerW));if(floors.size()>10)floors.remove(0);score++;sound("impact");towerX=20;towerY=55;towerV=id==37?12:10;dropping=false;}
    private void towerScenery(double dt){
        if(birdState==1){birdX+=dt*165;if(id==37){if(dropping&&birdX>=towerX-18&&birdX<=towerX+towerW+18&&birdY>=towerY-12&&birdY<=towerY+58){birdState=2;sound("impact");}else if(birdX>860)birdState=0;}else if(birdX>=floors.get(floors.size()-1).x+towerW/2){birdState=2;sound("impact");}}
        else if(birdState==2){birdY+=dt*420;if(birdY>650)birdState=0;}
        if(id==37&&planeState==1){planeX+=dt*150;if(planeX>850)planeState=0;else if(dropping&&Math.abs(planeX-(towerX+towerW/2))<towerW/2+25&&Math.abs(planeY-towerY)<35){planeState=2;sound("impact");}}
        else if(planeState==2){planeY+=dt*190;if(planeY>700)planeState=0;}
        if(now>=sceneryAt){sceneryAt=now+450;if(score>=(id==37?2:3)&&birdState==0&&rand(1,100)<=(id==37?12:10)){birdState=1;birdX=-50;birdY=rand(110,285);}if(id==37&&planeState==1&&planeX>180&&planeX<720&&rand(1,100)<=3){planeState=2;sound("impact");}if(id==37&&score>=5&&planeState==0&&rand(1,100)<=6){planeState=1;planeX=-50;planeY=rand(80,235);}}
    }
    private void fruitStep(){
        if(now>=actionAt){actionAt=now+520;for(int i=0;i<6;i++)if(type[i]==0){type[i]=rand(1,100)<=14?9:rand(1,5);x[i]=rand(100,900);y[i]=565;speed[i]=-rand(15,20);break;}}
        for(int i=0;i<6;i++)if(type[i]>0){y[i]+=speed[i];speed[i]+=1;if(y[i]>650&&speed[i]>0){if(type[i]!=9){lives--;combo=0;sound("bad");}type[i]=0;if(lives<=0){finish(false,"Three missed fruit");return;}}}
    }
    private void fruitClick(double px,double py){for(int i=5;i>=0;i--)if(type[i]>0&&Math.hypot(px-x[i],py-y[i])<52){if(type[i]==9){finish(false,"BOOM! You sliced a bomb");return;}score+=10+combo*2;bestCombo=Math.max(bestCombo,++combo);slashX=x[i];slashY=y[i];slashColor=fruitColor(type[i]);slashUntil=now+360;type[i]=0;sound("good");return;}}
    private static int fruitColor(int type){return switch(type){case 1->RED;case 2->0xfff79331;case 3->GOLD;case 4->GREEN;case 5->PINK;default->0xff151320;};}
    private static int tx(int code,int rot){int x=code%4,y=code/4;return switch(rot){case 0->x;case 1->3-y;case 2->3-x;default->y;};}
    private static int ty(int code,int rot){int x=code%4,y=code/4;return switch(rot){case 0->y;case 1->x;case 2->3-y;default->3-x;};}
    private boolean fits(int r,int x,int y){for(int n:TET[tet]){int gx=x+tx(n,r),gy=y+ty(n,r);if(gx<0||gx>=10||gy>=20||gy>=0&&board[gy][gx]>0)return false;}return true;}
    private void spawnTet(){tet=rand(0,6);tetRot=0;tetX=3;tetY=-1;if(!fits(tetRot,tetX,tetY))finish(false,"Top of the board reached");}
    private void tetDown(){if(fits(tetRot,tetX,tetY+1)){tetY++;return;}for(int n:TET[tet]){int gx=tetX+tx(n,tetRot),gy=tetY+ty(n,tetRot);if(gy<0){finish(false,"Top of the board reached");return;}board[gy][gx]=tet+1;}
        int cleared=0;for(int r=19;r>=0;r--){boolean full=true;for(int n:board[r])if(n==0){full=false;break;}if(full){for(int k=r;k>0;k--)System.arraycopy(board[k-1],0,board[k],0,10);Arrays.fill(board[0],0);cleared++;r++;}}
        lines+=cleared;score+=cleared>0?cleared*cleared*100:10;sound(cleared>0?"good":"impact");spawnTet();}
    private void tetShift(int d){if(fits(tetRot,tetX+d,tetY))tetX+=d;}
    private void tetRotate(){int r=(tetRot+1)%4;for(int d:new int[]{0,-1,1,-2,2})if(fits(r,tetX+d,tetY)){tetRot=r;tetX+=d;sound("click");return;}}
    private void hardDrop(){while(fits(tetRot,tetX,tetY+1))tetY++;tetDown();}
    private int keys(){long w=GLFW.glfwGetCurrentContext();if(w==0||GLFW.glfwGetWindowAttrib(w,GLFW.GLFW_FOCUSED)==0)return 0;return (key(w,GLFW.GLFW_KEY_W)||key(w,GLFW.GLFW_KEY_UP)?1:0)|(key(w,GLFW.GLFW_KEY_D)||key(w,GLFW.GLFW_KEY_RIGHT)?2:0)|(key(w,GLFW.GLFW_KEY_S)||key(w,GLFW.GLFW_KEY_DOWN)?4:0)|(key(w,GLFW.GLFW_KEY_A)||key(w,GLFW.GLFW_KEY_LEFT)?8:0)|(key(w,GLFW.GLFW_KEY_SPACE)?16:0);}
    private boolean key(long w,int key){return GLFW.glfwGetKey(w,key)==GLFW.GLFW_PRESS;}
    private void update(){
        long n=System.nanoTime();double dt=clamp((n-last)/1e9,0,.1);last=n;int k=keys(),pressed=k&~oldKeys;oldKeys=k;if(over)return;
        if(!started){if(pressed!=0){start();if(id==7)flap();}return;}
        now+=(long)(dt*1000);
        if(id==1){for(int d=0;d<4;d++)if((pressed&(1<<d))!=0)aimSnake(d);}
        if(id==5){if((k&1)!=0)paddle-=dt*490;if((k&4)!=0)paddle+=dt*490;paddle=clamp(paddle,0,360);}
        if((pressed&16)!=0){if(id==7)flap();if(id==27||id==34){reactionStep();if(!over)reactionClick();}if(id==37||id==48)towerDrop();if(id==46)tetRotate();}
        if(id==46){if((pressed&1)!=0)hardDrop();if(!over&&((pressed&14)!=0||((k&14)!=0&&now>=keyRepeat))){keyRepeat=now+85;if((k&2)!=0)tetShift(1);if((k&8)!=0)tetShift(-1);if((k&4)!=0)tetDown();}}
        if(over)return;
        if(id==27||id==34){reactionStep();return;}if(id==32){shellStep();return;}if(id==37||id==48)towerScenery(dt);
        int delay=switch(id){case 1->Math.max(145,220-(int)(score*1.5));case 5->26;case 7->45;case 18->60;case 37->dropping?45:30;case 48->score>=15?20:score>=10?27:score>=5?34:45;case 45->40;case 46->lines>=15?280:lines>=8?380:520;default->100;};
        int limit=8;while(!over&&now-stepAt>=delay&&limit-->0){stepAt+=delay;switch(id){case 1->snakeStep();case 5->pongStep();case 7->flappyStep();case 18->meteorStep();case 37,48->towerStep();case 45->fruitStep();case 46->tetDown();default->{}}}
    }

    private int screenX(double x){return (int)Math.round(ox+x*scale);}
    private int screenY(double y){return (int)Math.round(oy+y*scale);}
    private void rect(GuiGraphicsExtractor g,double x,double y,double w,double h,int c){if(w<=0||h<=0)return;int x0=screenX(x),y0=screenY(y),x1=screenX(x+w),y1=screenY(y+h);if(x1>x0&&y1>y0)g.fill(x0,y0,x1,y1,c);}
    private void border(GuiGraphicsExtractor g,double x,double y,double w,double h,int c){rect(g,x,y,w,3,c);rect(g,x,y+h-3,w,3,c);rect(g,x,y,3,h,c);rect(g,x+w-3,y,3,h,c);}
    private void label(GuiGraphicsExtractor g,String s,double x,double y,int color){g.centeredText(font,Component.literal(s),screenX(x),screenY(y)-4,color);}
    private void circle(GuiGraphicsExtractor g,double cx,double cy,double r,int color){for(int i=-((int)r);i<=r;i+=Math.max(1,(int)(1/scale))){double a=Math.sqrt(Math.max(0,r*r-i*i));rect(g,cx-a,cy+i,a*2,Math.max(1,(int)(1/scale)),color);}}
    private void block(GuiGraphicsExtractor g,double x,double y,double w,double h,int c){rect(g,x,y,w,h,c);rect(g,x+3,y+3,w-6,4,0x337fffff);rect(g,x+3,y+h-7,w-6,4,0x44000000);}
    private void button(GuiGraphicsExtractor g,String name,double x,double y,double w,double h,int c){rect(g,x,y,w,h,c);border(g,x,y,w,h,0xffe9faff);label(g,name,x+w/2,y+h/2,INK);}
    private boolean inside(double x,double y,double a,double b,double w,double h){return x>=a&&x<a+w&&y>=b&&y<b+h;}
    private String subtitle(){return switch(id){case 5,27,34->"YOU  "+score+"        FIRST TO "+(id==27?3:5)+"        BOT  "+bot;case 18->"DESTROYED  "+score+" / 20       LIVES "+lives+" / 3";case 32->"CORRECT  "+score+" / 3";case 37,48->"HEIGHT  "+score+"        BEST "+Math.max(score,BEST.getOrDefault(id,0));case 45->"SCORE "+score+"      MISSES "+(3-lives)+"/3      BEST COMBO "+bestCombo;case 46->"SCORE "+score+"      LINES "+lines;default->"SCORE  "+score+"        BEST "+Math.max(score,BEST.getOrDefault(id,0));};}
    private void drawSnake(GuiGraphicsExtractor g){
        double left=230,top=66;rect(g,left,top,540,540,0xff173f2b);border(g,left,top,540,540,0xff8cdb58);
        if(food>=0){double xx=left+(food%20)*27+13.5,yy=top+(food/20)*27+13.5;circle(g,xx,yy,11,0xff6c2331);circle(g,xx,yy,8,RED);rect(g,xx,yy-10,6,4,GREEN);}
        boolean head=true;for(int n:snake){double xx=left+(n%20)*27+2,yy=top+(n/20)*27+2;block(g,xx,yy,23,23,head?GREEN:0xff2e9c46);if(head){rect(g,xx+5,yy+5,4,4,INK);rect(g,xx+14,yy+5,4,4,INK);}head=false;}
        button(g,"UP",815,220,82,43,CYAN);button(g,"LEFT",775,270,82,43,CYAN);button(g,"RIGHT",865,270,82,43,CYAN);button(g,"DOWN",815,320,82,43,CYAN);
    }
    private void drawPong(GuiGraphicsExtractor g){double a=100,b=106;rect(g,a,b,800,480,0xff0a1735);border(g,a,b,800,480,CYAN);for(int i=0;i<480;i+=40)rect(g,498,b+i,4,20,0xff37517a);
        rect(g,a+8,b+paddle,22,120,0x6655ebff);block(g,a+11,b+paddle+3,16,114,CYAN);
        rect(g,a+770,b+opponent,22,120,0x66ff70a8);block(g,a+773,b+opponent+3,16,114,PINK);
        circle(g,a+ballX,b+ballY,12,0xff6c829a);circle(g,a+ballX,b+ballY,8,WHITE);
        if(started&&now<serve)label(g,"NEXT SERVE",500,330,WHITE);
        button(g,"UP",10,205,76,50,CYAN);button(g,"DOWN",10,265,76,50,CYAN);
    }
    private void drawFlappy(GuiGraphicsExtractor g){double a=50,b=60;rect(g,a,b,900,560,0xff55aff8);circle(g,a+760,b+72,45,GOLD);for(int i=0;i<3;i++){double cx=a+Math.floorMod((int)(90+i*275-now/15),980);for(int j=-1;j<=1;j++)circle(g,cx+j*26,b+97,28,WHITE);}rect(g,a,b+515,900,45,0xff329546);rect(g,a,b+542,900,18,0xff875732);
        for(int i=0;i<3;i++){double xx=a+x[i],gap=y[i];if(x[i]>900||x[i]+76<0)continue;double l=Math.max(a,xx),r=Math.min(a+900,xx+76);if(r<=l)continue;block(g,l,b,r-l,gap-82,0xff43d35b);block(g,l,b+gap+82,r-l,515-gap-82,0xff43d35b);rect(g,l,b+gap-100,r-l,18,0xff167c39);rect(g,l,b+gap+82,r-l,18,0xff167c39);}
        circle(g,a+150,b+ballY,18,GOLD);rect(g,a+166,b+ballY-4,9,8,0xfff58731);circle(g,a+157,b+ballY-5,5,WHITE);circle(g,a+159,b+ballY-5,2,INK);circle(g,a+143,b+ballY+6+(now/100%2)*4,7,0xffe5a438);
    }
    private void drawMeteor(GuiGraphicsExtractor g){double a=150,b=110;rect(g,a,b,700,480,0xff18182e);for(int r=0;r<4;r++)for(int c=0;c<4;c++){border(g,a+c*175,b+r*120,175,120,0xff283451);}rect(g,a,b,9,480,RED);
        for(int i=0;i<4;i++)if(x[i]<740){double xx=a+x[i],yy=b+y[i]*120+60;if(xx>a+700)continue;rect(g,xx+8,yy-8,Math.min(53,a+700-xx-8),16,0xffa84f36);circle(g,xx,yy,24,0xff973b28);circle(g,xx,yy,16,0xffff9636);circle(g,xx-6,yy-6,6,GOLD);}
    }
    private void drawReaction(GuiGraphicsExtractor g){if(id==27){rect(g,200,95,600,510,0xff162247);int c=phase==2?GREEN:RED;circle(g,500,345,200,0xff020812);circle(g,500,345,185,c);circle(g,455,295,35,0x33ffffff);label(g,started?message:"TAP TO START",500,345,WHITE);return;}
        int skyPhase=(int)((now/450)%32);int sky=skyPhase<14?0xffefa552:skyPhase<23?0xffb65d64:0xff17294a;rect(g,50,90,900,485,sky);circle(g,800,skyPhase<18?130+skyPhase*12:200,42,skyPhase<18?GOLD:WHITE);rect(g,50,410,900,165,0xff9d5f36);rect(g,50,410,900,10,0xffdfb074);for(int i=0;i<7;i++)rect(g,85+i*135,445+(i%3)*24,40,3,0xff744126);
        cowboy(g,220,290,true);cowboy(g,780,290,false);
        label(g,started?message:"WESTERN SHOWDOWN",500,155,WHITE);button(g,phase==2?"FIRE!":phase==1?"DON'T SHOOT!":started?"WAIT...":"START",370,485,260,70,phase==2?RED:phase==1?0xffa79fc6:GOLD);
    }
    private void cowboy(GuiGraphicsExtractor g,double x,double y,boolean left){int c=left?0xff303b5b:0xff613b3b;circle(g,x,y-55,22,0xffefb983);rect(g,x-32,y-80,64,8,0xff61412b);rect(g,x-17,y-104,34,28,0xff61412b);block(g,x-20,y-32,40,75,c);rect(g,x-18,y+43,12,53,0xff323341);rect(g,x+6,y+43,12,53,0xff323341);rect(g,x+(left?19:-64),y-12,45,13,c);rect(g,x+(left?58:-80),y-16,24,8,0xffd3d6e1);if(phase==3&&now<until-2050&&((left&&message.startsWith("YOU"))||(!left&&!message.startsWith("YOU"))))circle(g,x+(left?87:-87),y-11,12,GOLD);}
    private void drawShell(GuiGraphicsExtractor g){rect(g,65,95,870,490,0xff5b3a28);rect(g,65,325,870,260,0xffa46e42);rect(g,65,325,870,9,0xffd5ae6a);label(g,message,500,155,WHITE);for(int i=0;i<3;i++){double cx=230+i*270,cy=340;int cup=cups[i];if(phase==2&&(i==swapA||i==swapB)){double t=clamp((now-phaseAt)/400.0,0,1),dest=230+(i==swapA?swapB:swapA)*270;cx+=(dest-cx)*t;cy+=Math.sin(t*Math.PI)*(i==swapA?-35:35);}
        boolean reveal=phase==0&&cup==ballCup||phase==4&&(i==pick||cup==ballCup);if(reveal&&cup==ballCup)circle(g,cx,400,20,GOLD);double yy=cy-(reveal?95:0);block(g,cx-49,yy-88,98,130,0xffc15f34);rect(g,cx-63,yy+35,126,16,0xff58331f);rect(g,cx-57,yy-90,114,12,0xff753e29);if(phase==3)label(g,"CUP "+(i+1),cx,480,WHITE);}}
    private static int towerColor(int level){return level<4?RED:level<8?0xffef8c35:level<12?0xff9d58d8:level<16?0xff277b5d:level<20?GOLD:0xff826044;}
    private void floor(GuiGraphicsExtractor g,double offset,double x,double y,double w,int level){int c=id==37?0xffdf8336:towerColor(level);block(g,offset+x,70+y,w,48,c);rect(g,offset+x,70+y,w,5,0xff514739);rect(g,offset+x,113+y,w,5,0xff514739);for(int i=18;i+18<w;i+=37)rect(g,offset+x+i,83+y,18,20,0xffffe8a8);}
    private void drawTower(GuiGraphicsExtractor g){double a=70,b=70,drop=Math.min(id==37?500:260,score*(id==37?20:9));rect(g,a,b,860,610,0xff42cbec);circle(g,a+760,b+65+drop,45,GOLD);
        for(int i=0;i<3;i++){double cx=a+Math.floorMod((int)(50+i*300+now/(20-i*3)),900);double yy=b+95+i*70+drop;for(int j=-1;j<=1;j++)if(yy<650)circle(g,cx+j*24,yy,25,WHITE);}
        if(birdState>0){label(g,birdState==2?"V":now/150%2==0?"V":"v",a+birdX,b+birdY,birdState==2?RED:INK);}if(planeState>0){rect(g,a+planeX-28,b+planeY,56,9,WHITE);rect(g,a+planeX-5,b+planeY-14,10,36,WHITE);if(planeState==2){for(int i:new int[]{-1,1}){double xx=a+planeX+i*45,yy=b+planeY-40;circle(g,xx,yy,12,WHITE);rect(g,xx-1,yy+9,2,15,INK);label(g,"♪",xx,yy+29,WHITE);}}}
        double ground=565+(id==37?drop:0);if(ground<610){rect(g,a,b+ground,860,610-ground,0xff428f42);rect(g,a,b+ground+22,860,Math.max(0,588-ground),0xff7d4e2c);for(int i=0;i<4;i++){double x=a+40+i*250;rect(g,x,b+ground-25,18,35,0xff795239);circle(g,x+9,b+ground-35,22,0xff22794a);}}
        int begin=Math.max(0,floors.size()-9);for(int i=begin;i<floors.size();i++)floor(g,a,floors.get(i).x,520-(i-begin)*50,floors.get(i).w,Math.max(0,score-floors.size()+i+1));
        floor(g,a,towerX,id==37?towerY:landY(),towerW,score+1);
    }
    private void drawFruit(GuiGraphicsExtractor g){rect(g,0,60,1000,620,0xff3679bf);rect(g,0,600,1000,80,0xff825735);for(int i=0;i<6;i++)if(type[i]>0){double xx=x[i],yy=60+y[i];if(yy>665)continue;circle(g,xx,yy,32,fruitColor(type[i]));circle(g,xx-10,yy-11,8,0x44ffffff);if(type[i]==9){rect(g,xx+7,yy-40,5,15,0xfff1ae41);circle(g,xx+13,yy-40,5,GOLD);}else{rect(g,xx-2,yy-39,5,9,0xff674c2f);rect(g,xx+3,yy-37,14,6,GREEN);}}
        if(slashUntil>now){double d=(360-(slashUntil-now))/8.;circle(g,slashX-d,60+slashY-d/2,15,slashColor);circle(g,slashX+d,60+slashY+d/2,15,slashColor);rect(g,slashX-35,60+slashY,70,4,WHITE);}
    }
    private void tetBlock(GuiGraphicsExtractor g,int x,int y,int c){if(y>=0&&y<20&&x>=0&&x<10)block(g,365+x*27,70+y*27,25,25,c);}
    private void drawTet(GuiGraphicsExtractor g){rect(g,363,68,274,544,0xff0a1327);border(g,363,68,274,544,0xff7caaed);for(int y=0;y<20;y++)for(int x=0;x<10;x++)if(board[y][x]>0)tetBlock(g,x,y,TET_COLOR[board[y][x]-1]);else rect(g,365+x*27,70+y*27,25,25,0xff19233b);
        if(!over){int ghost=tetY;while(fits(tetRot,tetX,ghost+1))ghost++;for(int n:TET[tet]){int x=tetX+tx(n,tetRot),y=ghost+ty(n,tetRot);if(y>=0)border(g,365+x*27,70+y*27,25,25,0xff41506e);}for(int n:TET[tet])tetBlock(g,tetX+tx(n,tetRot),tetY+ty(n,tetRot),TET_COLOR[tet]);}
        button(g,"ROTATE",695,210,170,60,CYAN);button(g,"HARD DROP",695,280,170,60,GOLD);button(g,"LEFT",690,350,82,58,CYAN);button(g,"RIGHT",778,350,82,58,CYAN);button(g,"DOWN",695,418,170,60,CYAN);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){scale=Math.max(.05,Math.min(width/1000.0,(height-12)/740.0));ox=(width-1000*scale)/2;oy=(height-740*scale)/2;mx=(mouseX-ox)/scale;my=(mouseY-oy)/scale;update();g.fill(0,0,width,height,INK);rect(g,0,0,1000,740,0xff101d38);label(g,title(id),500,12,CYAN);label(g,subtitle(),500,36,WHITE);
        switch(id){case 1->drawSnake(g);case 5->drawPong(g);case 7->drawFlappy(g);case 18->drawMeteor(g);case 27,34->drawReaction(g);case 32->drawShell(g);case 37,48->drawTower(g);case 45->drawFruit(g);case 46->drawTet(g);default->{}}
        if(!started){rect(g,285,260,430,140,0xf208142b);border(g,285,260,430,140,CYAN);label(g,id==34?"READY FOR THE SHOWDOWN?":"READY TO PLAY?",500,295,WHITE);button(g,"START",355,325,290,53,GREEN);}
        if(over){rect(g,0,55,1000,630,0xbb050719);rect(g,225,220,550,230,0xff122541);border(g,225,220,550,230,won?GREEN:RED);label(g,won?"YOU WIN!":"GAME OVER",500,255,won?GREEN:RED);label(g,message,500,292,WHITE);label(g,subtitle(),500,331,GOLD);button(g,"PLAY AGAIN",285,370,205,56,GREEN);button(g,"ARCADE MENU",510,370,205,56,CYAN);}
        label(g,instructions(id),500,698,WHITE);button(g,"MENU",8,704,150,34,CYAN);button(g,"RESTART",840,704,152,34,GOLD);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(e.button()!=0)return super.mouseClicked(e,doubleClick);double px=(e.x()-ox)/scale,py=(e.y()-oy)/scale;
        if(inside(px,py,8,704,150,34)){onClose();return true;}if(inside(px,py,840,704,152,34)){reset();return true;}
        if(over){if(inside(px,py,285,370,205,56))reset();else if(inside(px,py,510,370,205,56))onClose();return true;}
        if(!started){start();if(id==7)flap();return true;}
        update();if(over)return true;
        switch(id){
            case 1->{if(inside(px,py,815,220,82,43))aimSnake(0);else if(inside(px,py,865,270,82,43))aimSnake(1);else if(inside(px,py,815,320,82,43))aimSnake(2);else if(inside(px,py,775,270,82,43))aimSnake(3);}
            case 5->{if(inside(px,py,10,205,76,50))paddle=clamp(paddle-60,0,360);else if(inside(px,py,10,265,76,50))paddle=clamp(paddle+60,0,360);else if(inside(px,py,100,106,800,480))paddle=clamp(py-106-60,0,360);}
            case 7->{if(inside(px,py,50,60,900,560))flap();}
            case 18->{if(inside(px,py,150,110,700,480))meteorClick(px-150,py-110);}
            case 27,34->{if(inside(px,py,50,90,900,515))reactionClick();}
            case 32->{for(int i=0;i<3;i++)if(inside(px,py,155+i*270,240,150,250)){shellPick(i);break;}}
            case 37,48->{if(inside(px,py,70,70,860,610))towerDrop();}
            case 45->{if(inside(px,py,0,60,1000,620))fruitClick(px,py-60);}
            case 46->{if(inside(px,py,695,210,170,60))tetRotate();else if(inside(px,py,695,280,170,60))hardDrop();else if(inside(px,py,690,350,82,58))tetShift(-1);else if(inside(px,py,778,350,82,58))tetShift(1);else if(inside(px,py,695,418,170,60))tetDown();}
            default->{}
        }return true;
    }
}
