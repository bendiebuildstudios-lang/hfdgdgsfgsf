package uk.bendiebuildstudios.partygames;

/** Local spectator greeting. It cannot change the shared clock or the actual Minecraft world. */
final class ParadeGreeting {
    static final long DURATION=3100, COOLDOWN=5200;
    static final double MAX_OFFSET=1.8, MAX_RADIUS=5.8;
    record Reaction(String actor,long start,double side,double forward){}
    record Step(ParadeTimeline.Pose pose,float facing,float pitch,float swing){}
    private ParadeGreeting(){}
    static double score(ParadeTimeline.Pose p,int side,double x,double y,double z){
        if(side!=1&&side!=-1)return Double.POSITIVE_INFINITY;
        double dx=x-p.x(),dz=z-p.z(),d=Math.hypot(dx,dz),angle=Math.toRadians(p.yaw());
        double across=dx*Math.cos(angle)+dz*Math.sin(angle);
        if(d<1.4||d>MAX_RADIUS||Math.abs(y-p.y())>1.4||side*across<.6)return Double.POSITIVE_INFINITY;
        return d;
    }
    static Reaction begin(String actor,long ms,ParadeTimeline.Pose p,int side,double x,double z){
        double angle=Math.toRadians(p.yaw()),dx=x-p.x(),dz=z-p.z();
        double across=dx*Math.cos(angle)+dz*Math.sin(angle);
        double along=-dx*Math.sin(angle)+dz*Math.cos(angle);
        return new Reaction(actor,ms,side*Math.min(MAX_OFFSET,Math.max(0,side*across-1.05)),Math.max(-.65,Math.min(.65,along*.22)));
    }
    static long randomKey(String session,String actor,long pass){
        long x=((long)session.hashCode()<<32)^actor.hashCode()^pass*0x9e3779b97f4a7c15L;
        x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;x=(x^(x>>>27))*0x94d049bb133111ebL;
        return x^(x>>>31);
    }
    static boolean selected(String session,String actor,long pass){return (randomKey(session,actor,pass)&1L)==0;}
    static int choose(String session,String actor,long pass,int count){return count<=0?-1:Math.floorMod(randomKey(session,actor,pass)>>>1,count);}
    private static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    static double weight(long age){
        if(age<0||age>=DURATION)return 0;
        return Math.min(smooth(age/800d),smooth((DURATION-age)/1150d));
    }
    static Step step(Reaction r,ParadeTimeline.Pose p,long now,double x,double z,String role,float defaultFacing,float defaultPitch,float defaultSwing){
        long age=now-r.start();double w=weight(age);
        var moved=p.local(r.side()*w,0,r.forward()*w);
        double dx=x-moved.x(),dz=z-moved.z();
        if(Math.hypot(dx,dz)>8)return new Step(moved,defaultFacing,defaultPitch,defaultSwing);
        float target=(float)Math.toDegrees(Math.atan2(-dx,dz));
        float delta=((target-defaultFacing+540)%360)-180;
        float facing=defaultFacing+(float)(delta*w);
        float wave=(float)(.55+.4*Math.sin(age*.016));
        float pitch=defaultPitch;
        double dance=smooth((age-800)/1200d);
        switch(role){
            case "princess_gold","isabela","mirabel","joy","bo_peep" -> { facing+=360*(float)dance; moved=moved.side(0,.11*w*Math.abs(Math.sin(age*.012))); wave=(float)(.65+.3*Math.sin(age*.01)); }
            case "princess_blue","black_panther","doctor_strange","loki","barley" -> { pitch+=18*(float)Math.sin(dance*Math.PI)*w; wave=.6f; }
            case "princess_rose","merida","ellie","elastigirl","scarlet_witch" -> { moved=moved.side(0,-.18*Math.sin(dance*Math.PI)*w); pitch+=10*(float)Math.sin(dance*Math.PI)*w; wave=.34f; }
            case "princess_green","vanellope","jessie","pinocchio","miguel","peter_pan","linguini" -> { facing+=32*(float)(Math.sin(dance*Math.PI*4)*w); moved=moved.side(0,.22*Math.abs(Math.sin(age*.009))*w); }
            case "thor","mr_incredible","ralph" -> { pitch-=12*(float)Math.sin(dance*Math.PI)*w; wave=.96f; }
            case "sadness" -> { pitch+=15*(float)Math.sin(dance*Math.PI)*w; wave=.25f; }
            case "nick","judy","jack_skellington" -> { facing+=24*(float)(Math.sin(dance*Math.PI*2)*w); wave=.7f; }
            default -> {}
        }
        return new Step(moved,facing,pitch,(float)(defaultSwing*(1-w)+wave*w));
    }
}
