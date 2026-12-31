package uk.bendiebuildstudios.partygames;

/** A display-only travel command. Never executes it or interprets chat formatting. */
final class BingoWarpCommand {
    private BingoWarpCommand(){}
    static String normalize(String raw){
        if(raw==null)return "";
        String command=raw.strip();
        if(command.isBlank()||command.length()>100||command.chars().anyMatch(c->Character.isISOControl(c)||c=='§'))return "";
        if(!command.startsWith("/"))command="/"+command;
        return command.matches("/[A-Za-z0-9_:-]+(?: +[^\\s].*)?")?command:"";
    }
}
