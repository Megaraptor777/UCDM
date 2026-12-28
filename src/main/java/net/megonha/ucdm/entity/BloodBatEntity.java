package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * One of the eight bats Scathrax falls apart into. They circle his prey and dive at it one after another, each in a straight line
 * at where it stood when it beat its wings. The one that carries his heart never bites, and glows: struck, it is him again.
 */
public class BloodBatEntity extends ScathraxSpellEntity {
    private static final EntityDataAccessor<Boolean> HEART = SynchedEntityData.defineId(BloodBatEntity.class, EntityDataSerializers.BOOLEAN), DIVING = SynchedEntityData.defineId(BloodBatEntity.class, EntityDataSerializers.BOOLEAN);
    static final int EACH = 48, FIRST = 14, APART = 6, AIM = 8, LOCK = 5, DIVE = 13; private static final double SPEED = 0.85;
    private int place; private Vec3 way = Vec3.ZERO; private boolean bitten;
    public BloodBatEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(HEART, false); builder.define(DIVING, false); }
    /** Its place among the eight; the first carries the heart. */
    void setup(int place) { this.place = place; entityData.set(HEART, place == 0); }
    public boolean heart() { return entityData.get(HEART); }
    public boolean diving() { return entityData.get(DIVING); }
    @Override public boolean isPickable() { return !isRemoved(); }

    @Override protected void act(ServerLevel server) {
        LivingEntity target = caster.getTarget(); Vec3 middle = target == null ? caster.position() : target.position();
        if (heart()) {   // low and slow around them, within reach of a sword
            if (tickCount % 14 == 0) playSound(SoundEvents.WARDEN_HEARTBEAT, 2.5F, 1.4F);
            double a = caster.getId() + tickCount * 0.03; drift(server, middle.add(Math.cos(a) * 5.5, 1.5 + 0.35 * Math.sin(tickCount * 0.21), Math.sin(a) * 5.5), 0.3); return;
        }
        int t = Math.floorMod(tickCount - FIRST - (place - 1) * APART, EACH); boolean bites = tickCount >= FIRST + (place - 1) * APART && life() - tickCount > 2;
        if (bites && t < AIM && target != null) {   // it hangs in the air and beats its wings
            if (t == 0) { playSound(SoundEvents.PHANTOM_FLAP, 2, 1.6F); bitten = false; }
            if (t <= LOCK) { way = target.position().add(0, target.getBbHeight() * 0.35, 0).subtract(position()).normalize(); face(way); }
            setPos(position().add(way.scale(-0.05))); return;
        }
        if (bites && t < AIM + DIVE && way.lengthSqr() > 0) {
            entityData.set(DIVING, true); Vec3 next = position().add(way.scale(SPEED));
            if (server.clip(new ClipContext(position(), next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) { way = Vec3.ZERO; return; }
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().minmax(getBoundingBox().move(way.scale(SPEED))), this::prey)) {
                if (bitten) break; bitten = caster.harm(victim, ScathraxEntity.skill("bat_bite")); if (bitten) playSound(SoundEvents.PHANTOM_BITE, 1.5F, 1);
            }
            setPos(next); return;
        }
        entityData.set(DIVING, false);
        double a = place * Math.PI * 2 / 7 + tickCount * 0.085; drift(server, middle.add(Math.cos(a) * 5.5, 3.1 + 0.5 * Math.sin(tickCount * 0.15 + place * 1.7), Math.sin(a) * 5.5), 0.55);
    }
    /** Fluttering towards there, no faster than that, and never through a wall. */
    private void drift(ServerLevel server, Vec3 to, double most) {
        Vec3 step = to.subtract(position()); step = step.scale(Math.min(0.25, most / Math.max(0.01, step.length()))).add(0, 0.05 * Mth.sin(tickCount * 1.1F + place), 0);
        if (server.clip(new ClipContext(position(), position().add(step.scale(1.5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) step = new Vec3(0, 0.12, 0);
        setPos(position().add(step)); if (step.horizontalDistanceSqr() > 1e-4) face(step);
    }
    private void face(Vec3 to) { setYRot(Mth.rotLerp(0.4F, getYRot(), (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90)); setXRot((float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()))); }
    void pop(ServerLevel server) {
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY(0.5), getZ(), 16, 0.25, 0.25, 0.25, 0.05); server.sendParticles(ScathraxEntity.BLOOD, getX(), getY(0.5), getZ(), 8, 0.2, 0.2, 0.2, 0); discard();
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || amount <= 0 || !(source.getEntity() instanceof LivingEntity striker) || caster == null || !prey(striker)) return false;
        playSound(net.megonha.ucdm.UCDM.SCATHRAX_SPLASH.get(), 2, heart() ? 0.7F : 1.4F); boolean his = heart(); Vec3 at = position(); pop(server);
        if (his) caster.heartStruck(at); return true;
    }
    @Override protected void show() { if (heart() && random.nextInt(2) == 0) level().addParticle(ScathraxEntity.BLOOD, getX(), getY(0.4), getZ(), 0, -0.05, 0); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1); }
}
