package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
/** Synthetic timing and archive safety checks; no bundled songs or audio used. */
public final class RideBeatSaberImportSmoke {
    private static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    private static void write(Path p,String s)throws Exception{Files.writeString(p,s,StandardCharsets.UTF_8);}
    private static void zip(Path path,Map<String,String> content)throws Exception{
        try(var z=new ZipOutputStream(Files.newOutputStream(path))){for(var e:content.entrySet()){z.putNextEntry(new ZipEntry(e.getKey()));z.write(e.getValue().getBytes(StandardCharsets.UTF_8));z.closeEntry();}}
    }
    private static final String INFO="""
        {"_version":"2.1.0","_songName":"Synthetic Test","_songAuthorName":"Test","_beatsPerMinute":120,
        "_songFilename":"ignored.egg","_difficultyBeatmapSets":[{"_beatmapCharacteristicName":"Standard","_difficultyBeatmaps":[{"_difficulty":"Expert","_beatmapFilename":"expert.dat"}]}]}
        """;
    private static final String V3="""
        {"version":"3.2.0","bpmEvents":[{"b":4,"m":60}],"colorNotes":[{"b":1,"c":0},{"b":1,"c":1},{"b":1.1,"c":1},{"b":5,"c":0}]}
        """;
    private static final String V2="""
        {"_version":"2.0.0","_notes":[{"_time":1,"_type":0},{"_time":2,"_type":1},{"_time":3,"_type":3}]}
        """;
    private static void rejected(Path dir,String name)throws Exception{try{RideBeatSaberImport.convert(dir,name,Set.of());throw new AssertionError("Accepted "+name);}catch(java.io.IOException expected){}}
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("ride-chart-smoke");
        try{
            Path folder=Files.createDirectory(root.resolve("Test Folder"));write(folder.resolve("Info.dat"),INFO);write(folder.resolve("expert.dat"),V3);
            // Deliberately invalid audio: chart import must never parse/copy it.
            write(folder.resolve("ignored.egg"),"not audio");
            var a=RideBeatSaberImport.convert(root,"Test Folder",Set.of());
            check(a.id().equals("import_synthetic_test")&&a.notes()==3&&a.difficulties()==1,"v3 spacing");
            var notes=a.chart().getAsJsonObject("charts").getAsJsonArray("expert");
            check(notes.get(0).getAsJsonObject().get("ms").getAsLong()==500&&notes.get(1).getAsJsonObject().get("ms").getAsLong()==500&&notes.get(2).getAsJsonObject().get("ms").getAsLong()==3000,"BPM timing and simultaneous opposite colors");
            check(a.chart().get("audio").getAsString().isBlank(),"audio ignored");
            check(a.chart().get("durationMs").getAsLong()==5500,"estimated duration");
            zip(root.resolve("Map zip.zip"),Map.of("nested/INFO.DAT",INFO,"nested/EXPERT.DAT",V2,"nested/ignored.egg","not audio"));
            var b=RideBeatSaberImport.convert(root,"Map zip.zip",Set.of(a.id()));
            check(b.id().equals(a.id()+"_2")&&b.notes()==2,"v2 bomb filtered and duplicate ID");
            check(RideBeatSaberImport.candidates(root).containsAll(List.of("Map zip.zip","Test Folder")),"suggested filenames");
            zip(root.resolve("unsafe.zip"),Map.of("Info.dat",INFO,"expert.dat",V2,"../evil","not safe"));rejected(root,"unsafe.zip");
            zip(root.resolve("multiple.zip"),Map.of("Info.dat",INFO,"nested/Info.dat",INFO,"expert.dat",V2));rejected(root,"multiple.zip");
            rejected(root,"../Test Folder");
            zip(root.resolve("v4.zip"),Map.of("Info.dat",INFO.replace("2.1.0","4.0.0"),"expert.dat",V2));rejected(root,"v4.zip");
            System.out.println("Ride Beat Saber chart-only import smoke checks passed");
        }finally{try(var walk=Files.walk(root)){for(var p:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    }
}
