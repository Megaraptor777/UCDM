package net.megonha.ucdm.entity;

import java.util.List;
import javax.annotation.Nullable;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

/** The Noose: a loop of vine lies on the ground for a second and a half and then closes; whoever is still inside hangs from it upside down, until it lets go or is cut. */
public class DryoskelNooseEntity extends DryoskelSpellEntity {
    private static final EntityDataAccessor<Integer> PREY = SynchedEntityData.defineId(DryoskelNooseEntity.class, EntityDataSerializers.INT), CAUGHT = SynchedEntityData.defineId(DryoskelNooseEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> TALL = SynchedEntityData.defineId(DryoskelNooseEntity.class, EntityDataSerializers.FLOAT);
    public static final int CLOSE = 30, HANG = 40, HOIST = 6, FALL = 10, SQUEEZE_EVERY = 10;
    public static final double RADIUS = 3.2;
    private int blows = 3, lastBlow = -100;
    /** Client: when it was last struck. */
    public int struckAt = -100;
    public DryoskelNooseEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(PREY, -1); builder.define(CAUGHT, -1); builder.define(TALL, 3F); }
    /** The tick it caught somebody at, or -1. */
    public int caughtAt() { return entityData.get(CAUGHT); }
    @Nullable public LivingEntity prey() { return level().getEntity(entityData.get(PREY)) instanceof LivingEntity living ? living : null; }
    /** How high above the ground whoever hangs from it is by now. */
    public double lift(float age) { float u = Mth.clamp((age - caughtAt()) / HOIST, 0, 1); return entityData.get(TALL) * (1 - (1 - u) * (1 - u)); }
    void grab(LivingEntity victim) {
        var roof = level().clip(new ClipContext(position().add(0, 0.5, 0), position().add(0, 6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        double room = roof.getType() == HitResult.Type.MISS ? 6 : roof.getLocation().y - getY();
        entityData.set(TALL, (float) Mth.clamp(room - victim.getBbHeight() - 0.6, 0, 2.8)); entityData.set(PREY, victim.getId()); entityData.set(CAUGHT, tickCount); live(tickCount + HANG + FALL);
    }
    @Override protected void act(ServerLevel server) {
        if (caughtAt() < 0) {
            if (tickCount == 1) playSound(SoundEvents.CAVE_VINES_PLACE, 3, 0.5F);
            if (tickCount < CLOSE) { if (tickCount % 7 == 0) playSound(SoundEvents.CAVE_VINES_STEP, 2.5F, 0.5F + tickCount * 0.02F); return; }
            if (tickCount > CLOSE) return;
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.4F); playSound(SoundEvents.LEASH_KNOT_PLACE, 3, 0.5F); bits(server, Blocks.MOSS_BLOCK, position().add(0, 0.2, 0), 30, 1.4, 0.1); live(tickCount + FALL);
            List<LivingEntity> inside = server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS + 1, 2, RADIUS + 1), v -> prey(v) && Math.hypot(v.getX() - getX(), v.getZ() - getZ()) <= RADIUS && v.getY() < getY() + 1.6 && v.getBbWidth() < 1.6F);
            for (int i = 0; i < Math.min(4, inside.size()); i++) {
                DryoskelNooseEntity loop = i == 0 ? this : cast(server, UCDM.DRYOSKEL_NOOSE.get(), caster, position().add(Math.cos(i * 2.1) * 1.4, 0, Math.sin(i * 2.1) * 1.4), HANG + FALL);
                if (loop != null) loop.grab(inside.get(i));
            }
            return;
        }
        LivingEntity victim = prey(); int held = tickCount - caughtAt();
        if (victim == null) return;
        if (!prey(victim) || held > HANG) { release(); return; }
        DryoskelVineEntity.hold(victim, position().add(0, lift(tickCount), 0));
        if (held % SQUEEZE_EVERY == 0 && held > 0) { victim.invulnerableTime = 0; caster.harm(victim, caster.skill("noose") / (HANG / SQUEEZE_EVERY)); playSound(SoundEvents.CAVE_VINES_STEP, 2, 0.6F); }
    }
    private void release() { entityData.set(PREY, -1); live(tickCount + FALL); }
    @Override protected void show() { LivingEntity victim = prey(); if (victim != null) hung = victim; if (hung != null) { hungTicks = victim != null ? Math.min(HOIST, hungTicks + 1) : hungTicks - 1; if (hungTicks < 0) hung = null; } }
    /** Client: whom it turns upside down, and how far (it takes a moment both ways). */
    @Nullable public LivingEntity hung; private int hungTicks = -1;
    public float turned(float partial) { return hung == null ? 0 : Mth.clamp((hungTicks + (prey() != null ? partial : -partial)) / HOIST, 0, 1); }
    @Override public boolean isPickable() { return caughtAt() >= 0 && entityData.get(PREY) >= 0; }
    @Override public boolean isAttackable() { return isPickable(); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || !isAttackable() || isRemoved() || amount <= 0 || tickCount - lastBlow < 4 || !foe(source.getEntity())) return false;
        lastBlow = tickCount; server.sendParticles(DryoskelEntity.SAP, getX(), getY() + lift(tickCount) + 2, getZ(), 14, 0.2, 0.5, 0.2, 0.05); playSound(SoundEvents.CAVE_VINES_BREAK, 2, 0.6F);
        if (--blows > 0) { server.broadcastEntityEvent(this, (byte) 5); return true; }
        playSound(SoundEvents.SHEEP_SHEAR, 2, 0.6F); release(); return true;
    }
    @Override public void handleEntityEvent(byte event) { if (event == 5) struckAt = tickCount; else super.handleEntityEvent(event); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(3.5, 5, 3.5); }
}
