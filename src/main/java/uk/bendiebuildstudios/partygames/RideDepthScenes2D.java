package uk.bendiebuildstudios.partygames;

/** Ground-level pixel scenery for Mineshaft and Nether. Perspective floor, walls,
 * supports and props share the same depth projection. No gameplay or note changes. */
final class RideDepthScenes2D {
    private RideDepthScenes2D(){}
    static boolean supports(String id){return id.equals("MINESHAFT")||id.equals("NETHER");}
    static void draw(String id,RideScenery.Paint target,int w,int h,long time){
        if(w<12||h<12)return;
        new Scene(target,w,h,time,id.equals("NETHER")).draw();
    }
    private static final class Scene {
        final RideScenery.Paint p;final int w,h,cx,hy;final double d;final boolean nether;final long time;
        Scene(RideScenery.Paint p,int w,int h,long t,boolean nether){this.p=p;this.w=w;this.h=h;cx=w/2;hy=h*35/100;d=Math.max(0,t)*.0065;time=t;this.nether=nether;}
        void r(int x,int y,int a,int b,int color){int l=Math.max(0,x),t=Math.max(0,y),rr=Math.min(w,x+a),bb=Math.min(h,y+b);if(rr>l&&bb>t)p.rect(l,t,rr-l,bb-t,color);}
        double q(double z){return 1/(1+z*.20);}
        int floor(double q){return hy+(int)((h-hy)*q*1.02);}
        int edge(double q){return (int)(w*(.016+.28*q));}
        int unit(double q){return Math.max(1,(int)(h*.055*q));}
        int shoulder(int side,double q,double offset){return cx+side*(edge(q)+(int)(h*offset*q));}
        int shade(int c,double q){double f=.48+.52*Math.min(1,q);return 0xff000000|((int)(((c>>16)&255)*f)<<16)|((int)(((c>>8)&255)*f)<<8)|(int)((c&255)*f);}
        void draw(){
            r(0,0,w,hy,nether?0xff351319:0xff2c292a);
            r(0,hy,w,h-hy,nether?0xff58282d:0xff51473d);
            // Continuous perspective slices: road, shoulders, inner walls, cavern.
            int slices=40;
            for(int i=0;i<slices;i++){
                double a=i/(double)slices,b=(i+1)/(double)slices;
                int y=floor(a),y2=Math.min(h,floor(b)+1),span=edge(b);
                int stone=nether?0xff58303a:0xff5d5752;
                for(int side:new int[]{-1,1}){
                    int outer=span+(int)(h*.28*b),l=side<0?0:cx+outer,rr=side<0?cx-outer:w;
                    r(l,y,rr-l,y2-y,shade(stone,.42+b*.58));
                    int inner=side<0?cx-outer:cx+span,innerR=side<0?cx-span:cx+outer;
                    r(inner,y,innerR-inner,y2-y,shade(nether?0xffa54826:0xff665648,.56+b*.44));
                    if(nether){
                        int lavaL=side<0?cx-outer:cx+span+(int)(h*.085*b),lavaR=side<0?cx-span-(int)(h*.085*b):cx+outer;
                        r(lavaL,y,lavaR-lavaL,y2-y,shade(0xffe85d19,.67+b*.33));
                        int phase=(int)Math.floor(d*.55+i*1.37+side*3);
                        for(int j=0;j<2;j++){int tx=lavaL+Math.floorMod(phase*13+j*37,Math.max(1,lavaR-lavaL));r(tx,y,Math.min(lavaR-tx,Math.max(1,(int)(h*.075*b))),Math.max(1,(y2-y)/2),0xffffa329);}
                    }
                }
                r(cx-span,y,2*span,y2-y,shade(nether?0xff382b31:0xff53463c,.70+b*.30));
                // Shoulder curb, not a floating bridge.
                int k=Math.max(1,(int)(h*.013*b));
                r(cx-span-k,y,k,y2-y,shade(nether?0xff82423d:0xff94714a,b));
                r(cx+span,y,k,y2-y,shade(nether?0xff82423d:0xff94714a,b));
            }
            // Walls above horizon are voxel-cut and recede to the same vanishing point.
            for(int i=0;i<20;i++){
                double q=(i+1)/20.0;int outside=edge(q)+(int)(h*.28*q),top=hy-(int)(hy*q*1.06);
                int color=shade(nether?0xff70303a:0xff655d55,.5+q*.5);
                int n=Math.max(1,h/90);int y=top;
                r(0,y,Math.max(0,cx-outside),n,color);r(cx+outside,y,w-cx-outside,n,color);
            }
            int first=(int)Math.floor(d/6)-1;
            // Stable world-space stations, far to near. Feet always lie on floor(q).
            for(int j=13;j>=0;j--){
                int id=first+j;double z=id*6-d;if(z< -3.8||z>72)continue;
                double q=q(z);int u=unit(q),y=floor(q);
                if(nether)netherStation(id,q,u,y);else mineStation(id,q,u,y);
            }
        }
        void tile(int x,int y,int a,int b,int c,int light,int dark,int seed){
            if(a<1||b<1)return; r(x,y,a,b,c);int k=Math.max(1,Math.min(a,b)/7);
            r(x,y,a,k,light);r(x,y,k,b,light);r(x+a-k,y,k,b,dark);r(x,y+b-k,a,k,dark);
            if(a>5&&b>5)for(int i=0;i<3;i++){int xx=x+k+Math.floorMod(seed*31+i*17,Math.max(1,a-2*k)),yy=y+k+Math.floorMod(seed*19+i*11,Math.max(1,b-2*k));r(xx,yy,Math.min(k*2,x+a-xx),Math.min(k,y+b-yy),i%2==0?light:dark);}
        }
        void log(int x,int y,int a,int b,double q,int seed){
            tile(x,y,a,b,shade(0xff84552e,q),shade(0xffbb8850,q),shade(0xff49301e,q),seed);
            if(a>3)for(int j=1;j<=2;j++)r(x+j*a/3,y+1,Math.max(1,a/10),Math.max(1,b-2),shade(j==1?0xff694223:0xffbc8750,q));
        }
        void mineStation(int id,double q,int u,int y){
            int a=shoulder(-1,q,.09),b=shoulder(1,q,.09),top=y-15*u;
            // Load-bearing cross beam and posts, with visible joinery and grain.
            log(a-u,top,2*u,15*u,q,id);log(b-u,top,2*u,15*u,q,id+1);
            if(top+u<hy)log(a-u,top,b-a+2*u,u,q,id+4);
            r(a-u,top+u,2*u,Math.max(1,u/3),shade(0xffd1a66a,q));r(b-u,top+u,2*u,Math.max(1,u/3),shade(0xffd1a66a,q));
            for(int side:new int[]{-1,1}){
                int x=shoulder(side,q,.23),k=Math.max(1,u/3),v=Math.floorMod(id*3+(side>0?2:0),7);
                // Ore seams built into rough stone, not free-floating.
                for(int row=0;row<2;row++)for(int col=0;col<2;col++){
                    int xx=x-u+col*u,yy=y-(row+1)*u;
                    tile(xx,yy,u,u,shade(0xff77716d,q),shade(0xff938b82,q),shade(0xff4d4845,q),id+col+row);
                    if((id+row+col)%3!=0){int ore=v%3==0?0xffcab093:v%3==1?0xff2e2d30:0xff62aca7;r(xx+k,yy+k,k,k,shade(ore,q));r(xx+u-k,yy+u-k,k,k,shade(ore,q));}
                }
                if(v==0||v==4){
                    // Cage and glowing core, spider with separated legs.
                    int xx=x-u,yy=y-3*u; r(xx,yy,2*u,2*u,shade(0xff252329,q));
                    r(xx+k,yy+k,2*u-2*k,2*u-2*k,shade(0xffa4482b,q));
                    for(int j=0;j<4;j++)r(xx+j*2*u/4,yy,k,2*u,shade(0xff525158,q));
                    r(xx,yy,2*u,k,shade(0xff777578,q));r(xx,yy+2*u-k,2*u,k,shade(0xff777578,q));
                    r(x-u,y-u,2*u,u,0xff242026);r(x-u/2,y-u-k,u,k,0xff403139);
                    for(int j=0;j<4;j++){int yy2=y-u+j*Math.max(1,u/4);r(x-2*u,yy2,u,k,0xff242026);r(x+u,yy2,u,k,0xff242026);}
                    r(x-k,y-u, k,k,0xffe7423d);r(x+k,y-u,k,k,0xffe7423d);
                }else if(v==1||v==5){
                    // Cart and storage barrel, small disused rail on stone shoulder.
                    r(x-2*u,y-k,4*u,k,shade(0xffa49ca0,q));
                    tile(x-u,y-2*u,2*u,u,shade(0xff787d82,q),shade(0xffb1b4b4,q),shade(0xff353a40,q),id);
                    r(x-u,y-u,u/2+1,k,0xff26282b);r(x+u/2,y-u,u/2+1,k,0xff26282b);
                }else{
                    // Explicit web strands hanging from side support.
                    int wx=x,wy=y-4*u;
                    for(int j=-2;j<=2;j++){r(wx+j*u/2,wy,Math.max(1,k/2),2*u,shade(0xffaaa8a3,q));r(wx-u,wy+(j+2)*u/2,2*u,Math.max(1,k/2),shade(0xffaaa8a3,q));}
                }
            }
            int side=(id&1)==0?-1:1,x=shoulder(side,q,.095),k=Math.max(1,u/3);
            r(x-k/2,top+u,k,u,shade(0xff4d3e31,q));
            tile(x-u/2,top+2*u,u,2*u,shade(0xffffbc58,q),shade(0xffffe397,q),shade(0xff795537,q),id);
        }
        void netherStation(int id,double q,int u,int y){
            for(int side:new int[]{-1,1}){
                int x=shoulder(side,q,.25),kind=Math.floorMod(id*3+(side>0?2:0),8),k=Math.max(1,u/3);
                // Bedrock-like shore, rough pixel netherrack bank, lava never interrupted.
                for(int n=0;n<3;n++){
                    int hh=u*(1+Math.floorMod(id+n+side,3));
                    for(int j=0;j<hh/u;j++)tile(x+(n-1)*u,y-(j+1)*u,u,u,shade(0xff853a3d,q),shade(0xffb95a52,q),shade(0xff50272e,q),id+n+j);
                }
                if(kind==0||kind==4||kind==7){
                    // Fortress buttress and brick bridge parapet.
                    int xx=x-side*u,high=5*u;
                    for(int j=0;j<5;j++){tile(xx-u,y-(j+1)*u,2*u,u,shade(0xff493039,q),shade(0xff67434a,q),shade(0xff251d26,q),id+j);
                        r(xx-u+Math.floorMod(j,2)*u,y-(j+1)*u,k,u,shade(0xff241c23,q));}
                    r(xx-2*u,y-high-k,4*u,k,shade(0xff67434a,q));for(int j=-1;j<=1;j++)r(xx+j*u,y-high-u,k,u,shade(0xff493039,q));
                }else if(kind==1||kind==5){
                    // Basalt columns, height staggered like stepped volcanic banks.
                    for(int j=-1;j<=1;j++){
                        int hh=(3+Math.floorMod(id+j,4))*u;tile(x+j*u,y-hh,u,hh,shade(0xff49454c,q),shade(0xff77717a,q),shade(0xff24252b,q),id+j);
                        r(x+j*u+k/2,y-hh+u,k,hh-u,shade(0xff2a292f,q));}
                    tile(x-u,y-u,u,u,shade(0xff702d20,q),shade(0xffe16b26,q),shade(0xff311e20,q),id);
                }else if(kind==2||kind==6){
                    boolean warped=(id&1)==0;int stem=warped?0xff287d79:0xff7b354e,cap=warped?0xff239c91:0xffa93442;
                    tile(x-k,y-5*u,2*k,5*u,shade(stem,q),shade(warped?0xff65ae9e:0xffa75567,q),shade(0xff472c43,q),id);
                    for(int j=-2;j<=2;j++){int top=y-(6-Math.abs(j)%2)*u;tile(x+j*u,top,u,2*u,shade(cap,q),shade(warped?0xff56c0ab:0xffd96758,q),shade(stem,q),id+j);}
                    tile(x,y-4*u,u,u,shade(0xffe99e4b,q),shade(0xffffd687,q),shade(0xff9a5c3a,q),id);
                }else{
                    // Lavafall descends along rocky ledge and feeds continuous river.
                    int xx=x+side*u;int top=y-7*u;
                    tile(xx-u,top-2*u,3*u,2*u,shade(0xff753239,q),shade(0xffa94e46,q),shade(0xff4d222c,q),id);
                    r(xx,top,u,7*u,shade(0xffe94c18,q));r(xx+k,top,k,7*u,0xffffa62a);
                    for(int j=0;j<6;j++)r(xx,top+Math.floorMod(j*u+(int)(time/80),7*u),k,k,0xffffdd60);
                    for(int j=0;j<3;j++)tile(xx-side*(j+1)*u,top-u,u,u,shade(0xfff3b04c,q),shade(0xffffe39a,q),shade(0xffb76a24,q),id+j);
                }
            }
        }
    }
}
