package net.megonha.ucdm.entity;

import net.minecraft.world.entity.LivingEntity;

/** A boss whose blood weapons (spears of black blood) strike for it: Scathrax and Sageki Kyiozaki. */
public interface BloodCaster {
    /** Deals {@code damage} to {@code victim} as this caster, with whatever its wounds carry; true if it landed. */
    boolean harm(LivingEntity victim, float damage);
}
