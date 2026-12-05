package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Morangoceratops: a strawberry triceratops (model by the author), a huge, calm grazer of the savannas, plains and old
 * pine taigas that comes out by day. It is neutral: whoever walks too close (or hurts it) is charged. It paws the
 * ground, lowers its three horns and runs straight at them; if the horns find their mark the victim takes 25 damage and
 * is left impaled on them, unable to climb off, losing 3 health a second until it is tossed away. It also tramples
 * and gores up close. Hay bales make two of them breed. Drops strawberries.
 */
public class MorangoceratopsEntity extends Animal {
    public static final double TOO_CLOSE = 5, GIVE_UP = 24, CHARGE_MIN = 5, CHARGE_MAX = 22;
    public static final float IMPALE_DAMAGE = 25, IMPALED_DAMAGE = 3;
    public static final int WINDUP_TICKS = 25, CHARGE_TICKS = 45, IMPALE_TICKS = 80, CHARGE_COOLDOWN = 160;
    public static final double CHARGE_SPEED = 0.75;
    /** 0: calm; 1: pawing the ground; 2: charging; 3: a victim on its horns. */
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(MorangoceratopsEntity.class, EntityDataSerializers.INT);
    public static final int CALM = 0, WINDUP = 1, CHARGE = 2, IMPALE = 3;
    private int chargeCooldown = 40, impaleTicks, heldFor;
    private LivingEntity impaled;
    private boolean releasing;

