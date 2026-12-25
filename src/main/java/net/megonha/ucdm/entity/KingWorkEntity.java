package net.megonha.ucdm.entity;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What King Lurker's skills leave in the world: the golden eggs his children hatch from (break them first),
 * the drops of acid of his sting and the pools they make, and the crown on the head of his heir.
 */
public class KingWorkEntity extends Entity {
    public static final int EGG = 0, BOLT = 1, POOL = 2, CROWN = 3;
    private static final EntityDimensions[] SIZE = {EntityDimensions.scalable(0.95F, 1.15F), EntityDimensions.scalable(0.5F, 0.5F), EntityDimensions.scalable(3.2F, 0.3F), EntityDimensions.scalable(0.6F, 0.5F)};
    /** Ticks an egg takes to hatch and a pool to dry. */
    public static final int HATCH = 60, DRY = 160;
    static final double WEIGHT = 0.06, POOL_RADIUS = 1.7, SPLASH = 2.2;
    private static final int EGG_BLOWS = 2;
    private static final double SLIDE = 0.8;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(KingWorkEntity.class, EntityDataSerializers.INT), SEAT = SynchedEntityData.defineId(KingWorkEntity.class, EntityDataSerializers.INT);

    private UUID owner;
    private int blows = EGG_BLOWS, lastBlow = -100, brood = 2;
    /** Client: when it was last struck, and where the head that wears it is, from its wearer's feet. */
    public int struckAt = -100;
    @Nullable public Vec3 worn;

