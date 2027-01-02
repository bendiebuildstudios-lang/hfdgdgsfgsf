package uk.bendiebuildstudios.partygames;

import java.util.*;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;

public final class RideBundledAssetsSmoke {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        Map<String,Integer> recordings=Map.of("import_barbie_girl",4157970,"import_i_think_i_m_okay",2964622,"import_eye_of_the_tiger",4567139);
        for(var row:recordings.entrySet()){byte[] ogg=RideBundledAssets.audio(row.getKey());check(ogg.length==row.getValue(),"Audio length mismatch");check(ogg[0]=='O'&&ogg[1]=='g'&&ogg[2]=='g'&&ogg[3]=='S',"Invalid Ogg header");}
        for(String id:List.of("bs_487aa","bs_d91b","bs_770","bs_4324c","bs_167ec","bs_3742e","bs_54a47","bs_4228a","bs_29464","bs_101b0","bs_8092","bs_306fe","bs_6ee0","bs_3db3b","bs_2b70f","bs_1d38a","bs_623c","bs_53397","bs_383e9","bs_4b1c7","bs_3fd67","bs_461f9","import_barbie_girl","import_i_think_i_m_okay","import_eye_of_the_tiger")){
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
        System.out.println("Ride bundled assets: exact verified audio, 25 readable covers, seven matched LRCs and exclusions passed.");
    }
}