    public MorangoceratopsEntity(EntityType<? extends Animal> type, Level level) { super(type, level); xpReward = 12; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ATTACK_DAMAGE, 18).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(STATE, CALM); }
    public int state() { return entityData.get(STATE); }
    void state(int state) { entityData.set(STATE, state); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new ChargeGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3, true) { @Override public boolean canUse() { return !isBaby() && super.canUse(); } });
        goalSelector.addGoal(3, new BigBreedGoal(this, 0.8));
        goalSelector.addGoal(4, new TemptGoal(this, 0.9, stack -> stack.is(Items.HAY_BLOCK), false));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Neutral: only those who come too close (from the edge of its body) are charged.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::tooClose));
    }
    /** Within 5 blocks of its body, and not in creative or spectator mode (and never by a baby). */
    public boolean tooClose(LivingEntity entity) {
        double reach = TOO_CLOSE + getBbWidth() / 2;
        return !isBaby() && entity instanceof Player player && !player.isCreative() && !player.isSpectator() && distanceToSqr(entity) < reach * reach;
    }

    /** The grudge ends when the target dies, gets away, or turns out to be in creative mode. */
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (chargeCooldown > 0) chargeCooldown--;
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
    }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        // After a reload (the save or the chunk, or the victim logging out and back in on its horns) the passenger comes
        // back but who was impaled does not: the one on its horns is picked up again and the count resumes.
        if (state() == IMPALE && impaled == null && impaleTicks > 0 && getFirstPassenger() instanceof LivingEntity rider) impaled = rider;
        if (state() == IMPALE) tickImpale(server);
        // Nobody else ever rides it, and nobody stays on its horns past the impale: whatever is still up there is thrown off.
        if (isVehicle() && (state() != IMPALE || impaled == null || ++heldFor > IMPALE_TICKS + 20)) ejectAll();
        if (!isVehicle()) heldFor = 0;
    }
    /** Throws off whatever is left on its back or horns, the way an impale ends. */
    private void ejectAll() {
        if (impaled != null && isVehicle()) { release(true); return; }
        impaled = null; heldFor = 0;
        if (state() == IMPALE) state(CALM);
        for (Entity rider : java.util.List.copyOf(getPassengers())) {
            releasing = true; rider.stopRiding(); releasing = false;
            Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90).scale(1.0);
            rider.setDeltaMovement(side.x, 0.7, side.z); rider.hurtMarked = true;
            if (rider instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
        }
    }
    /** The victim on its horns never steers it (a mob passenger otherwise would). */
    @Override public LivingEntity getControllingPassenger() { return null; }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putInt("ImpaleTicks", state() == IMPALE ? impaleTicks : 0); tag.putInt("ChargeCooldown", chargeCooldown);
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        impaleTicks = tag.getInt("ImpaleTicks"); chargeCooldown = tag.getInt("ChargeCooldown");
        if (impaleTicks > 0) state(IMPALE);
    }

    /** Pawing the ground, then a straight run with the horns lowered. */
    class ChargeGoal extends Goal {
        private int ticks;
        private Vec3 direction = Vec3.ZERO;
        ChargeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || isBaby() || chargeCooldown > 0 || state() != CALM || !onGround() || isVehicle()) return false;
            double distance = distanceTo(target);
            return distance >= CHARGE_MIN && distance <= CHARGE_MAX && hasLineOfSight(target);
        }
        @Override public boolean canContinueToUse() { return state() == WINDUP || state() == CHARGE; }
        @Override public void start() { ticks = 0; state(WINDUP); getNavigation().stop(); playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 1.4F); }
        @Override public void stop() { if (state() == WINDUP || state() == CHARGE) state(CALM); chargeCooldown = CHARGE_COOLDOWN; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            ticks++;
            if (state() == WINDUP) {
                if (target != null) { getLookControl().setLookAt(target, 30, 30); lookTowards(target); }
                if (ticks % 6 == 0 && level() instanceof ServerLevel server) {   // pawing: dirt flying from under its front feet
                    BlockState ground = level().getBlockState(blockPosition().below());
                    Vec3 front = position().add(Vec3.directionFromRotation(0, getYRot()).scale(getBbWidth() * 0.4));
                    if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), front.x, getY() + 0.1, front.z, 12, 0.5, 0.1, 0.5, 0.15);
                    playSound(SoundEvents.RAVAGER_STEP, 1.2F, 0.7F);
                }
                if (ticks >= WINDUP_TICKS) {
                    state(CHARGE); ticks = 0;
                    Vec3 to = target != null ? target.position().subtract(position()) : Vec3.directionFromRotation(0, getYRot());
                    direction = new Vec3(to.x, 0, to.z).normalize();
                    playSound(SoundEvents.RAVAGER_ROAR, 2F, 0.9F);
                }
                return;
            }
            // Charging: a straight line, nothing steers it.
            setYRot((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90); yBodyRot = getYRot(); yHeadRot = getYRot();
            setDeltaMovement(direction.x * CHARGE_SPEED, getDeltaMovement().y, direction.z * CHARGE_SPEED);
            if (level() instanceof ServerLevel server && ticks % 2 == 0)
                server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 3, getBbWidth() * 0.3, 0.1, getBbWidth() * 0.3, 0.02);
            if (level() instanceof ServerLevel server) {
                LivingEntity hit = gored();
                if (hit != null) { impale(server, hit); return; }
            }
            if (ticks >= CHARGE_TICKS || horizontalCollision) {
                if (horizontalCollision) playSound(SoundEvents.ANVIL_LAND, 0.8F, 0.6F);   // a wall stops it dead
                state(CALM);
            }
        }
        private void lookTowards(LivingEntity target) {
            Vec3 to = target.position().subtract(position());
            setYRot((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90); yBodyRot = getYRot();
        }
    }
    /** The first creature in front of its horns while it charges (its target, or anything else in the way). */
    private LivingEntity gored() {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot()).scale(getBbWidth() * 0.6 + 1);
        var horns = getBoundingBox().move(ahead.x, 0, ahead.z).inflate(0.4, 0, 0.4);
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, horns, e -> e != this && e.isAlive() && !(e instanceof MorangoceratopsEntity)
                && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))))
            return victim;
        return null;
    }

    /** 25 damage, and the victim stays on its horns (if it is small enough to be lifted). */
    public void impale(ServerLevel server, LivingEntity victim) {
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().mobAttack(this), IMPALE_DAMAGE);
        server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.HOSTILE, 1.5F, 0.6F);
        server.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.5), victim.getZ(), 20, 0.4, 0.5, 0.4, 0.3);
        setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
        boolean liftable = victim.isAlive() && !victim.isPassenger() && !victim.isVehicle() && BossCategory.of(victim) == null
                && victim.getBbWidth() < getBbWidth() && victim.getBbHeight() < getBbHeight();
        if (liftable && victim.startRiding(this, true)) { impaled = victim; impaleTicks = IMPALE_TICKS; state(IMPALE); }
        else {
            Vec3 push = Vec3.directionFromRotation(0, getYRot()).scale(1.6);
            victim.push(push.x, 0.5, push.z); victim.hurtMarked = true;
            state(CALM);
        }
    }
    private void tickImpale(ServerLevel server) {
        getNavigation().stop();
        if (impaled == null || !impaled.isAlive() || impaled.getVehicle() != this) { impaled = null; state(CALM); return; }
        impaleTicks--;
        if (impaleTicks % 20 == 0 && impaleTicks > 0) {   // 3 a second while it hangs there
            impaled.invulnerableTime = 0;
            impaled.hurt(damageSources().mobAttack(this), IMPALED_DAMAGE);
            server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, impaled.getX(), impaled.getY(0.5), impaled.getZ(), 3, 0.2, 0.2, 0.2, 0.1);
        }
        if (impaleTicks % 30 == 0) playSound(SoundEvents.RAVAGER_AMBIENT, 1.2F, 1.3F);   // it shakes its head with its prize
        if (impaleTicks <= 0) release(true);   // (and if anything ever kept it from counting down, the guard in tick() throws the victim off)
    }
    /** Lets the impaled victim go, tossed off to the side with a flick of the head. */
    public void release(boolean toss) {
        LivingEntity victim = impaled;
        impaled = null;
        state(CALM); heldFor = 0;
        if (victim == null) return;
        releasing = true; victim.stopRiding(); releasing = false;
        if (toss && victim.isAlive()) {
            Vec3 side = Vec3.directionFromRotation(0, getYRot() + (random.nextBoolean() ? 90 : -90)).scale(1.0);
            victim.setDeltaMovement(side.x, 0.7, side.z); victim.hurtMarked = true;
            if (victim instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
        }
    }
    public boolean holds(Entity passenger) { return passenger == impaled && !releasing; }
    /** Whether this passenger is the one on its horns. The client never learns who was impaled, only the state: there it is its passenger. */
    private boolean onHorns(Entity passenger) {
        return level().isClientSide ? state() == IMPALE && passenger == getFirstPassenger() : passenger == impaled;
    }
    public LivingEntity impaled() { return impaled; }

    /** The victim hangs off the tip of the horns, in front of the head. */
    /**
     * Run through on the horns: the victim's middle sits on the horns' line, 70% of the way from their base to their
     * tips, following the head as it holds it up and jolts it (the same pose the model draws, from the same numbers).
     */
    @Override protected void positionRider(Entity passenger, MoveFunction move) {
        if (!onHorns(passenger)) { super.positionRider(passenger, move); return; }
        Vec3 skewer = skewer(impaleRaise(tickCount));
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot).scale(skewer.z);
        move.accept(passenger, getX() + ahead.x, getY() + skewer.y - passenger.getBbHeight() * 0.5, getZ() + ahead.z);
    }
    /** The model's size, and the head's pivot and the skewer point in the model's own pixels (from its .bbmodel: Y up, forward is -Z). */
    public static final float MODEL_SCALE = 2.992F;   // 3.74 until 0.18.1, then 20% smaller
    private static final float HEAD_Y = 11, HEAD_Z = -7, SKEWER_Y = 22.15F, SKEWER_Z = -18.37F;
    /** How far the head is raised (radians) while it holds its prize up: a steady lift with a jolt every 2/3 of a second. */
    public static float impaleRaise(float age) { return 0.3F + net.minecraft.util.Mth.sin(age * 0.45F) * 0.06F; }
    /** Where the skewer point is, in blocks: {@code y} above the feet and {@code z} ahead, with the head raised by {@code raise}. */
    public Vec3 skewer(float raise) {
        double dy = SKEWER_Y - HEAD_Y, dz = SKEWER_Z - HEAD_Z, cos = Math.cos(raise), sin = Math.sin(raise);
        double y = HEAD_Y + dy * cos - dz * sin, z = HEAD_Z + dz * cos + dy * sin;
        double blocks = MODEL_SCALE * (isBaby() ? 0.5 : 1) / 16;
        return new Vec3(0, y * blocks, -z * blocks);
    }
    @Override public boolean shouldRiderSit() { return false; }
    @Override protected boolean canAddPassenger(Entity passenger) { return getPassengers().isEmpty(); }
    @Override public void remove(RemovalReason reason) { releasing = true; super.remove(reason); }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            playSound(SoundEvents.RAVAGER_ATTACK, 1, 1.2F);
            target.push(Vec3.directionFromRotation(0, getYRot()).x * 0.8, 0.4, Vec3.directionFromRotation(0, getYRot()).z * 0.8);
        }
        return hit;
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.HAY_BLOCK); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate5.MORANGOCERATOPS.get().create(level); }

    /** Savannas, plains and old pine taigas, by day, on grass or dirt under the open sky. */
    public static boolean canSpawn(EntityType<MorangoceratopsEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(reason) || reason == MobSpawnType.SPAWN_EGG) return true;
        BlockState below = level.getBlockState(pos.below());
        return (below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(BlockTags.DIRT)) && level.canSeeSky(pos) && level.getLevel().isDay();
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 0.6F, 0.9F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 1.6F : 1.25F); }
    @Override protected float getSoundVolume() { return 0.8F; }
    @Override public int getAmbientSoundInterval() { return 200; }
}
