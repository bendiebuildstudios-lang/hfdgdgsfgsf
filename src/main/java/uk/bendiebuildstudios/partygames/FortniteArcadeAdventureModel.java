package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Independent fixed-step simulations for the recovered Fortnite arcade rules. No world or inventory mutations. */
final class FortniteArcadeAdventureModel {
    private FortniteArcadeAdventureModel(){}
    static final int UP=0,DOWN=1,LEFT=2,RIGHT=3;
    static int opposite(int d){return d^1;}
    static int neighbor(int p,int d,int w,int h){
        int x=p%w,y=p/w;return switch(d){case UP->y>0?p-w:-1;case DOWN->y<h-1?p+w:-1;case LEFT->x>0?p-1:-1;default->x<w-1?p+1:-1;};
    }
    static int distance(int a,int b,int w){return Math.abs(a%w-b%w)+Math.abs(a/w-b/w);}
    static final class Pac {
        static final int W=19,H=15,N=W*H,SPAWN=12*W+9;
        final Random rng;final boolean[] walls=new boolean[N],pellets=new boolean[N],power=new boolean[N];
        final int[] ghosts=new int[3],ghostWait=new int[3],home={7*W+8,7*W+9,7*W+10};
        int player,dir=RIGHT,desired=RIGHT,score,lives=3,level=1,left,clock,fright,cherry=-1,ghostStep,grace=0;
        boolean playing,won,lost;
        String cue="";
        Pac(Random rng){this.rng=rng;setup();}
        static boolean wall(int r,int c,int level){
            if(r==0||r==14)return c!=9;if(c==0||c==18)return r!=7;
            return c==2&&r>=2&&r<=6||r==2&&c>=2&&c<=4||r==6&&c>=2&&c<=4||c==4&&r>=3&&r<=4
                ||c==6&&r>=3&&r<=7||r==3&&c>=6&&c<=7||r==5&&c>=6&&c<=7
                ||r==2&&c>=9&&c<=11||c==9&&r>=2&&r<=4||c==11&&r>=2&&r<=4
                ||(r==3||r==5)&&c>=12&&c<=14||(c==12||c==14)&&r>=3&&r<=5
                ||(c==15||c==16)&&r>=2&&r<=5||(r==2||r==4||r==5)&&c>=16&&c<=17
                ||r==6&&(c==8||c==10)||r==8&&c>=8&&c<=10||r==7&&(c==7||c==11)
                ||(c==9||c==10)&&r>=9&&r<=10||(c==8||c==10)&&r>=11&&r<=13
                ||(c==2||c==4)&&r>=10&&r<=11||r==13&&c>=1&&c<=5||c==6&&r>=11&&r<=13
                ||(c==14||c==17)&&r>=10&&r<=12||r==13&&c>=14&&c<=17||c==15&&r>=9&&r<=10
                ||level>=2&&r==9&&c>=3&&c<=4||level>=3&&r==9&&c>=12&&c<=13
                ||level>=4&&c==5&&r>=8&&r<=9||level>=5&&c==13&&r>=7&&r<=8;
        }
        int next(int p,int d){
            if(d==UP&&p==9)return 14*W+9;if(d==DOWN&&p==14*W+9)return 9;
            if(d==LEFT&&p==7*W)return 7*W+18;if(d==RIGHT&&p==7*W+18)return 7*W;
            int n=neighbor(p,d,W,H);return n<0||walls[n]?p:n;
        }
        int[] distances(int src){
            int[] out=new int[N],queue=new int[N];Arrays.fill(out,9999);out[src]=0;int head=0,tail=1;queue[0]=src;
            while(head<tail){int p=queue[head++];for(int d=0;d<4;d++){int n=next(p,d);if(out[n]>out[p]+1){out[n]=out[p]+1;queue[tail++]=n;}}}return out;
        }
        void setup(){
            for(int i=0;i<N;i++)walls[i]=wall(i/W,i%W,level);
            Arrays.fill(pellets,false);Arrays.fill(power,false);int[] reachable=distances(SPAWN);left=0;
            for(int i=0;i<N;i++)if(!walls[i]&&reachable[i]<9999&&i!=SPAWN&&!(i/W==7&&i%W>=8&&i%W<=10)){pellets[i]=true;left++;}
            for(int p:new int[]{W+1,W+17,12*W+1,12*W+17})if(pellets[p])power[p]=true;
            player=SPAWN;System.arraycopy(home,0,ghosts,0,3);Arrays.fill(ghostWait,14);dir=desired=RIGHT;clock=fright=grace=0;cherry=-1;playing=false;
        }
        void input(int d){if(d>=0&&d<4){desired=d;playing=true;}}
        void tick(){
            cue="";if(!playing||won||lost)return;clock++;if(fright>0)fright--;if(grace>0)grace--;
            for(int i=0;i<3;i++)if(ghostWait[i]>0)ghostWait[i]--;
            int previous=player;
            if(clock%3==0){
                if(next(player,desired)!=player)dir=desired;
                player=next(player,dir);
                if(player!=previous)cue=fright>0?"pac_power":"pac_move";
                if(pellets[player]){pellets[player]=false;left--;score+=10;
                    if(power[player]){power[player]=false;fright=150;score+=40;cue="pac_power";}}
                if(cherry==player){cherry=-1;score+=100;cue="pac_cherry";}
            }
            if(clock==100||clock%300==0){var candidates=new ArrayList<Integer>();int[] ds=distances(player);for(int i=0;i<N;i++)if(ds[i]>4&&ds[i]<9999&&!walls[i]&&i/W>0&&i/W<14)candidates.add(i);if(cherry<0&&!candidates.isEmpty())cherry=candidates.get(rng.nextInt(candidates.size()));}
            int[] old=ghosts.clone();if(clock%Math.max(3,7-level)==0){
                int[] ds=distances(player);
                for(int i=0;i<3;i++)if(ghostWait[i]==0){
                    int now=ghosts[i],best=now,bestValue=fright>0?-1:99999;
                    for(int d=0;d<4;d++){int n=next(now,d);if(n==now)continue;int value=ds[n]*10+rng.nextInt(10);
                        if(fright>0?value>bestValue:value<bestValue){best=n;bestValue=value;}}
                    ghosts[i]=best;
                }
            }
            for(int i=0;i<3;i++)if(ghostWait[i]==0&&(ghosts[i]==player||old[i]==player&&ghosts[i]==previous)){
                if(fright>0){score+=200;ghosts[i]=home[i];ghostWait[i]=45;cue="impact";}
                else if(grace==0){lives--;cue="bad";if(lives<=0){lost=true;return;}player=SPAWN;System.arraycopy(home,0,ghosts,0,3);Arrays.fill(ghostWait,20);grace=35;playing=false;break;}
            }
            if(left==0){if(level==5){won=true;cue="win";}else{level++;setup();cue="good";}}
        }
    }
    static final class Bomber {
        static final int W=15,H=11,N=W*H;
        static final int EMPTY=0,WALL=1,CRATE=2;
        record Bomb(int cell,int owner,int due){}
        record Flame(int cell,int owner,int until){}
        final Random rng;final int[] board=new int[N],pos={W+1,(H-2)*W+W-2},hp={3,3},safe={0,0};
        final List<Bomb> bombs=new ArrayList<>();final List<Flame> flames=new ArrayList<>();
        int clock,botLast;boolean won,lost;String cue="";
        Bomber(Random r){rng=r;for(int i=0;i<N;i++){int x=i%W,y=i/W;if(x==0||x==W-1||y==0||y==H-1||(x%2==0&&y%2==0))board[i]=WALL;else if(!(x<=2&&y<=2)&&!(x>=W-3&&y>=H-3)&&rng.nextInt(100)<42)board[i]=CRATE;}}
        boolean free(int cell){return cell>=0&&board[cell]==EMPTY&&bombs.stream().noneMatch(b->b.cell()==cell);}
        void place(int owner){if(bombs.stream().filter(b->b.owner()==owner).count()>=2||bombs.stream().anyMatch(b->b.cell()==pos[owner]))return;bombs.add(new Bomb(pos[owner],owner,clock+38));cue="click";}
        void explode(Bomb b){
            if(!bombs.remove(b))return;blast(b.cell(),b.owner());for(int d=0;d<4;d++){int p=b.cell();for(int n=0;n<3;n++){p=neighbor(p,d,W,H);if(p<0||board[p]==WALL)break;
                boolean crate=board[p]==CRATE;if(crate)board[p]=EMPTY;blast(p,b.owner());if(crate)break;}}
            cue="impact";
        }
        private void blast(int cell,int owner){flames.add(new Flame(cell,owner,clock+9));for(Bomb b:new ArrayList<>(bombs))if(b.cell()==cell)explode(b);}
        boolean enemyDanger(int cell,int owner){
            if(flames.stream().anyMatch(f->f.cell()==cell&&f.owner()!=owner))return true;
            for(Bomb b:bombs)if(b.owner()!=owner){if(b.cell()==cell)return true;
                for(int d=0;d<4;d++){int p=b.cell();for(int k=0;k<3;k++){p=neighbor(p,d,W,H);if(p<0||board[p]==WALL)break;if(p==cell)return true;if(board[p]==CRATE)break;}}}
            return false;
        }
        void tick(int dir,boolean shoot){
            cue="";if(won||lost)return;clock++;
            if(shoot)place(0);
            if(dir>=0&&clock%3==0){int n=neighbor(pos[0],dir,W,H);if(free(n))pos[0]=n;}
            if(clock%5==0){
                int best=pos[1],val=999;
                for(int d=0;d<4;d++){int n=neighbor(pos[1],d,W,H);if(!free(n))continue;int v=distance(n,pos[0],W)+(enemyDanger(n,1)?100:0)+rng.nextInt(4);if(v<val){val=v;best=n;}}
                boolean blocked=best==pos[1];if(!blocked)pos[1]=best;
                if(clock-botLast>35&&(distance(pos[1],pos[0],W)<6||blocked||rng.nextInt(5)==0)){place(1);botLast=clock;}
            }
            for(Bomb b:new ArrayList<>(bombs))if(b.due()<=clock)explode(b);
            flames.removeIf(f->f.until()<=clock);
            for(int i=0;i<2;i++){if(safe[i]>0)safe[i]--;int actor=i;
                if(safe[i]==0&&flames.stream().anyMatch(f->f.cell()==pos[actor]&&f.owner()!=actor)){
                    hp[i]--;safe[i]=30;pos[i]=i==0?W+1:(H-2)*W+W-2;cue=i==0?"bad":"good";
                }}
            if(hp[0]<=0){lost=true;cue="bad";}else if(hp[1]<=0){won=true;cue="win";}
        }
    }
    static final class Slither {
        static final int W=32,H=17,N=W*H;
        final Random rng;final List<ArrayDeque<Integer>> snakes=new ArrayList<>();
        final Set<Integer> food=new HashSet<>();final int[] dir={RIGHT,LEFT,RIGHT,RIGHT},wait=new int[4];
        int clock,score,best;boolean lost;String cue="";
        Slither(Random r){rng=r;for(int i=0;i<4;i++)snakes.add(new ArrayDeque<>());spawn(0,8*W+7,RIGHT,7);spawn(1,3*W+27,LEFT,5);spawn(2,13*W+20,RIGHT,9);spawn(3,4*W+14,RIGHT,13);fillFood();}
        private boolean occupied(int p){return snakes.stream().anyMatch(s->s.contains(p));}
        void spawn(int i,int cell,int heading,int length){var s=snakes.get(i);s.clear();int p=cell;
            for(int j=0;j<length&&p>=0;j++){s.addLast(p);p=neighbor(p,opposite(heading),W,H);}dir[i]=heading;wait[i]=0;}
        private void fillFood(){for(int i=0;i<200&&food.size()<64;i++){int p=rng.nextInt(N);if(!occupied(p))food.add(p);}}
        private void die(int i){var s=snakes.get(i);food.addAll(s);s.clear();if(i==0){lost=true;cue="bad";}else wait[i]=25;}
        private int bestBot(int i){var s=snakes.get(i);int p=s.peekFirst(),best=dir[i],bestScore=999;
            for(int d=0;d<4;d++){if(d==opposite(dir[i]))continue;int n=neighbor(p,d,W,H);if(n<0||s.contains(n))continue;
                int cost=5+rng.nextInt(7);for(int f:food)cost=Math.min(cost,distance(n,f,W));
                for(int j=0;j<4;j++)if(j!=i&&snakes.get(j).contains(n)&&snakes.get(j).size()>=s.size())cost+=100;
                if(cost<bestScore){bestScore=cost;best=d;}}return best;}
        private void move(int i){
            var s=snakes.get(i);if(s.isEmpty())return;int p=neighbor(s.peekFirst(),dir[i],W,H);if(p<0){die(i);return;}
            if(s.contains(p)&&p!=s.peekLast()){die(i);return;}
            for(int j=0;j<4;j++)if(j!=i&&snakes.get(j).contains(p)){
                if(s.size()>snakes.get(j).size()){int bonus=snakes.get(j).size();die(j);for(int k=0;k<Math.min(4,bonus);k++)s.addLast(s.peekLast());if(i==0){score+=bonus*10;cue="good";}}
                else{die(i);return;}
            }
            s.addFirst(p);if(food.remove(p)){if(i==0){score+=10;cue="good";}}else s.removeLast();
            if(i==0)best=Math.max(best,s.size());
        }
        void tick(int input){
            cue="";if(lost)return;clock++;if(input>=0&&input!=opposite(dir[0]))dir[0]=input;
            if(clock%4==0){move(0);if(lost)return;}
            if(clock%6==0)for(int i=1;i<4;i++){
                if(snakes.get(i).isEmpty()){if(--wait[i]<=0){for(int j=0;j<100;j++){int p=3*W+3+rng.nextInt(N-6*W-6);if(!occupied(p)){spawn(i,p,RIGHT,5);break;}}}continue;}
                dir[i]=bestBot(i);move(i);if(lost)return;
            }
            fillFood();
        }
    }
    static final class Agar {
        static final double W=32,H=18;
        static final class Blob {double x,y,mass,tx,ty;int wait;Blob(double x,double y,double m){this.x=x;this.y=y;mass=m;tx=x;ty=y;}}
        record Dot(double x,double y){}
        final Random rng;final Blob player=new Blob(16,9,24);final Blob[] bots={new Blob(4,3,18),new Blob(27,3,28),new Blob(5,14,40),new Blob(26,14,55),new Blob(29,9,72)};
        final List<Dot> food=new ArrayList<>();int clock;boolean lost;String cue="";
        Agar(Random r){rng=r;fill();}
        static double radius(Blob b){return Math.max(.27,Math.min(4.2,Math.sqrt(b.mass)*.13));}
        void fill(){while(food.size()<85)food.add(new Dot(.35+rng.nextDouble()*(W-.7),.35+rng.nextDouble()*(H-.7)));}
        void target(double x,double y){player.tx=Math.clamp(x,0,W);player.ty=Math.clamp(y,0,H);}
        private void move(Blob b){double dx=b.tx-b.x,dy=b.ty-b.y,d=Math.hypot(dx,dy),speed=.23/Math.max(1,Math.sqrt(b.mass/24)*.65);
            if(d>.001){double k=Math.min(speed,d)/d;b.x=Math.clamp(b.x+dx*k,radius(b),W-radius(b));b.y=Math.clamp(b.y+dy*k,radius(b),H-radius(b));}}
        private void eat(Blob b,boolean human){for(var it=food.iterator();it.hasNext();){var dot=it.next();if(Math.hypot(dot.x()-b.x,dot.y()-b.y)<radius(b)){it.remove();b.mass+=human?3:2;if(human)cue="good";}}}
        void tick(int direction){
            cue="";if(lost)return;clock++;
            if(direction>=0)target(player.x+(direction==LEFT?-2:direction==RIGHT?2:0),player.y+(direction==UP?-2:direction==DOWN?2:0));
            move(player);eat(player,true);
            for(Blob b:bots){
                if(b.mass<=0){if(--b.wait<=0){b.x=1+rng.nextDouble()*30;b.y=1+rng.nextDouble()*16;b.mass=14+rng.nextInt(35);b.tx=b.x;b.ty=b.y;}continue;}
                if(clock%10==0){
                    if(player.mass>b.mass*1.25&&Math.hypot(player.x-b.x,player.y-b.y)<5){b.tx=Math.clamp(b.x+(b.x-player.x)*2,0,W);b.ty=Math.clamp(b.y+(b.y-player.y)*2,0,H);}
                    else if(b.mass>player.mass*1.3&&Math.hypot(player.x-b.x,player.y-b.y)<8){b.tx=player.x;b.ty=player.y;}
                    else{Dot nearest=null;double dist=999;for(Dot f:food){double v=Math.hypot(f.x()-b.x,f.y()-b.y);if(v<dist){dist=v;nearest=f;}}if(nearest!=null){b.tx=nearest.x();b.ty=nearest.y();}}
                }
                move(b);eat(b,false);
                double dist=Math.hypot(b.x-player.x,b.y-player.y);
                if(player.mass>b.mass*1.2&&dist<radius(player)*.80){player.mass+=b.mass;b.mass=0;b.wait=60;cue="good";}
                else if(b.mass>player.mass*1.2&&dist<radius(b)*.80){lost=true;cue="bad";return;}
            }
            fill();
        }
    }
}
