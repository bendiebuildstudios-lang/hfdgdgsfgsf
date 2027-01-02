package uk.bendiebuildstudios.partygames;

import java.util.random.RandomGenerator;

/** Pure local cutscene geometry and observer policy. This does not eliminate
 * anyone; the host chooses a variant only after a validated virtual kill. */
final class AmongDeathSequence {
    static final int DURATION_MS=2200,SLASH=0,BLAST=1,TENDRIL=2,COUNT=3;
    record Layout(int left,int top,int right,int bottom,int center,int actorY,float scale){}
    record Motion(float attackerX,float victimX,float victimY,float victimRotation,float impact,float effect,float fade){}
    private AmongDeathSequence(){}
    static int choose(RandomGenerator rng){return rng.nextInt(COUNT);}
    static int variant(int variant){return Math.max(0,Math.min(COUNT-1,variant));}
    static boolean visible(String victim,String killer,String viewer,boolean deadBody,long age){
        return deadBody&&age>=0&&age<=DURATION_MS&&viewer!=null&&!viewer.isBlank()&&(viewer.equals(victim)||killer!=null&&!killer.isBlank()&&viewer.equals(killer));
    }
    private static float clamp(float n){return Math.max(0,Math.min(1,n));}
    private static float ease(float v){float f=clamp(v);return f*f*(3-2*f);}
    static Layout layout(int width,int height){
        int w=Math.max(1,width),h=Math.max(1,height);
        int panelW=Math.max(1,Math.min(w-4,Math.min(244,Math.max(100,w*52/100))));
        int bottom=Math.max(1,h-Math.min(18,Math.max(3,h/18)));
        int panelH=Math.max(1,Math.min(Math.max(1,bottom-h/2-1),Math.min(79,Math.max(44,h*26/100))));
        int cx=w/2,top=bottom-panelH;
        float scale=Math.max(.32f,Math.min(2.6f,Math.min((panelW-5)/74f,(panelH-12)/28f)));
        int actorY=top+Math.max(4,(panelH-16)/2);
        return new Layout(Math.max(0,cx-panelW/2),top,Math.min(w,cx+(panelW+1)/2),bottom,cx,actorY,scale);
    }
    static Motion motion(int variant,long millis){
        float ms=Math.max(0,Math.min(DURATION_MS,millis)),arrival=ease(ms/440f),impact=ease((ms-580)/360f),effect=clamp((ms-500)/460f),fade=1-ease((ms-1800)/400f);
        return switch(variant(variant)){
            case BLAST->new Motion(-28+9*arrival,-0+13+12*impact,3*impact,1.35f*impact,impact,effect,fade);
            case TENDRIL->new Motion(-29+12*arrival,11+8*impact,3*impact,1.24f*impact,impact,effect,fade);
            default->new Motion(-28+20*arrival-5*impact,11+8*impact,3*impact,1.28f*impact,impact,effect,fade);
        };
    }
}
