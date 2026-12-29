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

/** One line of Hungry Roots: the ground cracks straight ahead, and then a row of roots with mouths runs along it, biting whatever is in the way. */
public class DryoskelRootsEntity extends DryoskelSpellEntity {
    private static final EntityDataAccessor<Float> WAY = SynchedEntityData.defineId(DryoskelRootsEntity.class, EntityDataSerializers.FLOAT), LENGTH = SynchedEntityData.defineId(DryoskelRootsEntity.class, EntityDataSerializers.FLOAT);
    /** Ticks the crack is seen before they come, blocks they run in a tick, how far, and how long each of them stands. */
    public static final int WAIT = 9, STAND = 14;
    public static final double SPEED = 0.95, FURTHEST = 24, HALF = 0.9;
    private final Set<Entity> bitten = new HashSet<>();
    public DryoskelRootsEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(WAY, 0F); builder.define(LENGTH, 0F); }
    void setup(float yaw) {
        entityData.set(WAY, yaw); Vec3 way = way(); double far = 0, height = 0;
        while (far < FURTHEST) {   // as far as the ground lets them go: up a step, down a few, never through a wall
            double next = far + 0.5; Vec3 at = position().add(way.scale(next)); double floor = ground(at.x, at.z);
            if (floor - height > 1.3 || height - floor > 3 || !level().getBlockState(net.minecraft.core.BlockPos.containing(at.x, getY() + floor + 0.6, at.z)).getCollisionShape(level(), net.minecraft.core.BlockPos.containing(at.x, getY() + floor + 0.6, at.z)).isEmpty()) break;
            far = next; height = floor;
        }
        entityData.set(LENGTH, (float) far); live(WAIT + Mth.ceil(far / SPEED) + STAND + 4);
    }
    public Vec3 way() { return Vec3.directionFromRotation(0, entityData.get(WAY)); }
    public float yaw() { return entityData.get(WAY); }
    public float length() { return entityData.get(LENGTH); }
    /** How far along the line they have come up. */
    public double reach(float age) { return Mth.clamp((age - WAIT) * SPEED, 0, length()); }
    @Override protected void act(ServerLevel server) {
        if (tickCount == 1) playSound(SoundEvents.ROOTED_DIRT_BREAK, 2.5F, 0.4F);
        if (tickCount <= WAIT) return;
        double before = reach(tickCount - 1), now = reach(tickCount); if (now <= before) return;
        Vec3 way = way(), head = position().add(way.scale(now)); double floor = getY() + ground(head.x, head.z);
        bits(server, Blocks.ROOTED_DIRT, new Vec3(head.x, floor + 0.2, head.z), 14, 0.4, 0.1);
        if (tickCount % 3 == 0) playSoundAt(server, head, tickCount % 6 == 0);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(head, head).inflate(3, 4, 3), v -> prey(v) && !bitten.contains(v))) {
            Vec3 to = victim.position().subtract(position()); double w = victim.getBbWidth() / 2, along = to.dot(way), aside = Math.abs(to.x * way.z - to.z * way.x);
            if (along < before - 0.5 - w || along > now + 0.4 + w || aside > HALF + w || Math.abs(victim.getY() - floor) > 1.8) continue;
            bitten.add(victim); victim.invulnerableTime = 0;
            if (caster.harm(victim, caster.skill("hungry_roots"))) { victim.push(way.x * 0.25, 0.42, way.z * 0.25); victim.hurtMarked = true; }
        }
    }
    private static void playSoundAt(ServerLevel server, Vec3 at, boolean teeth) {
        server.playSound(null, at.x, at.y, at.z, teeth ? SoundEvents.EVOKER_FANGS_ATTACK : SoundEvents.ROOTS_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 1.8F, teeth ? 0.6F : 0.5F);
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().expandTowards(way().scale(length())).inflate(1.5, 3, 1.5); }
}
