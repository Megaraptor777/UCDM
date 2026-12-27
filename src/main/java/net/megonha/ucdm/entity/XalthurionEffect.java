package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * What Xal'thurion does to a mind: Mind Control (the client walks the other way round, see XalthurionMind), Terror (blows land weaker and
 * footsteps that are not there come closer) and Crushed (nobody jumps, nor walks as fast, under the weight of his mind).
 */
public class XalthurionEffect extends MobEffect {
    private XalthurionEffect(int color) { super(MobEffectCategory.HARMFUL, color); }
    public static XalthurionEffect control() { return new XalthurionEffect(0xFFCB2E); }
    public static XalthurionEffect terror() { return new XalthurionEffect(0x2A2118); }
    public static MobEffect crushed() {
        return new XalthurionEffect(0x6A5A2A).addAttributeModifier(Attributes.JUMP_STRENGTH, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "crushed_jump"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "crushed_speed"), -0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}
