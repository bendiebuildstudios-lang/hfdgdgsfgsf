package uk.bendiebuildstudios.partygames;

import java.util.Locale;

/** Local-only game search; fuzzy word/compact matching with user-facing aliases. */
final class MenuGameSearch {
    private MenuGameSearch(){}
    private static String normal(String value){return value==null?"":value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").strip();}
    private static String compact(String value){return value.replace(" ","");}
    private static String aliases(String id){return switch(id){
        case "hungergames"->"hg br battle royale hunger games";
        case "amongus"->"au impostor crewmate among us";
        case "hidenseek"->"hns hide and seek hide seek";
        case "hotpotato"->"tnt tag potato";
        case "rockpaperscissors"->"rps rock paper scissors";
        case "murdermystery"->"mm murder mystery";
        case "connectfour"->"connect 4 four in a row";
        case "tictactoe"->"tic tac toe noughts and crosses";
        case "memorymatch"->"matching pairs memory cards";
        case "memoryfour"->"memory 4 memory four";
        case "memorybuilders"->"speed builders memory builders";
        case "checkers"->"draughts checker";
        case "drawguess"->"draw and guess skribbl drawing";
        case "buildguess"->"build and guess";
        case "buildbattle"->"building battle";
        case "partycards"->"family cards card game";
        case "npat"->"categories name place animal thing";
        case "ride"->"beat saber beatsaber minecart rhythm ride";
        case "rhythm"->"keyboard warrior keyboard hero piano";
        case "lava"->"floor is lava parkour";
        default->"";
    };}
    static boolean matches(String id,String title,String query){
        String q=normal(query);if(q.isEmpty())return true;
        String words=normal(id+" "+title+" "+aliases(id)),joined=compact(words);
        if(words.contains(q)||joined.contains(compact(q)))return true;
        for(String part:q.split(" "))if(!words.contains(part)&&!joined.contains(part))return false;
        return true;
    }
}
