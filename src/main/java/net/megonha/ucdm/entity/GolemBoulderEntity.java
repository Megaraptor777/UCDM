package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The chunk of ground (or wall) Lord Golem tears out for Municipal Boulder: a rough ball of the very blocks it was made
 * of, held overhead and then hurled in an arc, bursting on impact (800 damage around it) and blasting a crater in the
 * blocks where it lands.
 */
public class GolemBoulderEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(GolemBoulderEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(GolemBoulderEntity.class, EntityDataSerializers.FLOAT);
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<BlockState>[] STATES = new EntityDataAccessor[]{
            SynchedEntityData.defineId(GolemBoulderEntity.class, EntityDataSerializers.BLOCK_STATE),
            SynchedEntityData.defineId(GolemBoulderEntity.class, EntityDataSerializers.BLOCK_STATE),
            SynchedEntityData.defineId(GolemBoulderEntity.class, EntityDataSerializers.BLOCK_STATE)};
    static final double GRAVITY = 0.06;
    private int life;

    public GolemBoulderEntity(EntityType<? extends GolemBoulderEntity> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HELD, true); builder.define(SIZE, 1.5F);
        for (var state : STATES) builder.define(state, Blocks.STONE.defaultBlockState());
    }
    /** The three most common blocks it was torn from give its look; the more blocks, the bigger it is. */
    void setup(Entity owner, List<BlockState> taken) {
        setOwner(owner);
        Map<BlockState, Integer> counts = new HashMap<>();
        for (BlockState state : taken) counts.merge(state.getBlock().defaultBlockState(), 1, Integer::sum);
        List<BlockState> common = counts.entrySet().stream().sorted(Map.Entry.<BlockState, Integer>comparingByValue(Comparator.reverseOrder())).map(Map.Entry::getKey).toList();
        for (int i = 0; i < STATES.length; i++) entityData.set(STATES[i], common.get(Math.min(i, common.size() - 1)));
        entityData.set(SIZE, (float) Math.cbrt(taken.size()) * 0.62F);
    }
    public BlockState state(int index) { return entityData.get(STATES[index % STATES.length]); }
    public float size() { return entityData.get(SIZE); }
    public boolean isHeld() { return entityData.get(HELD); }
    void holdAt(Vec3 point) { setPos(point.x, point.y, point.z); setDeltaMovement(Vec3.ZERO); }
    /** A ballistic arc that lands on the target: flight time grows with distance (0.5 to 2 s). */
    void launchAt(LivingEntity target) {
        entityData.set(HELD, false);
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.4, 0).subtract(position());
        double time = Math.max(10, Math.min(40, to.horizontalDistance() / 1.4));
        setDeltaMovement(to.x / time, (to.y + 0.5 * GRAVITY * time * time) / time, to.z / time);
    }
    void drop() { entityData.set(HELD, false); setDeltaMovement(Vec3.ZERO); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (!isHeld() && random.nextInt(2) == 0) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state(random.nextInt(3))), getRandomX(1), getRandomY(), getRandomZ(1), 0, 0, 0);
            if (isHeld()) return;
        } else {
            if (isHeld()) {   // carried by the golem; if it is gone, the boulder just falls
                if (!(getOwner() instanceof LordGolemEntity golem) || !golem.isAlive() || golem.cast() != LordGolemEntity.BOULDER) drop();
                return;
            }
            if (++life > 200) { burst((ServerLevel) level()); return; }
        }
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !level().isClientSide) { burst((ServerLevel) level()); return; }
        Vec3 velocity = getDeltaMovement();
        setPos(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z);
        setDeltaMovement(velocity.x * 0.995, velocity.y - GRAVITY, velocity.z * 0.995);
    }
    @Override protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity) || entity instanceof GolemBoulderEntity) return false;
        return !(getOwner() instanceof LivingEntity owner && entity instanceof LivingEntity living && (living == owner || DryoskelRules.allied(owner, living)));
    }
    /** It shatters: everything around takes the blow, and the blocks it was made of rain down as dust. */
    void burst(ServerLevel server) {
        if (isRemoved()) return;
        double radius = size() + 1.5;
        Entity owner = getOwner();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), e -> e != owner && e.isAlive()
                && (!(owner instanceof Mob mob) || BossTargeting.validVictim(mob, e)) && e.distanceToSqr(this) <= (radius + e.getBbWidth()) * (radius + e.getBbWidth()))) {
            victim.invulnerableTime = 0;
            victim.hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity living ? living : null), LordGolemEntity.boulderDamage());
            Vec3 push = victim.position().subtract(position()).multiply(1, 0, 1);
            if (push.lengthSqr() > 1e-4) victim.knockback(1.2, -push.x, -push.z);
        }
        crater(server, size() * 2 + 3);   // a crater far wider than the boulder itself
        for (int i = 0; i < 3; i++) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state(i)), getX(), getY(), getZ(), 60, size(), size(), size(), 0.3);
        server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 3, size(), size() * 0.5, size(), 0);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.7F);
        playSound(UCDM.LORD_GOLEM_RIP.get(), 4, 0.8F);
        discard();
    }
    /** Everything but bedrock (and blocks holding containers or machines) within the radius is smashed; a little of it drops. */
    void crater(ServerLevel server, double radius) {
        Vec3 center = position().add(0, getBbHeight() / 2, 0);
        BlockPos middle = BlockPos.containing(center);
        int r = net.minecraft.util.Mth.ceil(radius), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (broken >= 1500 || pos.distToCenterSqr(center) > radius * radius || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            if (broken % 25 == 0) server.destroyBlock(pos, true, getOwner()); else server.removeBlock(pos, false);   // few drops, so the crater is not buried in items
            broken++;
        }
    }
    @Override public boolean isNoGravity() { return true; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putInt("Life", life); tag.putBoolean("Held", isHeld()); tag.putFloat("Size", size());
        for (int i = 0; i < STATES.length; i++) tag.put("State" + i, NbtUtils.writeBlockState(state(i)));
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); life = tag.getInt("Life"); entityData.set(HELD, tag.getBoolean("Held")); entityData.set(SIZE, tag.getFloat("Size"));
        for (int i = 0; i < STATES.length; i++) if (tag.contains("State" + i))
            entityData.set(STATES[i], NbtUtils.readBlockState(level().holderLookup(net.minecraft.core.registries.Registries.BLOCK), tag.getCompound("State" + i)));
    }
}
