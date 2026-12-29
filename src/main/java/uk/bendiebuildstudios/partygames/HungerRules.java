package uk.bendiebuildstudios.partygames;

import java.util.List;
import java.util.HashSet;
import java.util.Random;

/** Pure match rules, shared with regression tests. No Minecraft server mutation. */
final class HungerRules {
    private HungerRules(){}
    record Vitals(int health,int shield){}
    static Vitals damage(int health,int shield,int amount){
        amount=Math.max(0,amount);int absorbed=Math.min(shield,amount);
        return new Vitals(Math.max(0,health-(amount-absorbed)),Math.max(0,shield-absorbed));
    }
    static Vitals heal(int health,int shield,int hp,int sp){
        return new Vitals(Math.min(20,Math.max(0,health+Math.max(0,hp))),Math.min(20,Math.max(0,shield+Math.max(0,sp))));
    }
    static <T> boolean allOnDistinctPads(List<T> participantPads,List<T> registered){
        return !participantPads.isEmpty() && participantPads.stream().noneMatch(java.util.Objects::isNull)
            && registered.containsAll(participantPads) && new HashSet<>(participantPads).size()==participantPads.size();
    }
    static int chooseRarity(boolean rare,boolean[] available,Random random){
        int[] weights=rare?new int[]{10,20,32,24,10,4}:new int[]{55,28,12,4,1,1};
        int total=0;for(int r=0;r<weights.length;r++)if(available[r])total+=weights[r];
        if(total==0)return -1;
        int roll=random.nextInt(total);
        for(int r=0;r<weights.length;r++)if(available[r]&&(roll-=weights[r])<0)return r;
        return -1;
    }
}
