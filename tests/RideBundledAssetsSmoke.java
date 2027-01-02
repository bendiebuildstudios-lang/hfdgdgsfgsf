package uk.bendiebuildstudios.partygames;

import java.util.*;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;

public final class RideBundledAssetsSmoke {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        Map<String,Integer> recordings=Map.ofEntries(Map.entry("import_barbie_girl",4157970),Map.entry("import_i_think_i_m_okay",2964622),Map.entry("import_eye_of_the_tiger",4567139),Map.entry("bs_11505",4106693),Map.entry("bs_119ed",8748270),Map.entry("bs_19605",3193932),Map.entry("bs_1b6c2",4891784),Map.entry("bs_3f8b8",4947472),Map.entry("bs_42673",4319841),Map.entry("bs_45826",11533622),Map.entry("bs_592",1568103),Map.entry("bs_5fc1",2441180),Map.entry("bs_6307",10734380),Map.entry("bs_865",3941615),Map.entry("bs_1b51",1960158),Map.entry("bs_525b",2251226));
        for(var row:recordings.entrySet()){byte[] ogg=RideBundledAssets.audio(row.getKey());check(ogg.length==row.getValue(),"Audio length mismatch");check(ogg[0]=='O'&&ogg[1]=='g'&&ogg[2]=='g'&&ogg[3]=='S',"Invalid Ogg header");}
        for(String id:List.of("bs_487aa","bs_d91b","bs_770","bs_4324c","bs_167ec","bs_3742e","bs_54a47","bs_4228a","bs_29464","bs_101b0","bs_8092","bs_306fe","bs_6ee0","bs_3db3b","bs_2b70f","bs_1d38a","bs_623c","bs_53397","bs_383e9","bs_4b1c7","bs_3fd67","bs_461f9","import_barbie_girl","import_i_think_i_m_okay","import_eye_of_the_tiger","bs_11505","bs_119ed","bs_19605","bs_1b6c2","bs_3f8b8","bs_42673","bs_45826","bs_592","bs_5fc1","bs_6307","bs_865","bs_1b51","bs_525b")){
            byte[] cover=RideBundledAssets.cover(id);check(cover!=null,"Missing cover: "+id);check(ImageIO.read(new ByteArrayInputStream(cover))!=null,"Unreadable cover: "+id);
        }
        Map<String,Integer> timed=Map.of("bs_487aa",140836,"bs_3742e",162946,"bs_4324c",230101,"bs_167ec",243365,"bs_2b70f",209039,"bs_4228a",88252,"import_barbie_girl",199467);
        for(var row:timed.entrySet()){
            var text=RideBundledAssets.lyrics(row.getKey());check(text!=null,"Missing supplied lyrics");
            var cues=RideLyrics.parse(text);check(!cues.isEmpty(),"No valid cues");check(cues.stream().allMatch(c->c.ms()<=row.getValue()),"Cue exceeds supplied chart duration");
        }
        check(RideBundledAssets.lyrics("bs_101b0")==null,"Wrong alternate Lucid Dreams lyric");
        check(RideBundledAssets.lyrics("bs_54a47")==null,"Unmatched Thousand Miles must not be installed");
        check(RideBundledAssets.lyrics("import_eye_of_the_tiger")==null,"No lyrics supplied for Eye of the Tiger");
        check(RideBundledAssets.cover("../bad")==null,"Invalid ID accepted");
        for(String id:List.of("bs_11505","bs_119ed","bs_19605","bs_1b6c2","bs_3f8b8","bs_42673","bs_45826","bs_592","bs_5fc1","bs_6307","bs_865","bs_1b51","bs_525b"))check(RideBundledAssets.lyrics(id)==null,"Unprovided lyrics must remain absent");
        System.out.println("Ride bundled assets: 16 exact verified recordings, 38 readable covers, seven matched LRCs and exclusions passed.");
    }
}
