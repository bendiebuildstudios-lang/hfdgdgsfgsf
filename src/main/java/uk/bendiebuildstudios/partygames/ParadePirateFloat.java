package uk.bendiebuildstudios.partygames;

/** Original dark pirate ship float, fixed route footprint; virtual scenery only. */
final class ParadePirateFloat {
    @FunctionalInterface interface Boxes {void add(double x1,double y1,double z1,double x2,double y2,double z2,int color);}
    private static final int OAK=0xff4b3526,DARK=0xff2d271f,PLANK=0xff624a32,BLACK=0xff23242b,
        SAIL=0xff34343c,SAIL_SHADE=0xff272933,SAIL_LIGHT=0xff41434d,TRIM=0xffbb9552,BRASS=0xffc7a765,
        ROPE=0xff937b58,LAMP=0xffffd184,GLASS=0xffa67b4b,WHITE=0xffc9c6b8,BASE=0xff304c5a;
    private ParadePirateFloat(){}
    private static void b(Boxes p,double x,double y,double z,double w,double h,double d,int c){p.add(x-w/2,y,z-d/2,x+w/2,y+h,z+d/2,c);}
    private static void line(Boxes p,double x1,double y1,double z1,double x2,double y2,double z2,double thick,int c){
        int count=10;for(int i=0;i<=count;i++){double f=i/(double)count;b(p,x1+(x2-x1)*f,y1+(y2-y1)*f,z1+(z2-z1)*f,thick,thick,thick,c);}
    }
    static void draw(Boxes p,long ms){
        // Low wheeled parade platform dressed as water; ship silhouette occupies
        // the same original ~5.4×12-block route footprint.
        b(p,0,.05,-.1,4.8,.14,9.55,BASE);
        for(int side:new int[]{-1,1})for(int i=0;i<7;i++){
            double a=i*.66-2.2,phase=((ms*.0015+i*.31+side*.22)%1+1)%1;
            b(p,side*(2.30+.13*phase),.19,a,.17,.08,.56,0xff6890a2);
        }
        // Wide stern, tapered hull with dark wooden bands and coherent plank rows.
        b(p,0,.23,-.47,3.65,.49,7.75,DARK);b(p,0,.69,-.44,4.50,.46,8.0,OAK);
        b(p,0,1.15,-.41,4.69,.57,8.16,DARK);
        for(int j=0;j<4;j++){
            double z=3.76+j*.48,w=3.5-j*.77;
            b(p,0,.57+j*.045,z,w,.60,.55,OAK);
            b(p,0,1.17,z,w+.10,.55,.58,DARK);
        }
        b(p,0,.83,5.6,.63,.65,.48,TRIM);
        b(p,0,1.70,-.36,4.35,.15,8.07,PLANK);
        for(int j=0;j<12;j++)b(p,0,1.85,-3.97+j*.65,4.22,.035,.045,DARK);
        for(int side:new int[]{-1,1}){
            double x=side*2.32;
            for(int j=0;j<4;j++)b(p,x,.32+j*.36,-.42,.11,.085,8.05,j==3?BRASS:PLANK);
            // Side gallery apertures and bronze trim; ornamental black panels.
            for(int j=0;j<6;j++){
                double z=-3.72+j*1.16;
                b(p,x,1.20,z,.13,.42,.83,TRIM);b(p,side*2.39,1.26,z,.055,.32,.64,BLACK);
                b(p,side*2.40,1.26,z,.06,.065,.64,BRASS);
            }
            b(p,side*2.15,1.92,-.30,.16,.13,7.66,TRIM);
            for(int j=0;j<8;j++)b(p,side*2.15,1.74,-3.96+j*1.02,.14,.25,.15,OAK);
            // Warm lanterns and rail behind the captain's platform.
            for(double z:new double[]{-3.62,2.80}){
                b(p,side*2.05,1.88,z,.15,.52,.17,DARK);
                b(p,side*2.05,2.38,z,.34,.36,.34,BRASS);
                b(p,side*2.05,2.45,z,.27,.20,.27,LAMP);
                b(p,side*2.05,2.74,z,.38,.08,.37,DARK);
            }
        }
        // Raised stern cabin, stepped crown and lancet window gallery.
        b(p,0,1.85,-3.10,4.0,.82,2.06,OAK);b(p,0,2.67,-3.10,4.26,.20,2.24,BLACK);
        b(p,0,2.87,-3.38,3.72,.17,1.79,TRIM);
        for(int j=0;j<5;j++){
            double x=(j-2)*.72;
            b(p,x,2.10,-4.18,.55,.44,.13,BRASS);b(p,x,2.15,-4.255,.40,.31,.055,GLASS);
            b(p,x,2.26,-4.29,.06,.16,.045,TRIM);
        }
        for(int side:new int[]{-1,1}){
            for(int j=0;j<2;j++){double z=-3.65+j*.85;b(p,side*2.04,2.12,z,.12,.42,.53,BRASS);b(p,side*2.10,2.17,z,.06,.31,.38,GLASS);}
            b(p,side*1.97,2.82,-3.12,.16,.38,.16,DARK);
            b(p,side*1.97,3.19,-3.12,.22,.14,.22,BRASS);
        }
        // Captain's original raised podium kept at y=2.45; clean silhouette
        // and decorative compass/star trim do not intersect the native actor.
        b(p,0,1.85,3.10,1.65,.52,1.54,DARK);
        b(p,0,2.37,3.10,1.72,.08,1.62,TRIM);
        for(int side:new int[]{-1,1})b(p,side*.83,2.06,3.10,.09,.25,1.61,PLANK);
        // Two masts, curved dark sails with broken lower hems and rigging.
        mast(p,0,-.72,7.31,2.12,3.49,6.18,ms,0);
        mast(p,0,2.58,6.23,1.52,3.25,5.41,ms,1);
        b(p,0,1.98,4.30,.19,.23,3.4,DARK);b(p,0,2.18,5.57,.31,.10,.38,TRIM);
    }
    private static void mast(Boxes p,double x,double z,double top,double half,double lo,double hi,long ms,int variant){
        b(p,x,1.85,z,.23,top-1.85,.23,OAK);b(p,x,top-.39,z,.38,.20,.34,TRIM);
        b(p,x,hi,z,half*2.23,.14,.18,PLANK);b(p,x,lo-.08,z,half*1.90,.12,.17,DARK);
        double step=half*2/11;
        // Cloth's only motion is modest billow; it is never a cartoon rainbow.
        for(int j=0;j<11;j++){
            double xx=x-half+(j+.5)*step,curve=.32*Math.sin((j+.5)*Math.PI/11)+.035*Math.sin(ms*.0024+j*.4);
            double hem=lo+((j*7+variant*3)%4)*.095;
            b(p,xx,hem,z+curve,step+.016,hi-hem,.12,j%4==0?SAIL_SHADE:j%3==0?SAIL_LIGHT:SAIL);
            b(p,xx,hi-.15,z+curve-.072,step,.08,.035,SAIL_LIGHT);
        }
        // Original stylized skull emblem: two dark eyes, cheekbones, teeth.
        if(variant==0){
            double zz=z+.43,y=(hi+lo)*.50;
            b(p,x,y+.25,zz,1.02,.55,.07,WHITE);b(p,x,y-.14,zz,.72,.43,.07,WHITE);
            for(int side:new int[]{-1,1}){b(p,x+side*.26,y+.42,zz+.043,.19,.19,.06,BLACK);
                b(p,x+side*.31,y+.07,zz+.045,.12,.13,.06,BLACK);}
            b(p,x,y+.16,zz+.044,.12,.15,.05,BLACK);
            for(int j=0;j<3;j++)b(p,x+(j-1)*.18,y-.08,zz+.042,.11,.16,.05,BLACK);
        }
        // Rigging ties mast into the hull; ropes use short voxel segments.
        for(int side:new int[]{-1,1}){
            line(p,x+side*half,hi,z,x+side*2.00,1.97,z-.46,.065,ROPE);
            line(p,x+side*.08,top-.25,z,x+side*2.12,1.97,z+.84,.060,ROPE);
        }
        // Short weathered pennant, within original mast height.
        b(p,x+.42,top-.27,z,.85,.22,.08,BLACK);
        b(p,x+.74,top-.20,z+.02,.45,.07,.07,TRIM);
    }
}
