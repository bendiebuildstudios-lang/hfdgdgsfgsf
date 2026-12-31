package uk.bendiebuildstudios.partygames;
import java.util.Random;

public final class AmongLightsCircuitSmoke {
    private static int tests;
    private static void check(boolean test,String message){tests++;if(!test)throw new AssertionError(message);}
    public static void main(String[] args){
        int all=AmongLightsCircuit.ALL_ON;
        Random random=new Random(42);
        for(int i=0;i<500;i++){
            int mask=AmongLightsCircuit.randomBrokenMask(random);
            check(mask>=0&&mask<all,"Every fresh puzzle starts broken");
        }
        for(int mask=0;mask<=all;mask++){
            check(AmongLightsCircuit.repaired(mask)==(mask==all),"Only all five ON repairs lights");
            for(int a=0;a<5;a++){
                int toggled=AmongLightsCircuit.toggle(mask,a);
                check(toggled==(mask^(1<<a)),"Only selected switch changes");
                check(AmongLightsCircuit.toggle(toggled,a)==mask,"An opposite player can undo a switch");
                for(int b=0;b<5;b++)
                    check(AmongLightsCircuit.toggle(toggled,b)==AmongLightsCircuit.toggle(AmongLightsCircuit.toggle(mask,b),a),"Independent simultaneous flips commute");
            }
            for(int a=0;a<5;a++){
                String payload=AmongLightsCircuit.target(12,87,a);
                check(AmongLightsCircuit.parseTarget(payload,12,87)==a,"Current puzzle click accepted");
                check(AmongLightsCircuit.parseTarget(payload,13,87)==-1,"Old round ignored");
                check(AmongLightsCircuit.parseTarget(payload,12,88)==-1,"Old sabotage ignored");
            }
        }
        for(String bad:new String[]{"","12:87:5","12:87:-1","12:87:1:5","12,87,3","12:87:foo",null})
            check(AmongLightsCircuit.parseTarget(bad,12,87)==-1,"Invalid packet refused");
        System.out.println("Among Us lights switch smoke: "+tests+" checks passed");
    }
}
