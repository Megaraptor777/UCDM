package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Bogaras: a big six-legged amphibian of rivers and coasts. It walks on land and swims very fast, breathes under water,
 * and stores up to three electric charges: touching its prey (in or out of water) discharges one, shocking it with
 * paralysis and poison. In water the shock spreads to everything around it. It hunts sea creatures as well as land
 * animals, villagers and players. Immune to poison and paralysis.
 */
public class BogarasEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "bogaras_biomes"));
    public static final int MAX_CHARGES = 3, RECHARGE = 160, SHOCK_COOLDOWN = 30;
    static final float SHOCK_DAMAGE = 6;
    /** Share of its land speed it swims with (dolphin-fast), and the water depth below which it wades instead of swimming. */
    static final float SWIM_SPEED = 0.38F;
    static final double SWIM_DEPTH = 1.7;
    private static final EntityDataAccessor<Integer> CHARGES = SynchedEntityData.defineId(BogarasEntity.class, EntityDataSerializers.INT);
    /** Never 21, 35 or 63: the client handles those before the entity does (63 is cast to a Sniffer and crashes). */
    private static final byte SHOCK_EVENT = 66;
    public final AnimationState shockAnimation = new AnimationState();
    private int recharge = RECHARGE, shockCooldown;
    /** Client: 0..1 weight of the swimming pose. */
    public float swimBlend, swimBlendO;

    public BogarasEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 25;
        moveControl = new SmoothSwimmingMoveControl(this, 85, 10, SWIM_SPEED, 1.0F, false);
        lookControl = new SmoothSwimmingLookControl(this, 10);
        setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ATTACK_DAMAGE, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CHARGES, MAX_CHARGES); }
    @Override protected PathNavigation createNavigation(Level level) { return new AmphibiousPathNavigation(this, level); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, BogarasEntity::seaPrey));
    }
    /** Fish, squids, dolphins, turtles and axolotls. */
    public static boolean seaPrey(LivingEntity entity) {
        return entity instanceof net.minecraft.world.entity.animal.WaterAnimal || entity instanceof net.minecraft.world.entity.animal.Turtle
                || entity instanceof net.minecraft.world.entity.animal.axolotl.Axolotl;
    }
    /** It roars when it picks a new prey (at most every ten seconds). */
    @Override public void setTarget(LivingEntity target) {
        if (target != null && target != getTarget() && !level().isClientSide && tickCount - lastRoar > 200) {
            lastRoar = tickCount;
            playSound(UCDM.BOGARAS_ROAR.get(), 2.0F, 0.95F + random.nextFloat() * 0.1F);
        }
        super.setTarget(target);
    }
    private int lastRoar = -1000;

    public int charges() { return entityData.get(CHARGES); }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && !effect.is(UCDM.PARALYSIS) && super.canBeAffected(effect);
    }

    /** Deep enough water to swim in; in shallower water it wades (and walks out onto the banks). */
    public boolean swimming() { return isInWater() && getFluidHeight(FluidTags.WATER) > SWIM_DEPTH; }
    /** In the water or just out of it, still over the water (climbing a bank). */
    boolean atWater() {
        return isInWater() || level().getFluidState(blockPosition()).is(FluidTags.WATER) || level().getFluidState(blockPosition().below()).is(FluidTags.WATER);
    }

    /**
     * Swims with its whole body, as fast as its move control allows, and walks normally on land and in shallow water.
     * It never pokes out of the water while swimming (it would look like it flies over the surface): once its back
     * reaches the surface it stops rising. Bumping into a bank lifts it out, so it climbs onto land easily.
     */
    @Override public void travel(Vec3 input) {
        if (isControlledByLocalInstance() && swimming()) {
            moveRelative(getSpeed(), input);
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
            Vec3 motion = getDeltaMovement().scale(0.9);
            if (horizontalCollision) motion = new Vec3(motion.x, 0.4, motion.z);
            else if (getFluidHeight(FluidTags.WATER) < getBbHeight() * 0.85) motion = new Vec3(motion.x, Math.min(motion.y, 0) - 0.02, motion.z);
            setDeltaMovement(motion);
        } else {
            super.travel(input);
            // Against a bank, in the water or just out of it: it heaves itself up and out (out of the water it cannot
            // step up, since it is not on the ground, and vanilla only lifts mobs whose whole jump is clear).
            if (isControlledByLocalInstance() && horizontalCollision && atWater())
                setDeltaMovement(getDeltaMovement().x, Math.max(getDeltaMovement().y, 0.3), getDeltaMovement().z);
        }
    }

    /**
     * Out of deep water the pathfinder rarely finds a way up a bank for such a big body, so when its prey is on land
     * and the path cannot reach it, it heads straight for it; bumping into the bank then heaves it out (see travel).
     */
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || !atWater() || onGround() && !isInWater() || target.isInWater() || Paralysis.paralyzed(this)) return;
        var path = getNavigation().getPath();
        Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
        if (path != null && path.canReach() || to.lengthSqr() > 16 * 16 || to.lengthSqr() < 1e-4) return;
        to = to.normalize();
        setYRot((float) (net.minecraft.util.Mth.atan2(to.z, to.x) * 180 / Math.PI) - 90); yBodyRot = getYRot();
        setDeltaMovement(getDeltaMovement().add(to.scale(0.06)));
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            swimBlendO = swimBlend;
            swimBlend = net.minecraft.util.Mth.approach(swimBlend, swimming() ? 1 : 0, 0.1F);
            return;
        }
        if (charges() < MAX_CHARGES && --recharge <= 0) { entityData.set(CHARGES, charges() + 1); recharge = RECHARGE; }
        if (shockCooldown > 0) shockCooldown--;
        LivingEntity target = getTarget();
        // Contact: brushing against its prey is enough to discharge.
        if (target != null && target.isAlive() && shockCooldown <= 0 && charges() > 0
                && getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) shock(target);
    }

    /** Hitting in melee also discharges when a charge is ready. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim && shockCooldown <= 0 && charges() > 0) shock(victim);
        return hit;
    }

    /** One charge: shock, paralysis and poison on the victim; in water, on everything within four blocks. */
    public void shock(LivingEntity victim) {
        if (!(level() instanceof ServerLevel server)) return;
        entityData.set(CHARGES, charges() - 1);
        shockCooldown = SHOCK_COOLDOWN;
        if (charges() < MAX_CHARGES && recharge <= 0) recharge = RECHARGE;
        java.util.List<LivingEntity> victims = new java.util.ArrayList<>(java.util.List.of(victim));
        if (isInWater())
            for (LivingEntity near : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4), e -> e != this && e != victim && e.isAlive()
                    && e.isInWater() && !(e instanceof BogarasEntity) && !(e instanceof Player player && (player.isCreative() || player.isSpectator()))))
                victims.add(near);
        Vec3 from = position().add(0, getBbHeight() * 0.6, 0);
        for (LivingEntity target : victims) {
            target.hurt(damageSources().mobAttack(this), SHOCK_DAMAGE);
            Paralysis.apply(target, 40);
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), this);
            PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 64, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.LIGHTNING_BLUE,
                    ElectroniteArcPayload.NONE, target.getId(), from, target.position().add(0, target.getBbHeight() * 0.5, 0), 8));
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.5), target.getZ(), 16, target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0.15);
        }
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.6), getZ(), 30, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.2);
        level().playSound(null, blockPosition(), UCDM.ELECTRONITE_ZAP.get(), SoundSource.HOSTILE, 1.4F, 1.3F);
        level().broadcastEntityEvent(this, SHOCK_EVENT);
    }
    @Override public void handleEntityEvent(byte id) { if (id == SHOCK_EVENT) shockAnimation.start(tickCount); else super.handleEntityEvent(id); }

    /** At home in the water, so a spawner may make one there. */
    @Override public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) { return level.isUnobstructed(this); }
    public static boolean canSpawn(EntityType<BogarasEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (MobSpawnType.isSpawner(reason)) return true;
        if (random.nextInt(RARITY) != 0) return false;   // a whole river is room for it, and hardly any other monster wants it
        boolean water = false;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) if (level.getFluidState(near).is(FluidTags.WATER)) { water = true; break; }
        return water && level.getBiome(pos).is(BIOMES) && Monster.isDarkEnoughToSpawn(level, pos, random) && !crowded(level, pos);
    }
    /** One in this many tries succeeds, no more than {@link #NEIGHBOURS} of them live within {@link #TERRITORY} blocks of each other. */
    static final int RARITY = 6, NEIGHBOURS = 2, TERRITORY = 64;
    static boolean crowded(ServerLevelAccessor level, BlockPos pos) {
        return level.getEntitiesOfClass(BogarasEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(TERRITORY), BogarasEntity::isAlive).size() >= NEIGHBOURS;
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("Charges", charges()); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); if (tag.contains("Charges")) entityData.set(CHARGES, Math.min(MAX_CHARGES, tag.getInt("Charges")));
    }

    @Override protected SoundEvent getAmbientSound() { return UCDM.BOGARAS_GROWL.get(); }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.BOGARAS_GROWL.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.BOGARAS_ROAR.get(); }
    /** Hurt: the growl, cut short and a little higher. */
    @Override protected void playHurtSound(DamageSource source) { playSound(getHurtSound(source), getSoundVolume(), 1.2F + random.nextFloat() * 0.15F); }
    @Override protected float getSoundVolume() { return 1.3F; }
}
