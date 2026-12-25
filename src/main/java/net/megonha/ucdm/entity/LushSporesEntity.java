package net.megonha.ucdm.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A cloud of spores from Lushfiend's mane: the green one poisons, the pink one slows and, after two seconds in it, puts to sleep. */
public class LushSporesEntity extends Entity {
    private static final EntityDataAccessor<Boolean> POISON = SynchedEntityData.defineId(LushSporesEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(LushSporesEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(LushSporesEntity.class, EntityDataSerializers.INT);
    static final int DRIFT = 24, DROWSY = 40, ASLEEP = 40;
    private static final DustParticleOptions[] MIST = {new DustParticleOptions(LushfiendEntity.PINK.getColor(), 3.5F), new DustParticleOptions(LushfiendEntity.VENOM.getColor(), 3.5F)};
    private UUID owner;
    private float damage;
    private Vec3 drift = Vec3.ZERO;
    private final Map<UUID, Integer> breathed = new HashMap<>();

    public LushSporesEntity(EntityType<? extends LushSporesEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    void setup(LushfiendEntity caster, boolean poison, Vec3 drift, float radius, int life, float damage) {
        owner = caster.getUUID(); this.drift = drift; this.damage = damage; entityData.set(POISON, poison); entityData.set(RADIUS, radius); entityData.set(LIFE, life);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(POISON, false); builder.define(RADIUS, 4F); builder.define(LIFE, 160); }
    public boolean poisonous() { return entityData.get(POISON); }
    /** It spreads as it drifts, and thins out at the end. */
    public float radius() { return entityData.get(RADIUS) * Mth.clamp((tickCount + 6) / (float) DRIFT, 0.2F, 1) * Mth.clamp((entityData.get(LIFE) - tickCount) / 20F, 0, 1); }

    @Override public void tick() {
        super.tick();
        float radius = radius();
        if (level().isClientSide) {
            for (int i = 0; i < 9; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * radius, y = (random.nextDouble() - 0.35) * radius * 0.7;
                level().addParticle(i == 0 ? ParticleTypes.SPORE_BLOSSOM_AIR : MIST[poisonous() ? 1 : 0], getX() + Math.cos(a) * r, getY() + y, getZ() + Math.sin(a) * r, 0, 0.01, 0);
            }
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (tickCount >= entityData.get(LIFE) || owner == null || !(server.getEntity(owner) instanceof LushfiendEntity caster)) { discard(); return; }
        if (tickCount <= DRIFT) setPos(position().add(drift));
        if (tickCount % 5 != 0) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(radius + 1), e -> BossTargeting.validVictim(caster, e) && e.getBoundingBox().getCenter().distanceTo(position()) <= radius + e.getBbWidth() / 2)) {
            int since = breathed.merge(victim.getUUID(), 5, Integer::sum);
            if (poisonous()) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), caster);
                if (since % 20 == 5) caster.strike(victim, damage, Vec3.ZERO, 0);
            } else {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), caster);
                if (since != DROWSY) continue;
                breathed.put(victim.getUUID(), -100);   // it takes a while longer the next time
                victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ASLEEP + 10), caster);
                Paralysis.apply(victim, ASLEEP, true);
                server.sendParticles(UCDM.SLEEP_Z.get(), victim.getX(), victim.getY() + victim.getBbHeight() + 0.3, victim.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
                victim.playSound(SoundEvents.FOX_SLEEP, 2, 0.7F);
            }
        }
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
