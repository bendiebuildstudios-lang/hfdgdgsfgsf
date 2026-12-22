package uk.bendiebuildstudios.partygames;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class PartyGamesClient implements ClientModInitializer {
    public static final String MOD_ID = "partygames";
    public static final String VERSION = "1.0.0";
    public static final int VARIANT = 7;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
            dispatcher.register(ClientCommands.literal("bingo").executes(context -> {
                var client = net.minecraft.client.Minecraft.getInstance();
                client.execute(() -> client.gui.setScreen(new PartyGamesMenuScreen()));
                context.getSource().sendFeedback(Component.literal("§aMinecraft Party Games 1.0.0 • Variant 7"));
                return 1;
            }))
        );

        HudElementRegistry.addLast(
            Identifier.fromNamespaceAndPath(MOD_ID, "party_games_hud"),
            new PartyGamesHud()
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> PartyGamesGameState.tick());
    }
}
