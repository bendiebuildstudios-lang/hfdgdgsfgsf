package uk.bendiebuildstudios.partygames;

final class PartyMysteryRules {
    static final int PRICE=10;
    static boolean armed(String role,int gold){
        return "INNOCENT".equals(role)&&gold==PRICE;
    }
    static boolean lethal(boolean bow,String target){
        return target!=null&&(!bow||"KILLER".equals(target));
    }
    static int killerIndex(int participants,int local,boolean solo,String preference,java.util.Random rng){
        if(solo&&local>=0){
            if("killer".equals(preference))return local;
            if("innocent".equals(preference))return (local+1+rng.nextInt(participants-1))%participants;
        }
        return rng.nextInt(participants);
    }
}
