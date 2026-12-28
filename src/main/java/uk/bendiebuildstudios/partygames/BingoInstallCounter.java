package uk.bendiebuildstudios.partygames;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;

/** Reads the durable success count written by ModUpdaterPlus after a Bingo module installs. */
public final class BingoInstallCounter {
    private BingoInstallCounter() {}

    public static int successfulInstalls() {
        Path file = Minecraft.getInstance().gameDirectory.toPath()
            .resolve("FabricModUpdater").resolve("bingo-install-count.txt");
        try {
            if (!Files.isRegularFile(file)) return 0;
            return Math.max(0, Integer.parseInt(Files.readString(file, StandardCharsets.UTF_8).trim()));
        } catch (IOException | NumberFormatException ignored) {
            return 0;
        }
    }
}
