package uk.bendiebuildstudios.partygames;

/** Room Rush: a floorless night track threading lit, distinct doorway frames.
 * Stable world stations are projected far-to-near; the note lanes stay empty. */
final class RideRoomRush2D {
    static final float SPACING=10f,SPEED=.0065f;
    private static final int[] FRAME={0xffae7d49,0xff35a3bb,0xffae6154,0xff7f63bd,0xff619e63,0xffab789c};
    private static final int[] LIGHT={0xffffdda1,0xff91ecf1,0xffffb495,0xffd6baff,0xffb0e8a3,0xffffdaed};
    private RideRoomRush2D(){}
    static float depth(long station,long time){return (float)(station*SPACING-Math.max(0,time)*SPEED);}
    static int room(long station){return Math.floorMod(station,6);}
    static double perspective(float z){double f=1-Math.max(0,Math.min(1,z/47.0));return .025+.975*f*f;}
    static void draw(RideScenery.Paint p,int w,int h,long time){
        if(w<=0||h<=0)return;
        int cx=w/2,hy=h*35/100,near=h*78/100;double max=Math.min(w*.45,h*.69);
        // Black-blue open sky, never an opaque road or a brown floor.
        rect(p,w,h,0,0,w,hy,0xff080d23);
        rect(p,w,h,0,hy,w,h-hy,0xff080d23);
        for(int i=0;i<5;i++)rect(p,w,h,0,i*hy/5,w,Math.max(1,(i+1)*hy/5-i*hy/5),blend(0xff131b3c,0xff080d23,i/4d));
        // Unmirrored distant stars above and below the rail; some shift gently
        // outward with approach. No big blocks or alternating tiled ground.
        for(int i=0;i<58;i++){
            int side=(i&1)==0?-1:1;
            double f=Math.floorMod(Math.max(0,time)+i*173L,8400L)/8400d;
            int x=cx+(int)(side*w*(.12+.35*f)*(.63+(i*37%19)*.022)),y=(int)(h*(i*53%97)/100.0);
            if(y>=hy)y=Math.min(h-1,hy+(int)((h-hy)*(.15+.85*f)*(i*19%13)/13.0));
            int r=Math.max(1,(i%8==0?2:1)+(int)(f*Math.min(w,h)/500));
            if(side<0)r=Math.min(r,cx-x);else x=Math.max(cx+1,x);
            if(r>0)rect(p,w,h,x,y,r,r,i%5==0?0xffa9bbff:i%3==0?0xffb9c7e7:0xffe4ebfb);
        }
        long first=(long)Math.floor(Math.max(0,time)*SPEED/SPACING)-1;
        for(long n=first+5;n>=first;n--){
            float z=depth(n,time);if(z<-.35f||z>46)continue;
            double k=perspective(z),scale=Math.max(1,Math.min(w*.065,h*.115)*(.12+1.13*k));
            int base=(int)Math.round(hy+(near-hy)*k),edge=(int)Math.ceil(max*(.055+1.02*k)),r=room(n);
            int thick=Math.max(1,(int)Math.round(scale*.28)),postHeight=Math.max(3,(int)Math.round(scale*4.9));
            int l=cx-edge-thick-2,rr=cx+edge+2,top=Math.min(hy-3-thick,base-postHeight);
            // A continuous lintel is only painted above the lane horizon. The
            // actual gap remains open, and the frame grows outward as it passes.
            rect(p,w,h,l,top,rr+thick-l,thick,FRAME[r]);
            rect(p,w,h,l,top,rr+thick-l,Math.max(1,thick/3),LIGHT[r]);
            for(int side:new int[]{-1,1}){
                int x=side<0?l:rr;
                rect(p,w,h,x,top,thick,Math.max(1,base-top),FRAME[r]);
                rect(p,w,h,side<0?x+thick-1:x,top,1,Math.max(1,base-top),LIGHT[r]);
                // Perspective side face beyond the frame, distinct left/right.
                int wing=Math.max(1,(int)Math.round(scale*.48));
                rect(p,w,h,side<0?x-wing:x+thick,top+thick,wing,Math.max(1,base-top-thick),blend(FRAME[r],0xff111125,.50));
                int anchor=cx+side*(edge+thick+2+Math.max(2,(int)(scale*.95)));
                motif(p,w,h,cx,edge,anchor,base,side,r,scale,n);
            }
        }
    }
    private static int blend(int a,int b,double f){return 0xff000000|((int)(((a>>>16)&255)*(1-f)+((b>>>16)&255)*f)<<16)|((int)(((a>>>8)&255)*(1-f)+((b>>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    private static void motif(RideScenery.Paint p,int w,int h,int cx,int edge,int x,int y,int side,int room,double s,long id){
        // Grounded perspective objects grow at the doorway base. The opposite
        // side gets a complementary prop within the same themed room.
        class Painter {
            void r(double a,double b,double ww,double hh,int col){
                int xx=x+(int)Math.round(a*s),yy=y-(int)Math.round((b+hh)*s),bw=Math.max(1,(int)Math.round(ww*s)),bh=Math.max(1,(int)Math.round(hh*s));
                int left=side>0?Math.max(xx,cx+edge+2):xx,right=side<0?Math.min(xx+bw,cx-edge-2):xx+bw;
                if(right>left)rect(p,w,h,left,yy,right-left,bh,col);
            }
        }
        Painter q=new Painter();int c=FRAME[room],lit=LIGHT[room];
        if(s<2.1){q.r(-.6,0,1.2,1.6,c);q.r(-.45,1.15,.9,.15,lit);return;}
        switch(room){
            case 0->{ // library: bookshelves and reading desk
                if(side<0){q.r(-.85,0,1.7,2.6,0xff66452f);for(int row=0;row<3;row++){q.r(-.74,.35+row*.73,1.48,.1,0xffbf945a);for(int j=0;j<4;j++)q.r(-.66+j*.32,.46+row*.73,.23,.40+(j%2)*.13,new int[]{0xffa34e52,0xff658b9e,0xff9d9653,0xff7b68a2}[(j+row)%4]);}}
                else{q.r(-.65,0,.18,1.03,0xff6c4730);q.r(.48,0,.18,1.03,0xff6c4730);q.r(-.82,1,1.6,.15,0xffbc8c4f);q.r(-.28,1.15,.62,.10,0xfff4d9a8);q.r(.4,1.15,.06,.48,0xffd49a52);q.r(.15,1.63,.55,.30,0xffffdc8e);}
            }
            case 1->{ // aquarium tank, coral plants
                if(side<0){q.r(-.82,.15,1.64,1.9,0xff2d657d);q.r(-.7,.28,1.4,1.64,0xff338eab);q.r(-.68,1.83,1.36,.09,0xff91dce7);for(int j=0;j<3;j++){q.r(-.48+j*.34,.65+(j%2)*.49,.29,.14,j%2==0?0xffffc06d:0xffa2c9ef);q.r(-.55+j*.34,.61+(j%2)*.49,.08,.21,0xffd7a16e);}}
                else{q.r(-.77,0,1.54,.24,0xff594e65);for(int j=0;j<3;j++){double xx=-.52+j*.39,hg=.8+j*.33;q.r(xx,.22,.12,hg,j%2==0?0xffec85a7:0xff83d2c9);q.r(xx-.14,.65+hg*.33,.38,.13,lit);}}
            }
            case 2->{ // workshop bench and machinery
                if(side<0){q.r(-.80,0,.18,1.07,0xff765042);q.r(.55,0,.18,1.07,0xff765042);q.r(-.86,1,1.72,.15,0xffd09a62);q.r(-.61,1.15,.33,.31,0xff7e8a97);q.r(.02,1.18,.52,.22,0xffc4c8cf);q.r(-.38,1.68,.76,.07,lit);}
                else{for(int j=0;j<3;j++){q.r(-.71+j*.11,j*.53,1.12,.49,0xff915d43);q.r(-.60+j*.11,j*.53+.09,.86,.08,0xffd6a477);}q.r(.38,1.65,.20,.43,0xffbbc4ce);}
            }
            case 3->{ // observatory telescope and star map
                if(side<0){q.r(-.08,0,.16,1.0,0xffa098bd);q.r(-.55,0,.37,.12,0xff8776af);q.r(.2,0,.37,.12,0xff8776af);q.r(-.57,1.05,1.14,.33,0xffd2b8e5);q.r(-.75,1.06,.24,.34,0xff8ba9db);q.r(.39,1.09,.25,.23,0xff6f609c);}
                else{q.r(-.74,.31,1.48,1.92,0xff56477c);q.r(-.61,.45,1.22,1.64,0xff26375d);for(int j=0;j<6;j++)q.r(-.49+(j*3%5)*.20,.64+(j*7%6)*.21,.075,.075,lit);}
            }
            case 4->{ // conservatory: tree and hanging plant pots
                if(side<0){q.r(-.48,0,.96,.35,0xffa86b50);q.r(-.08,.35,.16,1.47,0xff8a6345);q.r(-.75,1.34,1.49,.48,0xff418b62);q.r(-.53,1.81,1.04,.42,0xff77ae72);q.r(-.12,1.79,.35,.18,0xffed9eb2);}
                else{for(int j=0;j<3;j++){double xx=-.66+j*.49;q.r(xx,0,.40,.29,0xffae7552);q.r(xx+.17,.28,.08,.68+j*.23,0xff6bb27f);q.r(xx+.03,.66+j*.18,.37,.18,0xffa1d28d);q.r(xx+.09,.91+j*.21,.26,.19,lit);}}
            }
            default->{ // festival ballroom: column/banner and lantern stand
                if(side<0){q.r(-.65,0,.35,2.45,0xffe4b5bd);q.r(.35,0,.35,2.45,0xffe4b5bd);q.r(-.7,2.24,1.4,.21,lit);q.r(-.35,1.32,.7,.73,0xffb96896);q.r(-.14,1.55,.28,.25,0xfff2cfb7);}
                else{q.r(-.15,0,.30,1.6,0xffb48caa);q.r(-.56,1.59,1.12,.19,0xffd7ac99);q.r(-.46,1.78,.92,.43,0xffffdba7);q.r(-.32,2.21,.64,.14,lit);}
            }
        }
    }
    private static void rect(RideScenery.Paint p,int w,int h,int x,int y,int a,int b,int c){
        int xx=Math.max(0,x),yy=Math.max(0,y),r=Math.min(w,x+a),bottom=Math.min(h,y+b);
        if(r>xx&&bottom>yy)p.rect(xx,yy,r-xx,bottom-yy,c);
    }
}
