package uk.bendiebuildstudios.partygames;
/** Import only explicitly scoped, bounded local calibration files; no commands are run. */
final class TowerStageImportPolicy {
    static final long MAX_BYTES=2_000_000;
    static boolean safeFile(String name){return name!=null&&name.matches("[A-Za-z0-9_-]{1,80}\\.json");}
    static boolean knownSource(String hash){return hash!=null&&hash.matches("[0-9a-f]{64}");}
    static boolean modeAllowed(String mode,boolean privateSingleplayer,boolean remote,boolean originalCoordinates){
        return "local".equals(mode)?privateSingleplayer: "original".equals(mode)&&remote&&originalCoordinates;
    }
    private TowerStageImportPolicy(){}
}
