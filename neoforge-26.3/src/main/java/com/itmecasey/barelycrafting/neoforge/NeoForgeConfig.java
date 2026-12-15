package com.itmecasey.barelycrafting.neoforge;

import com.itmecasey.barelycore.api.config.BarelyCoreConfigs;
import com.itmecasey.barelycrafting.BarelyCrafting;
import com.itmecasey.barelycrafting.Settings;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The config file, built from the one key list in {@link Settings#KEYS}: {@code barelycrafting-common.toml} (everything the
 * server decides). A loaded or reloaded config pushes its values into {@link Settings}, which the game code reads.
 */
final class NeoForgeConfig {
    private NeoForgeConfig() {
    }

    static void register() {
        var builder = BarelyCoreConfigs.builder(BarelyCrafting.MODID, BarelyCoreConfigs.Side.LOCAL, "barelycrafting-common.toml");
        Map<String, Supplier<?>> values = new LinkedHashMap<>();
        for (Settings.Key k : Settings.KEYS) {
            builder.comment(k.describe()).translation("barelycrafting.configuration." + k.path());
            values.put(k.path(), switch (k.kind()) {
                case BOOL -> builder.define(k.path(), (boolean) k.def());
                case INT -> builder.define(k.path(), (int) k.def(), k.min(), k.max());
                case FACES -> builder.define(k.path(), (String) k.def(), Settings::validFaces);
            });
        }
        builder.onChange(() -> values.forEach((path, value) -> Settings.set(path, value.get()))).register();
    }
}
