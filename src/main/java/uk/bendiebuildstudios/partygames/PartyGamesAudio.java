package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Plays prerecorded Bingo calls from the mod's OGG resource pack. */
public final class PartyGamesAudio {
    private static float volume = 0.85F;

    private PartyGamesAudio() {}

    public static float volume() { return volume; }

    public static void setVolume(float value) {
        volume = Math.max(0.0F, Math.min(1.0F, value));
    }

    public static void playTutorialStep(int step) {
        String clip = switch (step) {
            case 1 -> "first-a-line";
            case 2 -> "then-a-pattern";
            case 3 -> "full-house";
            default -> null;
        };
        if (clip == null) return;
        Identifier soundId = Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID, "bingo/british/" + clip);
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, volume));
    }

    public static void playNumber(PartyGamesGameState.Mode mode, int number) {
        if (number < 1) return;

        String path = switch (mode) {
            case BRITISH_90 -> number <= 90 ? "bingo/british/" + number : null;
            case AMERICAN_75 -> number <= 75 ? "bingo/american/" + number : null;
            case IMAGE_5X5 -> {
                String themeId = PartyGamesGameState.imageTheme.id();
                // Numbered call recordings are currently present for Fortnite
                // and Disney image themes. Do not play unrelated audio for the
                // other image themes.
                yield (themeId.equals("fortnite") || themeId.equals("disney"))
                    ? "bingo/image/" + themeId + "/" + number : null;
            }
            case ARCADE_4X4 -> number <= 80 ? "bingo/arcade/" + number : null;
        };
        if (path == null) return;

        Identifier soundId = Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID, path);
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, volume));
    }
}
