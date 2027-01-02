package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Tick-driven model for the four recovered Habbo-inspired rooms. All contestants are local. */
final class FortniteArcadeRoomGame {
    static final int COLS=12, ROWS=7, CELLS=COLS*ROWS, WALK_MS=120;
    enum Phase { LOBBY,GATE,PLACING,MUSIC,RACE,ROUND_END,HOST_ROLL,TURN,ROLLING,ITEM,CHOOSE,RESULT }
    record Seat(int cell,int group){}
    final int id,count;final Random rng;final boolean[] alive;final int[] cells,seated,goals,dice;final long[] ready;
    final List<Seat> seats=new ArrayList<>();int[] owner=new int[0];int shown,lobbyCount,round=1,turn=-1,hostRoll,roll,item,winner=-1;
    Phase phase;long due,nextWalk,nextBeat;String status="";String cue="";private int rolls;private boolean started;
    FortniteArcadeRoomGame(int id,long seed){if(id<67||id>70)throw new IllegalArgumentException("Room game id");this.id=id;rng=new Random(seed);count=id==68?16:12;alive=new boolean[count];Arrays.fill(alive,true);cells=new int[count];seated=new int[count];goals=new int[count];dice=new int[count];ready=new long[count];Arrays.fill(seated,-1);Arrays.fill(goals,-1);
        for(int i=0;i<count;i++)cells[i]=rng.nextInt(CELLS);
        phase=id==68?Phase.LOBBY:id==67?Phase.PLACING:Phase.HOST_ROLL;status="Ready to play";}
    static int cell(int x,int y){return Math.max(0,Math.min(COLS-1,x))+COLS*Math.max(0,Math.min(ROWS-1,y));}
    static int x(int c){return c%COLS;}static int y(int c){return c/COLS;}
    static int distance(int a,int b){return Math.abs(x(a)-x(b))+Math.abs(y(a)-y(b));}
    static int step(int from,int dest){int x=x(from),y=y(from);if(x!=x(dest))x+=Integer.signum(x(dest)-x);else y+=Integer.signum(y(dest)-y);return cell(x,y);}
    int aliveCount(){int n=0;for(boolean b:alive)if(b)n++;return n;}
    int freeSeats(){int n=0;for(int i=0;i<shown;i++)if(owner[i]<0)n++;return n;}
    boolean started(){return started;}boolean ended(){return phase==Phase.RESULT;}
    String takeCue(){String c=cue;cue="";return c;}
    private void cue(String c){cue=c;}
    private int rand(int min,int max){return min+rng.nextInt(max-min+1);}
    void start(long now){if(started)return;started=true;nextWalk=now;nextBeat=now;
        if(id==68){phase=Phase.LOBBY;lobbyCount=1;due=now+110;for(int i=0;i<count;i++)cells[i]=cell(1+i%10,i/10);status="WAITING ROOM  1 / 16";}
        else if(id==67)chairsRound(now);
        else {fixedSeats();if(id==69){round=0;hostCycle(now);}else{turn=-1;nextFridgeTurn(now);}}}
    private void fixedSeats(){seats.clear();for(int i=0;i<12;i++)seats.add(new Seat(cell(3+(i%3)*2,1+i/3),i));owner=new int[12];shown=12;for(int i=0;i<12;i++){owner[i]=i;seated[i]=i;cells[i]=seats.get(i).cell;}}
    private void chairsRound(long now){
        if(checkWinner())return;seats.clear();Arrays.fill(seated,-1);Arrays.fill(goals,-1);int wanted=aliveCount()-1;boolean[] used=new boolean[CELLS];
        int group=0;while(seats.size()<wanted){int c=rng.nextInt(CELLS);if(used[c])continue;used[c]=true;seats.add(new Seat(c,group));
            if(id==68&&seats.size()<wanted&&rng.nextBoolean()&&x(c)<COLS-1&&!used[c+1]){used[c+1]=true;seats.add(new Seat(c+1,group));}group++;}
        owner=new int[wanted];Arrays.fill(owner,-1);shown=0;phase=Phase.PLACING;due=now+100;status="ROUND "+round+" — HOST PLACING CHAIRS...";}
    private boolean checkWinner(){if(aliveCount()>1)return false;winner=-1;for(int i=0;i<count;i++)if(alive[i])winner=i;phase=Phase.RESULT;status=winner==0?"YOU ARE THE CHAMPION!":"BOT "+(winner+1)+" WINS — SPECTATOR RESULT";cue(winner==0?"win":"bad");return true;}
    private int freeSeatAt(int c){for(int i=0;i<shown;i++)if(owner[i]<0&&seats.get(i).cell==c)return i;return -1;}
    private int closestFree(int c){int best=-1,dist=999;for(int i=0;i<shown;i++)if(owner[i]<0){int d=distance(c,seats.get(i).cell);if(d<dist){best=i;dist=d;}}return best;}
    private int chooseBotSeat(){if(freeSeats()==0)return -1;int n=rng.nextInt(freeSeats());for(int i=0;i<shown;i++)if(owner[i]<0&&n--==0)return i;return -1;}
    private boolean sit(int who,int seat,long now){if(seat<0||seat>=shown||!alive[who]||seated[who]>=0||owner[seat]>=0)return false;owner[seat]=who;seated[who]=seat;cells[who]=seats.get(seat).cell;goals[who]=-1;if(who==0){status="SEAT CLAIMED — FIRST TO ARRIVE KEEPS IT!";cue("good");}
        if(freeSeats()==0){phase=Phase.ROUND_END;due=now+900;for(int i=0;i<count;i++)if(alive[i]&&seated[i]<0){alive[i]=false;status=i==0?"YOU ARE OUT — SPECTATING BOTS":"BOT "+(i+1)+" IS OUT";if(i==0)cue("bad");else cue("impact");break;}checkWinner();}return true;}
    private void chase(long stamp){
        List<Integer> order=new ArrayList<>();for(int i=0;i<count;i++)if(alive[i]&&seated[i]<0)order.add(i);Collections.shuffle(order,rng);
        for(int who:order){if(phase!=Phase.RACE)break;if(stamp<ready[who])continue;
            if(who>0&&(goals[who]<0||freeSeatAt(goals[who])<0)){int s=chooseBotSeat();if(s<0)continue;goals[who]=seats.get(s).cell;}
            if(goals[who]<0)continue;cells[who]=step(cells[who],goals[who]);if(cells[who]==goals[who]){int s=freeSeatAt(goals[who]);goals[who]=-1;sit(who,s,stamp);}}
    }
    void move(int dx,int dy){if(!started||!alive[0]||seated[0]>=0)return;if(id==67&&(phase==Phase.MUSIC||phase==Phase.RACE)||id==70&&phase==Phase.TURN&&turn==0)cells[0]=cell(x(cells[0])+dx,y(cells[0])+dy);}
    void clickCell(int c,long now){if(c<0||c>=CELLS||!alive[0])return;
        if(id==68&&phase==Phase.RACE&&seated[0]<0){goals[0]=c;ready[0]=Math.max(ready[0],now);}
        else if(id==70&&phase==Phase.CHOOSE&&turn==0){int target=-1;for(int i=1;i<count;i++)if(alive[i]&&cells[i]==c){target=i;break;}if(target>=0)kick(target,now);}}
    void action(long now){if(!started){start(now);return;}if(!alive[0]||ended())return;
        if(id==67&&phase==Phase.RACE&&seated[0]<0){int seat=closestFree(cells[0]);if(seat>=0&&distance(cells[0],seats.get(seat).cell)<=1)sit(0,seat,now);else status="MOVE BESIDE A FREE CHAIR THEN PRESS SPACE";}
        else if(id==69&&phase==Phase.TURN&&turn==0)startRoll(now);
        else if(id==70&&phase==Phase.TURN&&turn==0){if(x(cells[0])<=1&&y(cells[0])>=5)openFridge(now);else status="MOVE TO THE BOTTOM LEFT FRIDGE — THEN SPACE";}}
    private void beginRace(long now){phase=Phase.RACE;status=id==67?"MUSIC STOPPED — GET BESIDE A CHAIR, PRESS SPACE!":"GO! CLICK A SEAT — EVERYONE MOVES AT THE SAME SPEED";nextWalk=now+WALK_MS;Arrays.fill(goals,-1);for(int i=0;i<count;i++)ready[i]=now+(i==0?0:rand(id==67?280:180,850));cue("jump");}
    private void hostCycle(long now){round++;phase=Phase.HOST_ROLL;rolls=7;turn=-1;hostRoll=0;roll=0;Arrays.fill(dice,0);due=now+90;status="HOST IS ROLLING THE MASTER HOLODICE...";}
    private void nextDiceTurn(long now){if(checkWinner())return;int next=turn+1;while(next<count&&!alive[next])next++;if(next>=count){hostCycle(now);return;}turn=next;phase=Phase.TURN;roll=0;due=turn==0?Long.MAX_VALUE:now+rand(450,950);status=turn==0?"HOST ROLLED "+hostRoll+" — ROLL YOUR DIE; SAME NUMBER = OUT":"BOT "+(turn+1)+" IS ROLLING AGAINST "+hostRoll;}
    private void startRoll(long now){phase=Phase.ROLLING;rolls=6;roll=0;due=now+90;cue("click");}
    private void resolveRoll(long now){roll=rand(1,6);dice[turn]=roll;if(roll==hostRoll){eliminate(turn);status=turn==0?"YOU MATCHED "+roll+" — OUT! SPECTATING BOTS":"BOT "+(turn+1)+" MATCHED "+roll+" — OUT!";cue(turn==0?"bad":"impact");}else{status=(turn==0?"YOU ARE":"BOT "+(turn+1)+" IS")+" SAFE WITH "+roll;cue("good");}
        if(!checkWinner()){phase=Phase.ROUND_END;due=now+650;}}
    private void eliminate(int who){alive[who]=false;goals[who]=-1;int s=seated[who];if(s>=0&&s<owner.length)owner[s]=-1;seated[who]=-1;}
    private void returnChair(int who){int c=seats.get(who).cell;owner[who]=who;seated[who]=who;cells[who]=c;}
    private void nextFridgeTurn(long now){if(checkWinner())return;int next=turn;for(int i=0;i<count;i++){next++;if(next>=count){next=0;round++;}if(alive[next])break;}turn=next;item=0;phase=Phase.TURN;seated[turn]=-1;owner[turn]=-1;nextWalk=now+WALK_MS;status=turn==0?"YOUR TURN — WASD TO BOTTOM LEFT FRIDGE, SPACE TO OPEN":"BOT "+(turn+1)+" IS WALKING TO THE FRIDGE";}
    private void openFridge(long now){phase=Phase.ITEM;item=0;due=now+350;cue("click");}
    private void kick(int target,long now){if(target<0||target==turn||!alive[target])return;eliminate(target);returnChair(turn);status="ICE CREAM! "+(turn==0?"YOU":"BOT "+(turn+1))+" KICKED "+(target==0?"YOU":"BOT "+(target+1));cue(target==0?"bad":"impact");if(!checkWinner()){phase=Phase.ROUND_END;due=now+750;}}
    private void resolveItem(long now){item=rand(1,3);if(item==1){eliminate(turn);status=turn==0?"CARROT — YOU'RE OUT! SPECTATING BOTS":"CARROT — BOT "+(turn+1)+" IS OUT";cue(turn==0?"bad":"impact");}
        else if(item==3){returnChair(turn);status="SODA — "+(turn==0?"YOU ARE":"BOT "+(turn+1)+" IS")+" SAFE";cue("good");}
        else {phase=Phase.CHOOSE;status=turn==0?"ICE CREAM — CLICK A LIVING PLAYER TO KICK THEM":"BOT "+(turn+1)+" IS CHOOSING SOMEONE TO KICK";due=turn==0?Long.MAX_VALUE:now+550;return;}
        if(!checkWinner()){phase=Phase.ROUND_END;due=now+750;}}
    void tick(long now){
        if(!started||ended())return;
        if(id==67||id==68){
            if(phase==Phase.LOBBY&&now>=due){lobbyCount++;due=now+110;status="WAITING ROOM "+lobbyCount+" / 16";if(lobbyCount>=16){phase=Phase.GATE;due=now+720;nextWalk=now;status="16 / 16 — GATE OPEN! ENTERING THE GRID ROOM";}}
            else if(phase==Phase.GATE){if(now>=due)chairsRound(now);else if(now>=nextWalk){nextWalk=now+WALK_MS;for(int i=0;i<count;i++)cells[i]=step(cells[i],cell(1+i%10,4+i/10));}}
            else if(phase==Phase.PLACING&&now>=due){shown++;due=now+(id==67?100:90);cue("click");if(shown>=seats.size()){if(id==67){phase=Phase.MUSIC;due=now+rand(3500,4100);nextWalk=now;nextBeat=now;status="MUSIC PLAYING — MOVE WITH WASD!";}else beginRace(now);}}
            else if(phase==Phase.MUSIC){if(now>=due)beginRace(now);else{if(now>=nextBeat){nextBeat=now+450;cue("click");}if(now>=nextWalk){nextWalk=now+180;for(int i=1;i<count;i++)if(alive[i])cells[i]=cell(x(cells[i])+rand(-1,1),y(cells[i])+rand(-1,1));}}}
            else if(phase==Phase.RACE&&now>=nextWalk){nextWalk=now+WALK_MS;chase(now);}
            else if(phase==Phase.ROUND_END&&now>=due){round++;chairsRound(now);}
            return;
        }
        if(id==69&&now>=due){switch(phase){case HOST_ROLL->{hostRoll=rand(1,6);cue("click");due=now+90;if(--rolls<=0){turn=-1;nextDiceTurn(now);}}case TURN->startRoll(now);case ROLLING->{roll=rand(1,6);dice[turn]=roll;cue("click");due=now+90;if(--rolls<=0)resolveRoll(now);}case ROUND_END->nextDiceTurn(now);default->{}}}
        else if(id==70){if(phase==Phase.TURN&&turn>0&&now>=nextWalk){nextWalk=now+WALK_MS;cells[turn]=step(cells[turn],cell(0,6));if(cells[turn]==cell(0,6))openFridge(now);}
            else if(now>=due){switch(phase){case ITEM->resolveItem(now);case CHOOSE->{if(turn>0){List<Integer> targets=new ArrayList<>();for(int i=0;i<count;i++)if(alive[i]&&i!=turn)targets.add(i);if(!targets.isEmpty())kick(targets.get(rng.nextInt(targets.size())),now);}}case ROUND_END->nextFridgeTurn(now);default->{}}}}
    }
}
