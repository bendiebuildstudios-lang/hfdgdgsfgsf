package uk.bendiebuildstudios.partygames;

import java.util.Locale;
/** Travel commands only: no arbitrary remotely supplied Minecraft command execution. */
final class ArenaTravelPolicy {
    private ArenaTravelPolicy(){}
    static String safe(String raw){
        if(raw==null||raw.length()>256||raw.codePoints().anyMatch(Character::isISOControl))return "";
        String value=raw.strip();if(value.startsWith("/"))value=value.substring(1).strip();
        value=value.replaceAll(" +"," ");
        if(value.equalsIgnoreCase("spawn"))return "spawn";
        if(!value.matches("(?i)(warp|visit) [A-Za-z0-9_-]{1,64}"))return "";
        int split=value.indexOf(' ');return value.substring(0,split).toLowerCase(Locale.ROOT)+value.substring(split);
    }
    /** Local setup accepts the existing full command or a plain warp name. */
    static String configured(String raw){
        String safe=safe(raw);if(!safe.isBlank())return safe;
        if(raw==null||raw.codePoints().anyMatch(Character::isISOControl))return "";
        String name=raw.strip();if(name.startsWith("/"))name=name.substring(1).strip();
        if(name.matches("[A-Za-z0-9_-]{1,64}")&&!name.equalsIgnoreCase("warp")&&!name.equalsIgnoreCase("visit"))
            return "warp "+name;
        return "";
    }
    static String choose(String primary,String legacy){String command=configured(primary);return command.isBlank()?configured(legacy):command;}
    static String hunger(String saved,String arena,boolean practice){
        String explicit=configured(saved);
        if(!explicit.isBlank())return explicit;
        if(practice||arena==null||arena.equalsIgnoreCase("default")||!arena.matches("[A-Za-z0-9_-]{1,64}"))return "";
        return "warp "+arena;
    }
    static String returnWarp(String selected){return safe(selected);}
}
