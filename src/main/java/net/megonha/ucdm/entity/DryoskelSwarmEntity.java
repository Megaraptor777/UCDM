package net.megonha.ucdm.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Insects out of the hollow of Dryoskel's back: they follow their victim around corners and sting, but water and fire (even a torch in the hand) drive them away. */
public class DryoskelSwarmEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private static final EntityDataAccessor<Boolean> SCARED = SynchedEntityData.defineId(DryoskelSwarmEntity.class, EntityDataSerializers.BOOLEAN);
    static final int LIFE = 260, LEAVE = 24;
    private static final double SPEED = 0.27;   // a walk does not shake them off, a run does
    private UUID owner, prey;
    private int leaving;
    public DryoskelSwarmEntity(EntityType<? extends DryoskelSwarmEntity> type, Level level) { super(type, level); setNoGravity(true); }
    static void release(ServerLevel server, DryoskelEntity caster, LivingEntity prey, Vec3 at, Vec3 velocity) {
        var swarm = UCDM.DRYOSKEL_SWARM.get().create(server); if (swarm == null) return;
        swarm.owner = caster.getUUID(); swarm.prey = prey.getUUID(); swarm.moveTo(at.x, at.y, at.z); swarm.setDeltaMovement(velocity); server.addFreshEntity(swarm);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(SCARED, false); }
    public boolean scared() { return entityData.get(SCARED); }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (!(server.getEntity(owner) instanceof DryoskelEntity caster) || !caster.isAlive() || tickCount > LIFE) scare(server, false);
        if (scared()) { setDeltaMovement(getDeltaMovement().scale(0.9).add(0, 0.035, 0)); setPos(position().add(getDeltaMovement())); if (++leaving > LEAVE) discard(); return; }
        LivingEntity victim = server.getEntity(prey) instanceof LivingEntity living && living.isAlive() ? living : null;
        DryoskelEntity caster = (DryoskelEntity) server.getEntity(owner);
        if (victim == null || !BossTargeting.validVictim(caster, victim)) { victim = caster.getTarget(); if (victim == null) { scare(server, false); return; } prey = victim.getUUID(); }
        if (tickCount % 4 == 0 && frightened(server, victim)) { scare(server, true); return; }
        Vec3 to = victim.getBoundingBox().getCenter().add(Math.sin(tickCount * 0.3 + getId()) * 0.4, 0.3, Math.cos(tickCount * 0.27 + getId()) * 0.4).subtract(position());
        double distance = to.length();
        if (tickCount > 8) setDeltaMovement(getDeltaMovement().lerp(distance < 0.3 ? Vec3.ZERO : to.scale(Math.min(SPEED, distance * 0.3) / distance), 0.18)); else setDeltaMovement(getDeltaMovement().scale(0.94));
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) setDeltaMovement(getDeltaMovement().multiply(0.6, 0, 0.6).add(0, 0.16, 0));   // over the wall
        if (tickCount % 16 == getId() % 16) playSound(SoundEvents.BEE_LOOP_AGGRESSIVE, 0.9F, 1.5F);
        if (tickCount > 8 && tickCount % 10 == 0 && distance < 1.2 + victim.getBbWidth() / 2) { victim.invulnerableTime = 0; if (caster.harm(victim, caster.skill("swarm"))) playSound(SoundEvents.BEE_STING, 1, 1.3F); }
    }
    private boolean frightened(ServerLevel server, LivingEntity victim) {
        if (isInWaterRainOrBubble() || isInLava() || victim.isUnderWater() || distanceToSqr(victim) < 9 && (victim.isOnFire() || flame(victim.getMainHandItem()) || flame(victim.getOffhandItem()))) return true;
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-2, -2, -2), blockPosition().offset(2, 1, 2))) if (burns(server.getBlockState(pos))) return true;
        return false;
    }
    static boolean burns(BlockState state) { return state.is(BlockTags.FIRE) || state.getFluidState().is(FluidTags.LAVA) || state.is(BlockTags.CAMPFIRES) && state.getValue(CampfireBlock.LIT); }
    private static boolean flame(ItemStack held) { return held.is(Items.TORCH) || held.is(Items.SOUL_TORCH) || held.is(Items.LANTERN) || held.is(Items.SOUL_LANTERN) || held.is(Items.LAVA_BUCKET) || held.is(Items.CAMPFIRE) || held.is(Items.SOUL_CAMPFIRE) || held.is(Items.FIRE_CHARGE); }
    private void scare(ServerLevel server, boolean smoke) {
        if (scared()) return;
        entityData.set(SCARED, true); noPhysics = true; setDeltaMovement(random.nextGaussian() * 0.12, 0.1, random.nextGaussian() * 0.12);
        if (smoke) { server.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.4, getZ(), 16, 0.4, 0.4, 0.4, 0.02); playSound(SoundEvents.BEE_HURT, 1.5F, 1.4F); }
    }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isAttackable() { return !scared(); }
    /** Blows go through them; only fire does something. */
    @Override public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel server && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) { scare(server, true); return true; }
        return false;
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
