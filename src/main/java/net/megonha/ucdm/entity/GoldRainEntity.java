package net.megonha.ucdm.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Rain of Spears: one of its circles on the ground, and the golden spear that comes down in the middle of it. */
public class GoldRainEntity extends PenasydSpellEntity {
    private static final EntityDataAccessor<Integer> FALLS = SynchedEntityData.defineId(GoldRainEntity.class, EntityDataSerializers.INT);
    public static final double RADIUS = 1.5, HEIGHT = 18;
    /** Ticks the spear is seen coming down, and those it stays in the ground. */
    public static final int DROP = 6, STUCK = 22;
    public GoldRainEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(FALLS, 25); }
    /** The tick its spear lands. */
    public int falls() { return entityData.get(FALLS); }
    void fall(int tick) { entityData.set(FALLS, tick); live(tick + STUCK); }
    @Override protected void act(ServerLevel server) {
        if (tickCount == falls() - DROP) server.playSound(null, getX(), getY() + 3, getZ(), SoundEvents.TRIDENT_THROW.value(), getSoundSource(), 1.6F, 0.5F);
        if (tickCount != falls()) return;
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT_GROUND, getSoundSource(), 2, 0.6F);
        sand(server, getX(), getY() + 0.1, getZ(), 24, 0.4, 0.1, 0.2); server.sendParticles(LightAreaEffects.GOLD, getX(), getY() + 0.3, getZ(), 6, 0.6, 0.2, 0.6, 0.02);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS + 1, 3, RADIUS + 1), this::prey))
            if (victim.position().subtract(position()).horizontalDistance() <= RADIUS + victim.getBbWidth() / 4) caster.wound(victim, "spear_rain");
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().expandTowards(0, HEIGHT, 0); }
}
