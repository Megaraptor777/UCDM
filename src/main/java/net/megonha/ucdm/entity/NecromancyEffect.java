package net.megonha.ucdm.entity;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * The mark of Rocket Tyrant's necromancy on what he raised from the dead (and on the dark doppelgangers of those he
 * killed). It does nothing by itself: the client draws whoever carries it translucent and in black and white.
 */
public class NecromancyEffect extends MobEffect {
    public NecromancyEffect() { super(MobEffectCategory.NEUTRAL, 0x2A2A2A); }
}
