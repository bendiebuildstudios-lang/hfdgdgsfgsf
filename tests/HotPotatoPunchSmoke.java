package uk.bendiebuildstudios.partygames;
public final class HotPotatoPunchSmoke {
    public static void main(String[] args){
        if(!HotPotatoPunchPolicy.externalObservation(true,true,"server:1234")||
            HotPotatoPunchPolicy.externalObservation(false,true,"server:1234")||
            HotPotatoPunchPolicy.externalObservation(true,false,"server:1234")||
            HotPotatoPunchPolicy.externalObservation(true,true,"relay-member")||
            HotPotatoPunchPolicy.externalObservation(true,true,null))
            throw new AssertionError("External swings must be restricted to authoritative practice carrier");
        if(HotPotatoPunchPolicy.REACH>5||HotPotatoPunchPolicy.AIM_PADDING>.3||HotPotatoPunchPolicy.RETRY_TICKS>2)throw new AssertionError("Practice ray tolerance too large");
        System.out.println("PASS: external Hot Potato swing observation policy");
    }
}
