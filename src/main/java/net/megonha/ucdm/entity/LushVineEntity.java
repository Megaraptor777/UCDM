package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Wild Vine: a thick vine rooted in the ground. It whips its target, grabs and squeezes it, or yanks it toward
 * Lushfiend, poisoning on every hit; in SWING mode it is the rope Lushfiend swings on. The vine's tip is the
 * synced target, so the client draws it reaching from the root to whatever it holds.
 */
public class LushVineEntity extends Entity {
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(LushVineEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(LushVineEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LATCH = SynchedEntityData.defineId(LushVineEntity.class, EntityDataSerializers.INT);
    public static final int WHIP = 0, GRAB = 1, PULL = 2, SWING = 3;
    public static final int GRAB_HOLD = 60, PULL_TICKS = 14, REACH = 16, POISON_TICKS = 100;
    private UUID owner;
    private float damage = 120, squeeze = 8;
    /** Blows it takes to cut the vine that holds someone. */
    private int blows = 3, lastBlow = -100;

    public LushVineEntity(EntityType<? extends LushVineEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    void setup(LushfiendEntity caster, Entity target, int mode, float damage, float squeeze, int latchTick) {
        owner = caster.getUUID(); entityData.set(MODE, mode); entityData.set(TARGET, target.getId()); entityData.set(LATCH, latchTick);
        this.damage = damage; this.squeeze = squeeze;
    }
    public int mode() { return entityData.get(MODE); }
    public int latchTick() { return entityData.get(LATCH); }
    public Entity tipTarget() { return level().getEntity(entityData.get(TARGET)); }
    public int lifetime() {
        return switch (mode()) { case GRAB -> latchTick() + GRAB_HOLD + 8; case PULL -> latchTick() + PULL_TICKS + 6; case SWING -> 200; default -> latchTick() + 8; };
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(MODE, WHIP); builder.define(TARGET, -1); builder.define(LATCH, 8); }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        Entity caster = owner == null ? null : server.getEntity(owner);
        if (tickCount >= lifetime() || caster == null || !caster.isAlive()) { discard(); return; }
        if (mode() == SWING) return;
        if (!(tipTarget() instanceof LivingEntity target) || !target.isAlive()) return;
        int latch = latchTick();
        if (tickCount == latch) {
            if (target.distanceTo(this) > REACH || !(caster instanceof Mob boss) || !BossTargeting.validVictim(boss, target)) { entityData.set(TARGET, -1); return; }
            strike(target, (LivingEntity) caster, damage);
            playSound(UCDM.LUSHFIEND_WHIP.get(), 2.5F, 0.9F + random.nextFloat() * 0.2F);
        }
        if (tickCount <= latch) return;
        switch (mode()) {
            case GRAB -> {
                if (tickCount > latch + GRAB_HOLD) { entityData.set(TARGET, -1); return; }
                Vec3 hold = position().add(0, 2.5, 0);   // lifted off the ground, wrapped in the vine
                if (target instanceof ServerPlayer player) player.teleportTo(hold.x, hold.y, hold.z); else target.setPos(hold);
                target.setDeltaMovement(Vec3.ZERO); target.fallDistance = 0; target.hurtMarked = true;
                if ((tickCount - latch) % 10 == 0) strike(target, (LivingEntity) caster, squeeze);
            }
            case PULL -> {
                if (tickCount > latch + PULL_TICKS) { entityData.set(TARGET, -1); return; }
                Vec3 toward = caster.position().subtract(target.position());
                if (toward.lengthSqr() > 9) { target.setDeltaMovement(toward.normalize().scale(1.1).add(0, 0.15, 0)); target.hurtMarked = true; }
            }
            default -> { }
        }
    }
    // --- Cutting it ---
    private boolean holding() { return (mode() == GRAB || mode() == PULL) && tickCount >= latchTick() && entityData.get(TARGET) != -1; }
    @Override public boolean isPickable() { return holding(); }
    @Override public boolean isAttackable() { return holding(); }
    @Override public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) { return net.minecraft.world.entity.EntityDimensions.scalable(1, mode() == GRAB ? 2.6F : 1); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (MODE.equals(key)) refreshDimensions(); }
    /** Struck three times (or shorn once) it gives way and lets go of whoever it held. */
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || !holding() || source.getEntity() instanceof LushfiendEntity || !(source.getEntity() instanceof LivingEntity) || tickCount - lastBlow < 4) return false;
        lastBlow = tickCount; cut(server, --blows <= 0); return true;
    }
    @Override public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!holding() || !stack.is(net.minecraft.world.item.Items.SHEARS)) return net.minecraft.world.InteractionResult.PASS;
        if (level() instanceof ServerLevel server) { stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand)); cut(server, true); }
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }
    private void cut(ServerLevel server, boolean through) {
        server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.CAVE_VINES.defaultBlockState()), getX(), getY() + 1.2, getZ(), through ? 40 : 12, 0.3, 0.8, 0.3, 0.1);
        playSound(net.minecraft.sounds.SoundEvents.CAVE_VINES_BREAK, 2, through ? 0.6F : 0.9F);
        if (through) discard();
    }
    private void strike(LivingEntity target, LivingEntity caster, float amount) {
        target.invulnerableTime = 0;
        if (target.hurt(damageSources().mobAttack(caster), amount)) target.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 1), caster);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
