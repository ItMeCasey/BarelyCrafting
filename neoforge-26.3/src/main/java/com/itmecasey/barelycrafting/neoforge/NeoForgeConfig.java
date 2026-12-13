package com.itmecasey.barelycrafting.neoforge;

import com.itmecasey.barelycrafting.Settings;
import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The NeoForge config files, built from the one key list in {@link Settings#KEYS}: {@code barelycrafting-common.toml} (everything the
 * server decides). A loaded or reloaded config pushes its values into
 * {@link Settings}, which the game code reads.
 */
// Minecraft 26.3 (FML 12) names the per-instance config type LOCAL; 26.2 calls it COMMON.
final class NeoForgeConfig {
    private static final Map<String, ModConfigSpec.ConfigValue<?>> COMMON = new LinkedHashMap<>();
    private static ModConfigSpec commonSpec;

    private NeoForgeConfig() {
    }

    static void register(ModContainer container, IEventBus modBus) {
        commonSpec = build(COMMON);
        container.registerConfig(ModConfig.Type.LOCAL, commonSpec, "barelycrafting-common.toml");
        modBus.addListener(ModConfigEvent.Loading.class, e -> push(e.getConfig()));
        modBus.addListener(ModConfigEvent.Reloading.class, e -> push(e.getConfig()));
    }

    private static ModConfigSpec build(Map<String, ModConfigSpec.ConfigValue<?>> into) {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        for (Settings.Key k : Settings.KEYS) {
            b.comment(k.describe()).translation("barelycrafting.configuration." + k.path());
            into.put(k.path(), switch (k.kind()) {
                case BOOL -> b.define(k.path(), (boolean) k.def());
                case INT -> b.defineInRange(k.path(), (int) k.def(), k.min(), k.max());
                case FACES -> b.define(k.path(), (String) k.def(), o -> o instanceof String s && Settings.validFaces(s));
            });
        }
        return b.build();
    }

    private static void push(ModConfig config) {
        Map<String, ModConfigSpec.ConfigValue<?>> values = config.getSpec() == commonSpec ? COMMON : null;
        if (values != null) {
            values.forEach((path, value) -> Settings.set(path, value.get()));
        }
    }
}
