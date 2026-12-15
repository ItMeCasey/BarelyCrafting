package com.itmecasey.barelycrafting.neoforge;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelycrafting.ModContent;
import com.itmecasey.barelycrafting.client.StationScreen;

/** Client-only setup: the screen. Never loaded on a dedicated server. */
public final class NeoForgeClient {
    private NeoForgeClient() {
    }

    /** The in-game config screen of the loader (Mods list, Config button). */
    static void installConfigScreen(net.neoforged.fml.ModContainer container) {
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class, net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
    }

    static void register() {
        BarelyCoreClient.screen(() -> ModContent.STATION_MENU, StationScreen::new);
        BarelyCoreClient.tick(client -> com.itmecasey.barelycrafting.client.StationOverlays.tick());
    }
}
