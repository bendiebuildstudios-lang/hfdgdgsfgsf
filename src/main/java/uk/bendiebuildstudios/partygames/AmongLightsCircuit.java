package uk.bendiebuildstudios.partygames;

import java.util.Random;

/** Five independent binary switches. No Minecraft state is needed to test this protocol. */
final class AmongLightsCircuit {
    static final int SWITCH_COUNT=5, ALL_ON=(1<<SWITCH_COUNT)-1;
    private AmongLightsCircuit(){}
    static int randomBrokenMask(Random random){return random.nextInt(ALL_ON);}
    static int toggle(int mask,int index){
        if(index<0||index>=SWITCH_COUNT)return mask&ALL_ON;
        return (mask^(1<<index))&ALL_ON;
    }
    static boolean repaired(int mask){return mask==ALL_ON;}
    static String target(int round,int cycle,int index){return round+":"+cycle+":"+index;}
    static int parseTarget(String value,int round,int cycle){
        if(value==null||value.length()>40)return -1;
        String[] fields=value.split(":",-1);
        if(fields.length!=3)return -1;
        try{
            if(Integer.parseInt(fields[0])!=round||Integer.parseInt(fields[1])!=cycle)return -1;
            int index=Integer.parseInt(fields[2]);
            return index>=0&&index<SWITCH_COUNT?index:-1;
        }catch(NumberFormatException ex){return -1;}
    }
}
