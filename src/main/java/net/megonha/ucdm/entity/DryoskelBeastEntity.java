package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What runs hidden in the grass of The Hunt: it goes round its prey, comes straight at it and springs, three times. */
public class DryoskelBeastEntity extends DryoskelSpellEntity {
    /** The tick its present spring began at, or -1. */
    private static final EntityDataAccessor<Integer> LEAPT = SynchedEntityData.defineId(DryoskelBeastEntity.class, EntityDataSerializers.INT);
    /** When it lands from each spring; the run before it, the last of which is in the air; and what it goes on for after. */
    static final int[] LANDS = {62, 107, 152};
    public static final int RUN = 18, LEAP = 9, PAST = 10, LIFE = 174;
    static final double ROUND = 7.5, BITE = 1.6;
    private final Set<Entity> bitten = new HashSet<>();
    private double bearing; private Vec3 from, to, away = Vec3.ZERO;
    /** Client: how far its legs have run. */
    public float gallop, gallopO;
    public DryoskelBeastEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(LEAPT, -1); }
    /** How far into its spring it is, 0 to 1, or -1 on the ground. */
    public float leaping(float partial) { int at = entityData.get(LEAPT); float u = (tickCount - at + partial) / LEAP; return at < 0 || u < 0 || u > 1 ? -1 : u; }
    @Override protected void act(ServerLevel server) {
        LivingEntity target = caster.getTarget();
        if (caster.cast() != DryoskelEntity.HUNT || target == null || !prey(target)) { if (life() - tickCount > 10) live(tickCount + 10); return; }
        int left = 1000; for (int land : LANDS) if (land >= tickCount) { left = land - tickCount; break; }
        int since = 1000; for (int land : LANDS) if (land < tickCount) since = tickCount - land;
        if (tickCount == 1) { bearing = Math.atan2(caster.getZ() - target.getZ(), caster.getX() - target.getX()) + Math.PI; playSound(SoundEvents.RAVAGER_AMBIENT, 3, 0.5F); }
        if (left <= LEAP) {   // in the air: where it comes down was settled when it left the ground
            if (left == LEAP) { from = position(); Vec3 aim = caster.ahead(target, LEAP * 0.7); to = new Vec3(aim.x, floor(aim.x, aim.z), aim.z); bitten.clear(); entityData.set(LEAPT, tickCount); playSound(SoundEvents.RAVAGER_ROAR, 3, 0.75F); bits(server, Blocks.SHORT_GRASS, position().add(0, 0.8, 0), 20, 0.5, 0.4); }
            if (from == null) return;
            double u = 1 - left / (double) LEAP; Vec3 at = from.lerp(to, u); go(new Vec3(at.x, at.y + Math.sin(u * Math.PI) * 1.7, at.z));
            if (left <= 2) bite(server);
            if (left == 0) { away = to.subtract(from).multiply(1, 0, 1).normalize(); playSound(SoundEvents.RAVAGER_STEP, 3, 0.6F); bits(server, Blocks.ROOTED_DIRT, position().add(0, 0.2, 0), 24, 0.6, 0.1); }
            return;
        }
        if (left <= RUN) {   // straight at it
            if (left == RUN) playSound(SoundEvents.RAVAGER_AMBIENT, 3, 0.7F);
            Vec3 way = target.position().subtract(position()).multiply(1, 0, 1); double gap = way.length() - 3.6; if (gap > 0) creep(way.normalize().scale(Math.min(0.62, gap)));
            if (tickCount % 3 == 0) bits(server, Blocks.SHORT_GRASS, position().add(0, 1, 0), 8, 0.4, 0.3);
            return;
        }
        if (since <= PAST) { creep(away.scale(0.55)); bearing = Math.atan2(getZ() - target.getZ(), getX() - target.getX()); return; }
        bearing += 0.075; Vec3 spot = target.position().add(Math.cos(bearing) * ROUND, 0, Math.sin(bearing) * ROUND), way = spot.subtract(position()).multiply(1, 0, 1);
        if (way.lengthSqr() > 1e-3) creep(way.normalize().scale(Math.min(0.66, way.length())));
        if (tickCount % 5 == 0) { playSound(SoundEvents.GRASS_STEP, 2.4F, 0.6F); bits(server, Blocks.SHORT_GRASS, position().add(0, 1.1, 0), 5, 0.4, 0.3); }
    }
    private double floor(double x, double z) { return DryoskelGrowthEntity.ground(level(), new Vec3(x, Math.max(getY(), caster.getY() - 3), z)).y; }
    private void creep(Vec3 step) { double x = getX() + step.x, z = getZ() + step.z, y = floor(x, z); go(new Vec3(x, Math.abs(y - getY()) > 4 ? getY() : y, z)); }
    private void go(Vec3 at) { Vec3 step = at.subtract(position()); if (step.horizontalDistanceSqr() > 1e-4) setYRot((float) Math.toDegrees(Math.atan2(step.z, step.x)) - 90); setPos(at); }
    private void bite(ServerLevel server) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(to, to).inflate(3), v -> prey(v) && !bitten.contains(v) && Math.hypot(v.getX() - to.x, v.getZ() - to.z) <= BITE + v.getBbWidth() / 2 && v.getY() < to.y + 2)) {
            bitten.add(victim); victim.invulnerableTime = 0; Vec3 push = to.subtract(from).multiply(1, 0, 1).normalize();
            if (caster.harm(victim, caster.skill("hunt"))) { victim.push(push.x * 0.6, 0.3, push.z * 0.6); victim.hurtMarked = true; playSound(SoundEvents.EVOKER_FANGS_ATTACK, 2.5F, 0.6F); }
        }
    }
    @Override protected void show() { gallopO = gallop; double moved = Math.hypot(getX() - xo, getZ() - zo); gallop += (float) Math.min(1.5, moved) * 0.42F; }
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) { super.lerpTo(x, y, z, yaw, pitch, 1); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1.5); }
}
