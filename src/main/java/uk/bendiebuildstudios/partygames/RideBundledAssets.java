package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Only user-supplied recordings, covers and timed captions already included in this JAR.
 * No network, no reconstruction, no writes to the user's local config.
 * Resource audio is split into transport-sized parts, then verified byte-for-byte on read. */
final class RideBundledAssets {
    private static final String ROOT="/assets/partygames/ride/bundled/";
    private static final int PART=524288;
    private record Audio(int size,String sha256){}
    private static final Map<String,Audio> AUDIO=Map.of(
        "import_barbie_girl",new Audio(4157970,"6fa7d5a40c4e95533e13793f53c53e445bb33fcf8c5031f6377bae9d0e37003e"),
        "import_i_think_i_m_okay",new Audio(2964622,"cb53832e417431f87bf6c6e0c44617c37c0b928b81a4d59848defb6aa0edf4de"),
        "import_eye_of_the_tiger",new Audio(4567139,"e5d71186b212eb6cdbca13ea5b1e2d10c8c79198bf7069eb89b410d02e11b1ca"));
    private static final Map<String,String> ALIASES=Map.ofEntries(
        Map.entry("bs_487aa","import_empty_out_your_pockets"),Map.entry("bs_d91b","import_sunflower"),Map.entry("bs_770","import_sorry"),
        Map.entry("bs_4324c","import_lucid_dreams"),Map.entry("bs_167ec","import_robbery"),Map.entry("bs_3742e","import_what_just_happened"),
        Map.entry("bs_54a47","import_thousand_miles"),Map.entry("bs_4228a","import_nights_like_this"),Map.entry("bs_29464","import_stay"),
        Map.entry("bs_101b0","import_lucid_dreams_2"),Map.entry("bs_8092","import_beauty_and_a_beat"),Map.entry("bs_306fe","import_goodbyes"),
        Map.entry("bs_6ee0","import_circles"),Map.entry("bs_3db3b","import_everything_is_not_what_i"),Map.entry("bs_2b70f","import_come_go"),
        Map.entry("bs_1d38a","import_stay_2"),Map.entry("bs_623c","import_ransom"),Map.entry("bs_53397","import_siren_sounds"),
        Map.entry("bs_383e9","import_greedy"),Map.entry("bs_4b1c7","import_revolving_door"),Map.entry("bs_3fd67","import_godzilla"),Map.entry("bs_461f9","import_sports_car"));
    private RideBundledAssets(){}
    static String alias(String id){return id==null||!id.matches("[a-z0-9_-]{1,40}")?null:ALIASES.getOrDefault(id,id);}
    private static byte[] read(String relative,int max)throws IOException{
        try(var in=RideBundledAssets.class.getResourceAsStream(ROOT+relative)){
            if(in==null)return null;byte[] b=in.readNBytes(max+1);
            if(b.length==0||b.length>max)throw new IOException("Bundled asset size invalid");
            return b;
        }
    }
    static byte[] cover(String id)throws IOException{String key=alias(id);return key==null?null:read("covers/"+key+".cover.png",2_000_000);}
    static String lyrics(String id){
        String key=alias(id);if(key==null)return null;
        try{byte[] b=read("lyrics/"+key+".lrc",65536);return b==null?null:new String(b,StandardCharsets.UTF_8);}
        catch(IOException ignored){return null;}
    }
    static boolean hasAudio(String id){return id!=null&&AUDIO.containsKey(id);}
    static byte[] audio(String id)throws IOException{
        Audio asset=AUDIO.get(id);if(asset==null)throw new IOException("No supplied local or bundled audio");
        ByteArrayOutputStream out=new ByteArrayOutputStream(asset.size());
        for(int n=0,remaining=asset.size();remaining>0;n++){
            int expected=Math.min(remaining,PART);byte[] part=read("audio/"+id+"/"+n+".part",expected);
            if(part==null||part.length!=expected)throw new IOException("Bundled Ogg part missing or damaged");
            out.write(part);remaining-=expected;
        }
        byte[] bytes=out.toByteArray();
        try{String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            if(!hash.equals(asset.sha256()))throw new IOException("Bundled audio hash mismatch");
        }catch(java.security.NoSuchAlgorithmException e){throw new IOException("Audio verification unavailable",e);}
        return bytes;
    }
}
