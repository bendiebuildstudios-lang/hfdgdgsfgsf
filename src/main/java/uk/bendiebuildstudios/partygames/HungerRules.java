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
    /** Prefer merging into a partial stack over spending an empty hotbar slot. */
    static int stackSlot(String[] slots,int[] counts,String id,int limit){
        for(int i=0;i<slots.length;i++)if(id.equals(slots[i])&&counts[i]>0&&counts[i]<limit)return i;
        for(int i=0;i<slots.length;i++)if("EMPTY".equals(slots[i])||counts[i]<=0)return i;
        return -1;
    }
    static int secondsToTicks(double seconds){
        if(!Double.isFinite(seconds)||seconds<0||seconds>30)throw new IllegalArgumentException("Seconds must be 0–30");
        return (int)Math.round(seconds*20);
    }
    static double stepDistance(double remaining,double speed){return Math.max(0,Math.min(remaining,speed));}
    static <T> boolean allOnDistinctPads(List<T> participantPads,List<T> registered){
        return !participantPads.isEmpty() && participantPads.stream().noneMatch(java.util.Objects::isNull)
            && registered.containsAll(participantPads) && new HashSet<>(participantPads).size()==participantPads.size();
    }
    static boolean potionLoot(String itemId,String name,boolean shieldDrink){
        if(shieldDrink)return true;
        String item=itemId==null?"":itemId.toLowerCase(java.util.Locale.ROOT);
        String title=name==null?"":name.toLowerCase(java.util.Locale.ROOT);
        return item.equals("minecraft:potion")||item.equals("minecraft:splash_potion")||item.equals("minecraft:lingering_potion")||item.equals("minecraft:glass_bottle")||title.contains("potion");
    }
    static boolean allowPotionDrop(boolean rare,Random random){return random.nextInt(100)<(rare?15:8);}
    static int chooseRarity(boolean rare,boolean[] available,Random random){
        int[] weights=rare?new int[]{10,20,32,24,10,4}:new int[]{55,28,12,4,1,1};
        int total=0;for(int r=0;r<weights.length;r++)if(available[r])total+=weights[r];
        if(total==0)return -1;
        int roll=random.nextInt(total);
        for(int r=0;r<weights.length;r++)if(available[r]&&(roll-=weights[r])<0)return r;
        return -1;
    }
}
