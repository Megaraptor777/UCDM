package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lush Hands: a giant hand of mossy slate that bursts out of the ground. It punches straight ahead, slams down on
 * the spot in front of it, grabs and crushes its target in its fist, or smashes a wall out of Lushfiend's way.
 * The timeline (rise, strike, sink) is shared with the renderer through the action and the entity's age.
 */
public class LushHandEntity extends Entity {
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(LushHandEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(LushHandEntity.class, EntityDataSerializers.INT);
    public static final int PUNCH = 0, SMASH = 1, GRAB = 2, BREAK = 3, CLAP = 4, SPROUT = 5;
    /** The Palm: ticks from rising to the clap, and how far from the target each hand comes out. The hand that breaks the silence strikes much sooner. */
    public static final int CLAP_HIT = 20, SPROUT_HIT = 8;
    public static final double CLAP_APART = 4.4, CLAP_WIDTH = 1.7;
    public static final int RISE = 10, STRIKE = 16, GRAB_HOLD = 60, SINK = 10;
    /** Scale 2: the hand stands ~5 blocks tall; the fist closes about 3.6 blocks up, a block in front of the wrist. */
    static final double PALM_HEIGHT = 3.6, PALM_FORWARD = 1.0, REACH = 5.5, SMASH_RADIUS = 2.6;
    private UUID owner;
    private float damage = 250, crush = 20;

    public LushHandEntity(EntityType<? extends LushHandEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    void setup(LushfiendEntity caster, LivingEntity target, int action, float damage, float crush) {
        owner = caster.getUUID(); entityData.set(ACTION, action); entityData.set(TARGET, target.getId()); this.damage = damage; this.crush = crush;
    }
    public int action() { return entityData.get(ACTION); }
    public int lifetime() { return switch (action()) { case GRAB -> STRIKE + GRAB_HOLD + SINK; case CLAP -> CLAP_HIT + 14 + SINK; default -> STRIKE + 8 + SINK; }; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(ACTION, PUNCH); builder.define(TARGET, -1); }
    Vec3 forward() { return Vec3.directionFromRotation(0, getYRot()); }
    Vec3 palm() { return position().add(forward().scale(PALM_FORWARD)).add(0, PALM_HEIGHT, 0); }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= lifetime()) { discard(); return; }
        if (tickCount == 1) emergeEffects(server);
        Entity caster = owner == null ? null : server.getEntity(owner);
        Entity targetEntity = level().getEntity(entityData.get(TARGET));
        LivingEntity target = targetEntity instanceof LivingEntity living && living.isAlive() ? living : null;
        switch (action()) {
            case PUNCH -> { if (tickCount == STRIKE) punch(server, caster, target); }
            case SMASH -> { if (tickCount == STRIKE + 4) smash(server, caster); }
            case BREAK -> { if (tickCount == STRIKE) breakWall(server); }
            case CLAP -> { if (tickCount == CLAP_HIT) clap(server, caster); }
            case SPROUT -> { if (tickCount == SPROUT_HIT) sprout(server, caster); }
            case GRAB -> holdAndCrush(server, caster, target);
        }
    }
    private void emergeEffects(ServerLevel server) {
        BlockState ground = server.getBlockState(blockPosition().below());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.3, getZ(), 30, 1, 0.3, 1, 0.1);
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 2, 0.5F);
    }
    private boolean canHit(Entity caster, LivingEntity entity) {
        return entity.isAlive() && !(entity instanceof LushfiendEntity) && (!(caster instanceof Mob boss) || BossTargeting.validVictim(boss, entity));
    }
    /** A straight jab: anything in front of the hand, up to its full length, takes the blow and is knocked back. */
    private void punch(ServerLevel server, Entity caster, LivingEntity target) {
        Vec3 forward = forward();
        AABB reach = new AABB(position(), position().add(forward.scale(REACH)).add(0, 4, 0)).inflate(1.5, 0.5, 1.5);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, reach, e -> canHit(caster, e))) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(caster instanceof LivingEntity living ? living : null), damage)) {
                victim.setDeltaMovement(victim.getDeltaMovement().add(forward.scale(1.4)).add(0, 0.5, 0)); victim.hurtMarked = true;
            }
        }
        playSound(SoundEvents.IRON_GOLEM_ATTACK, 3, 0.5F);
    }
    /** Both hands meet halfway: whoever stands between them takes the clap, from this one's side. */
    private void clap(ServerLevel server, Entity caster) {
        Vec3 forward = forward(), side = new Vec3(-forward.z, 0, forward.x);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(CLAP_APART + 2), e -> canHit(caster, e))) {
            Vec3 off = victim.position().subtract(position());
            double along = off.dot(forward);
            if (along < 0.5 || along > CLAP_APART + 0.01 || Math.abs(off.dot(side)) > CLAP_WIDTH + victim.getBbWidth() / 2 || off.y > 4.6 || off.y < -2) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(caster instanceof LivingEntity living ? living : null), damage)) { victim.setDeltaMovement(0, 0.6, 0); victim.hurtMarked = true; Paralysis.apply(victim, 20, true); }
        }
        Vec3 middle = position().add(forward.scale(CLAP_APART)).add(0, 1.8, 0);
        server.sendParticles(ParticleTypes.GUST, middle.x, middle.y, middle.z, 1, 0, 0, 0, 0); server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), middle.x, middle.y, middle.z, 30, 0.6, 0.8, 0.6, 0.2);
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.6F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.9F);
    }
    /** The fist that comes for whoever broke the silence, straight up from under their feet. */
    private void sprout(ServerLevel server, Entity caster) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(1.6, 3, 1.6), e -> canHit(caster, e))) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(caster instanceof LivingEntity living ? living : null), damage)) { victim.setDeltaMovement(victim.getDeltaMovement().x, 1.05, victim.getDeltaMovement().z); victim.hurtMarked = true; }
        }
        emergeEffects(server); playSound(SoundEvents.IRON_GOLEM_ATTACK, 3, 0.4F);
    }
    /** Falls flat on the ground in front of it, hitting everything within a few blocks of where it lands. */
    private void smash(ServerLevel server, Entity caster) {
        Vec3 impact = position().add(forward().scale(3.5));
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(impact, impact).inflate(SMASH_RADIUS, 2.5, SMASH_RADIUS), e -> canHit(caster, e))) {
            victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(caster instanceof LivingEntity living ? living : null), damage);
        }
        BlockState ground = server.getBlockState(BlockPos.containing(impact).below());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), impact.x, impact.y + 0.2, impact.z, 40, 1.5, 0.2, 1.5, 0.15);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.6F);
    }
    /** Grabs the target into its fist after rising, crushing it every half second, then lets go before sinking. */
    private void holdAndCrush(ServerLevel server, Entity caster, LivingEntity target) {
        if (target == null || tickCount < STRIKE || tickCount > STRIKE + GRAB_HOLD) return;
        if (tickCount == STRIKE) {
            if (target.distanceToSqr(palm()) > 5 * 5 || !canHit(caster, target)) { entityData.set(TARGET, -1); return; }
            target.invulnerableTime = 0; target.hurt(damageSources().mobAttack(caster instanceof LivingEntity living ? living : null), damage);
            playSound(SoundEvents.IRON_GOLEM_DAMAGE, 3, 0.5F);
        }
        Vec3 palm = palm().subtract(0, target.getBbHeight() / 2, 0);
        if (target instanceof ServerPlayer player) player.teleportTo(palm.x, palm.y, palm.z); else target.setPos(palm);
        target.setDeltaMovement(Vec3.ZERO); target.fallDistance = 0; target.hurtMarked = true;
        if (tickCount > STRIKE && (tickCount - STRIKE) % 10 == 0) {
            target.invulnerableTime = 0; target.hurt(damageSources().mobAttack(caster instanceof LivingEntity living ? living : null), crush);
            server.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, palm.x, palm.y + 1, palm.z, 4, 0.4, 0.4, 0.4, 0);
        }
        if (tickCount == STRIKE + GRAB_HOLD) entityData.set(TARGET, -1);
    }
    /** Clears a wide path: the hand slams through up to 48 blocks in front of it (never bedrock or containers). */
    private void breakWall(ServerLevel server) {
        Vec3 forward = forward(); int broken = 0;
        BlockPos base = blockPosition();
        for (int along = 1; along <= 4 && broken < 48; along++) for (int side = -2; side <= 2 && broken < 48; side++) for (int up = 0; up <= 4 && broken < 48; up++) {
            Vec3 point = position().add(forward.scale(along)).add(-forward.z * side, up, forward.x * side);
            BlockPos pos = BlockPos.containing(point);
            if (pos.getY() < base.getY() || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null) continue;
            if (server.destroyBlock(pos, false, this)) broken++;
        }
        playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 3, 0.5F);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
