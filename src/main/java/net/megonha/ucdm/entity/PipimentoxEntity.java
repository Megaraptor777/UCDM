package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Pipimentox: a red-hot pepper on two legs, in shirt and trousers, that walks the savannas, deserts and plains at
 * night. It hunts animals, villagers and players, and every blow sets its victim on fire for 7 seconds; fire never
 * harms it. Now and then it grabs a smaller victim with both hands, lifts it over its head and hurls it: straight up,
 * to fall back down, or far away, smashing through the blocks in its path and taking a hard blow where it lands.
 * Drops peppers.
 */
public class PipimentoxEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "pipimentox_biomes"));
    public static final int BURN_SECONDS = 7, HOLD_TICKS = 24, THROW_TICKS = 10, GRAB_COOLDOWN = 200, FLIGHT_TICKS = 50;
    public static final float IMPACT_DAMAGE = 14, BREAKABLE_HARDNESS = 3.0F;
    /** 0: free hands; 1: holding a victim over its head; 2: hurling it. */
    private static final EntityDataAccessor<Integer> GRIP = SynchedEntityData.defineId(PipimentoxEntity.class, EntityDataSerializers.INT);
    private int gripTicks, grabCooldown = 60;
    private boolean throwUp, releasing;
    private LivingEntity held;
    private record Flight(LivingEntity victim, int[] ticks) { }
    private final List<Flight> flights = new ArrayList<>();

    public PipimentoxEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 20; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 90).add(Attributes.ATTACK_DAMAGE, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.37).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(GRIP, 0); }
    public int grip() { return entityData.get(GRIP); }
    /** The hurl, on the client: started when the grip turns to 2. */
    public final net.minecraft.world.entity.AnimationState throwAnimation = new net.minecraft.world.entity.AnimationState();
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (GRIP.equals(key) && grip() == 2) throwAnimation.start(tickCount);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override public boolean canContinueToUse() { return grip() == 0 && super.canContinueToUse(); }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** Its long arms reach a block further than its body suggests. */
    public static final double EXTRA_REACH = 1;
    @Override protected net.minecraft.world.phys.AABB getAttackBoundingBox() { return super.getAttackBoundingBox().inflate(EXTRA_REACH, 0, EXTRA_REACH); }

    /** Every blow sets the victim on fire for 7 seconds; sometimes, instead of hitting again, it grabs. */
    @Override public boolean doHurtTarget(Entity target) {
        if (target instanceof LivingEntity victim && grabCooldown <= 0 && random.nextInt(3) == 0 && canGrab(victim)) { grab(victim); return true; }
        boolean hit = PrimordialEnergy.as(Release.FIRE, () -> super.doHurtTarget(target));
        if (hit) {
            target.igniteForSeconds(BURN_SECONDS);
            if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(0.5), target.getZ(), 14, 0.3, 0.5, 0.3, 0.04);
            playSound(SoundEvents.FIRECHARGE_USE, 0.8F, 1.2F);
        }
        return hit;
    }

    /** Only something smaller than itself, standing free (not riding, not a boss, not in creative mode). */
    public boolean canGrab(LivingEntity victim) {
        return victim.isAlive() && victim != this && !victim.isPassenger() && !victim.isVehicle() && BossCategory.of(victim) == null
                && victim.getBbHeight() < getBbHeight() * 0.6F && victim.getBbWidth() < getBbWidth()
                && !(victim instanceof Player player && (player.isCreative() || player.isSpectator()));
    }
    /** Lifts the victim over its head with both hands. */
    public void grab(LivingEntity victim) {
        if (!(level() instanceof ServerLevel server) || !victim.startRiding(this, true)) return;
        held = victim; gripTicks = HOLD_TICKS; throwUp = random.nextBoolean(); grabCooldown = GRAB_COOLDOWN;
        entityData.set(GRIP, 1);
        getNavigation().stop();
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1.2F, 0.6F);
        server.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(), 20, 0.4, 0.4, 0.4, 0.05);
    }
    public boolean holds(Entity passenger) { return passenger == held && !releasing; }
    public void throwUp(boolean up) { throwUp = up; }

    @Override protected void positionRider(Entity passenger, MoveFunction move) {
        if (!(level().isClientSide ? grip() == 1 && passenger == getFirstPassenger() : passenger == held)) { super.positionRider(passenger, move); return; }   // the client only knows the grip
        // Held high between both hands, a little in front of the head.
        Vec3 front = Vec3.directionFromRotation(0, yBodyRot).scale(getBbWidth() * 0.35);
        move.accept(passenger, getX() + front.x, getY() + getBbHeight() * 0.92, getZ() + front.z);
    }
    @Override public boolean shouldRiderSit() { return false; }
    @Override protected boolean canAddPassenger(Entity passenger) { return getPassengers().isEmpty(); }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (grabCooldown > 0) grabCooldown--;
        if (grip() != 0) {
            getNavigation().stop();
            if (held != null && held.isAlive() && held.getVehicle() == this) { getLookControl().setLookAt(held); }
            if (--gripTicks <= 0) {
                if (grip() == 1) { hurl(); entityData.set(GRIP, 2); gripTicks = THROW_TICKS; }
                else entityData.set(GRIP, 0);
            } else if (grip() == 1 && (held == null || !held.isAlive() || held.getVehicle() != this)) { held = null; entityData.set(GRIP, 0); }
        }
    }

    /** Lets go: straight up (the fall does the rest), or far ahead, smashing through what is in the way. */
    public void hurl() {
        LivingEntity victim = held;
        held = null;
        if (victim == null || !victim.isAlive()) return;
        releasing = true; victim.stopRiding(); releasing = false;
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        victim.teleportTo(getX() + ahead.x * (getBbWidth() * 0.5 + victim.getBbWidth() * 0.5 + 0.3), getY() + getBbHeight() * 0.85, getZ() + ahead.z * (getBbWidth() * 0.5 + victim.getBbWidth() * 0.5 + 0.3));
        Vec3 push = throwUp ? new Vec3(ahead.x * 0.15, 1.7, ahead.z * 0.15) : new Vec3(ahead.x * 2.6, 0.55, ahead.z * 2.6);
        victim.setDeltaMovement(push);
        victim.hurtMarked = true; victim.hasImpulse = true;
        // A player's own game decides how it moves: tell it at once, after the teleport, or it just drops where it was let go.
        if (victim instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
        victim.fallDistance = 0;
        if (!throwUp) flights.add(new Flight(victim, new int[]{FLIGHT_TICKS}));
        playSound(SoundEvents.WIND_CHARGE_BURST.value(), 1.5F, 0.7F);
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(), 24, 0.4, 0.4, 0.4, 0.15);
    }

    /** Thrown far: whatever soft blocks it flies into break; a wall it cannot break, or the ground, stops it hard. */
    private void tickFlights(ServerLevel server) {
        flights.removeIf(flight -> {
            LivingEntity victim = flight.victim;
            if (!victim.isAlive() || victim.level() != server || --flight.ticks[0] <= 0) return true;
            Vec3 motion = victim.getDeltaMovement();
            if (server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && motion.horizontalDistanceSqr() > 0.25) {
                AABB path = victim.getBoundingBox().expandTowards(motion.x, 0, motion.z).inflate(0.2);
                for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(path.minX, path.minY, path.minZ), BlockPos.containing(path.maxX, path.maxY, path.maxZ))) {
                    BlockState state = server.getBlockState(pos);
                    float hardness = state.getDestroySpeed(server, pos);
                    if (!state.isAir() && hardness >= 0 && hardness <= BREAKABLE_HARDNESS && !state.hasBlockEntity() && !state.getCollisionShape(server, pos).isEmpty())
                        server.destroyBlock(pos.immutable(), true, this);
                }
            }
            boolean landed = FLIGHT_TICKS - flight.ticks[0] > 3 && (victim.horizontalCollision || victim.onGround());
            if (!landed) {
                server.sendParticles(ParticleTypes.SMOKE, victim.getX(), victim.getY(0.5), victim.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
                return false;
            }
            impact(server, victim);
            return true;
        });
    }
    void impact(ServerLevel server, LivingEntity victim) {
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().mobAttack(this), IMPACT_DAMAGE);
        server.sendParticles(ParticleTypes.EXPLOSION, victim.getX(), victim.getY(0.5), victim.getZ(), 2, 0.3, 0.3, 0.3, 0);
        server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8F, 1.4F);
    }
    /** For the tests: how many victims are still flying. */
    public int flying() { return flights.size(); }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && !flights.isEmpty()) tickFlights(server);
        if (level().isClientSide && random.nextInt(6) == 0) {   // the hot pepper smokes, and a flame licks up from its head now and then
            level().addParticle(ParticleTypes.SMOKE, getRandomX(0.4), getY() + getBbHeight() * (0.6 + random.nextDouble() * 0.35), getRandomZ(0.4), 0, 0.03, 0);
            if (random.nextInt(4) == 0) level().addParticle(ParticleTypes.SMALL_FLAME, getX(), getY() + getBbHeight() * 0.95, getZ(), 0, 0.04, 0);
        }
    }
    @Override public void remove(RemovalReason reason) { releasing = true; super.remove(reason); }

    /** Savannas, deserts and plains, at night, on the surface. */
    public static boolean canSpawn(EntityType<PipimentoxEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) return false;
        return MobSpawnType.isSpawner(reason) || level.canSeeSky(pos);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.BLAZE_BURN; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.BLAZE_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.BLAZE_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 0.5F, 1.5F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.7F; }
}
