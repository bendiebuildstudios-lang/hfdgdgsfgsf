package uk.bendiebuildstudios.partygames;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import com.google.gson.JsonParser;

public final class RideAutoImportSmoke {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static final byte[] AUDIO="OggS-synthetic-auto-import-test".getBytes(StandardCharsets.UTF_8);
    static byte[] cover(){
        try{var image=new java.awt.image.BufferedImage(2,2,java.awt.image.BufferedImage.TYPE_INT_ARGB);image.setRGB(0,0,0xffee55aa);var out=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"png",out);return out.toByteArray();}catch(Exception ex){throw new IllegalStateException(ex);}
    }
    static Map<String,byte[]> entries(String title){
        String info="{\"_version\":\"2.0.0\",\"_songName\":\""+title+"\",\"_songAuthorName\":\"Synthetic Test\",\"_beatsPerMinute\":120,\"_songFilename\":\"audio.egg\",\"coverImageFilename\":\"missing.jpg\",\"_difficultyBeatmapSets\":[{\"_beatmapCharacteristicName\":\"Standard\",\"_difficultyBeatmaps\":[{\"_difficulty\":\"Normal\",\"_beatmapFilename\":\"Normal.dat\"}]}]}";
        String chart="{\"_version\":\"2.0.0\",\"_notes\":[{\"_time\":1,\"_type\":0},{\"_time\":2,\"_type\":1},{\"_time\":3,\"_type\":0}]}";
        return Map.of("info.dat",info.getBytes(StandardCharsets.UTF_8),"Normal.dat",chart.getBytes(StandardCharsets.UTF_8),"audio.egg",AUDIO,"Cover.PNG",cover());
    }
    static void zip(Path p,String title)throws Exception{
        try(var out=new ZipOutputStream(Files.newOutputStream(p))){for(var e:entries(title).entrySet()){out.putNextEntry(new ZipEntry(e.getKey()));out.write(e.getValue());out.closeEntry();}}
    }
    static void folder(Path p,String title)throws Exception{Files.createDirectories(p);for(var e:entries(title).entrySet())Files.write(p.resolve(e.getKey()),e.getValue());}
    static long count(Path chart)throws Exception{try(var files=Files.list(chart)){return files.filter(p->p.getFileName().toString().endsWith(".json")).count();}}
    static void stateChecks(){
        var state=RideAutoImportState.create();check(!state.stable("a.zip","1",0));check(!state.stable("a.zip","1",1000));check(state.stable("a.zip","1",2000));state.handled("a.zip");check(!state.stable("a.zip","1",9000));check(!state.stable("a.zip","2",10000));check(state.stable("a.zip","2",12000));state.retain(List.of());check(!state.stable("a.zip","2",15000));
        check(!RideAutoImportState.validName("../bad.zip")&&!RideAutoImportState.validName("C:\\bad.zip")&&RideAutoImportState.validName("My map (1).zip"));
        check(state.firstBad("bad","error")&&!state.firstBad("bad","error")&&state.firstBad("bad","new error"));
    }
    public static void main(String[] args)throws Exception{
        stateChecks();Path charts=Path.of(args[0],"songs"),imports=charts.resolve("imports");Files.createDirectories(imports);
        Path top=imports.resolve("first.zip");zip(top,"Test One");String fingerprint=RideAutoImportState.fingerprint(imports,"first.zip");
        check(RideAutoImport.scan(charts,imports,Set.of(),0)==null);
        var one=RideAutoImport.scan(charts,imports,Set.of(),2000);check(one!=null&&one.imported()&&count(charts)==1);
        check(Arrays.equals(Files.readAllBytes(charts.resolve(one.id()+".ogg")),AUDIO));check(Arrays.equals(Files.readAllBytes(charts.resolve(one.id()+".cover")),cover()));
        check(JsonParser.parseString(Files.readString(charts.resolve(one.id()+".json"))).getAsJsonObject().get("importSourceFingerprint").getAsString().equals(fingerprint));
        var restored=RideAutoImportState.create();restored.load(charts.resolve("auto-beatsaber-receipts.properties"));check(restored.recorded(fingerprint));
        Files.delete(charts.resolve(one.id()+".cover"));Files.copy(top,imports.resolve("renamed.zip"));check(RideAutoImportState.fingerprint(imports,"renamed.zip").equals(fingerprint));
        check(RideAutoImport.scan(charts,imports,Set.of(),3000)==null);var repaired=RideAutoImport.scan(charts,imports,Set.of(),5000);check(repaired!=null&&repaired.repaired()&&repaired.id().equals(one.id())&&count(charts)==1&&Arrays.equals(Files.readAllBytes(charts.resolve(one.id()+".cover")),cover()));
        folder(imports.resolve("same-extracted"),"Test One");check(RideAutoImport.scan(charts,imports,Set.of(),6000)==null);check(RideAutoImport.scan(charts,imports,Set.of(),8000)==null&&count(charts)==1);
        folder(imports.resolve("another"),"Test Two");check(RideAutoImport.scan(charts,imports,Set.of(),9000)==null);var two=RideAutoImport.scan(charts,imports,Set.of(),11000);check(two!=null&&two.imported()&&count(charts)==2);
        Files.writeString(imports.resolve("broken.zip"),"bad zip");check(RideAutoImport.scan(charts,imports,Set.of(),12000)==null);var bad=RideAutoImport.scan(charts,imports,Set.of(),14000);check(bad!=null&&!bad.imported()&&bad.error()!=null);check(RideAutoImport.scan(charts,imports,Set.of(),16000)==null);
        zip(imports.resolve("broken.zip"),"Test Three");check(RideAutoImport.scan(charts,imports,Set.of(),17000)==null);var three=RideAutoImport.scan(charts,imports,Set.of(),19000);check(three!=null&&three.imported()&&count(charts)==3);
        zip(imports.resolve("manual.zip"),"Manual Silent");var manual=RideAutoImport.manual(charts,imports,"manual.zip",Set.of(),false);check(manual.suppliedAudio()==null&&!Files.exists(charts.resolve(manual.id()+".ogg")));
        check(RideAutoImport.scan(charts,imports,Set.of(),20000)==null);check(RideAutoImport.scan(charts,imports,Set.of(),22000)==null&&count(charts)==4);
        System.out.println("Auto import: stable ZIP/folder, exact local supplied bytes, persistent receipts, rename/extracted dedup, failed-source recovery, chart-only manual choice and retained-cover restoration passed");
    }
}
