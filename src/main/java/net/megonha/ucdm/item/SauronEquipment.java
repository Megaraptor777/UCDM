package net.megonha.ucdm.item;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class SauronEquipment {
    private SauronEquipment() { }
    public static boolean lavaBoots(LivingEntity entity, FluidState fluid) {
        return entity.getItemBySlot(EquipmentSlot.FEET).is(UCDM.SAURON_BOOTS.get()) && fluid.is(FluidTags.LAVA);
    }
    public static boolean onLavaSurface(LivingEntity entity) {
        if (!entity.getItemBySlot(EquipmentSlot.FEET).is(UCDM.SAURON_BOOTS.get())) return false;
        BlockPos pos = BlockPos.containing(entity.getX(), entity.getY() - 0.05, entity.getZ());
        FluidState fluid = entity.level().getFluidState(pos);
        return fluid.is(FluidTags.LAVA) && !entity.level().getFluidState(pos.above()).is(FluidTags.LAVA)
                && entity.getY() >= pos.getY() + fluid.getHeight(entity.level(), pos) - 0.15;
    }
    public static void invulnerability(EntityInvulnerabilityCheckEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || !event.getSource().is(DamageTypeTags.IS_FIRE)) return;
        if (entity.getItemBySlot(EquipmentSlot.CHEST).is(UCDM.SAURON_CHESTPLATE.get()) || onLavaSurface(entity)) event.setInvulnerable(true);
    }
    public static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity entity
                && (entity.getItemBySlot(EquipmentSlot.CHEST).is(UCDM.SAURON_CHESTPLATE.get()) || onLavaSurface(entity))) entity.clearFire();
    }
}
