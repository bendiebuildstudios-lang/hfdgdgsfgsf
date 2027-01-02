package uk.bendiebuildstudios.partygames;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Set;

/** Only genuine completed gameplay on an intact bundled Bye Bye Bye chart can
 * satisfy the Deadpool challenge. Ratings and stray presses are not misses. */
final class RideDeadpoolChallenge {
    static final String PACK="ride_environment_deadpool", SONG="bs_3f8b8", AUDIO="local_ride/bs_3f8b8";
    private static final long DURATION=202134L;
    private static final Set<String> AUTHORED=Set.of(
        "8a4057ab997a624c579f8a50d9a1f299cfde594f9b7bd0a6e6a904fdcfdb11ea", // Hard
        "b53eb6574c4ca4530880d2d5a7b7508bdf5eedd4647bab4da4e9e4faf432c81d"  // Expert
    );
    private RideDeadpoolChallenge(){}
    static String fingerprint(RhythmEngine.Chart chart){
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            for(var n:chart.notes())digest.update((n.ms()+":"+n.lane()+":"+n.slot()+":"+n.high()+"\n").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        }catch(java.security.NoSuchAlgorithmException e){return "";}
    }
    static boolean official(RhythmEngine.Chart chart){
        return chart!=null&&SONG.equals(chart.id())&&chart.durationMs()==DURATION&&AUTHORED.contains(fingerprint(chart));
    }
    static boolean complete(RhythmEngine game,String audio,boolean genuineGameplay){
        return genuineGameplay&&AUDIO.equals(audio)&&game!=null&&game.finished()
            &&game.misses()==0&&game.hits()==game.chart().notes().size()&&official(game.chart());
    }
}
