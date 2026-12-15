package com.itmecasey.barelycrafting.client;

import com.itmecasey.barelycrafting.ModContent;
import com.itmecasey.barelycrafting.block.StationBlockEntity;
import com.itmecasey.barelycore.api.client.overlay.BlockOverlays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** Shows occupied crafting input cells on the station top through Barely Core's block overlay API. */
public final class StationOverlays {
    private static final int SCAN_PERIOD = 10;
    private static final double RANGE = 24.0;
    /** Centers of the three cell columns and rows drawn on crafting_station_top.png, in model pixels. */
    private static final double[] CELL_CENTER = {3.0, 8.0, 13.0};
    /** The slab top in crafting_station.json; the rim and posts rise to 16 around it. */
    private static final double SURFACE_Y = 15.0;
    private static final double FLAT_ITEM_SIZE = 0.45;
    private static final double BLOCK_ITEM_SIZE = 0.75;
    /** Vanilla ground scales, applied here because the items are drawn with no display transform. */
    private static final double FLAT_GROUND_SCALE = 0.5;
    private static final double BLOCK_GROUND_SCALE = 0.25;
    private static final double SPRITE_DEPTH = 1.0 / 16.0;
    private static ClientLevel trackedLevel;
    private static final Set<BlockPos> tracked = new HashSet<>();
    private static int ticks;

    private StationOverlays() {}

    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        if (level != trackedLevel) {
            removeAll();
            tracked.clear();
            trackedLevel = level;
            ticks = 0;
        }
        if (level == null || client.player == null || ++ticks % SCAN_PERIOD != 0) return;

        Vec3 camera = client.player.position();
        BlockPos playerPos = client.player.blockPosition();
        int centerX = playerPos.getX() >> 4;
        int centerZ = playerPos.getZ() >> 4;
        Set<BlockPos> nearby = new HashSet<>();
        for (int cx = centerX - 2; cx <= centerX + 2; cx++) {
            for (int cz = centerZ - 2; cz <= centerZ + 2; cz++) {
                if (!level.getChunkSource().hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (var entity : chunk.getBlockEntities().values()) {
                    if (!(entity instanceof StationBlockEntity)) continue;
                    BlockPos pos = entity.getBlockPos().immutable();
                    if (Vec3.atCenterOf(pos).distanceToSqr(camera) > RANGE * RANGE) continue;
                    nearby.add(pos);
                    if (!tracked.contains(pos)) register(level, pos);
                }
            }
        }
        for (BlockPos old : tracked) {
            if (!nearby.contains(old)) remove(level, old);
        }
        tracked.clear();
        tracked.addAll(nearby);
    }

    private static void register(ClientLevel level, BlockPos pos) {
        for (int slot = 0; slot < 9; slot++) {
            final int index = slot;
            int row = slot / 3;
            int col = slot % 3;
            // Core anchors an UP overlay just above y = 16; lower it to the slab top.
            Vec3 offset = new Vec3(CELL_CENTER[col] / 16.0 - 0.5, SURFACE_Y / 16.0 - 1.0, CELL_CENTER[row] / 16.0 - 0.5);
            BlockOverlays.put(level, overlayId(pos, slot), new BlockOverlays.Definition(pos, Direction.UP, offset, RANGE,
                    state -> state.is(ModContent.STATION_BLOCK), (clientLevel, blockPos) -> {
                        if (!(clientLevel.getBlockEntity(blockPos) instanceof StationBlockEntity station)) return java.util.List.of();
                        var stack = station.grid.getItem(index);
                        if (stack.isEmpty()) return java.util.List.of();
                        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                        if (itemId == null) return java.util.List.of();
                        // NONE applies no display transform, so the model stays centered on the cell;
                        // GROUND moved it by the model's own translation (2/16 sprites, 3/16 blocks) times the size.
                        var probe = new ItemStackRenderState();
                        Minecraft.getInstance().getItemModelResolver()
                                .updateForTopItem(probe, stack, ItemDisplayContext.NONE, clientLevel, null, 0);
                        boolean block = probe.usesBlockLight();
                        double size = block ? BLOCK_ITEM_SIZE * BLOCK_GROUND_SCALE : FLAT_ITEM_SIZE * FLAT_GROUND_SCALE;
                        // Overlay-local z is the face normal: lift the center so the model rests on the surface.
                        double lift = (block ? size : size * SPRITE_DEPTH) / 2.0;
                        return java.util.List.of(new BlockOverlays.Item(itemId, size, ItemDisplayContext.NONE,
                                new Vec3(0.0, 0.0, lift), block));
                    }));
        }
    }

    private static net.minecraft.resources.Identifier overlayId(BlockPos pos, int slot) {
        return ModContent.id("station_input/" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ() + "/" + slot);
    }

    private static void remove(ClientLevel level, BlockPos pos) {
        for (int slot = 0; slot < 9; slot++) BlockOverlays.remove(level, overlayId(pos, slot));
    }

    private static void removeAll() {
        if (trackedLevel != null) for (BlockPos pos : tracked) remove(trackedLevel, pos);
    }
}