    public KingWorkEntity(EntityType<? extends KingWorkEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    void setup(KingLurkerEntity king, int kind) { owner = king.getUUID(); entityData.set(KIND, kind); refreshDimensions(); }
    void fill(int children) { brood = children; }
    void fling(Vec3 velocity) { setDeltaMovement(velocity); }
    /** It slides there and stops: the same few steps on both sides. */
    void roll(Vec3 to) { setDeltaMovement(to.subtract(position()).scale(1 - SLIDE)); }
    void sit(LivingEntity seat) { entityData.set(SEAT, seat.getId()); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(KIND, EGG); builder.define(SEAT, -1); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (KIND.equals(key)) refreshDimensions(); }
    @Override public EntityDimensions getDimensions(Pose pose) { return SIZE[kind()]; }
    public int kind() { return entityData.get(KIND); }
    @Nullable public LivingEntity seat() { return level().getEntity(entityData.get(SEAT)) instanceof LivingEntity living ? living : null; }
    @Nullable private KingLurkerEntity king(ServerLevel server) { return owner != null && server.getEntity(owner) instanceof KingLurkerEntity king && king.isAlive() ? king : null; }

    @Override public void tick() {
        super.tick();
        LivingEntity seat = kind() == CROWN ? seat() : null;
        if (seat != null) { setPos(level().isClientSide && worn != null ? seat.position().add(worn) : seat.position().add(0, seat.getBbHeight(), 0)); setYRot(seat.getYHeadRot()); }
        if (kind() == BOLT) fly();
        if (kind() == EGG && tickCount < 30) { setPos(position().add(getDeltaMovement())); setDeltaMovement(getDeltaMovement().scale(SLIDE)); }
        if (!(level() instanceof ServerLevel server)) { clientTick(); return; }
        KingLurkerEntity king = king(server);
        switch (kind()) {
            case EGG -> {
                if (king == null) { shatter(server); return; }
                if (tickCount == HATCH - 20) playSound(SoundEvents.TURTLE_EGG_CRACK, 2, 0.5F);
                if (tickCount >= HATCH) hatch(server, king);
            }
            case BOLT -> { if (king == null || tickCount > 60) discard(); }
            case POOL -> {
                if (king == null || tickCount >= DRY) { discard(); return; }
                if (tickCount % 10 == 0) for (LivingEntity victim : near(server, king, POOL_RADIUS)) {
                    king.strike(victim, KingLurkerEntity.skill("acid_pool"), Vec3.ZERO, 0);
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), king);
                }
            }
            default -> { if (king == null || seat == null || !seat.isAlive()) discard(); }
        }
    }
    private void clientTick() {
        if (kind() == POOL && random.nextInt(4) == 0) level().addParticle(KingLurkerEntity.GREEN, getX() + (random.nextDouble() - 0.5) * 2.8, getY() + 0.1, getZ() + (random.nextDouble() - 0.5) * 2.8, 0, 0.03, 0);
        if (kind() == BOLT) level().addParticle(KingLurkerEntity.GREEN, getX(), getY(), getZ(), 0, 0, 0);
        if (kind() == EGG && random.nextInt(6) == 0) level().addParticle(ParticleTypes.WAX_ON, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.02, 0);
    }
    private List<LivingEntity> near(ServerLevel server, KingLurkerEntity king, double radius) {
        return server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 0.8, radius), e -> BossTargeting.validVictim(king, e) && Math.hypot(e.getX() - getX(), e.getZ() - getZ()) <= radius + e.getBbWidth() / 2);
    }

    // --- Acid ---
    private void fly() {
        Vec3 velocity = getDeltaMovement(), from = position(), to = from.add(velocity);
        if (level() instanceof ServerLevel server && king(server) instanceof KingLurkerEntity king) {
            var block = server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            boolean wall = block.getType() != HitResult.Type.MISS;
            if (wall) to = block.getLocation();
            Vec3 end = to;
            boolean struck = tickCount > 2 && !server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(velocity).inflate(0.4), e -> BossTargeting.validVictim(king, e) && e.getBoundingBox().inflate(0.4).clip(from, end).isPresent()).isEmpty();
            if (wall || struck) { setPos(to); burst(server, king); return; }
        }
        setPos(to); setDeltaMovement(velocity.add(0, -WEIGHT, 0));
    }
    private void burst(ServerLevel server, KingLurkerEntity king) {
        for (LivingEntity victim : near(server, king, SPLASH)) king.strike(victim, KingLurkerEntity.skill("royal_sting"), Vec3.ZERO, 0);
        server.sendParticles(KingLurkerEntity.GREEN, getX(), getY() + 0.2, getZ(), 50, 1, 0.3, 1, 0.1); server.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY() + 0.3, getZ(), 30, 0.8, 0.2, 0.8, 0.1);
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 3, 0.5F); playSound(SoundEvents.FIRE_EXTINGUISH, 1.6F, 0.6F);
        Vec3 floor = KingLurkerEntity.ground(server, position().add(0, 0.2, 0));
        if (getY() - floor.y > 6) { discard(); return; }
        entityData.set(KIND, POOL); refreshDimensions(); setDeltaMovement(Vec3.ZERO); tickCount = 0; setPos(floor); setYRot(random.nextInt(4) * 90);
    }

    // --- Eggs ---
    private void hatch(ServerLevel server, KingLurkerEntity king) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()), getX(), getY() + 0.6, getZ(), 40, 0.3, 0.4, 0.3, 0.2);
        playSound(SoundEvents.TURTLE_EGG_HATCH, 3, 0.6F);
        for (int i = 0; i < brood; i++) KingLurkerRules.hatch(king, server, king.getTarget(), position().add((random.nextDouble() - 0.5) * 1.4, 0, (random.nextDouble() - 0.5) * 1.4));
        discard();
    }
    private void shatter(ServerLevel server) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()), getX(), getY() + 0.6, getZ(), 40, 0.3, 0.4, 0.3, 0.15); server.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.6, getZ(), 12, 0.3, 0.3, 0.3, 0.02);
        playSound(SoundEvents.TURTLE_EGG_BREAK, 3, 0.6F); discard();
    }
    @Override public boolean isPickable() { return kind() == EGG; }
    @Override public boolean isAttackable() { return kind() == EGG; }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || kind() != EGG || isRemoved() || amount <= 0 || tickCount - lastBlow < 4) return false;
        if (!(source.getEntity() instanceof LivingEntity striker) || king(server) instanceof KingLurkerEntity king && (striker == king || DryoskelRules.serves(striker, king))) return false;
        lastBlow = tickCount;
        if (--blows > 0) { server.broadcastEntityEvent(this, (byte) 5); playSound(SoundEvents.TURTLE_EGG_CRACK, 2, 0.7F); return true; }
        shatter(server); return true;
    }
    @Override public void handleEntityEvent(byte event) { if (event == 5) struckAt = tickCount; else super.handleEntityEvent(event); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
