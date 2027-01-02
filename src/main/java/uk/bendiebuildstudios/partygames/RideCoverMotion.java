package uk.bendiebuildstudios.partygames;

/** Stack cover transition: forward overlays a stationary cover; reverse uncovers it. */
final class RideCoverMotion {
    static final long DURATION_NS=360_000_000L;
    record Frame(double x,double size,boolean selected){}
    record Stack(Frame underneath,Frame top){}
    private RideCoverMotion(){}
    static double progress(long elapsed){return Math.max(0,Math.min(1,elapsed/(double)DURATION_NS));}
    static Stack stack(int direction,double p,double center,double distance,double large,double side){
        p=Math.max(0,Math.min(1,p));double ease=p*p*(3-2*p);
        var base=new Frame(center,large,direction<0);
        // Incoming card slides onto the old one, which does not drift. In reverse,
        // the previous album is already underneath and the top card peels right.
        double travel=direction<0?ease:1-ease;
        return new Stack(base,new Frame(center+distance*travel,large-(large-side)*travel,direction>0));
    }
}
