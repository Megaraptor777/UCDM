package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * One of Dryoskel's thick, thorny vines, bursting from the ground beside it. It reaches its victim in 0.4 s and then
 * either GRABs it (holds it up and squeezes it for 3 s), PULLs it (a lash, then yanks it to Dryoskel's feet) or WHIPs
 * it (two lashes). Lashes deal the Wild Vine damage, squeezing a little every quarter second; all of it poisons.
 */
public class DryoskelVineEntity extends Entity {
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(DryoskelVineEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(DryoskelVineEntity.class, EntityDataSerializers.INT);
    public static final int GRAB = 0, PULL = 1, WHIP = 2, REACH_TICKS = 8, HOLD = 60, PULL_TICKS = 12, REACH = 16;
    private UUID owner;
    private float lash = 45, squeeze = 4;
    private Vec3 grip;

    public DryoskelVineEntity(EntityType<? extends DryoskelVineEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(TARGET, -1); builder.define(MODE, GRAB); }
    public void setup(DryoskelEntity caster, LivingEntity target, int mode, float lash, float squeeze) {
        owner = caster.getUUID(); entityData.set(TARGET, target.getId()); entityData.set(MODE, mode); this.lash = lash; this.squeeze = squeeze;
    }
    public int mode() { return entityData.get(MODE); }
    public Entity tipTarget() { int id = entityData.get(TARGET); return id < 0 ? null : level().getEntity(id); }
    public int lifetime() { return REACH_TICKS + (mode() == GRAB ? HOLD : mode() == PULL ? PULL_TICKS : 18) + 8; }
    /** Client: 0..1 strike pulse of a whip lash, for the renderer's snap. */
    public float lashPulse(float age) {
        if (mode() != WHIP) return 0;
        float a = Math.abs(age - REACH_TICKS), b = Math.abs(age - REACH_TICKS - 12);
        return Math.max(0, 1 - Math.min(a, b) / 3F);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= lifetime() || !(server.getEntity(owner) instanceof DryoskelEntity caster) || !caster.isAlive()) { discard(); return; }
        if (tickCount == 1) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), getX(), getY() + 0.2, getZ(), 20, 0.4, 0.2, 0.4, 0.1);
        if (!(tipTarget() instanceof LivingEntity target) || !target.isAlive()) return;
        if (tickCount == REACH_TICKS && (target.distanceTo(this) > REACH || !BossTargeting.validVictim(caster, target))) { entityData.set(TARGET, -1); return; }
        switch (mode()) {
            case GRAB -> {
                if (tickCount == REACH_TICKS) { grip = target.position().add(0, 1.2, 0); playSound(SoundEvents.CAVE_VINES_PLACE, 2, 0.6F); }
                if (grip != null && tickCount > REACH_TICKS) {
                    if (tickCount > REACH_TICKS + HOLD) { entityData.set(TARGET, -1); return; }
                    hold(target, grip);
                    if (tickCount % 5 == 0) {
                        target.invulnerableTime = 0; caster.harm(target, squeeze);   // squeezed tighter every quarter second
                        server.sendParticles(DryoskelEntity.VENOM, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 4, 0.3, 0.4, 0.3, 0);
                    }
                }
            }
            case PULL -> {
                if (tickCount == REACH_TICKS) { target.invulnerableTime = 0; caster.harm(target, lash); playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.6F); }
                if (tickCount > REACH_TICKS && tickCount <= REACH_TICKS + PULL_TICKS) {
                    // Yanked toward Dryoskel's feet, stopping just in front of it.
                    Vec3 goal = caster.position().add(Vec3.directionFromRotation(0, caster.yBodyRot).scale(2.5));
                    Vec3 toward = goal.subtract(target.position());
                    if (toward.lengthSqr() > 1) {
                        Vec3 pull = toward.normalize().scale(Math.min(1.1, toward.length() * 0.4)).add(0, 0.12, 0);
                        target.setDeltaMovement(pull); target.hurtMarked = true; target.fallDistance = 0;
                    }
                }
            }
            case WHIP -> {
                if (tickCount == REACH_TICKS || tickCount == REACH_TICKS + 12) {
                    target.invulnerableTime = 0;
                    if (caster.harm(target, lash)) {
                        Vec3 away = target.position().subtract(position()).multiply(1, 0, 1);
                        if (away.lengthSqr() > 0.01) target.push(away.normalize().x * 0.6, 0.35, away.normalize().z * 0.6);
                        target.hurtMarked = true;
                    }
                    playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5F); playSound(SoundEvents.CAVE_VINES_PLACE, 2, 0.5F);
                }
            }
            default -> { }
        }
    }
    private static void hold(LivingEntity target, Vec3 at) {
        if (target instanceof ServerPlayer player) player.teleportTo(at.x, at.y, at.z); else target.setPos(at);
        target.setDeltaMovement(Vec3.ZERO); target.fallDistance = 0; target.hurtMarked = true;
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
