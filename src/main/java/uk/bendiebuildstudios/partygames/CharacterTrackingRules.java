package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.util.regex.Pattern;

/** Pure identity rules: display names and unlisted lookalike NPCs never select a target. */
final class CharacterTrackingRules {
    private static final Pattern ACCOUNT=Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern LISTING=Pattern.compile("(?im)^\\h*(?:\\[[^\\]\\r\\n]{1,48}\\]\\h*)?(?:[-*•»>|:]\\h*)?CHARACTER(?![A-Za-z0-9_])\\h*[:|\\-]?\\h*([A-Za-z0-9_]{1,16})(?![A-Za-z0-9_])");
    private CharacterTrackingRules(){}
    static String account(String input){
        if(input==null)return "";String v=input.trim();
        return ACCOUNT.matcher(v).matches()?v.toLowerCase(Locale.ROOT):"";
    }
    static Set<String> characters(String text){
        if(text==null||text.isBlank())return Set.of();
        String clean=text.replaceAll("(?i)§[0-9a-fk-orx]","");
        var result=new LinkedHashSet<String>();var m=LISTING.matcher(clean);
        while(m.find()){String name=account(m.group(1));if(!name.isEmpty()&&!name.equals("server"))result.add(name);}
        return result;
    }
    static boolean verified(UUID id,String profile,Map<UUID,String> listed){
        String name=account(profile);return id!=null&&!name.isEmpty()&&name.equals(listed.get(id))&&listed.values().stream().filter(name::equals).limit(2).count()==1;
    }
    static boolean manual(UUID id,String profile,String desired,UUID pinned,Map<UUID,String> listed){
        String name=account(profile);return !desired.isEmpty()&&name.equals(desired)&&pinned!=null&&pinned.equals(id)&&verified(id,profile,listed);
    }
    static boolean character(UUID id,String profile,Set<String> characters,Map<UUID,String> listed){
        String name=account(profile);return !name.isEmpty()&&characters.contains(name)&&verified(id,profile,listed);
    }
}
