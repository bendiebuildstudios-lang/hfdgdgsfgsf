package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Deterministic, world-independent shooting-gallery targets and score. */
final class ToyManiaRules {
    enum Scene {
        PRACTICE("Practice gallery","Woody","parade_woody","Aim at the targets and pull the string!",2500,13000,0xffef393c,0xff40b5e5,0xffffd45f),
        FARM("Farmyard splash","Hamm","parade_woody","Hit the moving ducks before they float away!",27000,35000,0xffb14532,0xff9de8ee,0xfff1cb48),
        VOLCANO("Balloon blast","Rex","parade_buzz","Pop the rising balloons. Small ones are worth more!",6000,33000,0xfff96937,0xff354e3d,0xff7ce973),
        PLATES("Plate smash","Army crew","parade_jessie","Break the plates! Look for the golden ones.",11000,33000,0xffd1a57d,0xff60afd5,0xffffd33f),
        ROCKET("Space ring toss","Buzz","parade_buzz","Send rings through the alien targets!",8000,32000,0xff8272db,0xff291b5c,0xff4cecb8),
        CARNIVAL("Carnival showdown","Woody","parade_woody","Final round! Keep your streak and aim for the bonus targets!",21000,79000,0xffed5364,0xff7038a6,0xffffcf4e);
        final String title,host,skin,caption;
        final long transition,duration; final int frame,back,accent;
        Scene(String title,String host,String skin,String caption,long transition,long duration,int frame,int back,int accent){this.transition=transition;this.title=title;this.host=host;this.skin=skin;this.caption=caption;this.duration=duration;this.frame=frame;this.back=back;this.accent=accent;}
    }
    static final long TRANSITION=3000;
    /** Render-only route in the fixed 10-block ride room. All coordinates are
     * local and match the live targets at docking. Door leaves hinge outward. */
    static final double DOOR_HINGE_X=3.67,DOOR_LEAF_WIDTH=3.67;
    record TravelFrame(double departX,double arrivalZ,double doorZ,double doorAngle,boolean doorVisible,boolean arrivalVisible){}
    static double ease(double p){p=Math.max(0,Math.min(1,p));return p*p*(3-2*p);}
    static TravelFrame travel(double progress,int side){
        double p=Math.max(0,Math.min(1,progress));
        double departure=side*9.6*ease(p/.20),arrival=.25*(1-ease((p-.20)/.80));
        double opening=90*ease((p-.20)/.22);
        double door=2.87-6.70*ease((p-.42)/.48);
        return new TravelFrame(departure,arrival,door,opening,p>=.20&&p<.97,p>=.20);
    }
    /** Inner edge of either hinged leaf: at ninety degrees both leaves sit
     * beside their jamb and the complete 7.34-wide doorway clears the cart. */
    static double doorInnerEdge(double angle){return DOOR_HINGE_X-DOOR_LEAF_WIDTH*Math.cos(Math.toRadians(angle));}
    static final double SPACE_BUZZ_X=-1.78,SPACE_ALIEN_X=1.78;
    static double audienceStrokeX(double center,int chars,double pixel,int start,double width){return center+(chars*6-1)*pixel/2-start*pixel-width;}
    static final List<Scene> SCENES=List.of(Scene.values());
    record Cue(Scene scene,int index,long elapsed,long left,boolean transition,double spin,boolean done) {}
    record Target(int id,double x,double y,double z,double size,int points,int color) {
        Target { if(size<=0||points<=0)throw new IllegalArgumentException("Invalid target"); }
    }
    record Hit(Target target,int score,int streak) {}
    private static final int[] COLORS={0xffff5168,0xff44c8ff,0xffffd14a,0xff83ed70,0xffdc81ff,0xffff9860};
    enum ViewMode { THREE_D,SCREEN; static ViewMode parse(String value){return "screen".equalsIgnoreCase(value)?SCREEN:THREE_D;} }
    static final double SCREEN_TARGET_Z=3.62,SCREEN_FACE_Z=SCREEN_TARGET_Z-.14;
    private final ViewMode view;
    ToyManiaRules(){this(ViewMode.THREE_D);}
    ToyManiaRules(ViewMode view){this.view=view==null?ViewMode.THREE_D:view;}
    ViewMode view(){return view;}
    /** Screen art is only revealed on a live, physically docked gallery cue. */
    static boolean screenVisible(ViewMode mode,Cue cue,boolean active){return mode==ViewMode.SCREEN&&active&&cue!=null&&!cue.transition()&&!cue.done();}
    /** Dino and Army Men stop scoring before the original room exit; audio and travel remain untouched. */
    static long shootingLeft(Cue c){return c.transition()||c.done()?0:Math.max(0,c.left()-switch(c.scene()){case VOLCANO->7000;case PLATES->4000;default->0;});}
    static boolean shootingOpen(Cue c){return shootingLeft(c)>0;}
    boolean canShoot(long ms){return ms>=0&&shootingOpen(cue(ms));}
    private final HashSet<Integer> destroyed=new HashSet<>();
    private int sceneIndex=-1,score,shots,hits,streak,bestStreak,lastPoints;
    long duration(){long total=0;for(Scene s:SCENES)total+=s.duration+s.transition;return total;}
    Cue cue(long ms){
        long remaining=Math.max(0,ms);
        for(int i=0;i<SCENES.size();i++){
            Scene s=SCENES.get(i);
            if(remaining<s.transition){double p=Math.min(1,remaining/(double)Math.min(s.transition,4000));double smooth=p*p*(3-2*p);return new Cue(s,i,remaining,s.duration,true,-180*(1-smooth),false);}
            remaining-=s.transition;
            if(remaining<s.duration)return new Cue(s,i,remaining,s.duration-remaining,false,0,false);
            remaining-=s.duration;
        }
        return new Cue(Scene.CARNIVAL,SCENES.size()-1,Scene.CARNIVAL.duration,0,false,0,true);
    }
    void advance(long ms){Cue c=cue(ms);if(c.index!=sceneIndex){sceneIndex=c.index;destroyed.clear();streak=0;}}
    private int color(int slot,int wave){return COLORS[Math.floorMod(slot+wave,COLORS.length)];}
    private static double wrap(double n,double length){return n-Math.floor(n/length)*length;}
    private static double clamp(double v,double a,double b){return Math.max(a,Math.min(b,v));}
    List<Target> targets(long ms){
        Cue c=cue(ms);if(ms<0||!shootingOpen(c))return List.of();advance(ms);
        long t=c.elapsed;ArrayList<Target> result=new ArrayList<>();
        int slots=switch(c.scene){case PRACTICE->10;case FARM->9;case VOLCANO->10;case PLATES->12;case ROCKET->9;case CARNIVAL->15;};
        for(int slot=0;slot<slots;slot++){
            long life=switch(c.scene){case PRACTICE->4500;case FARM->6500;case VOLCANO->5300;case PLATES->4000;case ROCKET->5000;case CARNIVAL->3600;};
            long shift=slot*673L;int wave=(int)((t+shift)/life);double p=(double)((t+shift)%life)/life;
            int id=1000*slot+wave;if(destroyed.contains(id))continue;
            double x,y,z=view==ViewMode.SCREEN?SCREEN_TARGET_Z:3.45+((slot%3)*.13),size;int points;
            switch(c.scene){
                case PRACTICE->{x=(slot%5-2)*1.18;y=-.54+(slot/5)*1.13+.07*Math.sin(t*.004+slot);size=.76;points=100;}
                case FARM->{int row=slot%3;double q=wrap(p+(slot/3)/3d,1);x=(row%2==0?1:-1)*(q*6.1-3.05);y=-.73+row*.77+.09*Math.sin(t*.008+slot);size=.62;points=row==2?300:100+row*100;}
                case VOLCANO->{x=(slot%5-2)*1.12+.18*Math.sin(t*.002+slot);y=-1.15+2.58*wrap(p+(slot/5)*.5,1);size=.56+.22*(slot%3==0?1:0);points=size<.7?400:200;}
                case PLATES->{int row=slot/4;double q=wrap(p+(slot%4)*.25,1);x=(q*6.1-3.05)*(row%2==0?1:-1);y=-.79+row*.78+.15*Math.sin(p*Math.PI*2);size=slot%5==0?.50:.62;points=slot%5==0?500:200;}
                case ROCKET->{double angle=p*Math.PI*2+slot*2*Math.PI/slots;x=Math.cos(angle)*(1.1+slot%3*.72);y=.25+Math.sin(angle)*(0.84+slot%3*.3);size=.56;points=slot%4==0?600:300;}
                case CARNIVAL->{int row=slot/5;x=(slot%5-2)*1.16+.23*Math.sin(p*Math.PI*2+slot);y=-.73+row*.88+.18*Math.sin(t*.004+slot);size=slot%5==0?.46:.62;points=slot%5==0?1000:row==2?500:200;}
                default->throw new IllegalStateException();
            }
            y=clamp(y,-1.15,1.55);x=clamp(x,-3.25,3.25);
            int col=points>=500?0xffffdc56:color(slot,wave);
            result.add(new Target(id,x,y,z,size,points,col));
        }
        return List.copyOf(result);
    }
    static double rayDistance(double ox,double oy,double oz,double dx,double dy,double dz,Target t){
        double mag=Math.sqrt(dx*dx+dy*dy+dz*dz);if(mag<1e-10)return Double.POSITIVE_INFINITY;
        dx/=mag;dy/=mag;dz/=mag;
        // Forgiving face-aligned target bounds shared by rendering and input.
        if(dz<=.0001)return Double.POSITIVE_INFINITY;double distance=(t.z-.14-oz)/dz;
        if(distance<0||distance>12)return Double.POSITIVE_INFINITY;
        double x=ox+dx*distance-t.x,y=oy+dy*distance-t.y;
        return Math.abs(x)<=t.size*.58&&Math.abs(y)<=t.size*.58?distance:Double.POSITIVE_INFINITY;
    }
    Target aim(long ms,double ox,double oy,double oz,double dx,double dy,double dz){
        Target best=null;double nearest=Double.POSITIVE_INFINITY;
        for(Target t:targets(ms)){double d=rayDistance(ox,oy,oz,dx,dy,dz,t);if(d<nearest){best=t;nearest=d;}}
        return best;
    }
    Hit fire(long ms,double ox,double oy,double oz,double dx,double dy,double dz){
        Cue c=cue(ms);if(ms<0||!shootingOpen(c))return null;shots++;
        Target target=aim(ms,ox,oy,oz,dx,dy,dz);
        if(target==null){streak=0;lastPoints=0;return null;}
        if(!destroyed.add(target.id))return null;
        hits++;streak++;bestStreak=Math.max(bestStreak,streak);lastPoints=target.points*Math.min(3,1+streak/8);score+=lastPoints;
        return new Hit(target,lastPoints,streak);
    }
    int score(){return score;}int shots(){return shots;}int hits(){return hits;}int streak(){return streak;}int bestStreak(){return bestStreak;}
    int lastPoints(){return lastPoints;}int accuracy(){return shots==0?0:(int)Math.round(100d*hits/shots);}
}

