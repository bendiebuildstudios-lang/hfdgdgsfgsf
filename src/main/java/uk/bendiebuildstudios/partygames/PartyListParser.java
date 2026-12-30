package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.util.regex.*;

/** Accumulates a server's party-list response, never the whole tab list. */
final class PartyListParser {
    private static final Pattern LABEL=Pattern.compile("(?i)^\\s*(?:party\\s+)?(leader|owner|host|members?|players?|online|offline)(?:\\s*\\([^)]*\\)|\\s+\\d+)?\\s*[:»›>-]\\s*(.*)$");
    private static final Pattern HEADER=Pattern.compile("(?i)^(?:your\\s+)?party(?:\\s+(?:list|members|players|information|info))?(?:\\s*\\([^)]*\\)|\\s+\\d+)?\\s*[:!]?\\s*$");
    private static final Pattern NAME=Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern COUNTED_ROW=Pattern.compile("^\\s*\\((\\d{1,3})\\s*/\\s*(\\d{1,3})\\)\\s*(.*)$");
    private static final Pattern FINAL_NAME=Pattern.compile("(?<![A-Za-z0-9_])([A-Za-z0-9_]{1,16})\\s*$");
    private static final Pattern LEADER_STAR=Pattern.compile("[*★☆✦✧✩✪✫✬✭✮✯✰⋆✶✷✸✹✺✻✼✽✾♛♚]");
    private static final Set<String> STOP=Set.of("party","members","member","players","player","leader","owner","host","online","offline","you","none","and","with","is","are","your","in","a","no","not","the","currently","total","list","of","click","here","invite","joined","left","status","ready","count","size","unknown");
    private final LinkedHashMap<String,String> names=new LinkedHashMap<>();
    private final Map<String,String> online=new HashMap<>();
    private boolean recognized, noParty, countedRoster;
    private String leader="";
    PartyListParser(Collection<String> tab){
        for(String name:tab)online.put(name.toLowerCase(Locale.ROOT),name);
    }
    boolean recognized(){return recognized;}
    boolean noParty(){return noParty;}
    String leader(){return leader;}
    List<String> names(){return List.copyOf(names.values());}
    boolean accept(String raw){
        boolean changed=false;
        for(String line:raw.split("\\R")){
            String s=line.replaceAll("§[0-9A-FK-ORa-fk-or]","").strip();
            s=s.replaceFirst("^[\\s|»›•*═─=\\-]+","").replaceFirst("[═─=\\-]+$","").strip().replaceFirst("(?i)^\\[party\\]\\s*","");
            String lower=s.toLowerCase(Locale.ROOT);
            // Party join/leave notices are independent of the command response.
            if(lower.matches("^party\\s*:\\s*.*\\b(?:has|have)\\s+(?:joined|left|been kicked|been removed|been promoted)\\b.*"))continue;
            // The server surrounds "Party Members" with horizontal chat dividers.
            // Accept box-drawing characters, underscores, dashes and decorative symbols.
            String headerText=s.replaceAll("^[\\s\\p{Pd}\\p{So}_=]+|[\\s\\p{Pd}\\p{So}_=]+$","").trim();
            if(HEADER.matcher(headerText).matches()){
                recognized=true;changed=true;continue;
            }
            var count=COUNTED_ROW.matcher(s);
            if(recognized&&!noParty&&count.matches()){
                if(readCountedRoster(count.group(3)))changed=true;
                continue;
            }
            if(countedRoster)continue;
            if(lower.contains("not in a party")||lower.contains("not currently in a party")||lower.contains("aren't in a party")||lower.contains("do not have a party")||lower.contains("don't have a party")||lower.contains("no active party")){
                recognized=true;noParty=true;names.clear();leader="";changed=true;continue;
            }
            var label=LABEL.matcher(s);
            if(label.matches()){
                recognized=true;changed=true;
                String type=label.group(1).toLowerCase(Locale.ROOT);
                var added=add(label.group(2),true);
                if((type.equals("leader")||type.equals("owner")||type.equals("host"))&&!added.isEmpty())leader=added.get(0);
            }else if(HEADER.matcher(s).matches()||lower.matches("^-*\\s*(?:party list|party members)\\s*-*$")){
                recognized=true;changed=true;
            }else if(lower.matches("^(?:you(?:'re| are) in a party with|party(?: (?:list|members))?\\s*:)\\s*.*")){
                recognized=true;changed=true;add(s.substring(s.indexOf(':')>=0?s.indexOf(':')+1:lower.indexOf(" with ")+6),true);
            }else if(recognized&&!noParty){
                String trimmed=s.replaceFirst("^\\d+[.)]\\s*","");
                // Following rows must be names, ranks and simple separators, not ordinary chat.
                if(!trimmed.contains(":")&&!trimmed.contains("<")&&!trimmed.contains(">")&&!trimmed.isBlank()){
                    var candidates=add(trimmed,false);
                    changed|=!candidates.isEmpty();
                    if(!candidates.isEmpty()&&(lower.contains("(leader)")||lower.contains("[leader]")||lower.contains("(owner)")))leader=candidates.get(0);
                }
            }
        }
        return changed;
    }
    /** ImagineFun displays a count followed by comma-separated rank/name pairs.
     * Each pair ends with the username, even when the player is not in tab.
     * Read the leader symbol separately from the decorative rank badge. */
    private boolean readCountedRoster(String source){
        Map<String,String> parsed=new LinkedHashMap<>();
        String parsedLeader="";
        for(String field:source.split(",")){
            String part=field.strip();
            if(part.isEmpty())continue;
            boolean isLeader=LEADER_STAR.matcher(part).find();
            String cleaned=part.replaceAll("\\([^)]*\\)"," ").replaceAll("\\[[^]]*]"," ")
                .replaceAll("[✓✔✗✘●○★☆✦✧✩✪✫✬✭✮✯✰⋆✶✷✸✹✺✻✼✽✾♛♚]"," ").trim();
            var name=FINAL_NAME.matcher(cleaned);
            if(!name.find())continue;
            String token=name.group(1),key=token.toLowerCase(Locale.ROOT);
            if(STOP.contains(key)||key.matches("\\d+"))continue;
            String actual=online.getOrDefault(key,token);
            if(parsed.size()<80)parsed.putIfAbsent(key,actual);
            if(isLeader)parsedLeader=actual;
        }
        if(parsed.isEmpty())return false;
        names.clear();names.putAll(parsed);leader=parsedLeader;countedRoster=true;return true;
    }
    private List<String> add(String source,boolean explicit){
        String cleaned=source.replaceAll("\\[[^]]*]"," ").replaceAll("\\([^)]*\\)"," ").replaceAll("[✓✔✗✘●○★☆♛♚|•·]"," ");
        var tokens=NAME.matcher(cleaned);List<String> found=new ArrayList<>();
        while(tokens.find()){
            String token=tokens.group(),key=token.toLowerCase(Locale.ROOT);
            if(STOP.contains(key)||key.matches("\\d+"))continue;
            if(online.containsKey(key))found.add(online.get(key));
            else if(explicit&&cleaned.trim().matches("[A-Za-z0-9_,\\s]+"))found.add(token);
        }
        if(!explicit&&!cleaned.trim().matches("[A-Za-z0-9_,\\s]+"))return List.of();
        if(!explicit){
            var words=NAME.matcher(cleaned);
            while(words.find()){
                String key=words.group().toLowerCase(Locale.ROOT);
                if(!STOP.contains(key)&&!online.containsKey(key))return List.of();
            }
        }
        for(String name:found)if(names.size()<80)names.putIfAbsent(name.toLowerCase(Locale.ROOT),name);
        return found;
    }
}
