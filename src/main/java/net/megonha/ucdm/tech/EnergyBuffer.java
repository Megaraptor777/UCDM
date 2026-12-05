package net.megonha.ucdm.tech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Forge energy (FE, the same unit as RF) kept by a UCDM machine. Cables and other mods see only the public
 * receive/extract limits; the machine itself generates and spends with {@link #add} and {@link #take}, which ignore
 * them. Every change marks the owner dirty through {@code changed}.
 */
public class EnergyBuffer extends EnergyStorage {
    private final Runnable changed;

    public EnergyBuffer(int capacity, int maxReceive, int maxExtract, Runnable changed) {
        super(capacity, maxReceive, maxExtract);
        this.changed = changed;
    }

    @Override public int receiveEnergy(int amount, boolean simulate) {
        int received = super.receiveEnergy(amount, simulate);
        if (received > 0 && !simulate) changed.run();
        return received;
    }
    @Override public int extractEnergy(int amount, boolean simulate) {
        int extracted = super.extractEnergy(amount, simulate);
        if (extracted > 0 && !simulate) changed.run();
        return extracted;
    }

    public void set(int value) { energy = Math.max(0, Math.min(capacity, value)); changed.run(); }
    public boolean full() { return energy >= capacity; }
    public int room() { return capacity - energy; }
    /** Generated inside the machine; returns how much fitted. */
    public int add(int amount) { int added = Math.max(0, Math.min(amount, room())); if (added > 0) { energy += added; changed.run(); } return added; }
    /** Spent inside the machine; returns how much there was to spend. */
    public int take(int amount) { int taken = Math.max(0, Math.min(amount, energy)); if (taken > 0) { energy -= taken; changed.run(); } return taken; }

    /**
     * Offers up to {@code limit} FE to every neighbour that accepts energy, nearest face first; {@code skip} keeps
     * batteries from handing energy back and forth between themselves.
     */
    public void push(Level level, BlockPos pos, int limit, java.util.function.Predicate<BlockPos> skip) {
        int left = Math.min(limit, energy);
        for (Direction side : Direction.values()) {
            if (left <= 0) return;
            BlockPos other = pos.relative(side);
            if (skip.test(other)) continue;
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, other, side.getOpposite());
            if (target == null || !target.canReceive()) continue;
            int moved = target.receiveEnergy(left, false);
            if (moved > 0) { take(moved); left -= moved; }
        }
    }

    /** Thousands split by plain spaces: the system locale's separator can be a narrow no-break space the game font lacks. */
    public static String format(int energy) { return String.format(java.util.Locale.ROOT, "%,d", energy).replace(',', ' '); }
}
