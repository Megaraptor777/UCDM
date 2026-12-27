package net.megonha.ucdm.entity;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * What Xal'thurion's skills put in the world: the golden echo a leap leaves behind, the star a demon rises from and its five points (strike
 * them all and nobody comes), the rocks and trees his mind throws, the ground it crushes, the great pentagram of the Five Signs with its
 * poison and its ice, and the pages that fly out of the Forbidden Book.
 */
public class XalWorkEntity extends Entity {
    public static final int ECHO = 0, STAR = 1, POINT = 2, ROCK = 3, TREE = 4, WEIGHT = 5, CLOUD = 6, ICE = 7, SIGIL = 8, PAGES = 9;
    private static final EntityDimensions[] BOX = {box(3, 9), box(1, 0.3F), box(1.1F, 1.1F), box(2.4F, 2.4F), box(2.4F, 4), box(1, 0.3F), box(1, 1), box(1, 1), box(1, 0.3F), box(1, 1)};
    /** Ticks each of them lasts at most. */
    public static final int[] LIFE = {150, 100, 100, 140, 140, 75, 130, 60, 230, 110};
    /** How long the ground takes to give way and until when it presses; how long the ice shows where it will rise. */
    public static final int PRESSES = 10, LETS_GO = 70, ICE_RISES = 16;
    private static final DustParticleOptions POISON = new DustParticleOptions(new Vector3f(0.42F, 0.62F, 0.12F), 3.4F);
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(XalWorkEntity.class, EntityDataSerializers.INT), OUT = SynchedEntityData.defineId(XalWorkEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(XalWorkEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<BlockState> MADE = SynchedEntityData.defineId(XalWorkEntity.class, EntityDataSerializers.BLOCK_STATE);

    private UUID owner;
    private XalWorkEntity star;
    private int index;
    private boolean flung;
    private int lerpSteps; private double lerpX, lerpY, lerpZ;

    private static EntityDimensions box(float width, float height) { return EntityDimensions.scalable(width, height); }
    public XalWorkEntity(EntityType<? extends XalWorkEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Nullable static XalWorkEntity spawn(ServerLevel server, @Nullable XalthurionEntity xal, int kind, Vec3 at, float size) {
        XalWorkEntity work = UCDM.XAL_WORK.get().create(server); if (work == null) return null;
        work.owner = xal == null ? null : xal.getUUID(); work.entityData.set(KIND, kind); work.entityData.set(SIZE, size); work.refreshDimensions();
        work.moveTo(at.x, at.y, at.z, 0, 0); server.addFreshEntity(work); return work;
    }
    /** The pages that fly out of the Forbidden Book. */
    public static void pages(ServerLevel server, Vec3 at) { spawn(server, null, PAGES, at, 1); }
    void made(BlockState state) { entityData.set(MADE, state); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(KIND, ECHO); builder.define(OUT, 0); builder.define(SIZE, 1F); builder.define(MADE, Blocks.STONE.defaultBlockState()); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (KIND.equals(key)) refreshDimensions(); }
    @Override public EntityDimensions getDimensions(Pose pose) { return BOX[kind()]; }
    public int kind() { return entityData.get(KIND); }
    public float size() { return entityData.get(SIZE); }
    public BlockState made() { return entityData.get(MADE); }
    /** Whether that point of the star has been put out. */
    public boolean out(int point) { return (entityData.get(OUT) & 1 << point) != 0; }
    boolean allOut() { return entityData.get(OUT) == 31; }
    @Nullable private XalthurionEntity xal(ServerLevel server) { return owner != null && server.getEntity(owner) instanceof XalthurionEntity xal && xal.isAlive() ? xal : null; }

    // --- The star ---
    /** Where that point of the star is, one after another round it. */
    public Vec3 tip(int point) { Vec3 at = position().add(new Vec3(0, 0, size()).yRot(-(getYRot() + point * 72) * Mth.DEG_TO_RAD)); return level() instanceof ServerLevel server ? XalthurionEntity.ground(server, at) : at; }
    void points(ServerLevel server, XalthurionEntity xal) {
        for (int i = 0; i < 5; i++) { XalWorkEntity point = spawn(server, xal, POINT, tip(i), 1); if (point != null) { point.star = this; point.index = i; point.entityData.set(OUT, i << 8); } }
    }
    public int pointIndex() { return entityData.get(OUT) >> 8; }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) { lerpX = x; lerpY = y; lerpZ = z; lerpSteps = 3; setYRot(yaw); }
    @Override public void tick() {
        super.tick();
        int kind = kind();
        if (level().isClientSide) {
            if (lerpSteps > 0) { double u = 1.0 / lerpSteps--; setPos(Mth.lerp(u, getX(), lerpX), Mth.lerp(u, getY(), lerpY), Mth.lerp(u, getZ(), lerpZ)); }
            clientTick(kind); return;
        }
        ServerLevel server = (ServerLevel) level(); XalthurionEntity xal = xal(server);
        if (tickCount >= LIFE[kind] || xal == null && kind != PAGES) { if (flung) shatter(server, null); else discard(); return; }
        switch (kind) {
            case POINT -> { if (star == null || star.isRemoved()) discard(); }
            case ROCK, TREE -> { if (flung) fly(server, xal); }
            case WEIGHT -> press(server, xal);
            case CLOUD -> {
                if (tickCount > 16 && tickCount < LIFE[CLOUD] - 15 && tickCount % 10 == 0) for (LivingEntity victim : near(server, xal, size(), 4)) if (xal.harm(victim, XalthurionEntity.skill("sign_poison"))) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), xal);
            }
            case ICE -> {
                if (tickCount != ICE_RISES) return;
                for (LivingEntity victim : near(server, xal, size(), 5)) if (xal.strike(victim, XalthurionEntity.skill("sign_ice"), Vec3.ZERO, 0.5)) { victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3), xal); victim.setTicksFrozen(victim.getTicksRequiredToFreeze() + 160); }
                server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 1, getZ(), 60, size() * 0.5, 1, size() * 0.5, 0.15); playSound(SoundEvents.GLASS_BREAK, 4, 0.5F);
            }
            default -> { }
        }
    }
    private List<LivingEntity> near(ServerLevel server, XalthurionEntity xal, double radius, double up) {
        return server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 1, radius).expandTowards(0, up, 0).expandTowards(0, -4, 0), e -> BossTargeting.validVictim(xal, e) && Math.hypot(e.getX() - getX(), e.getZ() - getZ()) <= radius + e.getBbWidth() / 2);
    }
    private void clientTick(int kind) {
        double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * size(), x = getX() + Math.cos(a) * r, z = getZ() + Math.sin(a) * r;
        switch (kind) {
            case ECHO -> { if (random.nextBoolean()) level().addParticle(XalthurionRules.YELLOW, getRandomX(0.8), getY() + random.nextDouble() * 10, getRandomZ(0.8), 0, 0.02, 0); }
            case WEIGHT -> { if (tickCount > PRESSES && tickCount < LETS_GO) for (int i = 0; i < 4; i++) { double b = random.nextDouble() * Math.PI * 2, s = Math.sqrt(random.nextDouble()) * size(); level().addParticle(i == 0 ? XalthurionRules.YELLOW : ParticleTypes.SMOKE, getX() + Math.cos(b) * s, getY() + 4 + random.nextDouble() * 2, getZ() + Math.sin(b) * s, 0, -0.45, 0); } }
            case CLOUD -> { float full = Mth.clamp(tickCount / 16F, 0, 1) * Mth.clamp((LIFE[CLOUD] - tickCount) / 15F, 0, 1); for (int i = 0; i < 9 * full; i++) { double b = random.nextDouble() * Math.PI * 2, s = Math.sqrt(random.nextDouble()) * size() * full; level().addParticle(i == 0 ? ParticleTypes.SPORE_BLOSSOM_AIR : POISON, getX() + Math.cos(b) * s, getY() + random.nextDouble() * 2.6, getZ() + Math.sin(b) * s, 0, 0.01, 0); } }
            case ICE -> { if (tickCount < ICE_RISES) for (int i = 0; i < 3; i++) level().addParticle(ParticleTypes.SNOWFLAKE, x, getY() + 0.2, z, 0, 0.06, 0); }
            case ROCK, TREE -> { if (tickCount % 2 == 0) level().addParticle(XalthurionRules.YELLOW, getRandomX(1), getRandomY(), getRandomZ(1), 0, 0, 0); }
            case PAGES -> { if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.ENCHANT, getX() + random.nextGaussian(), getY() + 1 + random.nextDouble() * 2, getZ() + random.nextGaussian(), 0, 0.5, 0); }
            default -> { }
        }
    }

    // --- The weight of his mind ---
    private void press(ServerLevel server, XalthurionEntity xal) {
        if (xal.cast() != XalthurionEntity.WEIGHT) { discard(); return; }
        if (tickCount < PRESSES || tickCount > LETS_GO) return;
        for (LivingEntity victim : near(server, xal, size(), 6)) {
            victim.addEffect(new MobEffectInstance(UCDM.CRUSHED, 6, 0, false, false, true), xal);
            if (tickCount % 10 == 0) xal.harm(victim, XalthurionEntity.skill("mind_weight"));
        }
        if (tickCount == PRESSES || tickCount == 32 || tickCount == 54) { sink(server, tickCount == PRESSES ? size() : tickCount == 32 ? size() - 1.2 : size() - 2.4); playSound(SoundEvents.WARDEN_SONIC_BOOM, 2, 0.4F); playSound(SoundEvents.DEEPSLATE_BREAK, 4, 0.5F); }
    }
    /** The ground gives way a block, with whatever covers it: the top of each column goes down one. */
    private void sink(ServerLevel server, double radius) {
        int r = Mth.ceil(radius); BlockPos middle = blockPosition();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (x * x + z * z > radius * radius) continue;
            for (int y = 2; y >= -5; y--) {
                BlockPos pos = middle.offset(x, y, z); BlockState state = server.getBlockState(pos), below = server.getBlockState(pos.below());
                if (state.getCollisionShape(server, pos).isEmpty()) { if (!state.isAir() && state.getFluidState().isEmpty()) server.destroyBlock(pos, false, this); continue; }
                if (!ElectroniteEntity.breakable(server, pos, state) || !ElectroniteEntity.breakable(server, pos.below(), below) || server.getBlockEntity(pos) != null || server.getBlockEntity(pos.below()) != null || !state.isCollisionShapeFullBlock(server, pos)) break;
                server.setBlock(pos.below(), state, 3); server.removeBlock(pos, false);
                if (random.nextInt(4) == 0) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 8, 0.3, 0.1, 0.3, 0.1);
                break;
            }
        }
    }

    // --- What his mind throws ---
    void lift(Vec3 to) { if (!flung) { Vec3 at = position().lerp(to, 0.22); setPos(at.x, at.y, at.z); setYRot(getYRot() + 5); } }
    void fling(Vec3 to) { flung = true; Vec3 way = to.subtract(position()); double ticks = Math.max(8, way.length() / 1.5); setDeltaMovement(way.x / ticks, way.y / ticks + 0.04 * ticks / 2, way.z / ticks); }
    /** Let go in the air: it falls. */
    void drop() { if (!flung && !isRemoved()) { flung = true; setDeltaMovement(Vec3.ZERO); } }
    private void fly(ServerLevel server, XalthurionEntity xal) {
        Vec3 velocity = getDeltaMovement(), from = position().add(0, 1, 0), to = from.add(velocity);
        setYRot(getYRot() + 14); setPos(position().add(velocity)); setDeltaMovement(velocity.add(0, -0.04, 0));
        boolean wall = server.clip(new ClipContext(from, to.add(0, -0.8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
        if (wall || velocity.lengthSqr() > 0.2 && !near(server, xal, 0.6, 1).isEmpty()) shatter(server, xal);
    }
    private void shatter(ServerLevel server, @Nullable XalthurionEntity xal) {
        if (xal != null) for (LivingEntity victim : near(server, xal, 2.8, 2)) { Vec3 out = XalthurionEntity.away(position(), victim); xal.strike(victim, XalthurionEntity.skill("thrown"), out.scale(0.7), 0.35); }
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, made()), getX(), getY() + 1, getZ(), 90, 1.1, 0.9, 1.1, 0.25);
        playSound(kind() == TREE ? SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR : SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.6F); discard();
    }

    // --- The points of the star ---
    @Override public boolean isPickable() { return kind() == POINT; }
    @Override public boolean isAttackable() { return kind() == POINT; }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || kind() != POINT || isRemoved() || amount <= 0 || tickCount < 2) return false;
        if (!(source.getEntity() instanceof LivingEntity striker) || xal(server) instanceof XalthurionEntity xal && (striker == xal || DryoskelRules.serves(striker, xal))) return false;
        if (star != null) star.entityData.set(OUT, star.entityData.get(OUT) | 1 << index);
        server.sendParticles(XalthurionRules.YELLOW, getX(), getY() + 0.6, getZ(), 30, 0.3, 0.4, 0.3, 0.2); server.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.6, getZ(), 14, 0.3, 0.3, 0.3, 0.02);
        playSound(SoundEvents.CANDLE_EXTINGUISH, 3, 0.6F); playSound(SoundEvents.GLASS_BREAK, 2, 0.8F + index * 0.1F); discard();
        return true;
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
