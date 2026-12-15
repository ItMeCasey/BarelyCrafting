package com.itmecasey.barelycrafting.forge;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelycrafting.ModContent;
import com.itmecasey.barelycrafting.client.StationOverlays;
import com.itmecasey.barelycrafting.client.StationScreen;

/** Client-only setup: the screen and the items shown on the station. */
final class ForgeClient {
    private ForgeClient() {
    }

    static void register() {
        BarelyCoreClient.screen(() -> ModContent.STATION_MENU, StationScreen::new);
        BarelyCoreClient.tick(client -> StationOverlays.tick());
    }
}
