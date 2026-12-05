package net.megonha.ucdm.entity;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Marks a monster called by Dryoskel's "Fight For Me": green sap swirls around it and the client tints its skin green. */
public class DryoskelControlEffect extends MobEffect {
    public DryoskelControlEffect() { super(MobEffectCategory.NEUTRAL, 0x4CD13A); }
}
