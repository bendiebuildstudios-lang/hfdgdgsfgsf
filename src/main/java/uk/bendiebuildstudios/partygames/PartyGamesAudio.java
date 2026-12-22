package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Plays prerecorded Bingo calls from the mod's OGG resource pack. */
public final class PartyGamesAudio {
    private PartyGamesAudio() {}

    public static void playNumber(PartyGamesGameState.Mode mode, int number) {
        if (number < 1) return;

        String path = switch (mode) {
            case BRITISH_90 -> number <= 90 ? "bingo/british/" + number : null;
            case AMERICAN_75 -> number <= 75 ? "bingo/american/" + number : null;
            case IMAGE_5X5 -> number <= 25 ? "bingo/image/ducks/" + number : null;
            case ARCADE_4X4 -> number <= 80 ? "bingo/arcade/" + number : null;
        };
        if (path == null) return;

        Identifier soundId = Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID, path);
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F));
    }
}
