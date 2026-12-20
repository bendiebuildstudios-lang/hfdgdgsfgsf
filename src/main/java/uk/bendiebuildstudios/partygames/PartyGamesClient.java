package uk.bendiebuildstudios.partygames;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PartyGamesClient implements ClientModInitializer {
    public static final String MOD_ID = "partygames";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("Minecraft Party Games initialising.");
    }
}
