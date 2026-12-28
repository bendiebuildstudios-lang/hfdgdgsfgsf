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

/**
 * Uses only the server response to the explicit /characters command.
 * Highlighting is applied to client-side entity instances and is never sent to the server.
 */
public final class PartyCharactersTracker {
    private static final int LOOKUP_WINDOW_TICKS = 240;
    private static final Set<String> characterNames = new HashSet<>();
    private static final Map<UUID, OriginalDisplay> originals = new HashMap<>();
    private static int lookupTicksRemaining;

    private record OriginalDisplay(Component customName, boolean customNameVisible, boolean glowing) {}

    private PartyCharactersTracker() {}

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
            if (containsName(player.getName().getString())
                    || containsName(player.getGameProfile().name())) apply(player);
            else restore(player);
        }
    }

    private static boolean containsName(String name) {
        if (name == null) return false;
        return characterNames.stream().anyMatch(saved -> saved.equalsIgnoreCase(name));
    }

    private static void apply(Player player) {
        originals.computeIfAbsent(player.getUUID(), ignored ->
            new OriginalDisplay(player.getCustomName(), player.isCustomNameVisible(), player.hasGlowingTag()));
        player.setGlowingTag(true);
        player.setCustomName(Component.literal(player.getName().getString()).withStyle(ChatFormatting.GREEN));
        player.setCustomNameVisible(true);
    }

    private static void restore(Player player) {
        OriginalDisplay original = originals.remove(player.getUUID());
        if (original == null) return;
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
