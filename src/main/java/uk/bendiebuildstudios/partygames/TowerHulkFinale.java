package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;

/** Original Minecraft-style Hulk finale. All positions, poses and time are
 * deterministic decoration; there is no entity, collision or world mutation. */
final class TowerHulkFinale {
    static final long DURATION_MS=10800,ROAR_MS=4700,ROAR_WINDOW_MS=1100;
    record Sample(double x,double y,double z){}
    record Anchor(double x,double y,double z,double nx,double nz,double scale){}
    record Frame(double rise,double yaw,double away,double jump,double alpha,double left,double right,double roar,double windup,double leap){}
    @FunctionalInterface interface Boxes {void box(double x,double y,double z,double w,double h,double d,int rgb);}
    private static final int SKIN=0xff5d993d,LIGHT=0xff86bb54,SHADOW=0xff396d2d,HAIR=0xff293426,
        PURPLE=0xff656093,PURPLE_DARK=0xff494569,EYE=0xff283127,TEETH=0xffe7e5d1,MOUTH=0xff493333;
    private TowerHulkFinale(){}
    private static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
    private static double smooth(double t){t=clamp(t,0,1);return t*t*(3-2*t);}
    private static double pulse(double t,double at,double halfWidth){double f=1-Math.abs(t-at)/halfWidth;return smooth(f);}
    static boolean active(long age){return age>=0&&age<DURATION_MS;}
    static boolean roarDue(long age,boolean already){return !already&&age>=ROAR_MS&&age<ROAR_MS+ROAR_WINDOW_MS;}
    static Frame frame(long age){
        double t=clamp(age,0,DURATION_MS);
        double rise=smooth(t/1150),left=pulse(t,1800,520)+pulse(t,3400,520),right=pulse(t,2600,520)+pulse(t,4200,470);
        double roar=smooth((t-4350)/300)*(1-smooth((t-5350)/700));
        double yaw=180*smooth((t-5750)/1350),windup=pulse(t,7350,400),f=clamp((t-7700)/(DURATION_MS-7700.0),0,1);
        double away=9.3*f*f*(3-2*f),jump=4.15*Math.sin(Math.PI*f)-2.50*f*f;
        double alpha=1-smooth((f-.76)/.24),leap=f>0?Math.sin(Math.PI*f):0;
        return new Frame(rise,yaw,away,jump,alpha,left,right,roar,windup,leap);
    }
    private static double median(List<Double> a){a.sort(Comparator.naturalOrder());int n=a.size();return (a.get((n-1)/2)+a.get(n/2))*.5;}
    /** Choose the highest retained facade band rather than the box midpoint
     * (which may lie over a lower wing). A small inward offset seats the giant
     * on the roof instead of hanging in front of the audience-facing wall. */
    static Anchor anchor(int minX,int minY,int minZ,int maxX,int maxY,int maxZ,double viewerX,double viewerZ,
                         double fallbackNX,double fallbackNZ,List<Sample> surface){return anchor(minX,minY,minZ,maxX,maxY,maxZ,viewerX,viewerZ,fallbackNX,fallbackNZ,surface,false);}
    static Anchor anchor(int minX,int minY,int minZ,int maxX,int maxY,int maxZ,double viewerX,double viewerZ,
                         double fallbackNX,double fallbackNZ,List<Sample> surface,boolean roofSamples){
        double sx=maxX-minX+1,sz=maxZ-minZ+1,sy=maxY-minY+1;
        double size=clamp(sy*.225,9,28)/3.8;
        double cx=(minX+maxX+1)*.5,cz=(minZ+maxZ+1)*.5,top=maxY+1;
        double highest=Double.NEGATIVE_INFINITY;
        for(Sample p:surface)if(p.x>=minX&&p.x<maxX+1&&p.y>=minY&&p.y<=maxY&&p.z>=minZ&&p.z<maxZ+1)highest=Math.max(highest,p.y);
        if(Double.isFinite(highest)){
            var xs=new ArrayList<Double>();var zs=new ArrayList<Double>();
            for(Sample p:surface)if(p.y>=highest-2&&p.y<=maxY&&p.x>=minX&&p.x<maxX+1&&p.z>=minZ&&p.z<maxZ+1){xs.add(p.x);zs.add(p.z);}
            if(!xs.isEmpty()){cx=median(xs);cz=median(zs);top=highest+1;}
        }
        double nx=viewerX-cx,nz=viewerZ-cz,len=Math.hypot(nx,nz);
        if(!Double.isFinite(len)||len<.01){nx=fallbackNX;nz=fallbackNZ;len=Math.hypot(nx,nz);}
        if(!Double.isFinite(len)||len<.01){nx=0;nz=1;len=1;}nx/=len;nz/=len;
        if(Double.isFinite(highest)&&!roofSamples){
            double inward=clamp(size*.4,.75,2.8);
            cx-=nx*inward;cz-=nz*inward;
        }
        // Even small stages get a bounded anchor; model can overhang but feet
        // remain centered on that selected roof, not shifted outside the stage.
        cx=clamp(cx,minX+Math.min(.5,sx*.5),maxX+1-Math.min(.5,sx*.5));
        cz=clamp(cz,minZ+Math.min(.5,sz*.5),maxZ+1-Math.min(.5,sz*.5));
        return new Anchor(cx,top,cz,nx,nz,size);
    }
    private static void cube(Boxes p,double x,double y,double z,double w,double h,double d,int c){p.box(x-w*.5,y-h*.5,z-d*.5,w,h,d,c);}
    private static void limb(Boxes p,double x1,double y1,double z1,double x2,double y2,double z2,double w,int c){
        // Three overlapping chunky sections read like Minecraft articulated arms
        // without requiring a live NPC or a rotating physics object.
        for(int i=0;i<4;i++){double f=i/3d;cube(p,x1+(x2-x1)*f,y1+(y2-y1)*f,z1+(z2-z1)*f,w,w,w,c);}
    }
    static void model(Frame f,Boxes p){
        double crouch=(1-f.rise)*.40+f.windup*.3,leap=f.leap;
        // Oversized bare feet, powerful legs, torn purple shorts.
        for(int side:new int[]{-1,1}){
            double xx=side*.43,legBend=leap*.16;
            cube(p,xx,.16+legBend,.16-leap*.17,.68,.32,.95,SKIN);
            cube(p,xx,.38-crouch*.24+legBend,-.025,.61,.39,.67,SHADOW);
            cube(p,xx,.75-crouch*.42+legBend*.4,-.04,.76,.65,.76,SKIN);
            cube(p,xx,1.13-crouch*.51,-.03,.79,.51,.80,PURPLE);
            cube(p,xx,1.0-crouch*.46,.39,.42,.14,.09,PURPLE_DARK);
            for(int j=0;j<3;j++)cube(p,xx+(j-1)*.16,.19+legBend,.655-leap*.17,.12,.095,.055,LIGHT);
        }
        double waist=1.45-crouch,torso=2.06-crouch;
        cube(p,0,waist,0,1.42,.57,.86,PURPLE);
        cube(p,0,waist+.22,.43,1.42,.13,.10,PURPLE_DARK);
        cube(p,0,torso-.36,.015,1.42,.63,.86,SKIN);
        cube(p,0,torso+.12,0,1.84,.94,1.00,SKIN);
        // Highly readable chest/abs, shadow seam and lit pecs.
        for(int side:new int[]{-1,1}){
            cube(p,side*.43,torso+.17,.49,.72,.46,.17,LIGHT);
            cube(p,side*.30,torso-.42,.46,.43,.25,.13,LIGHT);
            cube(p,side*.32,torso-.09,.51,.48,.08,.07,SHADOW);
            cube(p,side*.55,torso-.26,.0,.38,.51,.80,SHADOW);
        }
        cube(p,0,torso+.1,.536,.075,.62,.04,SHADOW);
        cube(p,0,2.66-crouch,0,.61,.37,.70,SHADOW);
        // Expressive green square head, angular brow, dark short hair and roar.
        double head=3.08-crouch+f.roar*.095;
        cube(p,0,head,0,1.03,1.0,.94,SKIN);
        cube(p,0,head-.24,.48,.83,.24,.18,LIGHT);
        cube(p,0,head+.45,-.015,1.11,.26,1.01,HAIR);
        for(int side:new int[]{-1,1}){
            cube(p,side*.48,head+.19,-.01,.18,.45,.99,HAIR);
            cube(p,side*.23,head+.13,.49,.28,.105,.08,SHADOW);
            cube(p,side*.23,head+.045,.51,.20,.075,.055,TEETH);
            cube(p,side*.215,head+.046,.545,.065,.070,.023,EYE);
        }
        cube(p,0,head-.10,.54,.20,.20,.17,SKIN);
        double mouthH=.08+.25*f.roar;
        cube(p,0,head-.29,.60,.47,mouthH,.065,MOUTH);
        cube(p,0,head-.265+mouthH*.30,.638,.33,.038,.035,TEETH);
        for(int side:new int[]{-1,1}){
            double hit=side<0?f.left:f.right;
            double shoulderX=side*1.04,shoulderY=2.46-crouch,shoulderZ=.02;
            double elbowX=side*(1.23+.30*f.roar-.30*hit),elbowY=1.91-crouch+.38*hit+.15*f.roar,
                elbowZ=.08+.37*hit+.20*leap;
            double fistX=side*(1.29-.91*hit+.36*f.roar),fistY=1.42-crouch+.79*hit+.42*f.roar+.18*leap,
                fistZ=.03+.58*hit+.36*leap;
            cube(p,shoulderX,shoulderY,shoulderZ,.76,.71,.84,LIGHT);
            limb(p,shoulderX,shoulderY,shoulderZ,elbowX,elbowY,elbowZ,.62,SKIN);
            limb(p,elbowX,elbowY,elbowZ,fistX,fistY,fistZ,.56,SHADOW);
            cube(p,fistX,fistY,fistZ,.68,.60,.69,SKIN);
            for(int j=0;j<3;j++)cube(p,fistX+(j-1)*.17,fistY+.08,fistZ+.35,.14,.27,.07,LIGHT);
        }
    }
}
