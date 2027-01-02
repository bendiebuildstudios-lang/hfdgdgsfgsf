package uk.bendiebuildstudios.partygames;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.IntStream;

/** Shared practice names reuse seamlessly without replacing independent spawn positions. */
public final class PracticeBotRosterSmoke {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        var roster=new LinkedHashMap<String,String>();
        PracticeBotRoster.remember(roster,"Alex");PracticeBotRoster.remember(roster,"alex");PracticeBotRoster.remember(roster,"Sam Green");
        PracticeBotRoster.remember(roster,"");PracticeBotRoster.remember(roster,"!!!!!");
        check(roster.values().stream().toList().equals(List.of("Alex","Sam Green")),"shared name migration deduplicates case and rejects invalid names");
        check(PracticeBotRoster.names(List.of("Sam GREEN","Bot 1"),roster.values()).equals(List.of("Sam GREEN","Bot 1","Alex")),"local map aliases retain priority");
        check(PracticeBotRoster.firstFree(List.of(1,3),16)==2,"reuse free slot without altering existing positions");
        check(PracticeBotRoster.firstFree(IntStream.rangeClosed(1,16).boxed().toList(),16)==0,"full HG roster refuses new positions");
        check(PracticeBotRoster.autoName(1,List.of("bot 1","BOT 2")).equals("Bot 3"),"automatic names are unique");
        check(PracticeBotRoster.valid("Sam Green")&&!PracticeBotRoster.valid("a".repeat(25)),"nickname limit");
        System.out.println("Shared bot naming, migration deduplication and independent slots passed.");
    }
}
