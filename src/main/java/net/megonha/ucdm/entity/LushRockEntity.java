package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

/** The piece of terrain Lushfiend tears out, holds on his palms and hurls: where it lands it digs a crater and bursts into shrapnel, made of the same blocks. */
public class LushRockEntity extends Entity {
    private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(LushRockEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(LushRockEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(LushRockEntity.class, EntityDataSerializers.FLOAT);
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<BlockState>[] STATES = new EntityDataAccessor[]{SynchedEntityData.defineId(LushRockEntity.class, EntityDataSerializers.BLOCK_STATE),
            SynchedEntityData.defineId(LushRockEntity.class, EntityDataSerializers.BLOCK_STATE), SynchedEntityData.defineId(LushRockEntity.class, EntityDataSerializers.BLOCK_STATE)};
    static final double GRAVITY = 0.06, IMPACT_RADIUS = 4.2, BREAK_RADIUS = 3.2;
    static final int SHARDS = 9;
    private UUID owner;
    private float damage = 300, shrapnel = 90;
    private int flown;

    public LushRockEntity(EntityType<? extends LushRockEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    /** Made of the blocks torn out: the three most common give its look. */
    void hold(LushfiendEntity caster, List<BlockState> taken, float damage, float shrapnel) {
        owner = caster.getUUID(); this.damage = damage; this.shrapnel = shrapnel; entityData.set(HOLDER, caster.getId());
        Map<BlockState, Integer> counts = new HashMap<>();
        for (BlockState state : taken) counts.merge(state.getBlock().defaultBlockState(), 1, Integer::sum);
        List<BlockState> common = counts.entrySet().stream().sorted(Map.Entry.<BlockState, Integer>comparingByValue(Comparator.reverseOrder())).map(Map.Entry::getKey).toList();
        for (int i = 0; i < STATES.length && !common.isEmpty(); i++) entityData.set(STATES[i], common.get(Math.min(i, common.size() - 1)));
        setPos(caster.rockHold(0, size()));
    }
    public BlockState state(int index) { return entityData.get(STATES[index % STATES.length]); }
    /** Its radius, in blocks. */
    public float size() { return entityData.get(SIZE); }
    public boolean isShard() { return size() < 1; }
    public boolean isHeld() { return entityData.get(HELD); }
    public LushfiendEntity holder() { return level().getEntity(entityData.get(HOLDER)) instanceof LushfiendEntity holder ? holder : null; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HELD, true); builder.define(HOLDER, -1); builder.define(SIZE, 1.9F);
        builder.define(STATES[0], Blocks.MOSS_BLOCK.defaultBlockState()); builder.define(STATES[1], Blocks.DEEPSLATE.defaultBlockState()); builder.define(STATES[2], Blocks.STONE.defaultBlockState());
    }
    /** Ballistic launch so that, under its own gravity, it comes down on the aimed spot. */
    void launch(Vec3 aim) {
        entityData.set(HELD, false);
        Vec3 delta = aim.subtract(position());
        double ticks = Math.max(14, Math.min(36, delta.horizontalDistance() / 1.25));
        setDeltaMovement(delta.x / ticks, (delta.y + 0.5 * GRAVITY * ticks * ticks) / ticks, delta.z / ticks); hurtMarked = true;
    }
    void drop() { entityData.set(HELD, false); setDeltaMovement(Vec3.ZERO); }

    @Override public void tick() {
        super.tick();
        if (isHeld()) {
            LushfiendEntity holder = holder();
            if (holder != null) setPos(holder.rockHold(0, size()));
            if (!level().isClientSide && (holder == null || !holder.isAlive() || holder.cast() != LushfiendEntity.ROCKS)) drop();
            return;
        }
        if (!(level() instanceof ServerLevel server)) return;
        flown++;
        setDeltaMovement(getDeltaMovement().add(0, -GRAVITY, 0));
        Vec3 start = position(), end = start.add(getDeltaMovement());
        var blockHit = server.clip(new ClipContext(start, end.add(getDeltaMovement().normalize().scale(size() * 0.5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Entity caster = owner == null ? null : server.getEntity(owner);
        boolean blocked = blockHit.getType() != HitResult.Type.MISS && (flown > 2 || !isShard()), touched = (flown > 3 || !isShard()) && !server.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(size()), e -> canHit(caster, e)).isEmpty();
        setPos(blocked ? blockHit.getLocation() : end);
        if (blocked || touched || flown > 200) { if (isShard()) scatter(server, caster); else impact(server, caster); discard(); }
    }
    private boolean canHit(Entity caster, LivingEntity entity) { return entity.isAlive() && !(entity instanceof LushfiendEntity) && (!(caster instanceof Mob boss) || BossTargeting.validVictim(boss, entity)); }
    private void strike(ServerLevel server, Entity caster, double radius, float amount) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(radius), e -> canHit(caster, e))) { victim.invulnerableTime = 0; victim.hurt(damageSources().thrown(this, caster), amount); }
    }
    private void chips(ServerLevel server, int count, double spread) { for (int i = 0; i < 3; i++) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state(i)), getX(), getY(), getZ(), count, spread, spread * 0.7, spread, 0.2); }
    private void scatter(ServerLevel server, Entity caster) { strike(server, caster, 1.3, shrapnel); chips(server, 6, 0.3); playSound(SoundEvents.DEEPSLATE_BREAK, 1.5F, 1.1F); }
    /** It shatters: a crater (never bedrock or containers) and shrapnel flying every way. */
    void impact(ServerLevel server, Entity caster) {
        strike(server, caster, IMPACT_RADIUS, damage);
        BlockPos core = blockPosition(); int range = (int) Math.ceil(BREAK_RADIUS), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-range, -range, -range), core.offset(range, range, range))) {
            if (pos.distSqr(core) > BREAK_RADIUS * BREAK_RADIUS || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            if (broken++ % 12 == 0) server.destroyBlock(pos, true, this); else server.removeBlock(pos, false);
        }
        for (int i = 0; i < SHARDS; i++) {
            var shard = (LushRockEntity) getType().create(server); if (shard == null) continue;
            double a = i * Math.PI * 2 / SHARDS + random.nextDouble() * 0.4, speed = 0.35 + random.nextDouble() * 0.3;
            shard.owner = owner; shard.shrapnel = shrapnel; shard.entityData.set(HELD, false); shard.entityData.set(SIZE, 0.45F);
            for (int s = 0; s < 3; s++) shard.entityData.set(STATES[s], state(i + s));
            shard.setPos(position().add(Math.cos(a), 0.8, Math.sin(a))); shard.setDeltaMovement(Math.cos(a) * speed, 0.5 + random.nextDouble() * 0.25, Math.sin(a) * speed); server.addFreshEntity(shard);
        }
        chips(server, 45, 1.6); server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 4, 1.4, 0.7, 1.4, 0);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.7F); playSound(SoundEvents.DEEPSLATE_BREAK, 3, 0.5F);
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
