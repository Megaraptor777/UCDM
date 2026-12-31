package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/**
 * A red spike flung from a Stegas's tail: 11 damage to what it strikes (each spike counts, so a volley can land them
 * all), never to another Stegas. It cannot be picked up, and those stuck in the ground crumble after a while.
 */
public class StegasSpikeEntity extends AbstractArrow {
    public StegasSpikeEntity(EntityType<? extends StegasSpikeEntity> type, Level level) { super(type, level); pickup = Pickup.DISALLOWED; }
    public StegasSpikeEntity(EntityType<? extends StegasSpikeEntity> type, LivingEntity owner, Level level) {
        super(type, owner, level, new ItemStack(MonsterUpdate8.STEGAS_PLATE_FRAGMENT.get()), null);
        pickup = Pickup.DISALLOWED;
    }
    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(MonsterUpdate8.STEGAS_PLATE_FRAGMENT.get()); }
    @Override protected boolean canHitEntity(Entity entity) { return super.canHitEntity(entity) && !(entity instanceof StegasEntity) && !(entity instanceof BodyPart part && part.getParent() instanceof StegasEntity); }

    @Override protected void onHitEntity(EntityHitResult result) {
        Entity victim = result.getEntity(), owner = getOwner();
        victim.invulnerableTime = 0;
        if (victim.hurt(damageSources().arrow(this, owner != null ? owner : this), StegasEntity.SPIKE_DAMAGE)) playSound(UCDM.STEGAS_SPIKE_HIT.get(), 1.2F, 0.9F + random.nextFloat() * 0.2F);
        if (!level().isClientSide) discard();
    }
    @Override protected SoundEvent getDefaultHitGroundSoundEvent() { return UCDM.STEGAS_SPIKE_HIT.get(); }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && (inGround && tickCount > 100 || tickCount > 400)) discard();
    }
}
