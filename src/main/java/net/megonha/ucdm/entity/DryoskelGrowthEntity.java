package net.megonha.ucdm.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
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

/**
 * What Dryoskel's skills make grow, all of it breakable: the root pods his monsters come out of, the carnivorous plants hidden in the
 * undergrowth (and the seeds he throws to plant them), the four roots that feed him in his Last Spring, and the sprout of the seed he
 * leaves under the skin, which holds its host and feeds on it.
 */
public class DryoskelGrowthEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    public static final int POD = 0, TRAP = 1, ROOT = 2, SPROUT = 3, SEED = 4;
    private static final EntityDimensions[] SIZE = {EntityDimensions.scalable(1.4F, 2.1F), EntityDimensions.scalable(1.5F, 0.6F), EntityDimensions.scalable(1.3F, 3.5F), EntityDimensions.scalable(1.7F, 2.2F), EntityDimensions.scalable(0.4F, 0.4F)};
    private static final int[] BLOWS = {2, 2, 4, 3, 1};
    /** Ticks a pod takes to open, a trap stays hidden and keeps its prey, and a sprout feeds. */
    public static final int HATCH = 60, HIDDEN = 1200, ARMING = 15, BITE = 50, FEED = 60, WITHER = 10;
    static final double WEIGHT = 0.05, SNAP = 1.15;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(DryoskelGrowthEntity.class, EntityDataSerializers.INT), PREY = SynchedEntityData.defineId(DryoskelGrowthEntity.class, EntityDataSerializers.INT);
    /** Whether it is on its way out, sinking back into the ground. */
    private static final EntityDataAccessor<Boolean> WITHERING = SynchedEntityData.defineId(DryoskelGrowthEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID owner;
    @Nullable private EntityType<?> brood;
    private int blows, lastBlow = -100, withered, hatchAt = HATCH, heldFor;
    /** Client: when it was last struck, when it closed on its prey and when it began to wither. */
    public int struckAt = -100, shutAt = -1, witheredAt = -1;

    public DryoskelGrowthEntity(EntityType<? extends DryoskelGrowthEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Nullable static DryoskelGrowthEntity plant(ServerLevel server, DryoskelEntity sower, int kind, Vec3 at) {
        var growth = UCDM.DRYOSKEL_GROWTH.get().create(server); if (growth == null) return null;
        growth.owner = sower.getUUID(); growth.become(kind); growth.moveTo(at.x, at.y, at.z, server.random.nextInt(360), 0); server.addFreshEntity(growth);
        return growth;
    }
    static void sprout(ServerLevel server, DryoskelEntity sower, LivingEntity host) {
        Vec3 at = ground(server, host.position()); var growth = plant(server, sower, SPROUT, at.y < host.getY() - 4 ? host.position() : at); if (growth == null) return;
        growth.entityData.set(PREY, host.getId()); growth.playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); growth.playSound(SoundEvents.CAVE_VINES_PLACE, 3, 0.6F); growth.dirt(server, 40);
    }
    private void become(int kind) { entityData.set(KIND, kind); blows = BLOWS[kind]; refreshDimensions(); }
    void carry(EntityType<?> monster, int opensAt) { brood = monster; hatchAt = opensAt; }
    void fling(Vec3 velocity) { setDeltaMovement(velocity); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(KIND, POD); builder.define(PREY, -1); builder.define(WITHERING, false); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (KIND.equals(key)) refreshDimensions();
        if (PREY.equals(key) && entityData.get(PREY) >= 0) shutAt = tickCount;
        if (WITHERING.equals(key) && withering()) witheredAt = tickCount;
    }
    @Override public EntityDimensions getDimensions(Pose pose) { return SIZE[kind()]; }
    public int kind() { return entityData.get(KIND); }
    public boolean withering() { return entityData.get(WITHERING); }
    @Nullable public LivingEntity prey() { return level().getEntity(entityData.get(PREY)) instanceof LivingEntity living ? living : null; }
    boolean serves(Entity boss) { return boss.getUUID().equals(owner); }
    @Nullable private DryoskelEntity sower(ServerLevel server) { return owner != null && server.getEntity(owner) instanceof DryoskelEntity sower && sower.isAlive() ? sower : null; }
    /** The floor under that point, or the point itself when there is none near. */
    static Vec3 ground(Level level, Vec3 at) {
        var hit = level.clip(new ClipContext(at.add(0, 2.2, 0), at.add(0, -10, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
    }

    @Override public void tick() {
        super.tick();
        if (kind() == SEED) fly();
        if (!(level() instanceof ServerLevel server)) { clientTick(); return; }
        if (withering()) { if (++withered >= WITHER) discard(); return; }
        DryoskelEntity sower = sower(server);
        if (sower == null) { wither(); return; }
        LivingEntity prey = prey();
        switch (kind()) {
            case POD -> {
                if (tickCount == hatchAt - 24) playSound(SoundEvents.WARDEN_HEARTBEAT, 2, 1.2F);
                if (tickCount % 12 == 0) playSound(SoundEvents.ROOTS_STEP, 1.4F, 0.6F);
                if (tickCount >= hatchAt) hatch(server, sower);
            }
            case TRAP -> {
                if (prey == null) {
                    if (entityData.get(PREY) >= 0 || tickCount > HIDDEN) { wither(); return; }
                    if (tickCount < ARMING || tickCount % 2 != 0) return;
                    for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.6, 0.6, 0.6), e -> BossTargeting.validVictim(sower, e) && Math.hypot(e.getX() - getX(), e.getZ() - getZ()) < SNAP + e.getBbWidth() / 4)) { snap(server, victim); break; }
                } else if (++heldFor > BITE || !prey.isAlive()) wither();
                else {
                    if (prey.getBbWidth() < 1.6F) DryoskelVineEntity.hold(prey, position().add(0, 0.12, 0));
                    if (heldFor % 10 == 5) { prey.invulnerableTime = 0; sower.harm(prey, sower.skill("trap")); playSound(SoundEvents.GENERIC_EAT, 1.6F, 0.6F); }
                }
            }
            case ROOT -> {
                if (!sower.isRooted()) { wither(); return; }
                if (tickCount % 20 == 0) { sower.heal(DryoskelEntity.raw("spring_heal")); sower.sapStream(server, position().add(0, 1.8, 0)); playSound(SoundEvents.ROOTS_STEP, 2, 0.5F); }
            }
            case SPROUT -> {
                if (prey == null || !prey.isAlive() || ++heldFor > FEED) { wither(); return; }
                if (prey.getBbWidth() < 1.8F) DryoskelVineEntity.hold(prey, position().add(0, 0.15, 0));
                if (heldFor % 10 == 5) {
                    prey.invulnerableTime = 0;
                    if (sower.harm(prey, sower.skill("planted_seed"))) { sower.heal(sower.skill("planted_seed") * 2); server.sendParticles(DryoskelEntity.VENOM, prey.getX(), prey.getY() + prey.getBbHeight() * 0.6, prey.getZ(), 10, 0.3, 0.4, 0.3, 0.02); }
                    playSound(SoundEvents.CAVE_VINES_STEP, 2, 0.6F);
                }
            }
            default -> { if (tickCount > 80) discard(); }
        }
    }
    private void clientTick() {
        if (withering()) return;
        switch (kind()) {
            case POD -> { if (tickCount > hatchAt - 24 || random.nextInt(4) == 0) level().addParticle(DryoskelEntity.VENOM, getRandomX(0.6), getY() + 0.4 + random.nextDouble() * 1.4, getRandomZ(0.6), 0, 0.03, 0); }
            case ROOT -> { if (random.nextInt(2) == 0) level().addParticle(ParticleTypes.HAPPY_VILLAGER, getRandomX(1), getY() + random.nextDouble() * 3, getRandomZ(1), 0, 0.02, 0); }
            case SEED -> level().addParticle(DryoskelEntity.VENOM, getX(), getY(), getZ(), 0, 0, 0);
            default -> { }
        }
    }

    // --- Traps ---
    private void fly() {
        Vec3 velocity = getDeltaMovement(), from = position(), to = from.add(velocity);
        if (level() instanceof ServerLevel server) {
            var hit = server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 floor = ground(server, hit.getLocation().add(0, -1.6, 0)); setPos(hit.getLocation().y - floor.y > 1.2 ? floor : hit.getLocation());
                become(TRAP); setDeltaMovement(Vec3.ZERO); tickCount = 0; setYRot(random.nextInt(360)); dirt(server, 12); playSound(SoundEvents.CROP_PLANTED, 2, 0.6F);
                return;
            }
        }
        setPos(to); setDeltaMovement(velocity.add(0, -WEIGHT, 0));
    }
    private void snap(ServerLevel server, LivingEntity victim) {
        entityData.set(PREY, victim.getId()); heldFor = 0; playSound(SoundEvents.EVOKER_FANGS_ATTACK, 3, 0.6F); playSound(SoundEvents.CAVE_VINES_PLACE, 2, 0.6F);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState()), getX(), getY() + 0.4, getZ(), 30, 0.6, 0.3, 0.6, 0.1);
    }

    // --- Pods ---
    private void hatch(ServerLevel server, DryoskelEntity sower) {
        dirt(server, 45); server.sendParticles(DryoskelEntity.VENOM, getX(), getY() + 1, getZ(), 30, 0.5, 0.7, 0.5, 0.05); playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); playSound(SoundEvents.TURTLE_EGG_HATCH, 2, 0.5F);
        if (brood != null) DryoskelRules.answer(sower, server, sower.getTarget(), brood, position());
        discard();
    }

    void dirt(ServerLevel server, int amount) { server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, rooted()), getX(), getY() + getBbHeight() * 0.35, getZ(), amount, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.12); }
    private static BlockState rooted() { return Blocks.ROOTED_DIRT.defaultBlockState(); }
    void wither() { if (kind() == SEED) { discard(); return; } entityData.set(WITHERING, true); }
    @Override public boolean isPickable() { return kind() != SEED && !withering(); }
    @Override public boolean isAttackable() { return kind() != SEED && !withering(); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || !isAttackable() || isRemoved() || amount <= 0 || tickCount - lastBlow < 4) return false;
        DryoskelEntity sower = sower(server);
        if (!(source.getEntity() instanceof LivingEntity striker) || sower != null && (striker == sower || DryoskelRules.serves(striker, sower))) return false;
        lastBlow = tickCount;
        if (--blows > 0) { server.broadcastEntityEvent(this, (byte) 5); dirt(server, 14); playSound(SoundEvents.ROOTS_BREAK, 2, 0.8F); return true; }
        dirt(server, 45); server.sendParticles(DryoskelEntity.SAP, getX(), getY() + getBbHeight() / 2, getZ(), 25, 0.4, getBbHeight() * 0.3, 0.4, 0.05); playSound(SoundEvents.ROOTS_BREAK, 3, 0.5F); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.2F, 0.7F);
        discard(); if (kind() == ROOT && sower != null) sower.rootCut();
        return true;
    }
    @Override public void handleEntityEvent(byte event) { if (event == 5) struckAt = tickCount; else super.handleEntityEvent(event); }
    /** Client: how far out of the ground it is, from 0 to 1. */
    public float grown(float partial) {
        float t = tickCount + partial, out = Mth.clamp(t / (kind() == ROOT ? 16 : kind() == POD ? 10 : 6), 0, 1);
        out = 1 - (1 - out) * (1 - out);
        return withering() ? out * Mth.clamp(1 - (t - witheredAt) / WITHER, 0, 1) : out;
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
