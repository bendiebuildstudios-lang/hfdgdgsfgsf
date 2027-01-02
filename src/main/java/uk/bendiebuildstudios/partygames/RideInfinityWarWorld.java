package uk.bendiebuildstudios.partygames;

/** Six actual environment sets for the Infinity War journey. Only virtual art:
 * city, forge-space, ruined Titan, Wakanda jungle, battlefield, cosmic finale. */
final class RideInfinityWarWorld {
    private RideInfinityWarWorld(){}
    private static final float REAR=-19,FAR=47,HALF=15,GROUND=-1.70f,SPACE=14,SPEED=.0064f;
    private static final int[] SIDES={-1,1};
    private static final int[][] PALETTE={
        {0xff263853,0xff7187a3,0xff545b69,0xff424d60,0xffdceaff},
        {0xff111329,0xff4a354e,0xff4c4148,0xff57535d,0xffffba65},
        {0xff704b61,0xffd6815e,0xff985f4e,0xff6e514c,0xffffba7b},
        {0xff447d87,0xffa4cab0,0xff537943,0xff355f44,0xff98e1ca},
        {0xff433a58,0xff786879,0xff5e6b48,0xff594b53,0xffd2a777},
        {0xff1a1534,0xff493558,0xff584c66,0xff675376,0xffffda8a}
    };
    static int accent(int chapter){return PALETTE[chapter][4];}
    static float worldZ(long station,long time){return (float)(station*SPACE-Math.max(0,time)*SPEED);}
    private static int mix(int a,int b,double f){f=Math.max(0,Math.min(1,f));return 0xff000000|((int)(((a>>>16)&255)*(1-f)+((b>>>16)&255)*f)<<16)|((int)(((a>>>8)&255)*(1-f)+((b>>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    private static void box(RideScenery3D.Boxes p,float x,float y,float z,float w,float h,float d,int c){p.add(x-w/2,y,z-d/2,w,h,d,c);}
    private static void starRing(RideScenery3D.Boxes p,float x,float y,float z,float radius,int col,int count){
        for(int i=0;i<count;i++){double a=i*Math.PI*2/count;box(p,x+radius*(float)Math.cos(a),y+radius*(float)Math.sin(a),z,.41f,.36f,.20f,col);}
    }
    private static void city(RideScenery3D.Boxes p,float x,float z,int v,int side){
        float w=2.9f+(v%2)*.7f,h=5.4f+(v%4)*1.15f,d=4.3f;
        int c=0xff405162,trim=0xff8595a7;
        box(p,x,GROUND,z,w,h,d,c);
        box(p,x,GROUND+h,z,w+.18f,.22f,d+.18f,trim);
        box(p,x,GROUND+h+.22f,z,w*.50f,.88f,d*.48f,0xff536778);
        if(v%2==0)box(p,x,GROUND+h+1.1f,z,.12f,1.4f,.12f,trim);
        // Inward windows on the actual lane-facing facade plus front doors.
        float face=x-side*(w/2+.03f);
        for(int row=0;row<4;row++)for(int col=-1;col<=1;col++)box(p,face,GROUND+1.10f+row*(h-1.5f)/4,z+col*1.11f,.055f,.47f,.46f,(v+row+col)%3==0?0xffc8d6dd:0xff779fbb);
        box(p,face,GROUND+.10f,z,.07f,1.1f,1.04f,0xff26384b);
        box(p,x,GROUND+.26f,z-d*.5f-.04f,w*.62f,.21f,.07f,0xffb6c2cb);
    }
    private static void forge(RideScenery3D.Boxes p,float x,float z,int v,int side){
        int metal=0xff574e61,copper=0xff9e6a55,heat=0xffffb36b;
        box(p,x,GROUND,z,4.20f,.34f,4.8f,metal);
        box(p,x,GROUND+.34f,z,1.75f,1.05f,2.3f,copper);
        for(int j=-1;j<=1;j++)box(p,x+j*1.2f,GROUND+.34f,z,.34f,4.2f+(j==0?.5f:0),.40f,metal);
        box(p,x,GROUND+4.35f,z,3.4f,.36f,.55f,copper);
        starRing(p,x,GROUND+3.05f,z-.65f,1.54f,heat,10);
        box(p,x,GROUND+1.50f,z-.50f,.95f,1.2f,.85f,0xffe39350);
        box(p,x-side*.8f,GROUND+.38f,z-2.5f,.65f,.15f,3.8f,0xffcf713c);
    }
    private static void titan(RideScenery3D.Boxes p,float x,float z,int v,int side){
        int rock=0xff86594d,light=0xffbc805c;
        for(int k=0;k<4;k++){float y=GROUND+k*.79f,w=4.8f-k*.8f;
            box(p,x+side*k*.32f,y,z+k*.2f,w,.80f,5.0f-k*.62f,k%2==0?rock:0xff9d6453);}
        box(p,x-side*1.03f,GROUND+.35f,z-1.6f,.64f,3.45f,.77f,0xffad8873);
        box(p,x+side*1.16f,GROUND+.38f,z-1.45f,.64f,2.85f,.77f,0xffad8873);
        box(p,x-side*.31f,GROUND+3.46f,z-1.55f,2.0f,.26f,.66f,light);
        for(int i=0;i<3;i++)box(p,x+side*(i-1)*1.12f,GROUND+.18f,z+2.8f,.8f,.27f+(i%2)*.32f,.92f,0xff6b4b45);
    }
    private static void jungle(RideScenery3D.Boxes p,float x,float z,int v,int side){
        int wood=0xff70523c;
        for(int j=0;j<2;j++){
            float xx=x+side*(j-.5f)*1.8f,zz=z+(j-.5f)*2.6f,h=3.5f+(v+j)%3*.60f;
            box(p,xx,GROUND,zz,.44f,h,.47f,wood);
            box(p,xx,GROUND+h-.55f,zz,2.5f,.75f,2.1f,0xff356b47);
            box(p,xx+side*.25f,GROUND+h+.19f,zz,1.9f,.58f,2.0f,0xff55955a);
            box(p,xx,GROUND+h+.70f,zz,1.13f,.37f,1.22f,0xff8bb56b);
        }
        for(int j=0;j<3;j++)box(p,x+side*(j-1)*.78f,GROUND+.06f,z-2.7f,1.02f,.44f+(j%2)*.25f,1.3f,0xff497e47);
        if(v%2==0){
            box(p,x,GROUND,z+2.5f,3.5f,.45f,2.2f,0xff435f5e);
            box(p,x,GROUND+.45f,z+2.5f,2.7f,.67f,1.75f,0xff557578);
            box(p,x,GROUND+1.12f,z+2.5f,1.85f,.46f,1.32f,0xff729796);
            box(p,x,GROUND+1.58f,z+2.5f,.22f,1.0f,.22f,0xff79ddd4);
        }
    }
    private static void battle(RideScenery3D.Boxes p,float x,float z,int v,int side){
        int dark=0xff4e4b48,edge=0xff80634e;
        // Scorched ground banks and broken silhouettes, not city structures.
        box(p,x,GROUND,z,4.3f,.22f,4.6f,dark);
        for(int i=0;i<4;i++){
            float xx=x+(i-1.5f)*.92f,zz=z+(i%2-.5f)*2.3f,h=.36f+(i%3)*.37f;
            box(p,xx,GROUND+.22f,zz,.86f,h,1.0f,i%2==0?edge:0xff685752);
        }
        box(p,x,GROUND+.38f,z-.25f,3.18f,.48f,1.55f,0xff6a7276);
        box(p,x-side*.52f,GROUND+.86f,z-.5f,1.76f,.42f,.98f,0xff39434f);
        box(p,x+side*1.30f,GROUND+.44f,z+.60f,.63f,.37f,2.25f,0xff39434f);
        box(p,x,GROUND+1.28f,z-.8f,.5f,.20f,.45f,0xffd98a55);
        for(int j=0;j<3;j++)box(p,x+side*.22f*j,GROUND+1.6f+j*.63f,z-.9f,.60f+j*.28f,.38f,.46f+j*.22f,mix(0xff66505a,0xff8f7881,j*.21));
    }
    private static void cosmic(RideScenery3D.Boxes p,float x,float z,int v,int side){
        int rock=0xff695978,lit=0xffa989c3;
        for(int i=0;i<4;i++){
            float h=1.0f+(i%3)*.83f;box(p,x+side*(i-1.5f)*.95f,GROUND+h,z+(i%2-.5f)*1.9f,1.0f,.65f,.85f,i%2==0?rock:lit);
        }
        box(p,x,GROUND,z,3.65f,.35f,3.5f,rock);
        starRing(p,x,GROUND+3.5f,z,1.75f,0xffd4a7eb,12);
        box(p,x,GROUND+3.28f,z,.55f,.55f,.55f,0xffffd68a);
    }
    static void draw3D(int chapter,RideScenery3D.Boxes p,long t){
        int[] c=PALETTE[chapter];float ceiling=chapter==0?18:15;
        p.floor(-HALF,GROUND-.14f,REAR,HALF*2,.14f,FAR-REAR,c[2]);
        // Open depth, gradient horizon beyond actual silhouettes rather than a
        // single featureless near box. Rear matches virtual track/mask.
        for(int i=0;i<5;i++){
            float y=GROUND+i*ceiling/5,h=ceiling/5;int col=mix(c[1],c[0],i/4d);
            p.add(-HALF-.08f,y,REAR,.08f,h,FAR-REAR,col);p.add(HALF,y,REAR,.08f,h,FAR-REAR,col);
            p.add(-HALF,y,FAR,HALF*2,h,.08f,col);p.add(-HALF,y,REAR-.08f,HALF*2,h,.08f,col);
        }
        p.add(-HALF,GROUND+ceiling,REAR,HALF*2,.08f,FAR-REAR,c[0]);
        for(int side:SIDES)p.floor(side<0?-HALF:1.85f,GROUND+.005f,REAR,HALF-1.85f,.025f,FAR-REAR,c[3]);
        long first=(long)Math.floor((Math.max(0,t)*SPEED-5)/SPACE);
        for(long n=first;n<=first+4;n++){
            float z=worldZ(n,t);if(z<-5||z>42)continue;
            for(int side:SIDES){
                int v=Math.floorMod(n*3+(side>0?1:0),6);
                float x=side*(chapter==0?10.25f:10.65f);
                // Real distinct chapter silhouettes advancing at route speed.
                switch(chapter){case 0->city(p,x,z,v,side);case 1->forge(p,x,z,v,side);case 2->titan(p,x,z,v,side);case 3->jungle(p,x,z,v,side);case 4->battle(p,x,z,v,side);default->cosmic(p,x,z,v,side);}
            }
        }
        if(chapter==1||chapter==5){
            for(int i=0;i<20;i++){float x=(i*47%250)*.1f-12.5f,y=5.5f+(i*37%80)*.10f,r=.045f+i%3*.035f;box(p,x,y,46.5f,r,r,.09f,c[4]);}
            starRing(p,chapter==1?7.7f:-6.8f,9.1f,45.5f,3.4f,chapter==1?0xffffbc76:0xffbfa1e7,16);
        }else if(chapter==2||chapter==4){
            // Far jagged horizon silhouettes are outside active note depth.
            for(int i=0;i<7;i++){float x=-12+i*4,y=GROUND+1.5f+(i*7%4)*.72f;box(p,x,GROUND,46.1f,3.9f,y-GROUND,1.3f,c[3]);}
        }else if(chapter==3){
            for(int i=0;i<7;i++){float x=-12+i*4;box(p,x,GROUND,46.2f,3.5f,2.2f+(i%3)*.38f,1.6f,0xff527f50);}
        }
    }
    static void draw2D(int chapter,RideScenery.Paint p,int w,int h,long time){
        int hy=h*35/100,cx=w/2,near=h*78/100;double max=Math.min(w*.45,h*.69);int[] c=PALETTE[chapter];
        for(int i=0;i<10;i++){int y=i*hy/10,yy=(i+1)*hy/10;p.rect(0,y,w,yy-y,mix(c[0],c[1],i/9d));}
        p.rect(0,hy,w,h-hy,c[2]);
        for(int i=0;i<8;i++){double f=Math.floorMod(Math.max(0,time)+i*710,5680)/5680d,k=f*f;int yy=hy+(int)((near-hy)*k),edge=(int)(max*(.055+1.02*k))+3,len=Math.max(1,(int)(max*.18*k));
            for(int side:SIDES)p.rect(cx+side*(edge+len)-len/2,yy,len,Math.max(1,(int)(2*k)),mix(c[2],c[3],.65));}
        switch(chapter){
            case 0->{ // Manhattan skyline and actual lit windows
                for(int side:SIDES)for(int i=0;i<6;i++){
                    int x=cx+side*(w/11+i*w/15),bw=Math.max(2,w/(15+i%3*3)),bh=Math.max(3,hy*(27+(i*17+(side>0?9:0))%66)/100);
                    p.rect(x-bw/2,hy-bh,bw,bh,0xff405162);p.rect(x-bw/2,hy-bh,bw,Math.max(1,h/250),0xff8595a7);
                    p.rect(x-bw/5,hy-bh-bh/6,bw*2/5,Math.max(1,bh/6),0xff536778);
                    for(int j=1;j<=3;j++)for(int k=-1;k<=1;k++)p.rect(x+k*bw/4-1,hy-bh+j*bh/4,Math.max(1,bw/8),Math.max(1,h/110),(i+j+k)%3==0?0xffc8d6dd:0xff779fbb);
                }
            }
            case 1,5->{ // deep space/forge halo vs cosmic finale gold-purple rings
                for(int i=0;i<35;i++){int x=(i*71+19)%w,y=(i*41+13)%Math.max(1,hy);p.rect(x,y,Math.max(1,h/300),Math.max(1,h/300),i%3==0?c[4]:0xffd8e2f5);}
                int screenX=chapter==1?w*78/100:w*22/100,r=Math.max(3,h/13);
                for(int j=0;j<24;j++){double a=j*Math.PI*2/24;p.rect(screenX+(int)(r*Math.cos(a)),hy/2+(int)(r*Math.sin(a)),Math.max(1,r/6),Math.max(1,r/6),c[4]);}
                for(int side:SIDES)for(int i=0;i<3;i++){
                    int x=cx+side*(w/7+i*w/9),bw=Math.max(2,w/14);
                    if(chapter==1){p.rect(x-bw/2,hy-hy/2-i*hy/12,bw,hy/2+i*hy/12,0xff574e61);p.rect(x-bw/2,hy-hy/2-i*hy/12,bw,Math.max(1,h/140),0xff9e6a55);p.rect(x-bw/4,hy-hy/4,bw/2,Math.max(1,h/80),0xffffb36b);}
                    else{p.rect(x-bw/2,hy-hy/3-i*hy/12,bw,Math.max(1,hy/10),0xff695978);p.rect(x-bw/4,hy-hy/3-i*hy/12-hy/12,bw/2,Math.max(1,hy/10),0xffa989c3);}
                }
            }
            case 2,4->{ // Titan's fractured orange ridge, war-torn field with smoke
                for(int side:SIDES)for(int i=0;i<5;i++){
                    int x=cx+side*(w/10+i*w/13),bw=Math.max(2,w/12),bh=Math.max(3,hy*(25+(i*13+side*7+60)%58)/100);
                    for(int band=0;band<3;band++)p.rect(x-bw/2+band*bw/9,hy-bh*(band+1)/3,bw-band*bw/4,Math.max(1,bh/3),chapter==2?mix(0xff86594d,0xffbc805c,band*.24):mix(0xff4e4b48,0xff80634e,band*.20));
                    if(chapter==4)for(int j=0;j<3;j++)p.rect(x+j*bw/10,hy-bh-j*Math.max(1,h/60),Math.max(1,bw/4+j),Math.max(1,h/85),mix(0xff66505a,0xff8f7881,j*.24));
                }
            }
            case 3->{ // Wakanda forest silhouette with illuminated temple
                for(int side:SIDES)for(int i=0;i<6;i++){
                    int x=cx+side*(w/11+i*w/15),hh=Math.max(3,hy*(38+(i*17+side*4)%40)/100),bw=Math.max(2,w/16);
                    p.rect(x-bw/10,hy-hh,bw/5,hh,0xff70523c);
                    p.rect(x-bw/2,hy-hh,bw,Math.max(2,hh/3),0xff356b47);
                    p.rect(x-bw/3,hy-hh-hh/7,bw*2/3,Math.max(2,hh/4),0xff55955a);
                }
                int x=w*79/100,bw=w/9,h0=hy/3;
                p.rect(x-bw/2,hy-h0,bw,h0,0xff435f5e);p.rect(x-bw/3,hy-h0-h0/2,bw*2/3,h0/2,0xff729796);p.rect(x-1,hy-h0-h0,3,h0/2,0xff79ddd4);
            }
        }
    }
}
