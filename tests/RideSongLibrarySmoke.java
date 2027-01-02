package uk.bendiebuildstudios.partygames;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class RideSongLibrarySmoke {
    static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    interface Check {void run()throws Exception;}
    static void rejects(Check c)throws Exception{try{c.run();throw new AssertionError("Expected invalid library data to be rejected");}catch(java.io.IOException expected){}}
    public static void main(String[] args)throws Exception{
        String sample="{\"id\":\"practice_test\",\"title\":\"Test\",\"durationMs\":5000,\"charts\":{\"normal\":[{\"ms\":1000,\"side\":0}]}}";
        String hash=RideSongLibrary.sha(bytes(sample)),audio=RideSongLibrary.sha(bytes("local supplied test bytes"));
        String catalog="{\"version\":1,\"charts\":[{\"id\":\"practice_test\",\"authorized\":true,\"chartSha256\":\""+hash+"\",\"localAudioSha256\":\""+audio+"\"}]}";
        var entry=RideSongLibrary.parseIndex(bytes(catalog)).get(0);
        if(entry.shopPrice()!=0)throw new AssertionError("Existing chart must remain free");
        String priced=catalog.replace("\"authorized\":true","\"authorized\":true,\"shopPrice\":250");
        if(RideSongLibrary.parseIndex(bytes(priced)).get(0).shopPrice()!=250)throw new AssertionError("Explicit premium price not loaded");
        rejects(()->RideSongLibrary.parseIndex(bytes(priced.replace("250","-1"))));
        if(!RideSongLibrary.validateChart(bytes(sample),entry).get("audio").getAsString().isEmpty())throw new AssertionError("Remote chart was not silent");
        rejects(()->RideSongLibrary.parseIndex(bytes(catalog.replace("practice_test","../escape"))));
        rejects(()->RideSongLibrary.parseIndex(bytes(catalog.replace("true","false"))));
        rejects(()->RideSongLibrary.validateChart(bytes(sample+" "),entry));
        String illegal=sample.replace("\"title\":\"Test\"","\"title\":\"Test\",\"audio\":\"external_music\"");
        rejects(()->RideSongLibrary.validateChart(bytes(illegal),new RideSongLibrary.Entry("practice_test",RideSongLibrary.sha(bytes(illegal)),"")));
        Path dir=Files.createTempDirectory("ride-library-smoke-");
        try{
            Path cache=Files.createDirectory(dir.resolve("library-cache"));
            Files.write(cache.resolve("catalog.json"),bytes(catalog));Files.write(cache.resolve(hash+".json"),bytes(sample));
            Files.writeString(dir.resolve("practice_test.json"),"local edit");
            if(RideSongLibrary.load(dir).size()!=1||!RideSongLibrary.load(dir).get(0).get("audio").getAsString().isEmpty())throw new AssertionError("Missing audio not silent");
            Files.write(dir.resolve("practice_test.ogg"),bytes("wrong"));
            if(!RideSongLibrary.load(dir).get(0).get("audio").getAsString().isEmpty())throw new AssertionError("Wrong audio hash accepted");
            Files.write(dir.resolve("practice_test.ogg"),bytes("local supplied test bytes"));
            if(!RideSongLibrary.load(dir).get(0).get("audio").getAsString().equals("local_ride/practice_test"))throw new AssertionError("Matching local audio not enabled");
            if(!Files.readString(dir.resolve("practice_test.json")).equals("local edit"))throw new AssertionError("Local edit overwritten");
        }finally{try(var files=Files.walk(dir)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
        System.out.println("Song library: exact hashes, authorization, no traversal, silent fallback, local audio match and local edit preservation passed.");
    }
}
