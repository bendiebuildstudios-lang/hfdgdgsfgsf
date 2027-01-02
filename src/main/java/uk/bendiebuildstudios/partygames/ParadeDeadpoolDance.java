package uk.bendiebuildstudios.partygames;

/** A visual adaptation of the dance, not motion capture of the movie.
 * Timing follows 86 BPM and the installed float recording's measured length.
 * No musical notes or audio data are generated. */
final class ParadeDeadpoolDance {
    static final long TRACK_MS=185678;
    static final double BPM=86;
    record V(double x,double y,double z){
        V add(V v){return new V(x+v.x,y+v.y,z+v.z);}
        V sub(V v){return new V(x-v.x,y-v.y,z-v.z);}
        V mul(double f){return new V(x*f,y*f,z*f);}
        double dot(V v){return x*v.x+y*v.y+z*v.z;}
        V cross(V v){return new V(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x);}
        double len(){return Math.sqrt(dot(this));}
        V unit(){double n=len();return n<1e-8?new V(0,1,0):mul(1/n);}
    }
    record Frame(double x,double yaw,double hips,double lean,V leftHand,V rightHand,V leftFoot,V rightFoot,double fingers){}
    record Limb(V joint,V bend,V end){}
    private static double clamp(double a,double lo,double hi){return Math.max(lo,Math.min(hi,a));}
    private static double smooth(double a){a=clamp(a,0,1);return a*a*(3-2*a);}
    private static double mix(double a,double b,double f){return a+(b-a)*f;}
    private static V mix(V a,V b,double f){return a.add(b.sub(a).mul(f));}
    private static Frame mix(Frame a,Frame b,double f){return new Frame(mix(a.x,b.x,f),mix(a.yaw,b.yaw,f),mix(a.hips,b.hips,f),mix(a.lean,b.lean,f),mix(a.leftHand,b.leftHand,f),mix(a.rightHand,b.rightHand,f),mix(a.leftFoot,b.leftFoot,f),mix(a.rightFoot,b.rightFoot,f),mix(a.fingers,b.fingers,f));}
    private static final V L_BACK=new V(-.17,.94,-.35),R_BACK=new V(.17,.94,-.35);
    private static V foot(int side,double x,double y){return new V(side*x,y,.08);}
    private static Frame neutral(double yaw){return new Frame(0,yaw,.86,0,L_BACK,R_BACK,foot(-1,.19,.06),foot(1,.19,.06),0);}
    private static Frame step(int k,double yaw,boolean reverse,boolean lasso){
        int i=k%8,dir=reverse?-1:1;
        double x=switch(i){case 0,1,4,5,6,7->dir*.26;default->-dir*.26;};
        boolean spread=(i&1)==0;
        V lf=foot(-1,spread?.29:.12,.06),rf=foot(1,spread?.29:.12,.06);
        V r=R_BACK;
        if(lasso){double angle=k*Math.PI*.5;r=new V(.20+.30*Math.cos(angle),1.83+.12*Math.sin(angle),.24+.13*Math.sin(angle));}
        return new Frame(x,yaw,.82+(spread?0:.045),x*.20,L_BACK,r,lf,rf,0);
    }
    private static Frame key(int n){
        int rotations=Math.floorDiv(n,168),in=Math.floorMod(n,168);
        int rotation=rotations*5+Math.min(5,in/32),k=in%32;double yaw=rotation*90d;
        if(in>=160)return step(in-160,yaw,false,false);
        if(k<8)return step(k,yaw,false,false);
        if(k<16)return step(k-8,yaw,true,true);
        if(k<24){
            boolean right=k>=20;int q=k%4,side=right?1:-1;
            V hand=switch(q){case 0->new V(side*.61,1.64,.24);case 1->new V(side*.39,1.78,.30);case 2->new V(side*.18,1.82,.42);default->right?R_BACK:L_BACK;};
            return new Frame(-side*.25,yaw,.79,-side*.065,right?L_BACK:hand,right?hand:R_BACK,foot(-1,.31,.06),foot(1,.31,.06),0);
        }
        if(k<28){
            int q=k-24;double turn=yaw+Math.min(3,q+1)*30;
            V up=q==3?new V(-.34,1.23,.28):new V(-.35,1.91,.24);
            return new Frame(0,turn,.83,0,up,R_BACK,foot(-1,.18,.06),foot(1,.18,.06),0);
        }
        int q=k-28;
        V rh=switch(q){case 0->new V(.52,1.37,.38);case 1->new V(.15,1.40,.48);case 2->new V(-.38,1.34,.43);default->R_BACK;};
        return new Frame(0,yaw+90,.82,0,L_BACK,rh,foot(-1,.32,.06),foot(1,.32,.06),q<3?1:0);
    }
    static Frame sample(long age){
        long ms=Math.floorMod(Math.max(0,age),TRACK_MS);double beat=ms*BPM/60000.0;
        int index=(int)Math.floor(beat);double f=beat-index;
        Frame a=key(index),b=key(index+1),r=mix(a,b,smooth(f/.82));
        int k=Math.floorMod(index,168)%32;
        double lift=(k>=24&&k<=26||k==28)?Math.sin(Math.PI*f)*.12:0;
        double footPulse=(k<16&&k%2==0)?Math.sin(Math.PI*f)*.08:0;
        V lf=r.leftFoot.add(new V(0,lift+((k%4==0)?footPulse:0),0));
        V rf=r.rightFoot.add(new V(0,lift+((k%4==2)?footPulse:0),0));
        double fingers=r.fingers*(.24+.76*Math.sin(Math.PI*f));
        r=new Frame(r.x,r.yaw,r.hips+lift,r.lean,r.leftHand.add(new V(0,lift,0)),r.rightHand.add(new V(0,lift,0)),lf,rf,fingers);
        // The local supplied recording loops at a non-integral dance count.
        // Ease naturally through standing pose rather than snap orientation.
        double reset=smooth((ms-(TRACK_MS-650))/650.0);
        if(reset>0){double finalYaw=Math.rint(r.yaw/360.0)*360.0;r=mix(r,step(0,finalYaw,false,false),reset);}
        return r;
    }
    /** Two-bone IK with a stable bend pole; the joint stays connected even
     * when a target is beyond arm/leg length. */
    static Limb solve(V start,V target,V pole,double length1,double length2){
        V delta=target.sub(start);double distance=clamp(delta.len(),.001,length1+length2-.001);V dir=delta.unit();
        V bent=pole.sub(dir.mul(pole.dot(dir)));if(bent.len()<.01)bent=new V(0,0,1).sub(dir.mul(dir.z));
        if(bent.len()<.01)bent=new V(1,0,0).sub(dir.mul(dir.x));
        double along=clamp((length1*length1-length2*length2+distance*distance)/(2*distance),-length1,length1);
        double height=Math.sqrt(Math.max(0,length1*length1-along*along));
        return new Limb(start,start.add(dir.mul(along)).add(bent.unit().mul(height)),start.add(dir.mul(distance)));
    }
}
