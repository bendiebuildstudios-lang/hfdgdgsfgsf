package uk.bendiebuildstudios.partygames;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Uses only the server response to the explicit /characters command.
 * Highlighting is applied to client-side entity instances and is never sent to the server.
 */
public final class PartyCharactersTracker {
    private static final int LOOKUP_WINDOW_TICKS = 240;
    private static final Set<String> characterNames = new HashSet<>();
    private static final Map<UUID, OriginalDisplay> originals = new HashMap<>();
    private static final Set<UUID> clientAppliedGlowing = new HashSet<>();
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
                    if (!containsName(current.getName().getString())) restore(current);
                }
            }
        }
        manualTargetName = normalized;
        PartyGamesWorldRenderer.setFindPlayerTarget(normalized);
        PartyGamesWorldRenderer.setFindPlayerLineEnabled(false);
        return true;
    }

    public static boolean hasManualTarget() {
        return !manualTargetName.isEmpty();
    }

    public static void clearManualTarget() {
        String previous = manualTargetName;
        manualTargetName = "";
        PartyGamesWorldRenderer.setFindPlayerTarget("");
        Minecraft client = Minecraft.getInstance();
        if (client.level != null) {
            for (Player player : client.level.players()) {
                if (player.getName().getString().equalsIgnoreCase(previous) || player.getGameProfile().name().equalsIgnoreCase(previous)) {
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

        // Each real listing says CHARACTER followed by the account username.
        // Do not scan the rest of the line (world, ride, or server labels), or
        // match the plural "Online Characters" header.
        String clean=message.replaceAll("(?i)§[0-9a-fk-orx]","");
        var match=Pattern.compile("(?i)(?<![A-Za-z0-9_])CHARACTER(?![A-Za-z0-9_])[ \\t]*[:|\\-]?[ \\t]*([A-Za-z0-9_]{1,16})(?![A-Za-z0-9_])").matcher(clean);
        while(match.find()){
            String username=match.group(1);
            if(!username.equalsIgnoreCase("server"))characterNames.add(username);
        }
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

    public static boolean isTracked(Player player) {
        return player.getName().getString().equalsIgnoreCase(manualTargetName)
            || player.getGameProfile().name().equalsIgnoreCase(manualTargetName)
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
        return !manual && containsName(profile);
    }

    public static boolean hasCharacterGlowTargets() {
        return !characterNames.isEmpty();
    }

    private static void apply(Player player) {
        // Render-state mixins provide the vanilla outline and green name without
        // touching the server-owned effect or scoreboard information.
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
        OriginalDisplay original = originals.remove(player.getUUID());
        if (original == null) return;
        if (clientAppliedGlowing.remove(player.getUUID())) player.removeEffect(MobEffects.GLOWING);
        player.setGlowingTag(original.glowing());
        player.setCustomName(original.customName());
        player.setCustomNameVisible(original.customNameVisible());
    }

    private static void restoreAll(Minecraft client) {
        if (client.level != null) {
            for (Player player : client.level.players()) restore(player);
        }
        originals.clear();
    }
}
