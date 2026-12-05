package net.megonha.ucdm.tech;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/** Shared sounds of the UCDM machines. */
public final class MachineSounds {
    private MachineSounds() { }

    /** The panel's hatch clicking open. */
    public static void open(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.35F, 1.5F);
    }
    /** Powering up, or down. */
    public static void power(Level level, BlockPos pos, boolean on) {
        level.playSound(null, pos, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.4F, on ? 1.6F : 1.4F);
    }
}
