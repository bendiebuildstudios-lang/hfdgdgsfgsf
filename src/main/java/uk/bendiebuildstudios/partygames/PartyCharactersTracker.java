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

    /** Called only for incoming server chat while a /characters response is expected. */
    public static void acceptServerMessage(String message) {
        if (lookupTicksRemaining <= 0 || message == null || message.isBlank()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;

        for (Player player : client.level.players()) {
            String name = player.getGameProfile().name();
            if (name == null || name.isBlank()) continue;
            String regex = "(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])";
            if (Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(message).find()) {
                characterNames.add(name);
                apply(player);
            }
        }
    }

    public static void tick(Minecraft client) {
        if (lookupTicksRemaining > 0) lookupTicksRemaining--;
        if (client.level == null) {
            originals.clear();
            return;
        }
        for (Player player : client.level.players()) {
            if (containsName(player.getGameProfile().name())) apply(player);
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
        player.setCustomName(Component.literal(player.getGameProfile().name()).withStyle(ChatFormatting.GREEN));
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
