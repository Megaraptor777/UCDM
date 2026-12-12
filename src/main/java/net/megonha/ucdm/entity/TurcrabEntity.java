package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/**
 * Turcrab: an armoured orange crab of the swamps and beaches. It is neutral, but hurting one brings every Turcrab
 * around down on the attacker. It walks slowly and swims much faster, and breathes underwater. Fighting a player, its
 * pincers can snatch the item from their hand: it holds it in its claw (hitting harder if it is a weapon or tool, whose
 * attack damage it takes), and drops it when it dies. From either claw it shoots a jet of water that hits for 1 every
 * 2 ticks, through the invulnerability that follows a hit. Kelp tempts it and makes two breed. Drops seagrass, pieces
 * of its carapace and, sometimes, a sea pickle.
 */
public class TurcrabEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "turcrab_biomes"));
    public static final double JET_MIN = 2.5, JET_RANGE = 12, GIVE_UP = 24;
    public static final int JET_TICKS = 32, JET_WINDUP = 6, JET_COOLDOWN = 70;
    public static final float JET_DAMAGE = 1, STEAL_CHANCE = 0.3F;
    /** Which claw is shooting a jet: 0 none, 1 the right, 2 the left. */
    private static final EntityDataAccessor<Integer> JET = SynchedEntityData.defineId(TurcrabEntity.class, EntityDataSerializers.INT);
    private int jetCooldown = 40;

    public TurcrabEntity(EntityType<? extends Animal> type, Level level) {
        super(type, level);
        xpReward = 8;
        setPathfindingMalus(PathType.WATER, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 11).add(Attributes.ARMOR, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1).add(NeoForgeMod.SWIM_SPEED, 3.0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(JET, 0); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new WaterJetGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(3, new BreedGoal(this, 0.8));
        goalSelector.addGoal(4, new TemptGoal(this, 1.0, stack -> stack.is(Items.KELP), false));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendTheColonyGoal());
    }

    /** Hurt, it turns on the attacker, and so does every Turcrab within 16 blocks. */
    class DefendTheColonyGoal extends TargetGoal {
        private int lastHurt = Integer.MIN_VALUE;
        DefendTheColonyGoal() { super(TurcrabEntity.this, true); setFlags(EnumSet.of(Flag.TARGET)); }
        @Override public boolean canUse() {
            LivingEntity attacker = getLastHurtByMob();
            return attacker != null && getLastHurtByMobTimestamp() != lastHurt && canAttack(attacker, TargetingConditions.DEFAULT.ignoreLineOfSight());
        }
        @Override public void start() {
            LivingEntity attacker = getLastHurtByMob();
            lastHurt = getLastHurtByMobTimestamp();
            setTarget(attacker);
            for (TurcrabEntity member : level().getEntitiesOfClass(TurcrabEntity.class, getBoundingBox().inflate(16), c -> c != TurcrabEntity.this && !c.isBaby() && c.getTarget() == null))
                member.setTarget(attacker);
            super.start();
        }
    }

    @Override public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) { return false; }
    @Override public boolean isPushedByFluid() { return false; }

    // --- stealing ---
    /** A pinch that may snatch the item out of a player's hand, if its claws are free. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (!hit) return false;
        playSound(SoundEvents.SHULKER_CLOSE, 0.8F, 1.6F);
        if (target instanceof Player player && random.nextFloat() < STEAL_CHANCE) steal(player);
        return true;
    }
    /** Takes the item in the player's main hand into its claw (if it holds nothing yet); it drops it on death. */
    public boolean steal(Player player) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty() || !getMainHandItem().isEmpty() || player.isCreative()) return false;
        setItemSlot(EquipmentSlot.MAINHAND, held.copyAndClear());
        setDropChance(EquipmentSlot.MAINHAND, 2.0F);   // always dropped, and undamaged
        setPersistenceRequired();
        playSound(SoundEvents.ITEM_PICKUP, 1, 0.7F);
        return true;
    }
    public ItemStack stolen() { return getMainHandItem(); }

    // --- the water jet ---
    public int jetClaw() { return entityData.get(JET); }
    /** The tip of a claw, where the jet leaves (claw 1 is the right one). */
    public Vec3 claw(int claw) {
        float s = MonsterUpdate11.TURCRAB_SCALE / 16 * (isBaby() ? 0.5F : 1);
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(ahead.scale(11 * s)).add(side.scale((claw == 1 ? 4 : -4) * s)).add(0, 3.5 * s, 0);
    }
    /** With a target in sight a little way off, it raises a claw and shoots a jet of water at it. */
    class WaterJetGoal extends Goal {
        private int ticks;
        WaterJetGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || isBaby() || jetCooldown > 0 || !hasLineOfSight(target)) return false;
            double distance = distanceTo(target);
            return distance >= JET_MIN && distance <= JET_RANGE;
        }
        @Override public boolean canContinueToUse() {
            LivingEntity target = getTarget();
            return ticks < JET_TICKS && target != null && target.isAlive() && distanceTo(target) <= JET_RANGE + 2;
        }
        @Override public void start() { ticks = 0; entityData.set(JET, 1 + random.nextInt(2)); getNavigation().stop(); playSound(SoundEvents.BUCKET_FILL, 1, 1.3F); }
        @Override public void stop() { entityData.set(JET, 0); jetCooldown = JET_COOLDOWN + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ticks++;
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            getNavigation().stop();
            if (ticks >= JET_WINDUP && ticks % 2 == 0) spray(target, jetClaw());
        }
    }
    /** One pulse of the jet: water flies from the claw to the target, which takes 1 damage whatever hit it just took. */
    public boolean spray(LivingEntity target, int claw) {
        if (!(level() instanceof ServerLevel server)) return false;
        Vec3 from = claw(claw == 0 ? 1 : claw), to = target.position().add(0, target.getBbHeight() * 0.5, 0);
        HitResult wall = server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
        Vec3 step = end.subtract(from);
        double length = step.length();
        for (double d = 0; d < length; d += 0.45) {
            Vec3 at = from.add(step.scale(d / length));
            server.sendParticles(isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, at.x, at.y, at.z, 2, 0.04, 0.04, 0.04, 0);
        }
        server.sendParticles(ParticleTypes.FALLING_WATER, end.x, end.y, end.z, 4, 0.2, 0.2, 0.2, 0);
        if (ticksSinceSound++ % 6 == 0) playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.5F, 1.6F);
        if (wall.getType() != HitResult.Type.MISS || target instanceof TurcrabEntity) return false;
        target.invulnerableTime = 0;   // the jet goes through the moment of invulnerability after a hit
        boolean hurt = target.hurt(damageSources().mobAttack(this), JET_DAMAGE);
        if (target.isOnFire()) target.clearFire();
        target.push(step.x / length * 0.04, 0, step.z / length * 0.04);
        return hurt;
    }
    private int ticksSinceSound;

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (jetCooldown > 0) jetCooldown--;
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.KELP); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate11.TURCRAB.get().create(level); }

    /** Swamps and beaches, on sand, mud, clay or grass. */
    public static boolean canSpawn(EntityType<TurcrabEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        BlockState below = level.getBlockState(pos.below());
        return below.is(BlockTags.SAND) || below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(Blocks.MUD) || below.is(Blocks.CLAY) || below.is(Blocks.GRAVEL);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("UcdmJetCooldown", jetCooldown); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); jetCooldown = tag.getInt("UcdmJetCooldown"); }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.TURTLE_AMBIENT_LAND; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.TURTLE_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.TURTLE_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.TURTLE_SHAMBLE, 0.4F, 1.4F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 1.5F : 1.1F); }
}
