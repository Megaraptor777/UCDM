package net.megonha.ucdm.entity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A block of the Wall of Bones: a few ribs that shoot up out of the ground between him and his prey. It stops whoever
 * walks into it and whatever is shot at it, until it is broken or its time is up. One can always walk round it.
 */
public class BoneRibEntity extends RocketSpellEntity {
    private static final EntityDataAccessor<Boolean> SOLID = SynchedEntityData.defineId(BoneRibEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> KNOCKS = SynchedEntityData.defineId(BoneRibEntity.class, EntityDataSerializers.INT);
    /** Ticks it takes to shoot up, and to sink at the end. */
    public static final int RISE = 6, SINK = 10;
    /** How many of them there are, how far from him and how many degrees apart. */
    static final int COUNT = 3; static final double AWAY = 2.3; static final float APART = 27;
    private float health = 12;
    /** Client: ticks since it was last struck. */
    private int sinceKnock = 100;
    public BoneRibEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(SOLID, false); builder.define(KNOCKS, 0); }

    /** Raises the wall before him, towards that yaw; returns how many of its ribs found ground to stand on. */
    static int raise(RocketTyrantEntity rocket, ServerLevel server, float yaw) {
        int raised = 0;
        for (int i = 0; i < COUNT; i++) {
            float way = yaw + (i - (COUNT - 1) / 2F) * APART;
            BoneRibEntity rib = cast(BossUpdate.BONE_RIB.get(), rocket, rocket.position(), way, Math.round(rocket.skill("bone_wall_seconds") * 20));
            if (rib == null) continue;
            Vec3 around = rocket.position().add(Vec3.directionFromRotation(0, way).scale(AWAY)), spot = BossMovement.nearbyLanding(server, rib, around);
            if (spot == null || Math.abs(spot.y - rocket.getY()) > 2) continue;
            rib.health = rocket.skill("bone_wall_health"); rib.setPos(around.x, spot.y, around.z);
            server.addFreshEntity(rib); raised++;
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), rib.getX(), rib.getY() + 0.2, rib.getZ(), 14, 0.35, 0.2, 0.35, 0.1);
        }
        return raised;
    }
    @Override protected void act(ServerLevel server) {
        if (tickCount == 1) for (LivingEntity near : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox(), near -> near.isAlive() && near != caster)) {   // out of the way
            Vec3 out = near.position().subtract(caster.position()).multiply(1, 0, 1); out = out.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, getYRot()) : out.normalize();
            near.push(out.x * 0.55, 0.25, out.z * 0.55); near.hurtMarked = true;
        }
        boolean solid = tickCount >= RISE && tickCount < life() - SINK;
        if (solid && !entityData.get(SOLID)) solid = server.getEntitiesOfClass(LivingEntity.class, getBoundingBox(), LivingEntity::isAlive).isEmpty();   // it never closes on anyone
        entityData.set(SOLID, solid);
    }
    @Override public void tick() { super.tick(); sinceKnock++; }
    public int sinceKnock() { return sinceKnock; }
    public float health() { return health; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (KNOCKS.equals(key) && entityData.get(KNOCKS) > 0) sinceKnock = 0; }
    @Override public boolean canBeCollidedWith() { return entityData.get(SOLID) && isAlive(); }
    @Override public boolean isPickable() { return isAlive() && tickCount >= 2 && tickCount < life() - SINK; }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || his(source.getEntity()) || amount <= 0) return false;
        health -= amount; entityData.set(KNOCKS, entityData.get(KNOCKS) + 1);
        boolean broken = health <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), getX(), getY() + 1.1, getZ(), broken ? 45 : 10, 0.35, broken ? 0.7 : 0.4, 0.35, 0.1);
        server.playSound(null, getX(), getY(), getZ(), broken ? SoundEvents.BONE_BLOCK_BREAK : SoundEvents.BONE_BLOCK_HIT, getSoundSource(), 1.6F, broken ? 0.7F : 0.9F);
        if (broken) discard();
        return true;
    }
}
