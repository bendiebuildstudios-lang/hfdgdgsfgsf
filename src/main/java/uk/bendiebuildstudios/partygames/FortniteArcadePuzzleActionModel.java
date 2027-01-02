package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Shared pure logic for four distinct action puzzles. Coordinates use a fixed 340x148 board. */
final class FortniteArcadePuzzleActionModel {
    private FortniteArcadePuzzleActionModel(){}
    record Point(double x,double y){}
    static double dist(double x,double y,double a,double b){return Math.hypot(x-a,y-b);}
    static final class Marble {
        static final double W=340,H=148,SPACING=10.8;
        final Random random;final ArrayList<Integer> chain=new ArrayList<>();
        List<Point> path;double[] segment;double length,head,px,py,vx,vy;int shot,next,level=1,score,clock;
        boolean flying,won,lost;String cue="";
        Marble(Random r){random=r;setup();}
        void setup(){
            chain.clear();for(int i=0;i<14+level-1;i++)chain.add(random.nextInt(5));next=random.nextInt(5);
            path=switch((level-1)%4){
                case 0->List.of(new Point(0,22),new Point(44,22),new Point(76,48),new Point(118,48),new Point(150,22),new Point(235,22),new Point(290,56),new Point(300,104),new Point(266,126),new Point(212,126),new Point(184,103),new Point(132,103),new Point(92,126),new Point(40,126));
                case 1->List.of(new Point(340,26),new Point(286,26),new Point(245,52),new Point(180,52),new Point(144,23),new Point(75,23),new Point(35,48),new Point(35,106),new Point(75,125),new Point(132,125),new Point(172,100),new Point(245,100),new Point(306,126));
                case 2->List.of(new Point(0,125),new Point(40,125),new Point(80,95),new Point(80,36),new Point(130,20),new Point(225,20),new Point(288,45),new Point(288,100),new Point(240,124),new Point(185,110),new Point(145,80),new Point(115,80));
                default->List.of(new Point(340,120),new Point(285,120),new Point(252,80),new Point(280,40),new Point(230,18),new Point(150,18),new Point(95,42),new Point(45,42),new Point(25,90),new Point(63,130),new Point(145,130),new Point(188,96));
            };
            segment=new double[path.size()];length=0;for(int i=1;i<path.size();i++){length+=dist(path.get(i).x(),path.get(i).y(),path.get(i-1).x(),path.get(i-1).y());segment[i]=length;}
            head=SPACING*(chain.size()-1)+14;clock=0;flying=won=lost=false;
        }
        Point at(double d){
            d=Math.clamp(d,0,length);int i=1;while(i<segment.length-1&&segment[i]<d)i++;
            Point a=path.get(i-1),b=path.get(i);double t=(d-segment[i-1])/(segment[i]-segment[i-1]);return new Point(a.x()+(b.x()-a.x())*t,a.y()+(b.y()-a.y())*t);
        }
        Point ball(int i){return at(head-i*SPACING);}
        boolean shoot(double x,double y){
            if(flying||won||lost)return false;px=170;py=75;double d=dist(px,py,x,y);if(d<2)return false;vx=(x-px)/d*7;vy=(y-py)/d*7;shot=next;next=chain.isEmpty()?random.nextInt(5):chain.get(random.nextInt(chain.size()));flying=true;cue="click";return true;
        }
        int popAt(int index){
            int total=0;while(index>=0&&index<chain.size()){
                int c=chain.get(index),a=index,b=index;
                while(a>0&&chain.get(a-1)==c)a--;while(b+1<chain.size()&&chain.get(b+1)==c)b++;
                if(b-a+1<3)break;int n=b-a+1;chain.subList(a,b+1).clear();total+=n;
                if(a>0&&a<chain.size()&&chain.get(a-1).equals(chain.get(a)))index=a;else break;
            }
            if(total>0){score+=total*20;head=Math.max(0,head-total*SPACING*.7);cue="good";}
            return total;
        }
        void tick(){
            cue="";if(won||lost)return;clock++;head+=.28+level*.035;
            if(flying){
                for(int step=0;step<4&&flying;step++){
                    px+=vx/4;py+=vy/4;
                    int best=-1;double dd=8;
                    for(int i=0;i<chain.size();i++){if(head-i*SPACING<0)continue;Point a=ball(i);double d=dist(px,py,a.x(),a.y());if(d<dd){dd=d;best=i;}}
                    if(best>=0){Point a=ball(best);Point f=at(Math.min(length,head-best*SPACING+4));double dot=(px-a.x())*(f.x()-a.x())+(py-a.y())*(f.y()-a.y());
                        int index=dot>0?best:best+1;chain.add(index,shot);if(index==0)head+=SPACING;flying=false;popAt(index);}
                    else if(px< -8||px>W+8||py< -8||py>H+8)flying=false;
                }
            }
            if(chain.isEmpty()){won=true;cue="win";}else if(head>=length){lost=true;cue="bad";}
        }
        void nextLevel(){if(won){level++;setup();}}
    }
    static final class Peggle {
        static final double W=340,H=148;
        static final class Peg {double x,y;boolean orange;Peg(double x,double y,boolean o){this.x=x;this.y=y;orange=o;}}
        record Spark(double x,double y,int score,int until){}
        final Random random;final ArrayList<Peg> pegs=new ArrayList<>();final List<Spark> sparks=new ArrayList<>();
        int score,orange,balls=10,clock,level=1,flash,flight;double x,y,vx,vy,pot;boolean flying,won,lost;String cue="";
        Peggle(Random r){random=r;setup();}
        void setup(){
            pegs.clear();sparks.clear();balls=10;orange=0;clock=flash=flight=0;pot=170;flying=won=lost=false;
            var cells=new ArrayList<Point>();for(int row=0;row<7;row++)for(int col=0;col<12;col++)if((row*5+col*3+level)%4!=0)cells.add(new Point(25+col*26+(row%2)*5,31+row*14));
            Collections.shuffle(cells,random);for(int i=0;i<cells.size();i++){Point p=cells.get(i);boolean o=i<10;pegs.add(new Peg(p.x(),p.y(),o));if(o)orange++;}
        }
        boolean fire(double tx,double ty){
            if(flying||won||lost||balls<=0)return false;double dx=tx-170,dy=Math.max(12,ty-5),d=Math.hypot(dx,dy);
            x=170;y=5;vx=dx/d*3.2;vy=dy/d*3.2;balls--;flight=0;flying=true;cue="click";return true;
        }
        void tick(){
            cue="";clock++;pot=170+Math.sin(clock*.055)*126;if(flash>0)flash--;sparks.removeIf(s->s.until()<clock);
            if(!flying||won||lost)return;flight++;
            for(int step=0;step<5&&flying;step++){
                vy+=.035;x+=vx/5;y+=vy/5;
                if(x<3){x=3;vx=Math.abs(vx)*.9;}if(x>W-3){x=W-3;vx=-Math.abs(vx)*.9;}if(y<3){y=3;vy=Math.abs(vy);}
                for(var it=pegs.iterator();it.hasNext();){Peg p=it.next();double dx=x-p.x,dy=y-p.y,d=Math.hypot(dx,dy);
                    if(d<=7.2){it.remove();int earned=p.orange?10:1;score+=earned;if(p.orange)orange--;sparks.add(new Spark(p.x,p.y,earned,clock+18));cue="impact";
                        if(d<.001){dx=1;dy=-1;d=Math.sqrt(2);}double nx=dx/d,ny=dy/d,dot=vx*nx+vy*ny;
                        if(dot<0){vx-=1.80*dot*nx;vy-=1.80*dot*ny;}x=p.x+nx*7.3;y=p.y+ny*7.3;break;
                    }
                }
                if(y>H-5){flying=false;if(Math.abs(x-pot)<20){balls++;flash=18;score+=25;cue="good";}if(orange==0){won=true;cue="win";}else if(balls<=0){lost=true;cue="bad";}}
            }
            if(flight>200)vy=Math.max(1.2,vy);
        }
        void nextLevel(){if(won){level++;setup();}}
    }
    static final class Rope {
        final Random random;final double[] ax=new double[2],ay=new double[2],len=new double[2];
        final boolean[] attached={true,true},stars={true,true,true};final Point[] star=new Point[3];
        double x,y,prevX,prevY,mouthX;int level,score,clock;boolean won,lost;String cue="";
        Rope(Random r){random=r;level=r.nextInt(50)+1;setup();}
        void setup(){
            x=112+(level*31)%117;y=42+(level*17)%21;prevX=x;prevY=y;mouthX=x;
            ax[0]=Math.max(24,x-72-(level%4)*5);ax[1]=Math.min(316,x+72+(level%4)*5);ay[0]=10+(level*7)%12;ay[1]=10+(level*11)%12;
            for(int i=0;i<2;i++){len[i]=dist(x,y,ax[i],ay[i]);attached[i]=true;}
            for(int i=0;i<3;i++){star[i]=new Point(x+(i==0?0:i==1?(level%2==0?12:-12):0),72+i*19);stars[i]=true;}
            score=clock=0;won=lost=false;
        }
        boolean cut(int i){if(i<0||i>=2||!attached[i]||won||lost)return false;attached[i]=false;cue="click";return true;}
        boolean cutAt(double a,double b){
            int best=-1;double d=7;for(int i=0;i<2;i++)if(attached[i]){
                double dx=x-ax[i],dy=y-ay[i],n=dx*dx+dy*dy,t=Math.clamp(((a-ax[i])*dx+(b-ay[i])*dy)/Math.max(.001,n),0,1);
                double distance=dist(a,b,ax[i]+dx*t,ay[i]+dy*t);if(distance<d){d=distance;best=i;}
            }return cut(best);
        }
        void tick(){
            cue="";if(won||lost)return;clock++;
            for(int step=0;step<4;step++){
                double vx=(x-prevX)*.997,vy=(y-prevY)*.997;prevX=x;prevY=y;x+=vx;y+=vy+.035;
                for(int j=0;j<5;j++)for(int i=0;i<2;i++)if(attached[i]){
                    double dx=x-ax[i],dy=y-ay[i],d=Math.hypot(dx,dy);if(d>len[i]&&d>.001){x-=dx*(d-len[i])/d;y-=dy*(d-len[i])/d;}
                }
                for(int i=0;i<3;i++)if(stars[i]&&dist(x,y,star[i].x(),star[i].y())<10){stars[i]=false;score++;cue="good";}
                if(!attached[0]&&!attached[1]&&y>=127&&Math.abs(x-mouthX)<18){won=true;cue="win";return;}
                if(y>160||x< -20||x>360){lost=true;cue="bad";return;}
            }
        }
        void nextLevel(){level=level%50+1;setup();}
    }
    static final class Candy {
        static final int W=8,N=64;
        final Random random;final int[] colors=new int[N],special=new int[N];final boolean[] holes=new boolean[N];
        final Set<Integer> marked=new LinkedHashSet<>();
        int level=1,score,moves=25,selected=-1,theme,clock,flash,createAt=-1,createType;boolean won,lost;String cue="";
        Candy(Random r){random=r;setup();}
        void setup(){
            Arrays.fill(holes,false);Arrays.fill(special,0);Arrays.fill(colors,-1);marked.clear();score=0;moves=25;selected=-1;flash=0;won=lost=false;
            if(level%3==2)for(int i:new int[]{0,7,56,63,1,6,57,62})holes[i]=true;
            if(level%3==0)for(int i:new int[]{0,1,6,7,8,15,48,55,56,57,62,63})holes[i]=true;
            for(int i=0;i<N;i++)if(!holes[i]){int c;do{c=random.nextInt(6);}while(i%8>=2&&colors[i-1]==c&&colors[i-2]==c||i>=16&&colors[i-8]==c&&colors[i-16]==c);colors[i]=c;}
            ensureMove();
        }
        int target(){return 500+(level-1)*100;}
        private boolean adjacent(int a,int b){return a>=0&&b>=0&&a<N&&b<N&&Math.abs(a%8-b%8)+Math.abs(a/8-b/8)==1;}
        private void swap(int a,int b){int c=colors[a];colors[a]=colors[b];colors[b]=c;int d=special[a];special[a]=special[b];special[b]=d;}
        private Set<Integer> matches(){
            Set<Integer> out=new LinkedHashSet<>();
            for(int y=0;y<8;y++)for(int x=0;x<8;){int p=y*8+x,c=colors[p],e=x+1;while(e<8&&c>=0&&colors[y*8+e]==c)e++;if(c>=0&&e-x>=3)for(int j=x;j<e;j++)out.add(y*8+j);x=e;}
            for(int x=0;x<8;x++)for(int y=0;y<8;){int p=y*8+x,c=colors[p],e=y+1;while(e<8&&c>=0&&colors[e*8+x]==c)e++;if(c>=0&&e-y>=3)for(int j=y;j<e;j++)out.add(j*8+x);y=e;}
            return out;
        }
        private int run(int p,boolean horizontal){
            int c=colors[p],n=1;if(c<0)return 0;int dx=horizontal?1:0,dy=horizontal?0:1;
            for(int sign:new int[]{-1,1})for(int j=1;j<8;j++){int x=p%8+dx*j*sign,y=p/8+dy*j*sign;if(x<0||x>=8||y<0||y>=8||colors[y*8+x]!=c)break;n++;}return n;
        }
        private void blast(int p,Set<Integer> out){int type=special[p];if(type==0)return;special[p]=0;int x=p%8,y=p/8;
            for(int i=0;i<N;i++)if(!holes[i]&&(type==1&&i/8==y||type==2&&i%8==x||type==3&&(i/8==y||i%8==x)||type==4&&Math.abs(i%8-x)<=1&&Math.abs(i/8-y)<=1))out.add(i);
        }
        boolean click(int p){
            if(won||lost||flash>0||p<0||p>=N||holes[p])return false;
            if(selected<0){selected=p;return true;}if(selected==p){selected=-1;return true;}
            if(!adjacent(selected,p)){selected=p;return true;}
            int a=selected;selected=-1;swap(a,p);Set<Integer> found=matches();
            if(special[a]>0||special[p]>0){if(special[a]>0)found.add(a);if(special[p]>0)found.add(p);}
            if(found.isEmpty()){swap(a,p);cue="bad";return false;}
            moves--;createAt=-1;createType=0;
            for(int i:new int[]{p,a})if(found.contains(i)&&special[i]==0){int hr=run(i,true),vr=run(i,false);int kind=hr>=5||vr>=5?4:hr>=3&&vr>=3?3:hr>=4?1:vr>=4?2:0;if(kind>0){createAt=i;createType=kind;break;}}
            begin(found);return true;
        }
        private void begin(Set<Integer> found){
            marked.clear();marked.addAll(found);
            boolean more=true;while(more){more=false;for(int p:new ArrayList<>(marked))if(special[p]>0){int before=marked.size();blast(p,marked);more|=marked.size()>before;}}
            flash=5;cue="good";
        }
        void tick(){
            if(won||lost)return;
            if(flash<=0)return;
            if(--flash>0)return;
            score+=marked.size()*10;for(int i:marked)if(i!=createAt){colors[i]=-1;special[i]=0;}
            if(createAt>=0)special[createAt]=createType;createAt=-1;createType=0;
            marked.clear();
            for(int x=0;x<8;x++){
                var slots=new ArrayList<Integer>();for(int y=7;y>=0;y--)if(!holes[y*8+x])slots.add(y*8+x);
                int write=0;for(int p:slots)if(colors[p]>=0){int dest=slots.get(write++);colors[dest]=colors[p];special[dest]=special[p];if(dest!=p){colors[p]=-1;special[p]=0;}}
                for(int i=write;i<slots.size();i++){int dest=slots.get(i);colors[dest]=random.nextInt(6);special[dest]=0;}
            }
            var matches=matches();if(!matches.isEmpty()){begin(matches);return;}
            if(score>=target()){won=true;cue="win";}else if(moves<=0){lost=true;cue="bad";}else ensureMove();
        }
        private boolean legalMove(){
            for(int i=0;i<N;i++)if(!holes[i])for(int n:new int[]{i%8<7?i+1:-1,i+8<N?i+8:-1})if(n>=0&&!holes[n]){
                if(special[i]>0||special[n]>0)return true;swap(i,n);boolean found=!matches().isEmpty();swap(i,n);if(found)return true;
            }return false;
        }
        private void ensureMove(){
            if(legalMove())return;for(int tries=0;tries<100;tries++){
                Arrays.fill(colors,-1);Arrays.fill(special,0);
                for(int i=0;i<N;i++)if(!holes[i]){int c;do{c=random.nextInt(6);}while(i%8>=2&&colors[i-1]==c&&colors[i-2]==c||i>=16&&colors[i-8]==c&&colors[i-16]==c);colors[i]=c;}
                if(legalMove())return;
            }
            for(int i=0;i<N;i++)if(!holes[i]){special[i]=4;return;}
        }
        void nextLevel(){level++;setup();}
    }
}
