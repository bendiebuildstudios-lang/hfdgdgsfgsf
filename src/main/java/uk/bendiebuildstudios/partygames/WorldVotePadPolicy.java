package uk.bendiebuildstudios.partygames;

/** Pure step edge: starting already on a pad never votes, leaving arms the next entry. */
final class WorldVotePadPolicy {
    record Step(String previous,boolean armed){}
    record Transition(Step state,String vote){}
    static Step idle(){return new Step("",false);}
    static Transition move(Step prior,String map,boolean eligible){
        String current=map==null?"":map;
        if(!eligible)return new Transition(idle(),"");
        if(!prior.armed())return new Transition(new Step(current,current.isBlank()),"");
        String vote=!current.isBlank()&&!current.equals(prior.previous())?current:"";
        return new Transition(new Step(current,true),vote);
    }
    static boolean contains(double x,double y,double z,double px,double py,double pz){return Math.abs(x-px)<=.47&&Math.abs(y-py)<=.32&&Math.abs(z-pz)<=.47;}
    private WorldVotePadPolicy(){}
}
