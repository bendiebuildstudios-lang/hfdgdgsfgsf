package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Original fixed-step 72-column side-scroller, based on recovered 15 stage layouts. */
final class FortniteArcadeMarioModel {
    static final int WIDTH=72,LEVELS=15;
    static final double FLOOR=6.2;
    static final int[][] GAPS={{12,13,35,50},{9,10,22,40,41,58},{7,8,18,19,31,45,46,61},{11,25,26,38,52,53,64},{14,28,44,57},{8,9,20,34,35,48,60},{6,17,18,29,42,43,55,66},{},{10,11,23,36,37,49,62},{7,15,16,30,45,46,59},{9,21,22,33,47,58,59},{5,6,18,32,33,44,56,67},{},{8,19,20,34,47,48,61},{6,14,15,27,39,40,52,63}};
    static final int[][] BROWN={{5,6,15,16,27,28,39,40,54,55,63},{4,13,14,24,25,36,37,48,49,60,61},{7,8,20,21,32,33,44,45,57,58,65},{6,17,18,29,30,41,42,52,53,64},{4,5,16,17,28,29,40,41,51,52,62,63}};
    static final int[][] MYST={{9,23,34,47,60},{8,19,31,46,59},{11,25,38,51,64},{10,22,35,49,62},{12,24,37,50,65}};
    static final int[][] ENEMIES={{14,30,44,63},{11,27,41,58},{16,34,48,66},{13,29,45,61},{18,32,47,64}};
    static final int[] ENTRY={-1,18,-1,-1,-1,24,-1,-1,-1,20,-1,-1,-1,26,-1};
    static final int[] EXIT={-1,43,-1,-1,-1,49,-1,-1,-1,46,-1,-1,-1,54,-1};
    static final int[] DECOR={43,-1,37,55,-1,-1,47,-1,54,-1,42,60,-1,-1,50};
    record Tile(int col,double top,double bottom,int type){}
    static final int BRICK=1,MYSTERY=2,USED=3,PIPE=4,GROUND=5;
    static final class Actor {double x,y,vx,vy;boolean ground,big;Actor(double x,double y){this.x=x;this.y=y;}double height(){return big?1.08:.72;}}
    static final class Enemy {double x,y,dir;boolean alive=true;Enemy(double x,double d){this.x=x;this.dir=d;y=FLOOR;}}
    static final class Item {double x,y,dx,vy;int type,rise=12;Item(double x,double y,int type,double dx){this.x=x;this.y=y;this.type=type;this.dx=dx;}}
    static final class Fire {double x,y;Fire(double x,double y){this.x=x;this.y=y;}}
    final Random random;final boolean partner;
    final Actor player=new Actor(1.5,FLOOR),friend=new Actor(.7,FLOOR);
    final ArrayList<Enemy> enemies=new ArrayList<>();final ArrayList<Item> items=new ArrayList<>();final ArrayList<Fire> fires=new ArrayList<>();
    final LinkedHashMap<Integer,Integer> blocks=new LinkedHashMap<>();final Set<Integer> coins=new HashSet<>(),undergroundCoins=new HashSet<>();
    int level=1,lives=3,score,clock,invulnerable,star,deathPause,levelPause,swimCooldown;
    boolean underground,castle,won,lost;double bossX=10,bossY=FLOOR,bossDir=-1,returnX,camera;
    String cue="",notice="";
    FortniteArcadeMarioModel(Random r,boolean withPartner){random=r;partner=withPartner;setup();}
    boolean underwater(){return !underground&&!castle&&(level==8||level==13);}
    boolean gap(int col){if(underground||castle)return false;for(int n:GAPS[level-1])if(n==col)return true;return false;}
    boolean pipe(int col){return !underground&&!castle&&(col==ENTRY[level-1]||col==DECOR[level-1]);}
    boolean piranhaVisible(int col){return pipe(col)&&(clock+col*7)%150>=111;} // hidden for most of its cycle
    int worldWidth(){return underground||castle?18:WIDTH;}
    void setup(){
        underground=castle=false;clock=deathPause=levelPause=swimCooldown=0;invulnerable=25;player.x=1.5;player.y=FLOOR;player.vx=player.vy=0;player.ground=true;
        friend.x=.65;friend.y=FLOOR;friend.vx=friend.vy=0;friend.ground=true;friend.big=false;
        blocks.clear();coins.clear();undergroundCoins.clear();items.clear();enemies.clear();fires.clear();camera=0;
        int group=(level-1)/3;for(int n:BROWN[group])blocks.put(n,BRICK);for(int n:MYST[group])blocks.put(n,MYSTERY);
        for(int x=3;x<69;x+=3)if(!gap(x))coins.add(x);for(int x:ENEMIES[group])enemies.add(new Enemy(x+.5,x%2==0?-1:1));
        notice=level==5?"REACH THE CASTLE":underwater()?"SPACE TO SWIM • AVOID FISH":ENTRY[level-1]>=0?"DOWN ON THE GREEN PIPE: BONUS ROOM":"REACH THE FLAG";
    }
    private List<Tile> near(Actor a){
        var tiles=new ArrayList<Tile>();int min=Math.max(0,(int)Math.floor(a.x-2)),max=Math.min(worldWidth()-1,(int)Math.ceil(a.x+2));
        for(int x=min;x<=max;x++){
            if(!gap(x))tiles.add(new Tile(x,FLOOR,9,GROUND));
            if(pipe(x))tiles.add(new Tile(x,4.3,FLOOR,PIPE));
            if(!underground&&!castle&&blocks.containsKey(x))tiles.add(new Tile(x,3.45,4.35,blocks.get(x)));
            if(underground&&(x==1||x==15))tiles.add(new Tile(x,4.45,FLOOR,PIPE));
            if(castle&&(x==4||x==5||x==13))tiles.add(new Tile(x,3.8,4.7,BRICK));
        }return tiles;
    }
    private boolean overlapX(double x,int col){return x+.27>col&&x-.27<col+1;}
    private boolean overlapY(Actor a,Tile t){return a.y>t.top()+.001&&a.y-a.height()<t.bottom()-.001;}
    void physics(Actor a,int dir,boolean jump,boolean isPlayer){
        double speed=underwater()?.13:.17;double goal=dir*speed;a.vx+=Math.clamp(goal-a.vx,-.055,.055);
        if(jump&&(a.ground||underwater()&&(!isPlayer||swimCooldown==0))){a.vy=underwater()?-.24:-.55;a.ground=false;if(isPlayer){cue="jump";swimCooldown=10;}}
        double oldX=a.x,oldY=a.y;
        a.x=Math.clamp(a.x+a.vx,.3,worldWidth()-.3);
        for(Tile t:near(a))if(t.type()!=GROUND&&overlapX(a.x,t.col())&&overlapY(a,t)){
            if(a.vx>0&&oldX+.27<=t.col()+.05)a.x=t.col()-.272;
            else if(a.vx<0&&oldX-.27>=t.col()+.95)a.x=t.col()+1.272;
            else a.x=oldX;a.vx=0;
        }
        a.vy=Math.clamp(a.vy+(underwater()?.028:.055),-.60,.68);double proposed=a.y+a.vy;
        a.ground=false;
        if(a.vy>=0){
            double best=Double.POSITIVE_INFINITY;for(Tile t:near(a))if(overlapX(a.x,t.col())&&oldY<=t.top()+.04&&proposed>=t.top())best=Math.min(best,t.top());
            if(best<Double.POSITIVE_INFINITY){proposed=best;a.vy=0;a.ground=true;}
        }else{
            double best=Double.NEGATIVE_INFINITY;Tile struck=null;double oldTop=oldY-a.height(),newTop=proposed-a.height();
            for(Tile t:near(a))if(t.type()!=GROUND&&overlapX(a.x,t.col())&&oldTop>=t.bottom()-.04&&newTop<=t.bottom()&&t.bottom()>best){best=t.bottom();struck=t;}
            if(struck!=null){proposed=best+a.height()+.001;a.vy=.04;if(isPlayer)hit(struck);}
        }
        a.y=Math.max(a.height()+.03,proposed);
    }
    private void hit(Tile t){
        if(underground||castle)return;
        int v=blocks.getOrDefault(t.col(),0);
        if(v==MYSTERY){blocks.put(t.col(),USED);int roll=random.nextInt(100),type=roll<80?1:roll<90?2:3;items.add(new Item(t.col()+.5,t.top(),type,player.vx>=0?.085:-.085));score+=5;cue="good";notice=type==1?"MUSHROOM!":type==2?"STAR!":"1-UP!";}
        else if(v==BRICK&&player.big){blocks.remove(t.col());score+=2;cue="impact";}
    }
    private void takeCoins(Actor a){
        Set<Integer> set=underground?undergroundCoins:coins;if(castle)return;
        int col=(int)Math.floor(a.x);if(set.contains(col)&&Math.abs(a.x-col-.5)<.50&&Math.abs(a.y-(FLOOR-1.1))<1.25){set.remove(col);score+=10;cue="good";}
    }
    private boolean intersect(Actor a,double x,double y,double w,double h){
        return Math.abs(a.x-x)<w+.27&&a.y>y-h+.02&&a.y-a.height()<y-.02;
    }
    void damage(boolean fatal){
        if(!fatal&&(invulnerable>0||star>0))return;
        if(!fatal&&player.big){player.big=false;invulnerable=48;notice="YOU SHRANK!";cue="bad";return;}
        lives--;player.big=false;star=0;cue="bad";notice="YOU DIED!";
        if(lives<=0){lost=true;return;}deathPause=22;
    }
    void beginBonus(){underground=true;returnX=EXIT[level-1]+.5;player.x=2;player.y=FLOOR;player.vy=player.vx=0;friend.x=1.25;friend.y=FLOOR;undergroundCoins.clear();for(int i=3;i<15;i++)undergroundCoins.add(i);notice="BONUS ROOM • REACH EXIT PIPE";}
    void exitBonus(){underground=false;player.x=returnX;player.y=FLOOR;player.vy=0;friend.x=returnX-1;friend.y=FLOOR;cue="good";notice="BACK ABOVE GROUND";}
    void beginCastle(){castle=true;player.x=1.5;player.y=FLOOR;player.vx=player.vy=0;friend.x=.6;friend.y=FLOOR;bossX=10;bossDir=-1;fires.clear();notice="CASTLE BOSS • REACH THE SWITCH";}
    private void finishLevel(){if(levelPause>0||won)return;score+=100;levelPause=25;cue="win";notice="LEVEL "+level+" COMPLETE!";}
    private void companion(){
        double target=player.x-1.25,d=target-friend.x;int dir=Math.abs(d)<.35?0:d>0?1:-1;
        int next=(int)Math.floor(friend.x+(dir>=0?.85:-.85));boolean jump=friend.ground&&(gap(next)||pipe(next)||Math.abs(player.y-friend.y)>1.2||blocks.containsKey(next)&&clock%15==0);
        physics(friend,dir,jump,false);
        if(friend.y>8.8||Math.abs(friend.x-player.x)>8){friend.x=Math.max(.35,player.x-1);friend.y=player.y;friend.vx=friend.vy=0;}
    }
    private void moveEnemies(double beforeY){
        for(Enemy e:enemies)if(e.alive){
            if(underwater()){e.x+=e.dir*.055;e.y=4.2+Math.sin(clock*.04+e.x)*1.0;if(e.x<1||e.x>70)e.dir=-e.dir;}
            else{double n=e.x+e.dir*.06;if(n<1||n>70||gap((int)n)||pipe((int)n))e.dir=-e.dir;e.x+=e.dir*.06;}
            boolean hit=intersect(player,e.x,e.y,.33,.60);
            if(hit){
                if(star>0||!underwater()&&player.vy>0&&beforeY<=e.y-.47){e.alive=false;player.vy=-.26;score+=25;cue="impact";}
                else damage(false);
            }
            if(partner&&intersect(friend,e.x,e.y,.33,.60)&&friend.vy>0&&friend.y<=e.y-.30){e.alive=false;friend.vy=-.25;score+=15;cue="good";}
        }
        if(!underwater())for(int col:new int[]{ENTRY[level-1],DECOR[level-1]})if(col>=0&&piranhaVisible(col)&&intersect(player,col+.5,4.30,.30,.72))damage(false);
    }
    private void moveItems(){
        for(var it=items.iterator();it.hasNext();){Item a=it.next();
            if(a.rise>0){a.y-=.065;a.rise--;}else{
                if(pipe((int)(a.x+a.dx)))a.dx=-a.dx;a.x+=a.dx;a.vy=Math.min(.4,a.vy+.035);a.y+=a.vy;
                int col=(int)a.x;if(!gap(col)&&a.y>FLOOR){a.y=FLOOR;a.vy=0;}
                if(blocks.containsKey(col)&&a.y>3.45&&a.y<3.8&&a.vy>0){a.y=3.45;a.vy=0;}
            }
            if(intersect(player,a.x,a.y,.28,.5)){
                if(a.type==1){player.big=true;notice="SUPER!";}else if(a.type==2){star=170;notice="STAR POWER!";}else{lives++;notice="1-UP!";}score+=50;cue="good";it.remove();
            }else if(a.y>9||a.x<0||a.x>=WIDTH)it.remove();
        }
    }
    private void moveBoss(){
        bossX+=bossDir*.055;if(bossX<7||bossX>13)bossDir=-bossDir;
        if(clock%48==0)fires.add(new Fire(bossX,5.1));
        for(var it=fires.iterator();it.hasNext();){Fire f=it.next();f.x-=.19;if(f.x<0){it.remove();continue;}if(intersect(player,f.x,f.y+.15,.18,.30)){damage(false);it.remove();}}
        if(intersect(player,bossX,bossY,.68,1.0))damage(false);
        if(player.x>15.1){notice="BRIDGE SWITCH! BOSS DEFEATED";finishLevel();}
    }
    void tick(int direction,boolean jump,boolean down){
        cue="";if(won||lost)return;
        if(deathPause>0){if(--deathPause==0)setup();return;}
        if(levelPause>0){if(--levelPause==0){if(level>=LEVELS){won=true;cue="win";}else{level++;setup();}}return;}
        clock++;if(invulnerable>0)invulnerable--;if(star>0)star--;if(swimCooldown>0)swimCooldown--;
        double beforeY=player.y;
        physics(player,direction,jump,true);if(partner)companion();
        if(player.y>8.8){damage(true);return;}
        if(!castle)takeCoins(player);
        if(castle){moveBoss();return;}
        if(underground){if(player.x>14.5&&down)exitBonus();return;}
        moveEnemies(beforeY);moveItems();
        if(deathPause>0||lost)return;
        int entry=ENTRY[level-1];if(down&&entry>=0&&Math.abs(player.x-entry-.5)<.66&&Math.abs(player.y-4.3)<.12){beginBonus();return;}
        if(player.x>70.5){if(level==5)beginCastle();else finishLevel();}
        camera=Math.clamp(player.x-8,0,WIDTH-18);
    }
}
