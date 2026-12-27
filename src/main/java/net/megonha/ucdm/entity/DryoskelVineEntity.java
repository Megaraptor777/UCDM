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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * One of Dryoskel's thick, thorny vines. The ground cracks from his buried hand towards the victim, the vine bursts out beside it,
 * reaches it in 0.4 s and then either GRABs it (holds it up and squeezes it for 3 s), PULLs it (a lash, then yanks it to his feet) or
 * WHIPs it (two lashes). Lashes deal the Wild Vine damage, squeezing a little every quarter second; all of it poisons. Three blows
 * on its foot, from whoever it holds or from a friend, cut it.
 */
public class DryoskelVineEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(DryoskelVineEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(DryoskelVineEntity.class, EntityDataSerializers.INT);
    /** The tick it was cut at (it falls back limp from there), or -1. */
    private static final EntityDataAccessor<Integer> CUT = SynchedEntityData.defineId(DryoskelVineEntity.class, EntityDataSerializers.INT);
    /** Ticks the crack runs under the ground before the vine comes out, and from then on how long it takes to reach. */
    public static final int GRAB = 0, PULL = 1, WHIP = 2, CRACK_TICKS = 8, REACH_TICKS = CRACK_TICKS + 8, HOLD = 60, PULL_TICKS = 12, REACH = 16, FALL_TICKS = 8;
    private static final int BLOWS = 3;
    private UUID owner;
    private float lash = 45, squeeze = 4;
    private Vec3 grip, crackFrom;
    private int blows = BLOWS, lastBlow = -100;
    /** Client: when it was last struck. */
    public int struckAt = -100;

    public DryoskelVineEntity(EntityType<? extends DryoskelVineEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(TARGET, -1); builder.define(MODE, GRAB); builder.define(CUT, -1); }
    public void setup(DryoskelEntity caster, LivingEntity target, int mode, float lash, float squeeze) {
        owner = caster.getUUID(); entityData.set(TARGET, target.getId()); entityData.set(MODE, mode); this.lash = lash; this.squeeze = squeeze;
    }
    /** Where under the ground it comes from: his buried hand. */
    void comeFrom(Vec3 hand) { crackFrom = hand; }
    public int mode() { return entityData.get(MODE); }
    public Entity tipTarget() { int id = entityData.get(TARGET); return id < 0 ? null : level().getEntity(id); }
    public int cutAt() { return entityData.get(CUT); }
    public int lifetime() { return cutAt() >= 0 ? cutAt() + FALL_TICKS : REACH_TICKS + (mode() == GRAB ? HOLD : mode() == PULL ? PULL_TICKS : 18) + FALL_TICKS; }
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
        if (cutAt() >= 0) return;
        if (tickCount <= CRACK_TICKS && crackFrom != null) {   // the ground bursts along the way from his hand to where it comes out
            for (int i = 0; i < 3; i++) {
                Vec3 at = crackFrom.lerp(position(), (tickCount - 1 + i / 3.0) / CRACK_TICKS); at = DryoskelGrowthEntity.ground(server, at);
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), at.x, at.y + 0.15, at.z, 7, 0.25, 0.1, 0.25, 0.12);
            }
            if (tickCount % 3 == 0) playSound(SoundEvents.ROOTED_DIRT_BREAK, 1.6F, 0.6F);
        }
        if (tickCount == CRACK_TICKS) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), getX(), getY() + 0.2, getZ(), 30, 0.4, 0.2, 0.4, 0.15);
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
    @Override public boolean isPickable() { return tickCount >= CRACK_TICKS && cutAt() < 0; }
    @Override public boolean isAttackable() { return isPickable(); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || !isAttackable() || isRemoved() || amount <= 0 || tickCount - lastBlow < 4) return false;
        if (!(source.getEntity() instanceof LivingEntity striker) || server.getEntity(owner) instanceof DryoskelEntity caster && (striker == caster || DryoskelRules.serves(striker, caster))) return false;
        lastBlow = tickCount;
        server.sendParticles(DryoskelEntity.SAP, getX(), getY() + 1, getZ(), 14, 0.3, 0.6, 0.3, 0.05); playSound(SoundEvents.CAVE_VINES_BREAK, 2, 0.6F);
        if (--blows > 0) { server.broadcastEntityEvent(this, (byte) 5); return true; }
        entityData.set(CUT, tickCount); entityData.set(TARGET, -1); playSound(SoundEvents.SHEEP_SHEAR, 2, 0.6F);
        return true;
    }
    @Override public void handleEntityEvent(byte event) { if (event == 5) struckAt = tickCount; else super.handleEntityEvent(event); }
    static void hold(LivingEntity target, Vec3 at) {
        if (target instanceof ServerPlayer player) player.teleportTo(at.x, at.y, at.z); else target.setPos(at);
        target.setDeltaMovement(Vec3.ZERO); target.fallDistance = 0; target.hurtMarked = true;
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
