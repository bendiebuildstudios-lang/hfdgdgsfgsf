package uk.bendiebuildstudios.partygames;

/** Exact client-only command shortcuts. Never swallow server commands or game subcommands. */
final class MenuCommandRouting {
    enum Destination { MINIGAMES, PARTY, AMONG_US, HIDE_AND_SEEK, HUNGER_GAMES, MURDER_MYSTERY }
    static Destination route(String raw) {
        if(raw==null)return null;
        String command=raw.strip().toLowerCase(java.util.Locale.ROOT);
        if(command.startsWith("/"))command=command.substring(1).strip();
        command=command.replaceAll("\\s+"," ");
        return switch(command) {
            case "minigames","partyminigames","party minigames" -> Destination.MINIGAMES;
            case "party" -> Destination.PARTY;
            case "amongus","among_us","among us" -> Destination.AMONG_US;
            case "hidenseek","hideandseek","hide_and_seek","hide and seek" -> Destination.HIDE_AND_SEEK;
            case "hg","br","hungergames","hunger_games","hunger games","battleroyale","battle_royale","battle royale" -> Destination.HUNGER_GAMES;
            case "murdermystery","murder mystery" -> Destination.MURDER_MYSTERY;
            default -> null;
        };
    }
}
