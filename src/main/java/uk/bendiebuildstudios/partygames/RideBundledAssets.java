package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Only user-supplied recordings, covers and timed captions already included in this JAR.
 * No network, no reconstruction, no writes to the user's local config.
 * Resource audio is split into transport-sized parts, then verified byte-for-byte on read. */
final class RideBundledAssets {
    private static final String ROOT="/assets/partygames/ride/bundled/";
    private static final int PART=524288;
    private record Audio(int size,String sha256,int partSize){Audio(int size,String sha256){this(size,sha256,PART);}}
    private static final Map<String,Audio> AUDIO=Map.ofEntries(
        Map.entry("import_barbie_girl",new Audio(4157970,"6fa7d5a40c4e95533e13793f53c53e445bb33fcf8c5031f6377bae9d0e37003e")),
        Map.entry("import_i_think_i_m_okay",new Audio(2964622,"cb53832e417431f87bf6c6e0c44617c37c0b928b81a4d59848defb6aa0edf4de")),
        Map.entry("import_eye_of_the_tiger",new Audio(4567139,"e5d71186b212eb6cdbca13ea5b1e2d10c8c79198bf7069eb89b410d02e11b1ca")),
        Map.entry("bs_11505",new Audio(4106693,"9601402171c4ff5773bcd93c00a036b49e0c9c994bdba4ff9a77acb90f531845",1048576)),
        Map.entry("bs_119ed",new Audio(8748270,"fd133b994f114fc8d1d57733b00c8fd093515a0be28aaa0d97b0dd6961482679",1048576)),
        Map.entry("bs_19605",new Audio(3193932,"52858a1227e019daabeb0e80cf57bd5f7d619fe596fa0b35955c5c66bf570b6f",1048576)),
        Map.entry("bs_1b6c2",new Audio(4891784,"2741abca0ba81161fc40c4d1a2f7308760f221c2e741b68ec2939f1258161154",1048576)),
        Map.entry("bs_3f8b8",new Audio(4947472,"71d04faa9e9cbd4e1cf376d01553d9151e3af57671d377f9cadc064dbba9a1b9",1048576)),
        Map.entry("bs_42673",new Audio(4319841,"e04185c281c8fa3184080c9629b12e118caac6f80f0ffa133e9ed42c9eb30920",1048576)),
        Map.entry("bs_45826",new Audio(11533622,"d1c0f8738036aa83cbf8b8adeab084c741f3978aae347944e072f8e0257b1ee9",1048576)),
        Map.entry("bs_592",new Audio(1568103,"8df82ef4428d4c9a89116f627f2f8e6c59f3a3c7597e1efa6409c48b3633c568",1048576)),
        Map.entry("bs_5fc1",new Audio(2441180,"7a88a44a15c11b054c25ad10cf9783dffdecab8afdf32c9ffc767a853702428e",1048576)),
        Map.entry("bs_6307",new Audio(10734380,"67c325f42b900bee83ec106f23623fb7d8f2801d6e44a36c0f6dcd94717572fd",1048576)),
        Map.entry("bs_865",new Audio(3941615,"123bcd963f9bde37eaa71f9bbba95f100f49d9e7e0c3a9629c75b6beefd36f5a",1048576)),
        Map.entry("bs_1b51",new Audio(1960158,"adae469749dce44306114e3727c82fd9287b9d22a0102ee389902a2b41039c7a",1048576)),
        Map.entry("bs_525b",new Audio(2251226,"d21e8f2c00f2bc3c924646647c0861db9f5fe4daf642b57af2cb31670fa91620",1048576)),
        Map.entry("bs_139b",new Audio(3516316,"fd1b20df4094be68cbba38b00c551bbe7719906f7edd30b7a31fdeee58fb7e99",1048576)),
        Map.entry("bs_ed6c",new Audio(9283260,"cb522092530ce440ab664e722010a6707b1af8f5ee06dc73648de9eecee368bc",1048576)),
        Map.entry("bs_456",new Audio(2928918,"ea3268d10ac6575ed14956e1903c800e50f600745692459266b5c272080a29d3",1048576)),
        Map.entry("bs_c384",new Audio(2271123,"1e133c5ec26dae6ce9cfd209cadc8617a20b3eaa5c65153afd1a97ea5d3b38ae",1048576)),
        Map.entry("bs_366dd",new Audio(3404579,"00b9b3a6537ee6371bdda7ff4dddeba603a196f4821a7fd4c851053c80bd4f42",1048576)),
        Map.entry("bs_2bb7",new Audio(4344007,"50ae3b2792a08127f77f471727a7bc9aebf8c4f7b05ab145b3587cba5b79e9c4",1048576)),
        Map.entry("bs_42277",new Audio(9633488,"ba3db2c0974f7025976b4feb01d2cd1439d93d2352ef7ccef279baa4a09b9997",1048576)),
        Map.entry("bs_53abb",new Audio(5230379,"05eb87b41c2f89ae58761af108d9160d664a1391ec15632d08742ef4660d8b45",1048576)),
        Map.entry("bs_45322",new Audio(8537409,"ee8702c427e3f4c9bc8915c4d3bc7815fb023e81f601c50c4577c473e71ac13a",1048576)),
        Map.entry("bs_53397_native",new Audio(9024058,"5deea76a2160b6bdb8203dad6b3f9df37dda84bd599d05e96b9cfb42afa08c47",1048576)),
        Map.entry("bs_4ddff",new Audio(2106313,"a371a5111e09fa42a113c6f5f6998afd2a3682b3c1a4472d8d06ffc6bf477783",1048576)));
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
    static byte[] cover(String id)throws IOException{String key=alias(id);if(key==null)return null;byte[] png=read("covers/"+key+".cover.png",2_000_000);return png!=null?png:read("covers/"+key+".cover.jpg",2_000_000);}
    static String lyrics(String id){
        String key=alias(id);if(key==null)return null;
        try{byte[] b=read("lyrics/"+key+".lrc",65536);return b==null?null:new String(b,StandardCharsets.UTF_8);}
        catch(IOException ignored){return null;}
    }
    static boolean hasAudio(String id){return id!=null&&AUDIO.containsKey(id);}
    /** A local recording with the same filename can only inherit bundled cues
     * when it is byte-identical, or the bundled verified fallback is in use. */
    static boolean matchesRecording(String id,Path dir){
        Audio expected=AUDIO.get(id);if(expected==null||dir==null||Files.isSymbolicLink(dir))return false;
        Path file=dir.resolve(id+".ogg");
        if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS))return true;
        try{if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)!=expected.size())return false;
            MessageDigest digest=MessageDigest.getInstance("SHA-256");int count=0;
            try(var in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){byte[] buffer=new byte[32768];for(int n;(n=in.read(buffer))>0;){count+=n;if(count>expected.size())return false;digest.update(buffer,0,n);}}
            return count==expected.size()&&HexFormat.of().formatHex(digest.digest()).equals(expected.sha256());
        }catch(Exception ignored){return false;}
    }
    static byte[] audio(String id)throws IOException{
        Audio asset=AUDIO.get(id);if(asset==null)throw new IOException("No supplied local or bundled audio");
        ByteArrayOutputStream out=new ByteArrayOutputStream(asset.size());
        for(int n=0,remaining=asset.size();remaining>0;n++){
            int expected=Math.min(remaining,asset.partSize());byte[] part=read("audio/"+id+"/"+n+".part",expected);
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
