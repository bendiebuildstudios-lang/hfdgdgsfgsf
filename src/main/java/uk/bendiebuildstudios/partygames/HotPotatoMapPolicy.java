package uk.bendiebuildstudios.partygames;

/** No venue is selected by merely having a map open in the editor. */
public final class HotPotatoMapPolicy {
    private HotPotatoMapPolicy(){}
    private static boolean named(String name){return name!=null&&!name.isBlank();}
    public static String selectedMap(String explicitRequest,String successfullyLoaded){
        return named(explicitRequest)&&named(successfullyLoaded)?successfullyLoaded:"";
    }
    public static String travel(String selectedMap,String configuredWarp){
        return named(selectedMap)&&configuredWarp!=null?configuredWarp:"";
    }
    public static boolean remoteSelected(boolean explicit,String selectedMap){return explicit&&named(selectedMap);}
}
