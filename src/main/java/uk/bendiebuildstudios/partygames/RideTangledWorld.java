package uk.bendiebuildstudios.partygames;

/** Six storybook landscapes surrounding the passing Tangled props. Their
 * world identities differ in geometry, not only paint. */
final class RideTangledWorld {
    private RideTangledWorld(){}
    private static final float G=-1.68f,STEP=18f,SPEED=.0064f;
    private static final int[] SIDES={-1,1};
    static float z(long station,long time){return (float)(station*STEP-Math.max(0,time)*SPEED);}
    private static void box(RideScenery3D.Boxes p,float x,float y,float z,float w,float h,float d,int c){p.add(x-w/2,y,z-d/2,w,h,d,c);}
    static void draw3D(int chapter,RideScenery3D.Boxes p,long time,float half){
        long first=(long)Math.floor((Math.max(0,time)*SPEED-4)/STEP);
        for(long n=first;n<=first+3;n++){
            float z=z(n,time);if(z<-4||z>46)continue;
            for(int side:SIDES){
                int v=Math.floorMod(n+(side>0?2:0),5);
                float x=side*(half-2.4f);
                switch(chapter){
                    case 0->{ // forest canopy enclosing the tower clearing
                        for(int j=0;j<2;j++){float xx=x+side*(j-.5f)*.95f,zz=z+(j-.5f)*3.1f,h=3.6f+(v+j)%3*.68f;
                            box(p,xx,G,zz,.43f,h,.48f,0xff76573e);box(p,xx,G+h-.20f,zz,2.50f,.85f,2.25f,0xff4d8051);box(p,xx,G+h+.62f,zz,1.73f,.56f,1.74f,0xff85aa67);}
                        box(p,x,G,z-3.4f,2.7f,.55f,1.55f,0xff77945b);
                    }
                    case 1->{ // village skyline, half-timbered roof and shop windows
                        float h=2.3f+(v%3)*.48f;
                        box(p,x,G,z,3.25f,h,4.8f,0xffd1b58c);
                        float face=x-side*1.66f;
                        for(int j=-1;j<=1;j++){box(p,face,G+.76f,z+j*1.36f,.08f,.71f,.53f,0xff8fb6c3);box(p,face,G+.16f,z+j*1.37f,.11f,1.9f,.12f,0xff896048);}
                        for(int j=0;j<3;j++)box(p,x,G+h+j*.28f,z,3.60f-j*.67f,.29f,5.01f-j*.20f,v%2==0?0xffa87573:0xff8871b0);
                    }
                    case 2->{ // warm timbered inn courtyard: beam canopy and glow
                        box(p,x,G,z,2.95f,.26f,5.5f,0xff8d6b51);
                        for(int j=-1;j<=1;j++){box(p,x-side*.98f,G+.26f,z+j*2.15f,.20f,2.78f,.22f,0xff82543d);box(p,x+side*1.0f,G+.35f,z+j*2.15f,.18f,2.70f,.20f,0xff82543d);box(p,x,G+2.15f,z+j*2.15f,.29f,.44f,.29f,0xffe9ba72);}
                        box(p,x,G+3.04f,z,3.1f,.18f,5.7f,0xff725248);
                    }
                    case 3->{ // tall asymmetric canyon cliff and bright rushing water
                        for(int j=0;j<4;j++)box(p,x+side*j*.17f,G+j*.84f,z,3.8f-j*.54f,.85f,5.4f-j*.59f,0xff9b8376);
                        if(v%2==0){box(p,x-side*1.10f,G+.12f,z-2.8f,1.0f,2.62f,.08f,0xff7eb7c6);box(p,x-side*1.06f,G+.10f,z-2.86f,.26f,2.54f,.06f,0xffb6dadd);}
                        box(p,x,G+.05f,z-3.15f,3.2f,.12f,.65f,0xff7a9fb2);
                    }
                    case 4->{ // royal colonnade, pennants and stone ramparts
                        box(p,x,G,z,3.2f,.38f,5.4f,0xffb6afa0);
                        for(int j=-1;j<=1;j++){box(p,x-side*.92f,G+.38f,z+j*1.75f,.39f,2.95f,.40f,0xffe5d2b4);box(p,x-side*.92f,G+3.30f,z+j*1.75f,.56f,.18f,.58f,0xffb6a08a);box(p,x-side*1.0f,G+2.05f,z+j*1.75f,.10f,.74f,.56f,0xffa887c3);}
                        box(p,x,G+3.48f,z,3.4f,.21f,5.5f,0xffd9c5ad);
                    }
                    default->{ // lantern lake: shore reeds and amber sky, no second castle
                        box(p,x,G+.03f,z,2.75f,.14f,5.2f,0xff999e8f);
                        for(int j=-1;j<=1;j++)for(int k=0;k<2;k++)box(p,x+side*(k-.5f)*.50f,G+.16f,z+j*.95f,.11f,.65f+(j+1)*.16f,.10f,0xff638d5b);
                        for(int j=0;j<3;j++){float yy=4.2f+(v+j)%4*.79f;
                            box(p,x-side*.55f,yy,z+j*1.9f,.35f,.55f,.36f,0xffffda8c);
                            box(p,x-side*.55f,yy-.07f,z+j*1.9f,.30f,.09f,.30f,0xffbd8a5d);}
                    }
                }
            }
        }
        // Different distant story landmarks only beyond the hit corridor.
        for(int side:SIDES)for(int j=0;j<3;j++){
            float x=side*(5.7f+j*2.75f),depth=49.1f+j*1.1f;
            switch(chapter){
                case 0->{box(p,x,G,depth,3.4f,1.6f+j*.4f,1.6f,0xff60885d);box(p,x,G+1.3f+j*.4f,depth,2.1f,.73f,1.1f,0xff90b072);}
                case 1->{box(p,x,G,depth,2.9f,2.1f+j*.37f,1.35f,0xffc4aa8a);box(p,x,G+2.1f+j*.37f,depth,3.2f,.38f,1.48f,0xff8871b0);box(p,x,G+2.48f+j*.37f,depth,1.8f,.32f,1.11f,0xff8871b0);}
                case 2->{box(p,x,G,depth,3.1f,1.8f+j*.2f,1.15f,0xff9a765c);box(p,x,G+1.8f+j*.2f,depth,3.25f,.40f,1.30f,0xff725248);box(p,x,G+.70f,depth-.60f,.82f,.56f,.08f,0xffe8bc72);}
                case 3->{box(p,x,G,depth,3.6f,2.1f+j*.72f,1.6f,0xff8f7b73);box(p,x+side*.2f,G+2.1f+j*.72f,depth,2.65f,.71f,1.2f,0xffaf9583);}
                case 4->{box(p,x,G,depth,2.65f,2.2f+j*.41f,1.2f,0xffc4b7a3);for(int k=0;k<3;k++)box(p,x,G+2.2f+j*.41f+k*.22f,depth,2.70f-k*.65f,.24f,1.3f,0xff9880a9);}
                default->{box(p,x,G,depth,3.4f,.44f,1.5f,0xff6b8997);for(int k=0;k<2;k++){float y=5.2f+(j+k%2)*.53f;box(p,x+side*k*.7f,y,depth,.30f,.48f,.31f,0xffffdd8e);}}
            }
        }
    }
    static void draw2D(int chapter,RideScenery.Paint p,int w,int h,long time){
        int cx=w/2,hy=h*35/100,near=h*78/100;double max=Math.min(w*.45,h*.69);
        for(int side:SIDES)for(int i=0;i<5;i++){
            int x=cx+side*(w/10+i*w/15),bw=Math.max(2,w/(14+i%3*3)),bh=Math.max(3,hy*(20+(i*17+side*5+30)%65)/100);
            switch(chapter){
                case 0->{p.rect(x-bw/10,hy-bh,bw/5,bh,0xff76573e);p.rect(x-bw/2,hy-bh,bw,Math.max(2,bh/3),0xff4d8051);p.rect(x-bw/3,hy-bh-bh/8,bw*2/3,Math.max(2,bh/3),0xff85aa67);}
                case 1->{p.rect(x-bw/2,hy-bh,bw,bh,0xffd1b58c);p.rect(x-bw/2,hy-bh-bh/5,bw,Math.max(1,bh/5),0xff8871b0);p.rect(x-bw/4,hy-bh-bh/3,bw/2,Math.max(1,bh/6),0xffa87573);for(int j=1;j<=2;j++)p.rect(x-bw/5,hy-bh+j*bh/3,Math.max(1,bw/3),Math.max(1,bh/7),0xff8fb6c3);}
                case 2->{p.rect(x-bw/2,hy-bh,bw,bh,0xff9a765c);p.rect(x-bw/2,hy-bh-bh/5,bw,Math.max(1,bh/5),0xff725248);p.rect(x-bw/5,hy-bh/2,Math.max(1,bw/3),Math.max(1,bh/4),0xffe8bc72);p.rect(x-bw/2,hy-bh,bw/7,bh,0xff82543d);}
                case 3->{for(int j=0;j<3;j++)p.rect(x-bw/2+j*bw/10,hy-bh*(j+1)/3,bw-j*bw/4,Math.max(1,bh/3),j%2==0?0xff8f7b73:0xffaf9583);if(i%2==0)p.rect(x-bw/8,hy-bh,Math.max(1,bw/5),bh,0xff7eb7c6);}
                case 4->{p.rect(x-bw/2,hy-bh,bw,bh,0xffc4b7a3);p.rect(x-bw/2,hy-bh-bh/6,bw,Math.max(1,bh/6),0xff9880a9);p.rect(x-bw/3,hy-bh-bh/3,bw*2/3,Math.max(1,bh/6),0xff9880a9);p.rect(x-bw/5,hy-bh/2,Math.max(1,bw/4),Math.max(1,bh/4),0xffa887c3);}
                default->{p.rect(x-bw/2,hy-bh/7,bw,Math.max(1,bh/7),0xff6b8997);for(int j=0;j<2;j++){int yy=hy/4+i*hy/12+(int)(Math.sin(time/2400.0+j+i)*h*.009),s=Math.max(1,h/(39+j*10));p.rect(x+j*bw/3,yy,s,s*2,0xffffdd8e);p.rect(x+j*bw/3,yy+s*2-1,s,1,0xffbd8a5d);}}
            }
        }
        if(chapter==3||chapter==5){
            for(int i=0;i<14;i++){
                double f=Math.floorMod(Math.max(0,time)+i*410L,5740L)/5740d,k=f*f;
                int y=hy+(int)((near-hy)*k),edge=(int)(max*(.055+1.02*k))+3,len=Math.max(1,(int)(max*.19*k));
                for(int side:SIDES)p.rect(cx+side*(edge+len)-len/2,y,len,Math.max(1,(int)(h*.007*k)),chapter==5?0xff9dbbcc:0xffa0c1c1);
            }
        }
    }
}
