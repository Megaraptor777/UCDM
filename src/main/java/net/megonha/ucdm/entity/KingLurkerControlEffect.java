package net.megonha.ucdm.entity;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Marks a monster called by King Lurker's "My Children": the client coats its skin in a golden sheen. */
public class KingLurkerControlEffect extends MobEffect {
    public KingLurkerControlEffect() { super(MobEffectCategory.NEUTRAL, 0xFFC832); }
}
