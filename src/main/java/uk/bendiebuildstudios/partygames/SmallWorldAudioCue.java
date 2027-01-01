package uk.bendiebuildstudios.partygames;

/** Route-relative cue selection for the two independent Small World layouts.
 * All keys use the same user-supplied recording, edited into shared scene clips. */
final class SmallWorldAudioCue {
    record Cue(String key,long durationMs) {}
    private static final long END=878_602L;
    private static final Cue LOAD=new Cue("load",18_000), DISPATCH=new Cue("dispatch",22_000),
        GREETING=new Cue("greeting",65_000), NORTH=new Cue("north",28_000),
        EUROPE=new Cue("europe",65_000), DROP_A=new Cue("drop_a",12_000),
        PALACE=new Cue("palace",30_000), DROP_B=new Cue("drop_b",10_000),
        ASIA=new Cue("asia",45_000), INDIA=new Cue("india",30_000), EGYPT=new Cue("egypt",15_000),
        AFRICA=new Cue("africa",70_000), OCEANIA=new Cue("oceania",70_000), TROPICAL=new Cue("tropical",50_000),
        LATIN=new Cue("latin",55_000), NORTH_AM=new Cue("north_am",50_000), FINALE=new Cue("finale",95_000),
        LIFT=new Cue("lift",50_000), RETURN=new Cue("return",20_000), EXIT=new Cue("exit",78_602);
    static Cue at(long ms,long duration,boolean test){
        long t=Math.max(0,Math.min(END,Math.round(ms*(double)END/Math.max(1,duration))));
        if(t<18_000)return LOAD;
        if(test){
            if(t<95_000)return NORTH;if(t<198_000)return EUROPE;
            if(t<210_000)return DROP_A;if(t<240_000)return ASIA;if(t<250_000)return DROP_B;
            if(t<295_000)return INDIA;if(t<335_000)return EGYPT;if(t<455_000)return AFRICA;
            if(t<575_000)return OCEANIA;if(t<625_000)return LATIN;if(t<730_000)return NORTH_AM;
            if(t<780_000)return LIFT;if(t<800_000)return RETURN;if(t<865_000)return FINALE;return EXIT;
        }
        if(t<40_000)return DISPATCH;if(t<105_000)return GREETING;if(t<133_000)return NORTH;
        if(t<198_000)return EUROPE;if(t<210_000)return DROP_A;if(t<240_000)return PALACE;
        if(t<250_000)return DROP_B;if(t<295_000)return ASIA;if(t<325_000)return INDIA;
        if(t<340_000)return EGYPT;if(t<410_000)return AFRICA;if(t<480_000)return OCEANIA;
        if(t<530_000)return TROPICAL;if(t<585_000)return LATIN;if(t<635_000)return NORTH_AM;
        if(t<730_000)return FINALE;if(t<780_000)return LIFT;if(t<800_000)return RETURN;return EXIT;
    }
    static String event(Cue cue){return "events/small_world_"+cue.key();}
    private SmallWorldAudioCue(){}
}
