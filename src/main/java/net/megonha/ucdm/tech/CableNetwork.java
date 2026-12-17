package net.megonha.ucdm.tech;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * How cables move things. Cables keep nothing: whatever a machine pushes into an energy cable, or a hopper into an
 * item cable, is handed on at once to the blocks at the far ends of the connected cables, nearest first.
 * <ul>
 * <li>Energy: up to {@value #ENERGY_RATE} FE per push, shared evenly. What a battery pushes never goes to another
 * battery (as when they touch), so a bank of batteries does not pass its charge back and forth; a face set to pull
 * from a battery does move its charge on.</li>
 * <li>Items: into the first container with room.</li>
 * </ul>
 * Faces set to pull ({@link CableBlockEntity}) never get anything delivered.
 */
public final class CableNetwork {
    public static final int ENERGY_RATE = 16_000, LIMIT = 4_096;

    private CableNetwork() { }

    /** A face of a cable that leads into a block that is not a cable. */
    record End(BlockPos cable, Direction side) {
        BlockPos target() { return cable.relative(side); }
    }

    /** The ends of the network {@code start} belongs to, nearest first; pulling faces only if {@code pulling}. */
    static List<End> ends(Level level, BlockPos start, Block cable, boolean pulling) {
        List<End> ends = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>(Set.of(start));
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty() && seen.size() <= LIMIT) {
            BlockPos at = queue.poll();
            BlockState state = level.getBlockState(at);
            if (!state.is(cable)) continue;
            for (Direction side : Direction.values()) {
                CableBlock.Side value = state.getValue(CableBlock.SIDES.get(side));
                BlockPos next = at.relative(side);
                if (value == CableBlock.Side.NONE || !level.isLoaded(next)) continue;
                if (level.getBlockState(next).is(cable)) { if (seen.add(next)) queue.add(next); }
                else if (value == CableBlock.Side.CONNECTED || pulling) ends.add(new End(at, side));
            }
        }
        return ends;
    }

    /** The containers the item network around {@code cable} delivers to, without the one at {@code source}. */
    static List<IItemHandler> itemTargets(Level level, BlockPos cable, @Nullable BlockPos source) {
        List<IItemHandler> targets = new ArrayList<>();
        Set<BlockPos> done = new LinkedHashSet<>();
        for (End end : ends(level, cable, TechContent.ITEM_CABLE.get(), false)) {
            if (end.target().equals(source) || !done.add(end.target())) continue;
            IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, end.target(), end.side().getOpposite());
            if (target != null) targets.add(target);
        }
        return targets;
    }

    private static boolean delivering;   // another mod's cable at an end could push straight back in

    /**
     * Hands up to {@value #ENERGY_RATE} of {@code amount} FE to the blocks the energy network around {@code cable} delivers
     * to (not the one at {@code source}, nor batteries if {@code skipBatteries}): an even share each, then what is left to
     * whoever still has room. Returns how much they took.
     */
    static int deliver(Level level, BlockPos cable, @Nullable BlockPos source, int amount, boolean skipBatteries, boolean simulate) {
        if (delivering || amount <= 0) return 0;
        delivering = true;
        try {
            List<IEnergyStorage> targets = new ArrayList<>();
            Set<BlockPos> done = new HashSet<>();
            for (End end : ends(level, cable, TechContent.ENERGY_CABLE.get(), false)) {
                BlockPos at = end.target();
                if (at.equals(source) || !done.add(at) || skipBatteries && level.getBlockEntity(at) instanceof BatteryBlockEntity) continue;
                IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, end.side().getOpposite());
                if (target != null && target.canReceive()) targets.add(target);
            }
            int left = Math.min(amount, ENERGY_RATE), given = 0;
            for (int i = 0; i < targets.size() && left > 0; i++) {
                int moved = targets.get(i).receiveEnergy(left / (targets.size() - i), simulate);
                left -= moved; given += moved;
            }
            for (int i = 0; i < targets.size() && left > 0; i++) {
                int moved = targets.get(i).receiveEnergy(left, simulate);
                left -= moved; given += moved;
            }
            return given;
        } finally {
            delivering = false;
        }
    }

    /** What an energy cable shows to the machine on {@code side}: room for {@value #ENERGY_RATE} FE, passed straight on. */
    public static final class Energy implements IEnergyStorage {
        private final Level level;
        private final BlockPos pos;
        @Nullable private final Direction side;

        public Energy(Level level, BlockPos pos, @Nullable Direction side) { this.level = level; this.pos = pos; this.side = side; }

        @Override public int receiveEnergy(int amount, boolean simulate) {
            if (level.isClientSide) return 0;
            BlockPos source = side == null ? null : pos.relative(side);
            return deliver(level, pos, source, amount, source != null && level.getBlockEntity(source) instanceof BatteryBlockEntity, simulate);
        }
        @Override public int extractEnergy(int amount, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return 0; }
        @Override public int getMaxEnergyStored() { return ENERGY_RATE; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    }

    /** What an item cable shows to a hopper or another mod's pipe: one always-empty slot that sends items on. */
    public static final class Items implements IItemHandler {
        private static boolean busy;
        private final Level level;
        private final BlockPos pos;
        @Nullable private final Direction side;

        public Items(Level level, BlockPos pos, @Nullable Direction side) { this.level = level; this.pos = pos; this.side = side; }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (busy || stack.isEmpty() || level.isClientSide) return stack;
            busy = true;
            try {
                ItemStack left = stack;
                for (IItemHandler target : itemTargets(level, pos, side == null ? null : pos.relative(side))) {
                    left = ItemHandlerHelper.insertItemStacked(target, left, simulate);
                    if (left.isEmpty()) break;
                }
                return left;
            } finally {
                busy = false;
            }
        }
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return true; }
    }
}
