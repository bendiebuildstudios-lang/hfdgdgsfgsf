package uk.bendiebuildstudios.partygames;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;

/**
 * Uses only the server response to the explicit /characters command.
 * Highlighting is applied to client-side entity instances and is never sent to the server.
 */
public final class PartyCharactersTracker {
    private static final int LOOKUP_WINDOW_TICKS = 240;
    private static final Set<String> characterNames = new HashSet<>();
    private static final Map<UUID, OriginalDisplay> originals = new HashMap<>();
    private static final Map<UUID, PlayerTeam> originalTeams = new HashMap<>();
    private static final Set<UUID> clientAppliedGlowing = new HashSet<>();
    private static final String LIME_TEAM_NAME = "pg_find_lime";
    private static Scoreboard limeTeamScoreboard;
    private static PlayerTeam limeTeam;
    private static int lookupTicksRemaining;
    private static String manualTargetName = "";

    private record OriginalDisplay(Component customName, boolean customNameVisible, boolean glowing) {}

    private PartyCharactersTracker() {}

    /** Toggle a manually selected player; the target may be selected from the server tab list. */
    public static boolean toggleManualTarget(Player player) {
        return player != null && toggleManualTarget(player.getGameProfile().name());
    }

    public static boolean toggleManualTarget(String name) {
        if (name == null || name.isBlank()) return false;
        String normalized = name.trim();
        if (manualTargetName.equalsIgnoreCase(normalized)) {
            clearManualTarget();
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        if (!manualTargetName.isEmpty() && client.level != null) {
            String previous = manualTargetName;
            for (Player current : client.level.players()) {
                if (current.getName().getString().equalsIgnoreCase(previous)
                    || current.getGameProfile().name().equalsIgnoreCase(previous)) {
                    restoreLimeTeam(current);
                    if (!containsName(current.getName().getString())) restore(current);
                }
            }
        }
        manualTargetName = normalized;
        PartyGamesWorldRenderer.setFindPlayerTarget(normalized);
        PartyGamesWorldRenderer.setFindPlayerLineEnabled(true);
        return true;
    }

    public static boolean hasManualTarget() {
        return !manualTargetName.isEmpty();
    }

    public static void clearManualTarget() {
        String previous = manualTargetName;
        manualTargetName = "";
        PartyGamesWorldRenderer.setFindPlayerLineEnabled(false);
        Minecraft client = Minecraft.getInstance();
        if (client.level != null) {
            for (Player player : client.level.players()) {
                if (player.getName().getString().equalsIgnoreCase(previous) || player.getGameProfile().name().equalsIgnoreCase(previous)) {
                    restoreLimeTeam(player);
                    if (!containsName(player.getName().getString())) restore(player);
                }
            }
        }
    }

    public static void beginLookup() {
        characterNames.clear();
        lookupTicksRemaining = LOOKUP_WINDOW_TICKS;
        restoreAll(Minecraft.getInstance());
    }

    /**
     * The server formats each result with a CHARACTER label and then the player's
     * name, sometimes followed by a server label. Only inspect the text after
     * CHARACTER so that the label/server metadata is never treated as a player.
     */
    public static void acceptServerMessage(String message) {
        if (lookupTicksRemaining <= 0 || message == null || message.isBlank()) return;

        int marker = message.toUpperCase(java.util.Locale.ROOT).indexOf("CHARACTER");
        if (marker < 0) return;

        String resultText = message.substring(marker + "CHARACTER".length())
            .replaceFirst("^\\s*[:|\\-]?\\s*", "")
            .replaceAll("(?i)\\bserver\\b", " ");

        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;

        for (Player player : client.level.players()) {
            // Use the same visible player name used by /findplayer, with the
            // profile name as a fallback for servers that expose a different display name.
            String visibleName = player.getName().getString();
            String profileName = player.getGameProfile().name();
            if (matchesName(resultText, visibleName) || matchesName(resultText, profileName)) {
                characterNames.add(visibleName);
                characterNames.add(profileName);
                apply(player);
            }
        }
    }

    private static boolean matchesName(String text, String name) {
        if (text == null || name == null || name.isBlank()) return false;
        String regex = "(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])";
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(text).find();
    }

    public static void tick(Minecraft client) {
        if (lookupTicksRemaining > 0) lookupTicksRemaining--;
        if (client.level == null) {
            originals.clear();
            return;
        }
        for (Player player : client.level.players()) {
            if (isTracked(player)) apply(player);
            else restore(player);
        }
    }

    private static boolean isTracked(Player player) {
        return player.getName().getString().equalsIgnoreCase(manualTargetName)
            || player.getGameProfile().name().equalsIgnoreCase(manualTargetName)
            || containsName(player.getName().getString())
            || containsName(player.getGameProfile().name());
    }

    private static boolean containsName(String name) {
        if (name == null) return false;
        return characterNames.stream().anyMatch(saved -> saved.equalsIgnoreCase(name));
    }

    /** True for a player returned by /characters; manual /findplayer keeps its own lime outline. */
    public static boolean isCharacterGlowTarget(Player player) {
        if (player == null) return false;
        String visible = player.getName().getString();
        String profile = player.getGameProfile().name();
        boolean manual = visible.equalsIgnoreCase(manualTargetName) || profile.equalsIgnoreCase(manualTargetName);
        return !manual && (containsName(visible) || containsName(profile));
    }

    public static boolean hasCharacterGlowTargets() {
        return !characterNames.isEmpty();
    }

    private static void apply(Player player) {
        originals.computeIfAbsent(player.getUUID(), ignored ->
            new OriginalDisplay(player.getCustomName(), player.isCustomNameVisible(), player.hasGlowingTag()));
        if (player.getName().getString().equalsIgnoreCase(manualTargetName) || player.getGameProfile().name().equalsIgnoreCase(manualTargetName)) {
            // Reassert the client-side glow and team every tick so server scoreboard
            // refreshes cannot intermittently remove the lime outline.
            applyClientGlowingEffect(player);
            player.setGlowingTag(true);
            // Give the vanilla entity glow its own client-local lime team colour.
            // The original scoreboard team is saved and restored when tracking ends.
            applyLimeTeam(player);
        } else if (containsName(player.getName().getString()) || containsName(player.getGameProfile().name())) {
            applyClientGlowingEffect(player);
            player.setGlowingTag(true);
        }
        player.setCustomName(Component.literal(player.getName().getString()).withStyle(ChatFormatting.GREEN));
        player.setCustomNameVisible(true);
    }

    /** Apply the real vanilla GLOWING status effect to this client-side entity only. */
    private static void applyClientGlowingEffect(Player player) {
        MobEffectInstance current = player.getEffect(MobEffects.GLOWING);
        if (current == null) {
            player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, true, false, false));
            clientAppliedGlowing.add(player.getUUID());
        } else if (clientAppliedGlowing.contains(player.getUUID()) && current.getDuration() < 10) {
            player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, true, false, false));
        }
    }

    private static void restore(Player player) {
        restoreLimeTeam(player);
        OriginalDisplay original = originals.remove(player.getUUID());
        if (original == null) return;
        if (clientAppliedGlowing.remove(player.getUUID())) player.removeEffect(MobEffects.GLOWING);
        player.setGlowingTag(original.glowing());
        player.setCustomName(original.customName());
        player.setCustomNameVisible(original.customNameVisible());
    }

    /** Assign a client-local team to colour Minecraft's native glowing outline lime green. */
    private static void applyLimeTeam(Player player) {
        Scoreboard scoreboard = Minecraft.getInstance().level == null
            ? null : Minecraft.getInstance().level.getScoreboard();
        if (scoreboard == null) return;
        if (limeTeamScoreboard != scoreboard) {
            limeTeamScoreboard = scoreboard;
            limeTeam = scoreboard.getPlayerTeam(LIME_TEAM_NAME);
            if (limeTeam == null) limeTeam = scoreboard.addPlayerTeam(LIME_TEAM_NAME);
            limeTeam.setColor(Optional.of(TeamColor.GREEN));
        }
        String scoreboardName = player.getScoreboardName();
        originalTeams.computeIfAbsent(player.getUUID(), ignored -> scoreboard.getPlayersTeam(scoreboardName));
        if (scoreboard.getPlayersTeam(scoreboardName) != limeTeam) {
            scoreboard.addPlayerToTeam(scoreboardName, limeTeam);
        }
    }

    /** Restore the player's previous scoreboard team when manual tracking ends. */
    private static void restoreLimeTeam(Player player) {
        PlayerTeam original = originalTeams.remove(player.getUUID());
        if (limeTeamScoreboard == null || limeTeam == null) return;
        String scoreboardName = player.getScoreboardName();
        if (limeTeamScoreboard.getPlayersTeam(scoreboardName) == limeTeam) {
            limeTeamScoreboard.removePlayerFromTeam(scoreboardName, limeTeam);
            if (original != null) limeTeamScoreboard.addPlayerToTeam(scoreboardName, original);
        }
    }

    private static void restoreAll(Minecraft client) {
        if (client.level != null) {
            for (Player player : client.level.players()) restore(player);
        }
        originals.clear();
        originalTeams.clear();
    }
}
