package net.megonha.ucdm.tech;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Nuclear waste, left by the Megalomania Reactor with every niobium ingot. Carrying it is unhealthy: every few seconds
 * whoever holds it in their inventory is poisoned and weakened. Good for nothing but being thrown away (lava, a cactus,
 * a trash can); if too much of it stays in the reactor, the reactor blows up.
 */
public class NuclearWasteItem extends Item {
    public NuclearWasteItem(Properties properties) { super(properties); }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof LivingEntity living) || living.tickCount % 40 != 0) return;
        if (entity instanceof net.minecraft.world.entity.player.Player player && player.isCreative()) return;
        living.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
        living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
    }
}
