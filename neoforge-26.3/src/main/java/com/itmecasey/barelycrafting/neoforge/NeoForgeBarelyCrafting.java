package com.itmecasey.barelycrafting.neoforge;

import com.itmecasey.barelycrafting.BarelyCrafting;
import com.itmecasey.barelycrafting.ExternalInventory;
import com.itmecasey.barelycrafting.Inventories;
import com.itmecasey.barelycrafting.ModContent;
import com.itmecasey.barelycore.api.compat.BarelyCoreItemStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.registration.BarelyCoreTabs;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;

/** NeoForge entry point for Minecraft 26.x. Registers the content and teaches the station to read neighboring item storage. */
@Mod(BarelyCrafting.MODID)
public final class NeoForgeBarelyCrafting {
    public NeoForgeBarelyCrafting(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        boolean client = net.neoforged.fml.loading.FMLEnvironment.getDist() == net.neoforged.api.distmarker.Dist.CLIENT;
        BarelyCrafting.init(FMLPaths.CONFIGDIR::get, container.getModInfo().getVersion().toString(), org.slf4j.LoggerFactory.getLogger("BarelyCrafting")::info);
        NeoForgeConfig.register();
        if (client) {
            NeoForgeClient.installConfigScreen(container);
        }
        register();
        if (client) {
            NeoForgeClient.register();
        }
        com.itmecasey.barelycrafting.Crafter.craftedHook = net.neoforged.neoforge.event.EventHooks::firePlayerCraftingEvent;
        Inventories.loaderFinder = (level, pos, face) -> {
            BarelyCoreItemStorage storage = BarelyCoreTransfers.items(level, pos, face);
            return storage == null ? null : new StorageView(storage);
        };
        com.itmecasey.barelycrafting.Dev.call("com.itmecasey.barelycrafting.neoforge.dev.NeoForgeDev", "install", modBus);
    }

    /** Registered through BarelyCore; the factories run when the loader fills each registry. */
    private static void register() {
        String station = "crafting_station";
        BarelyCoreRegistrations.register(BarelyCrafting.MODID, Registries.BLOCK, station, id -> ModContent.STATION_BLOCK);
        BarelyCoreRegistrations.register(BarelyCrafting.MODID, Registries.ITEM, station, id -> ModContent.STATION_ITEM);
        BarelyCoreRegistrations.register(BarelyCrafting.MODID, Registries.BLOCK_ENTITY_TYPE, station, id -> ModContent.STATION);
        BarelyCoreRegistrations.register(BarelyCrafting.MODID, Registries.MENU, station, id -> ModContent.STATION_MENU);
        BarelyCoreTabs.register(BarelyCrafting.MODID, "main", Component.translatable("itemGroup.barelycrafting"), () -> ModContent.STATION_ITEM,
                output -> output.accept(ModContent.STATION_ITEM));
    }

    /** A BarelyCore item storage seen as an {@link ExternalInventory}. */
    private record StorageView(BarelyCoreItemStorage storage) implements ExternalInventory {
        @Override
        public int slots() {
            return storage.size();
        }

        @Override
        public ItemStack get(int slot) {
            return storage.getStack(slot);
        }

        @Override
        public ItemStack insert(ItemStack stack, boolean simulate) {
            return storage.insert(stack, simulate);
        }

        @Override
        public ItemStack insertSlot(int slot, ItemStack stack, boolean simulate) {
            return storage.insertSlot(slot, stack, simulate);
        }

        @Override
        public ItemStack extract(int slot, int amount, boolean simulate) {
            return storage.extract(slot, amount, simulate);
        }
    }
}
