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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Rock Throw: a huge boulder of mossy slate. Torn out of the ground beside Lushfiend, it rises to hover above its
 * raised arms (both sides compute that from the owner, so it follows smoothly), then flies in a ballistic arc and
 * shatters on impact, wrecking the blocks and everyone around the landing spot.
 */
public class LushRockEntity extends Entity {
    private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(LushRockEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(LushRockEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(LushRockEntity.class, EntityDataSerializers.INT);
    public static final int LIFT_TICKS = 15;
    static final double GRAVITY = 0.06, HOLD_HEIGHT = 4.6, SLOT_SPACING = 2.3, IMPACT_RADIUS = 3, BREAK_RADIUS = 2.2;
    private UUID owner;
    private float damage = 300;

    public LushRockEntity(EntityType<? extends LushRockEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    void hold(LushfiendEntity caster, int slot, float damage) {
        owner = caster.getUUID(); this.damage = damage; entityData.set(HOLDER, caster.getId()); entityData.set(SLOT, slot);
        Vec3 start = liftStart(caster); setPos(start.x, start.y, start.z);
    }
    public boolean isHeld() { return entityData.get(HELD); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(HELD, true); builder.define(HOLDER, -1); builder.define(SLOT, 1); }

    private Vec3 side(Entity holder) { return Vec3.directionFromRotation(0, holder.getYRot() - 90).scale((entityData.get(SLOT) - 1) * SLOT_SPACING); }
    private Vec3 liftStart(Entity holder) { return holder.position().add(side(holder).scale(1.4)).add(Vec3.directionFromRotation(0, holder.getYRot()).scale(1.5)); }
    private Vec3 holdPoint(Entity holder) { return holder.position().add(side(holder)).add(0, HOLD_HEIGHT, 0); }

    /** Ballistic launch so that, under its own gravity, the rock comes down on the aimed spot. */
    void launch(Vec3 aim) {
        entityData.set(HELD, false);
        Vec3 delta = aim.subtract(position());
        double ticks = Math.max(14, Math.min(40, delta.horizontalDistance() / 1.1));
        setDeltaMovement(delta.x / ticks, (delta.y + 0.5 * GRAVITY * ticks * ticks) / ticks, delta.z / ticks);
        hurtMarked = true;
    }

    @Override public void tick() {
        super.tick();
        if (isHeld()) {
            Entity holder = level().getEntity(entityData.get(HOLDER));
            if (holder != null) {
                float lift = Math.min(1, tickCount / (float) LIFT_TICKS);
                Vec3 point = liftStart(holder).lerp(holdPoint(holder), lift * (2 - lift));   // fast tear-out, easing into the hold
                setPos(point.x, point.y, point.z);
            }
            if (level() instanceof ServerLevel server && (holder == null || !holder.isAlive()) && tickCount > 100) discard();
            return;
        }
        if (!(level() instanceof ServerLevel server)) return;
        setDeltaMovement(getDeltaMovement().add(0, -GRAVITY, 0));
        Vec3 start = position(), end = start.add(getDeltaMovement());
        var blockHit = server.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Entity caster = owner == null ? null : server.getEntity(owner);
        boolean hitEntity = !server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(getDeltaMovement()).inflate(0.3), e -> canHit(caster, e)).isEmpty();
        if (blockHit.getType() != HitResult.Type.MISS) end = blockHit.getLocation();
        setPos(end.x, end.y, end.z);
        if (blockHit.getType() != HitResult.Type.MISS || hitEntity || tickCount > 200) { impact(server, caster); discard(); }
    }
    private boolean canHit(Entity caster, LivingEntity entity) {
        return entity.isAlive() && !(entity instanceof LushfiendEntity) && (!(caster instanceof Mob boss) || BossTargeting.validVictim(boss, entity));
    }
    /** Shatters: 300 damage to everyone within 3 blocks and a crater of broken blocks (never bedrock or containers). */
    void impact(ServerLevel server, Entity caster) {
        Vec3 center = position().add(0, 1, 0);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(IMPACT_RADIUS), e -> canHit(caster, e))) {
            victim.invulnerableTime = 0; victim.hurt(damageSources().thrown(this, caster), damage);
        }
        BlockPos core = BlockPos.containing(center); int range = (int) Math.ceil(BREAK_RADIUS);
        for (int x = -range; x <= range; x++) for (int y = -range; y <= range; y++) for (int z = -range; z <= range; z++) {
            if (x * x + y * y + z * z > BREAK_RADIUS * BREAK_RADIUS) continue;
            BlockPos pos = core.offset(x, y, z);
            if (!server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null) continue;
            server.destroyBlock(pos, false, this);
        }
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSSY_COBBLESTONE.defaultBlockState()), center.x, center.y, center.z, 60, 1.5, 1, 1.5, 0.2);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), center.x, center.y, center.z, 40, 1.5, 1, 1.5, 0.2);
        server.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 3, 1, 0.5, 1, 0);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.7F); playSound(SoundEvents.DEEPSLATE_BREAK, 3, 0.5F);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { if (owner != null) tag.putUUID("Owner", owner); tag.putFloat("Damage", damage); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); damage = tag.getFloat("Damage"); }
    @Override public boolean shouldBeSaved() { return !isHeld(); }
}
