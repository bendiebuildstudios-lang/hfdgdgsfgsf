package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Bounded walker layout, independent of render or live world state. */
final class ParadeCast {
    record Walker(String role,double before,double after,double fraction,int side,double lateral,boolean flying,String hat){}
    private static final List<Walker> WALKERS=build();
    private ParadeCast(){}
    static List<Walker> walkers(){return WALKERS;}
    private static List<Walker> build(){
        var result=new ArrayList<Walker>();
        group(result,16,32,"mirabel","black_panther","princess_blue");
        group(result,32,48,"ralph","joy","marcher_c");
        group(result,48,64,"judy","thor","princess_gold");
        // 64–82 is a linked vehicle sequence, deliberately kept empty.
        group(result,82,98,"bo_peep","linguini","marcher_a");
        group(result,98,112,"pinocchio","merida","loki");
        group(result,112,128,"isabela","jack_skellington","princess_rose");
        group(result,128,144,"jessie","sadness","marcher_b");
        group(result,144,160,"nick","miguel","doctor_strange");
        group(result,160,176,"mr_incredible","ellie","princess_green");
        group(result,176,192,"elastigirl","scarlet_witch","marcher_b");
        group(result,192,208,"vanellope","peter_pan","barley");
        group(result,208,224,"marcher_c","marcher_a");
        return List.copyOf(result);
    }
    private static void group(List<Walker> result,double before,double after,String... roles){
        for(int i=0;i<roles.length;i++){
            String role=roles[i];int side=i==1?1:-1;
            double lateral=i==2?4.0:2.8, fraction=i==2?.56:i==0?.44:.50;
            String hat=role.startsWith("princess")?"accessory_crown":role.startsWith("marcher")?"accessory_bow":"";
            result.add(new Walker(role,before,after,fraction,side,lateral,role.equals("peter_pan"),hat));
        }
    }
    static double lift(Walker w,long elapsed,int index){
        double phase=elapsed*.004+index*1.27;
        return w.flying()?1.85+.95*Math.sin(phase):.09*Math.abs(Math.sin(phase*2));
    }
}
