package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Megaloraptor: a lean green raptor of the plains and meadows at night, alone or in pairs, hunting animals, villagers
 * and players. From the right distance it crouches, glowing, and dashes at its prey wrapped in green energy that bursts
 * on whatever it hits, wall or prey: 25 damage to everything around the burst, never to itself. It lands every fall
 * unhurt. Drops raw beef, bones and meganium.
 */
public class MegaloraptorEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "megaloraptor_biomes"));
    public static final float BURST_DAMAGE = 25;
    public static final double BURST_RADIUS = 3.5, DASH_MIN = 6, DASH_MAX = 14, DASH_SPEED = 1.5;
    public static final int CROUCH_TICKS = 12, DASH_TICKS = 16, DASH_COOLDOWN = 100;
    public static final int CALM = 0, CROUCH = 1, DASH = 2;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(MegaloraptorEntity.class, EntityDataSerializers.INT);
    static final DustParticleOptions ENERGY = new DustParticleOptions(new Vector3f(0.35F, 1F, 0.25F), 1.6F);
    private int dashCooldown = 40, stateTicks;
    private Vec3 dashDirection = Vec3.ZERO;

    public MegaloraptorEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 12; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.MOVEMENT_SPEED, 0.47)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(STATE, CALM); }
    public int state() { return entityData.get(STATE); }
    void state(int state) { entityData.set(STATE, state); stateTicks = 0; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new DashGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** From 6 to 14 blocks away: a crouch, glowing green, then the dash. */
    class DashGoal extends Goal {
        DashGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || dashCooldown > 0 || state() != CALM || !onGround()) return false;
            double d = distanceTo(target);
            return d >= DASH_MIN && d <= DASH_MAX && hasLineOfSight(target);
        }
        @Override public boolean canContinueToUse() { return state() != CALM; }
        @Override public void start() { state(CROUCH); getNavigation().stop(); playSound(SoundEvents.BEACON_POWER_SELECT, 1, 1.8F); }
        @Override public void stop() { if (state() != CALM) state(CALM); dashCooldown = DASH_COOLDOWN + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            stateTicks++;
            if (state() == CROUCH) {
                if (target != null) { getLookControl().setLookAt(target, 30, 30); face(target.position()); }
                if (stateTicks >= CROUCH_TICKS) {
                    Vec3 to = target != null ? target.position().add(0, target.getBbHeight() * 0.3, 0).subtract(position()) : Vec3.directionFromRotation(0, getYRot());
                    dashDirection = to.normalize();
                    state(DASH);
                    playSound(SoundEvents.BREEZE_SHOOT, 1.4F, 1.2F);
                }
                return;
            }
            dash(target);
        }
        private void face(Vec3 at) {
            Vec3 to = at.subtract(position());
            setYRot((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90); yBodyRot = getYRot();
        }
    }
    /** One tick of the dash: on it flies until it meets a wall or its prey (or runs out), and then it bursts. */
    public void dash(LivingEntity target) {
        setDeltaMovement(dashDirection.scale(DASH_SPEED));
        if (level() instanceof ServerLevel server) server.sendParticles(ENERGY, getX(), getY(0.5), getZ(), 6, 0.3, 0.3, 0.3, 0);
        boolean reached = target != null && distanceToSqr(target) < (getBbWidth() + target.getBbWidth() + 0.8) * (getBbWidth() + target.getBbWidth() + 0.8);
        if (reached || horizontalCollision || stateTicks > 2 && verticalCollision && dashDirection.y < -0.1 || stateTicks >= DASH_TICKS) burst();   // a wall, the ground it dives into, or the prey
    }
    /** The green burst: 25 damage to everything within 3.5 blocks but itself, flung away. */
    public void burst() {
        state(CALM);
        setDeltaMovement(getDeltaMovement().scale(0.2));
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 center = position().add(0, getBbHeight() * 0.5, 0);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BURST_RADIUS), e -> e != this && e.isAlive()
                && e.distanceToSqr(center) < (BURST_RADIUS + e.getBbWidth()) * (BURST_RADIUS + e.getBbWidth()) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), BURST_DAMAGE)) {
                Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
                victim.push(away.x * 0.9, 0.45, away.z * 0.9); victim.hurtMarked = true;
                if (victim instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            }
        }
        server.sendParticles(ENERGY, center.x, center.y, center.z, 80, BURST_RADIUS * 0.4, 0.8, BURST_RADIUS * 0.4, 0);
        server.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.x, center.y, center.z, 30, BURST_RADIUS * 0.4, 0.8, BURST_RADIUS * 0.4, 0);
        server.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 3, 0.8, 0.5, 0.8, 0);
        server.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4F, 1.5F);
        server.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.5F, 1.8F);
    }
    @Override protected void customServerAiStep() { super.customServerAiStep(); if (dashCooldown > 0) dashCooldown--; }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide && state() == CROUCH && random.nextInt(2) == 0)
            level().addParticle(ENERGY, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.05, 0);
    }
    /** Never hurt by a fall. */
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return !source.is(net.minecraft.world.damagesource.DamageTypes.FALL) && super.hurt(source, amount); }

    /** Plains and meadows, at night, on the surface. */
    public static boolean canSpawn(EntityType<MegaloraptorEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos));
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.PARROT_IMITATE_RAVAGER; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.HOGLIN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.HOGLIN_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.CHICKEN_STEP, 0.6F, 0.6F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.1F; }
}
