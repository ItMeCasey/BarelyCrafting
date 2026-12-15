package com.itmecasey.barelycrafting.block;

import com.itmecasey.barelycrafting.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Holds the 3x3 grid. The items stay here when the screen closes and drop only when the block is broken. */
public class StationBlockEntity extends BlockEntity {
    public final GridContainer grid = new GridContainer(this::gridChanged);
    /** What this station crafted last (one craft's result); empty until it crafts something. Shown by SMWTI and Jade. */
    public ItemStack lastCrafted = ItemStack.EMPTY;
    private int storageLocks;

    /** Each bit describes one side of this station, matching Direction.ordinal(). */
    public boolean storageLocked(int side) {
        return side >= 0 && side < 6 && (storageLocks & (1 << side)) != 0;
    }

    public void toggleStorageLock(int side) {
        if (side < 0 || side >= 6) return;
        storageLocks ^= 1 << side;
        setChanged();
    }

    private void gridChanged() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    public StationBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.STATION, pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (storageLocks != 0) output.putInt("storage_locks", storageLocks);
        // Every slot is written, empty ones included: the stock helper skips empty slots, which would shuffle a crafting pattern.
        ValueOutput.TypedOutputList<ItemStack> list = output.list("grid", ItemStack.OPTIONAL_CODEC);
        for (int i = 0; i < grid.getContainerSize(); i++) {
            list.add(grid.getItem(i));
        }
        if (!lastCrafted.isEmpty()) {
            output.store("last_crafted", ItemStack.OPTIONAL_CODEC, lastCrafted);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        storageLocks = input.getIntOr("storage_locks", 0) & 63;
        int slot = 0;
        for (ItemStack stack : input.listOrEmpty("grid", ItemStack.OPTIONAL_CODEC)) {
            if (slot < grid.getContainerSize()) {
                grid.setItem(slot++, stack);
            }
        }
        for (; slot < grid.getContainerSize(); slot++) {
            grid.setItem(slot, ItemStack.EMPTY);
        }
        lastCrafted = input.read("last_crafted", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider registries) {
        return saveWithoutMetadata((HolderLookup.Provider) registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, grid);
        }
    }
}
