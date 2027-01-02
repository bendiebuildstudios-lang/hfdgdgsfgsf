package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Original UI arcade recreations. All matches and progression live locally. */
final class FortniteArcadeCasualScreen extends Screen {
    private static final int BG=0xff0d1736, PANEL=0xff203463, BORDER=0xff4268a0, WHITE=0xfff7fbff, GOLD=0xffffd45d, RED=0xffff5876, GREEN=0xff55e69b, CYAN=0xff55ddff, MUTED=0xffa8bbdd;
    private record Area(int x,int y,int w,int h,boolean enabled,Runnable action){}
    private final int id;private final Random random=new Random();private final List<Area> areas=new ArrayList<>();
    private String status="";private boolean ended,won,botTurn;
    private long now,botAt,deadline,phaseStart;
    private int[] board;private int round,playerScore,botScore,choice,stage,selected,lastFlash;
    private int target,remaining,total,answer;private int[] options;
    private final ArrayList<Integer> sequence=new ArrayList<>(),revealed=new ArrayList<>();
    private final boolean[] bombs=new boolean[16],enemyBombs=new boolean[16],ownReveal=new boolean[16],enemyReveal=new boolean[16];
    private int playerLives,botLives,bombCount,mathA,mathB,mathOp;
    private boolean endless;
    private double cookies,cps;private final int[] buildings=new int[6];private double cookieTotal;
    private long cookieLast;private int cookieTick;private long goldenUntil,nextGolden;
    private static final Path SAVE=FabricLoader.getInstance().getConfigDir().resolve("partygames-fortnite-cookie.json");
    private static final Gson GSON=new Gson();
    private static final String[] COOKIE_NAMES={"Cursor","Grandma","Bakery","Factory","Portal","Cookie planet"};
    private static final double[] COST={15,100,550,2800,15000,100000},RATE={.2,1,4,16,65,300};
    private static final String[] BOPS={"BOP","TWIST","FLICK","PULL","SPIN"};
    private static String name(int id){return switch(id){case 2->"TREASURE TIC TAC TOE";case 8->"SIMON SAYS";case 12->"COOKIE CLICKER";case 14->"POTATO CHIP BOMB";case 20->"DON'T SAY 21";case 22->"NUMBER GUESS";case 23->"MATH SPRINT";case 25->"CARD SWIPE";case 28->"CONSTELLATION MEMORY";case 58->"BOP IT EXTREME";default->"ARCADE";};}
    private FortniteArcadeCasualScreen(int id){super(Component.literal(name(id)));this.id=id;reset();}
    static void open(int id){if(WorldGameExclusivity.allowOther())Minecraft.getInstance().gui.setScreen(new FortniteArcadeCasualScreen(id));}
    private void cue(String s){FortniteArcadeAudio.play(s);}
    private void finish(boolean player,String text){ended=true;won=player;botTurn=false;status=text;cue(player?"win":"bad");}
    private void reset(){now=System.currentTimeMillis();ended=won=botTurn=false;round=1;playerScore=botScore=choice=stage=selected=total=0;lastFlash=-1;remaining=6;status="";deadline=botAt=0;sequence.clear();revealed.clear();
        switch(id){
            case 2->{board=new int[9];status="Choose a chest. Gold coins vs ruby gems.";botTurn=random.nextBoolean();botAt=now+700;}
            case 8->{for(int i=0;i<3;i++)sequence.add(random.nextInt(4));phaseStart=now+450;stage=0;status="WATCH THE SEQUENCE";}
            case 12->{java.util.Arrays.fill(buildings,0);cookies=cookieTotal=cps=0;loadCookie();cookieLast=now;nextGolden=now+25000;goldenUntil=0;status="Build your cookie empire.";}
            case 14->{Arrays.fill(bombs,false);Arrays.fill(enemyBombs,false);Arrays.fill(ownReveal,false);Arrays.fill(enemyReveal,false);playerLives=botLives=3;bombCount=0;while(java.util.stream.IntStream.range(0,16).filter(i->enemyBombs[i]).count()<3)enemyBombs[random.nextInt(16)]=true;status="Place three hidden bombs on your tray.";}
            case 20->{status="Choose 1, 2 or 3. Whoever says 21 loses.";botTurn=random.nextBoolean();botAt=now+800;}
            case 22->{target=1+random.nextInt(20);board=new int[20];playerLives=botLives=6;botTurn=random.nextBoolean();botAt=now+900;status="Guess a number from 1 to 20. Six guesses each.";}
            case 23->{newMath();status="First to five correct answers.";}
            case 25->{playerLives=3;phaseStart=now;status="Swipe when the moving marker enters the green zone.";}
            case 28->{newStars();}
            case 58->{playerLives=1;newBop();}
        }
    }
    private void loadCookie(){try{if(Files.isRegularFile(SAVE)&&Files.size(SAVE)<20000){var j=JsonParser.parseString(Files.readString(SAVE)).getAsJsonObject();cookies=Math.max(0,Math.min(1e15,j.get("cookies").getAsDouble()));cookieTotal=Math.max(cookies,Math.min(1e15,j.get("total").getAsDouble()));var a=j.getAsJsonArray("buildings");for(int i=0;i<Math.min(a.size(),buildings.length);i++)buildings[i]=Math.max(0,Math.min(100000,a.get(i).getAsInt()));recalc();}}catch(Exception ignored){}}
    private void saveCookie(){if(id!=12)return;try{var j=new JsonObject();j.addProperty("cookies",cookies);j.addProperty("total",cookieTotal);var a=new JsonArray();for(int v:buildings)a.add(v);j.add("buildings",a);Files.createDirectories(SAVE.getParent());Path temp=Files.createTempFile(SAVE.getParent(),"arcade-cookie-",".tmp");try{Files.writeString(temp,GSON.toJson(j));Files.move(temp,SAVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}}catch(Exception ignored){}}
    private void recalc(){cps=0;for(int i=0;i<buildings.length;i++)cps+=buildings[i]*RATE[i];}
    private double price(int i){return Math.min(1e15,Math.ceil(COST[i]*Math.pow(1.15,buildings[i])));}
    private void addCookie(double n){cookies=Math.min(1e15,cookies+n);cookieTotal=Math.min(1e15,cookieTotal+n);}
    private static String fmt(double v){if(v>=1e9)return String.format(Locale.ROOT,"%.1fB",v/1e9);if(v>=1e6)return String.format(Locale.ROOT,"%.1fM",v/1e6);if(v>=1000)return String.format(Locale.ROOT,"%.1fk",v/1000);return String.format(Locale.ROOT,"%.0f",v);}
    private int winBoard(int p){int[][] lines={{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};for(int[] l:lines)if(board[l[0]]==p&&board[l[1]]==p&&board[l[2]]==p)return l[0];return -1;}
    private void ticMove(int k,int p){if(ended||board[k]!=0)return;board[k]=p;cue("click");if(winBoard(p)>=0){finish(p==1,p==1?"Gold wins!":"Ruby bot wins.");return;}if(Arrays.stream(board).noneMatch(v->v==0)){ended=true;status="Draw.";return;}botTurn=p==1;botAt=now+600;}
    private int ticBot(){for(int p:new int[]{2,1})for(int k=0;k<9;k++)if(board[k]==0){board[k]=p;boolean w=winBoard(p)>=0;board[k]=0;if(w)return k;}if(board[4]==0)return 4;List<Integer> ks=new ArrayList<>();for(int k=0;k<9;k++)if(board[k]==0)ks.add(k);return ks.get(random.nextInt(ks.size()));}
    private void chip(int k,boolean player){boolean[] view=player?enemyReveal:ownReveal,hidden=player?enemyBombs:bombs;if(view[k]||ended)return;view[k]=true;if(hidden[k]){if(player)playerLives--;else botLives--;cue("impact");status=player?"You found a bomb!":"Bot found a bomb!";}else{cue("good");status=player?"Safe chip!":"Bot found a safe chip.";}if(playerLives<=0||botLives<=0){finish(botLives<=0,botLives<=0?"You win!":"Bot wins.");return;}botTurn=player;botAt=now+650;}
    private void startChips(){if(bombCount!=3)return;stage=1;botTurn=random.nextBoolean();botAt=now+750;status=botTurn?"Bot thinking…":"Your turn — choose a chip on the bot tray.";}
    private void sayNumber(int n,boolean player){if(ended||n<1||n>3||total+n>21)return;total+=n;cue("click");if(total==21){finish(!player,player?"You said 21!":"Bot said 21!");return;}status=(player?"You":"Bot")+" said "+total;botTurn=player;botAt=now+700;}
    private void guess(int n,boolean player){if(ended)return;if(player&&board[n-1]!=0)return;if(player){board[n-1]=1;playerLives--;}else{board[n-1]=-1;botLives--;}cue("click");if(n==target){finish(player,(player?"You":"Bot")+" guessed "+target+"!");return;}status=(player?"Your guess ":"Bot guess ")+n+(n<target?" • Higher":" • Lower");if(playerLives<=0&&botLives<=0){ended=true;status="Both ran out of guesses. Number: "+target;return;}botTurn=player?botLives>0:playerLives<=0;botAt=now+850;}
    private void newMath(){mathOp=random.nextInt(3);mathA=1+random.nextInt(mathOp==2?12:30);mathB=1+random.nextInt(mathOp==2?12:30);if(mathOp==1&&mathA<mathB){int a=mathA;mathA=mathB;mathB=a;}answer=mathOp==0?mathA+mathB:mathOp==1?mathA-mathB:mathA*mathB;options=new int[4];Set<Integer> set=new LinkedHashSet<>();set.add(answer);while(set.size()<4)set.add(Math.max(0,answer+random.nextInt(13)-6));var a=new ArrayList<>(set);Collections.shuffle(a,random);for(int i=0;i<4;i++)options[i]=a.get(i);botAt=now+2600+random.nextInt(2600);}
    private void mathChoose(int n){if(ended)return;if(n==answer){playerScore++;cue("good");status="Correct!";}else{cue("bad");status="Answer was "+answer;}if(playerScore>=5){finish(true,"You reached five!");return;}newMath();}
    private void swipe(){if(ended)return;double p=swipePos();double center=swipeTarget();if(Math.abs(p-center)<.105){playerScore++;cue("good");status="Clean swipe!";if(playerScore>=5){finish(true,"Five successful swipes!");return;}round++;phaseStart=now;}else{playerLives--;cue("bad");status="Outside the zone.";if(playerLives==0)finish(false,"Out of attempts.");}}
    private double swipePos(){return ((now-phaseStart)%Math.max(750,1600-round*110))/(double)Math.max(750,1600-round*110);}
    private double swipeTarget(){return .26+((round*17)%45)/100d;}
    private void newStars(){sequence.clear();revealed.clear();while(sequence.size()<5&&sequence.size()<25){int v=random.nextInt(25);if(!sequence.contains(v))sequence.add(v);}phaseStart=now;stage=0;status="MEMORIZE THE STARS";}
    private void star(int k){if(ended||stage!=1||revealed.contains(k))return;if(!sequence.contains(k)){finish(false,"Wrong star — try again.");return;}revealed.add(k);cue("good");if(revealed.size()==sequence.size()){playerScore++;if(!endless&&playerScore>=5){finish(true,"Constellation champion!");return;}round++;newStars();}}
    private void newBop(){choice=random.nextInt(BOPS.length);deadline=now+Math.max(560,2600-playerScore*95);status=BOPS[choice]+" IT!";cue("bop"+choice);}
    private void bop(int k){if(ended)return;if(k!=choice){finish(false,"Wrong command! Score: "+playerScore);return;}playerScore++;cue("good");newBop();}
    @Override public void tick(){super.tick();now=System.currentTimeMillis();if(ended)return;
        switch(id){
            case 2->{if(botTurn&&now>=botAt)ticMove(ticBot(),2);}
            case 8->{if(stage==0&&now>=phaseStart){int k=(int)((now-phaseStart)/850);if(k>=sequence.size()){stage=1;selected=0;status="YOUR TURN";}else if(k!=lastFlash){lastFlash=k;cue("simon"+sequence.get(k));}}}
            case 12->{double elapsed=Math.max(0,Math.min(5,(now-cookieLast)/1000d));addCookie(cps*elapsed);cookieLast=now;if(now>=nextGolden){goldenUntil=now+8000;nextGolden=now+25000+random.nextInt(16000);}if(++cookieTick%100==0)saveCookie();}
            case 14->{if(stage==1&&botTurn&&now>=botAt){List<Integer> available=new ArrayList<>();for(int k=0;k<16;k++)if(!ownReveal[k])available.add(k);if(available.isEmpty()){ended=true;status="No chips remain.";return;}chip(available.get(random.nextInt(available.size())),false);}}
            case 20->{if(botTurn&&now>=botAt){int optimal=4-total%4;if(optimal==4)optimal=1+random.nextInt(3);sayNumber(Math.max(1,Math.min(21-total,optimal)),false);}}
            case 22->{if(botTurn&&now>=botAt){var ks=new ArrayList<Integer>();for(int k=0;k<20;k++)if(board[k]==0)ks.add(k+1);if(!ks.isEmpty())guess(ks.get(random.nextInt(ks.size())),false);else finish(false,"No guesses remain.");}}
            case 23->{if(now>=botAt){boolean success=random.nextDouble()<.75;if(success)botScore++;status=success?"Bot answered correctly.":"Bot missed!";if(botScore>=5){finish(false,"Bot reached five.");return;}newMath();}}
            case 28->{if(stage==0&&now-phaseStart>=Math.max(900,2300-round*100)){stage=1;status="RECREATE THE CONSTELLATION";}}
            case 58->{if(now>=deadline)finish(false,"Too slow! Score: "+playerScore);}
        }
    }
    @Override public void removed(){saveCookie();super.removed();}
    private void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){if(w>0&&h>0)g.fill(x,y,x+w,y+h,c);}
    private void text(GuiGraphicsExtractor g,String s,int x,int y,int c,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(s,Math.max(1,max))),x,y,c);}
    private void btn(GuiGraphicsExtractor g,String s,int x,int y,int w,int h,int color,boolean enabled,Runnable action){rect(g,x,y,w,h,enabled?color:BORDER);rect(g,x+1,y+1,w-2,h-2,enabled?0xff142449:0xff19243c);text(g,s,x+w/2,y+Math.max(1,(h-8)/2),enabled?WHITE:MUTED,w-5);areas.add(new Area(x,y,w,h,enabled,action));}
    private void disc(GuiGraphicsExtractor g,int x,int y,int r,int c){for(int dy=-r;dy<=r;dy++){int dx=(int)Math.sqrt(r*r-dy*dy);rect(g,x-dx,y+dy,2*dx+1,1,c);}}
    private void boardCell(GuiGraphicsExtractor g,int x,int y,int size,int k,int color,Runnable action,boolean enabled){rect(g,x,y,size,size,BORDER);rect(g,x+2,y+2,size-4,size-4,color);areas.add(new Area(x,y,size,size,enabled,action));}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        areas.clear();rect(g,0,0,width,height,BG);rect(g,0,0,width,34,0xff152550);rect(g,0,33,width,2,CYAN);text(g,name(id),width/2,7,WHITE,width-10);text(g,status,width/2,21,ended?(won?GREEN:RED):GOLD,width-10);
        int w=Math.min(480,width-14),x=(width-w)/2,cy=(height+34)/2,foot=height-23;
        switch(id){
            case 2->{int size=Math.max(20,Math.min(52,(height-62)/3)),sx=width/2-size*3/2,sy=39;for(int k=0;k<9;k++){int xx=sx+k%3*size,yy=sy+k/3*size,cell=k;boardCell(g,xx,yy,size,k,0xff66462e,()->ticMove(cell,1),!ended&&!botTurn&&board[k]==0);if(board[k]!=0){int c=board[k]==1?GOLD:RED;disc(g,xx+size/2,yy+size/2,size/3,c);text(g,board[k]==1?"✦":"◆",xx+size/2,yy+size/2-4,BG,size-6);}else{rect(g,xx+size/6,yy+size/3,size*2/3,size/3,0xff9e7442);rect(g,xx+size/2-2,yy+size/2-2,5,5,GOLD);}}}
            case 8->{int size=Math.max(34,Math.min(100,Math.min(w/2-4,(height-58)/2-5))),sx=width/2-size,sy=40;int[] colors={RED,GREEN,CYAN,GOLD};int flashing=stage==0&&now>=phaseStart?(int)((now-phaseStart)/850):-1;int active=flashing>=0&&flashing<sequence.size()&&(now-phaseStart)%850<550?sequence.get(flashing):-1;
                for(int k=0;k<4;k++){int col=k,xx=sx+k%2*size,yy=sy+k/2*size;boardCell(g,xx,yy,size,k,k==active?WHITE:colors[k],()->{if(sequence.get(selected)!=col){finish(false,"Incorrect sequence — score "+playerScore);return;}cue("good");if(++selected>=sequence.size()){playerScore++;sequence.add(random.nextInt(4));phaseStart=now+450;lastFlash=-1;stage=0;status="WATCH LEVEL "+(playerScore+1);}},!ended&&stage==1);text(g,String.valueOf(k+1),xx+size/2,yy+size/2-4,BG,size-8);}}
            case 12->{int side=w/2,rad=Math.max(19,Math.min(63,Math.min(side/2-6,(height-85)/2)));int cx=x+side/2;disc(g,cx,cy,rad,0xff8d4d29);disc(g,cx,cy,rad-3,0xffd49a53);for(int i=0;i<11;i++){double a=i*2.399;int rr=(int)(rad*.75*Math.sqrt(i/11d));disc(g,cx+(int)(rr*Math.cos(a)),cy+(int)(rr*Math.sin(a)),Math.max(3,rad/11),0xff58331c);}areas.add(new Area(cx-rad,cy-rad,rad*2,rad*2,true,()->{addCookie(1);cue("click");}));text(g,fmt(cookies)+" cookies",cx,40,GOLD,side);text(g,String.format(Locale.ROOT,"%.1f / sec",cps),cx,52,MUTED,side);
                if(now<goldenUntil){btn(g,"GOLDEN COOKIE!",x+3,foot-18,side-6,16,GOLD,true,()->{addCookie(Math.max(25,cps*30));goldenUntil=0;cue("win");});}
                int h=Math.max(11,Math.min(23,(height-67)/6-2));for(int i=0;i<6;i++){int k=i;btn(g,COOKIE_NAMES[i]+" x"+buildings[i]+" • "+fmt(price(i)),x+side+4,42+i*(h+2),w-side-4,h,GOLD,cookies>=price(i),()->{double price=price(k);if(cookies>=price){cookies-=price;buildings[k]++;recalc();cue("good");saveCookie();}});}}
            case 14->{int sz=Math.max(17,Math.min(38,Math.min(w/9,(height-84)/4))),sx=width/2-sz*4-6,sy=52;text(g,"YOU ♥ "+playerLives,sx+sz*2-6,39,GOLD,sz*4);text(g,"BOT ♥ "+botLives,sx+sz*6+6,39,RED,sz*4);for(int k=0;k<16;k++){int cell=k,xx=sx+k%4*sz,yy=sy+k/4*sz;boardCell(g,xx,yy,sz,k,0xffa0784c,()->{if(stage==0&&!bombs[cell]&&bombCount<3){bombs[cell]=true;bombCount++;cue("click");}},stage==0&&!bombs[k]&&bombCount<3);disc(g,xx+sz/2,yy+sz/2,sz/3,ownReveal[k]||bombs[k]?bombs[k]?RED:0xffa1e9ad:0xffebc36a);int bx=sx+sz*4+12+k%4*sz;boardCell(g,bx,yy,sz,k,0xffa0784c,()->chip(cell,true),stage==1&&!botTurn&&!enemyReveal[k]&&!ended);disc(g,bx+sz/2,yy+sz/2,sz/3,enemyReveal[k]?enemyBombs[k]?RED:GREEN:0xffedc66d);}
                if(stage==0)btn(g,"READY • "+bombCount+"/3",x,foot-20,w,18,GOLD,bombCount==3,this::startChips);}
            case 20->{text(g,"CURRENT COUNT",width/2,cy-31,MUTED,w);text(g,String.valueOf(total),width/2,cy-15,total>=18?RED:GOLD,w);int b=(w-8)/3;for(int k=1;k<=3;k++){int n=k;btn(g,"ADD "+k,x+(k-1)*(b+4),cy+14,b,30,CYAN,!ended&&!botTurn&&total+k<=21,()->sayNumber(n,true));}if(botTurn)text(g,"Bot thinking…",width/2,cy+50,MUTED,w);}
            case 22->{text(g,"YOU "+playerLives+" guesses • BOT "+botLives,width/2,39,GOLD,w);int bw=Math.min(75,(w-16)/5),bh=Math.max(17,Math.min(33,(height-83)/4));for(int k=0;k<20;k++){int v=k+1;btn(g,String.valueOf(v),width/2-bw*5/2+k%5*bw,53+k/5*bh,bw-2,bh-2,CYAN,!ended&&!botTurn&&board[k]==0,()->guess(v,true));}}
            case 23->{text(g,"YOU "+playerScore+"   •   BOT "+botScore,width/2,41,GOLD,w);text(g,mathA+(mathOp==0?" + ":mathOp==1?" − ":" × ")+mathB+" = ?",width/2,cy-20,WHITE,w);int bw=(w-4)/2;for(int k=0;k<4;k++){int v=options[k];btn(g,String.valueOf(v),x+k%2*(bw+4),cy+k/2*26,bw,23,CYAN,!ended,()->mathChoose(v));}}
            case 25->{text(g,"SWIPES "+playerScore+"/5  •  LIVES "+playerLives,width/2,45,GOLD,w);int bx=x+10,bw=w-20,by=cy-10;rect(g,bx,by,bw,23,0xff294064);int z=bx+(int)(swipeTarget()*bw);rect(g,z-bw/10,by,bw/5,23,GREEN);rect(g,bx+(int)(swipePos()*bw)-2,by-5,4,33,WHITE);btn(g,"SWIPE NOW",x,cy+25,w,28,GOLD,!ended,this::swipe);}
            case 28->{int sz=Math.max(16,Math.min(35,(height-71)/5)),sx=width/2-5*sz/2,sy=39;for(int k=0;k<25;k++){int cell=k,xx=sx+k%5*sz,yy=sy+k/5*sz;boardCell(g,xx,yy,sz,k,0xff142950,()->star(cell),!ended&&stage==1);if((stage==0&&sequence.contains(k))||revealed.contains(k))text(g,"★",xx+sz/2,yy+sz/2-4,GOLD,sz-3);}btn(g,endless?"ENDLESS":"CLASSIC 5 ROUNDS",x,foot-19,w,16,CYAN,true,()->{endless=!endless;reset();});}
            case 58->{text(g,"SCORE "+playerScore,width/2,44,GOLD,w);int bw=Math.max(54,w/3-8),bh=Math.max(18,Math.min(40,(height-86)/3));for(int k=0;k<5;k++){int n=k,xx=width/2-bw/2,yy=cy-bh/2;if(k==1)yy-=bh+5;if(k==2){xx-=bw+6;yy-=bh/2;}if(k==3){xx+=bw+6;yy+=bh/2;}if(k==4){xx-=bw+6;yy+=bh/2;}btn(g,BOPS[k],xx,yy,bw,bh,new int[]{GOLD,CYAN,RED,GREEN,0xffd69bff}[k],!ended,()->bop(n));}int tw=(int)(w*Math.max(0,deadline-now)/(double)Math.max(560,2600-playerScore*95));rect(g,x,foot-8,w,4,BORDER);rect(g,x,foot-8,tw,4,GREEN);}
        }
        if(ended){rect(g,x,cy-14,w,29,0xe908122c);text(g,status,width/2,cy-4,won?GOLD:WHITE,w-8);}
        int half=(w-4)/2;btn(g,"BACK TO ARCADE",x,foot,half,20,BORDER,true,FortniteArcadeHub::open);btn(g,id==12?"SAVE":"RESTART",x+half+4,foot,half,20,GOLD,true,()->{if(id==12){saveCookie();status="Saved.";cue("good");}else{reset();cue("click");}});
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){if(e.button()==0)for(int i=areas.size()-1;i>=0;i--){var a=areas.get(i);if(QuickDuelUi.hit(e.x(),e.y(),a.x(),a.y(),a.w(),a.h())){if(a.enabled())a.action().run();return true;}}return super.mouseClicked(e,doubleClick);}
    @Override public void onClose(){saveCookie();FortniteArcadeHub.open();}
    @Override public boolean isPauseScreen(){return false;}
}
