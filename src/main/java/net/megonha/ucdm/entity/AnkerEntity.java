package net.megonha.ucdm.entity;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Anker: a living fortress of an ankylosaur, olive-armoured and bristling with spikes, that grazes the plains and
 * meadows by day in herds with its young. It is neutral: it turns on players (and monsters) that come too close, unless
 * a player has fed it hay, which it remembers. It swings the stone club on its tail around it (30 damage to everything
 * in reach but its own kind) and rams with its head (its base damage, and a hard shove back). Arrows and other
 * projectiles bounce off its armour. Hay bales make two of them breed. Drops raw beef, bones and, sometimes,
 * fragments of its club.
 */
public class AnkerEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "anker_biomes"));
    public static final double TOO_CLOSE = 5, GIVE_UP = 24, TAIL_REACH = 7.5;
    public static final float TAIL_DAMAGE = 30;
    public static final int TAIL_TICKS = 20, TAIL_HIT_TICK = 9, TAIL_COOLDOWN = 70;
    /** Ticks left in the tail swing (0: none), and the side it sweeps to (1 or -1). */
    private static final EntityDataAccessor<Integer> TAIL = SynchedEntityData.defineId(AnkerEntity.class, EntityDataSerializers.INT);
    private final Set<UUID> trusted = new HashSet<>();
    private int tailCooldown = 40, eatAnimation, tailSide = 1;

    public AnkerEntity(EntityType<? extends Animal> type, Level level) { super(type, level); xpReward = 15; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 140).add(Attributes.ATTACK_DAMAGE, 21).add(Attributes.ARMOR, 30)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(TAIL, 0); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TailSwingGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true) { @Override public boolean canUse() { return !isBaby() && super.canUse(); } });
        goalSelector.addGoal(3, new BigBreedGoal(this, 0.8));
        goalSelector.addGoal(4, new TemptGoal(this, 0.9, stack -> stack.is(Items.HAY_BLOCK), false));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(6, new EatBlockGoal(this));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendTheHerdGoal());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::tooClose));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.Mob.class, 10, true, false, this::tooClose));
    }

    /** A stranger within 5 blocks of its body: a player who never fed it (not in creative mode), or a monster. */
    public boolean tooClose(LivingEntity entity) {
        if (isBaby() || entity instanceof AnkerEntity) return false;
        boolean intruder = entity instanceof Player player ? !player.isCreative() && !player.isSpectator() && !trusts(player) : entity instanceof Enemy;
        double reach = TOO_CLOSE + getBbWidth() / 2;
        return intruder && distanceToSqr(entity) < reach * reach;
    }
    public boolean trusts(Player player) { return trusted.contains(player.getUUID()); }

    /** Fed hay, it remembers who fed it and lets them come close from then on (it still breeds as usual). */
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.HAY_BLOCK) && !level().isClientSide) {
            if (trusted.add(player.getUUID()) && level() instanceof ServerLevel server)
                server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(0.7), getZ(), 8, getBbWidth() * 0.4, 0.5, getBbWidth() * 0.4, 0);
            if (getTarget() == player) setTarget(null);
        }
        return super.mobInteract(player, hand);
    }

    /** Hurt, it turns on the attacker, and so does the rest of the herd (unless the attacker is a friend who fed them). */
    class DefendTheHerdGoal extends TargetGoal {
        private int lastHurt;
        DefendTheHerdGoal() { super(AnkerEntity.this, true); setFlags(EnumSet.of(Flag.TARGET)); }
        @Override public boolean canUse() {
            LivingEntity attacker = getLastHurtByMob();
            return attacker != null && getLastHurtByMobTimestamp() != lastHurt && canAttack(attacker, TargetingConditions.DEFAULT.ignoreLineOfSight());
        }
        @Override public void start() {
            LivingEntity attacker = getLastHurtByMob();
            lastHurt = getLastHurtByMobTimestamp();
            setTarget(attacker);
            for (AnkerEntity member : level().getEntitiesOfClass(AnkerEntity.class, getBoundingBox().inflate(16), a -> a != AnkerEntity.this && !a.isBaby() && a.getTarget() == null))
                member.setTarget(attacker);
            super.start();
        }
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (tailCooldown > 0) tailCooldown--;
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
    }

    // --- the tail swing ---
    /** When something is beside or behind it within the club's reach, or two or more are close, it swings the tail. */
    class TailSwingGoal extends Goal {
        private int ticks;
        TailSwingGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || isBaby() || tailCooldown > 0) return false;
            double distance = distanceTo(target);
            if (distance > TAIL_REACH) return false;
            Vec3 forward = Vec3.directionFromRotation(0, yBodyRot), to = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            return forward.dot(to) < 0.5 || victims().size() >= 2 || random.nextInt(4) == 0;
        }
        @Override public boolean canContinueToUse() { return ticks < TAIL_TICKS; }
        @Override public void start() {
            ticks = 0;
            LivingEntity target = getTarget();
            if (target != null) {   // it sweeps toward the side the target is on
                Vec3 right = Vec3.directionFromRotation(0, yBodyRot + 90);
                tailSide = target.position().subtract(position()).dot(right) >= 0 ? 1 : -1;
            }
            entityData.set(TAIL, TAIL_TICKS * tailSide);
            getNavigation().stop();
            playSound(SoundEvents.RAVAGER_ATTACK, 1.4F, 0.6F);
        }
        @Override public void stop() { entityData.set(TAIL, 0); tailCooldown = TAIL_COOLDOWN; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ticks++;
            entityData.set(TAIL, (TAIL_TICKS - ticks) * tailSide);
            if (ticks == TAIL_HIT_TICK && level() instanceof ServerLevel server) sweep(server);
        }
    }
    /** Everything the club can reach: anything alive within 7.5 blocks that is not an Anker. */
    public java.util.List<LivingEntity> victims() {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TAIL_REACH, 1.5, TAIL_REACH),
                e -> e != this && e.isAlive() && !(e instanceof AnkerEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                        && distanceToSqr(e) < (TAIL_REACH + e.getBbWidth() / 2) * (TAIL_REACH + e.getBbWidth() / 2));
    }
    /** The club comes round: 30 damage to everything in reach (never another Anker), flung away from it. */
    public void sweep(ServerLevel server) {
        for (LivingEntity victim : victims()) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), TAIL_DAMAGE)) {
                Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.4);
                victim.push(away.x, 0.45, away.z); victim.hurtMarked = true;
                if (victim instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            }
        }
        Vec3 behind = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(-getBbWidth() * 1.2));
        BlockState ground = level().getBlockState(blockPosition().below());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), behind.x, getY() + 0.3, behind.z, 40, 2.5, 0.2, 2.5, 0.2);
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, behind.x, getY() + 1, behind.z, 6, 2, 0.4, 2, 0);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.2F, 0.5F);
    }
    /** For the model: how far through the swing it is (0 to 1, 0 when not swinging), and to which side. */
    public float tailSwing(float partial) {
        int left = Math.abs(entityData.get(TAIL));
        return left == 0 ? 0 : Mth.clamp((TAIL_TICKS - left + partial) / TAIL_TICKS, 0, 1);
    }
    public float tailSide() { return Math.signum(entityData.get(TAIL)) == 0 ? 1 : Math.signum(entityData.get(TAIL)); }

    /** The headbutt: its base damage and a hard shove back. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) {
            Vec3 back = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
            victim.knockback(2.2, -back.x, -back.z);
            victim.push(0, 0.35, 0); victim.hurtMarked = true;
            if (victim instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            playSound(SoundEvents.RAVAGER_ATTACK, 1.2F, 0.8F);
        }
        return hit;
    }

    /** Arrows, tridents and the like glance off its armour. */
    @Override public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            if (!level().isClientSide) playSound(SoundEvents.SHIELD_BLOCK, 1, 0.6F);
            return false;
        }
        return super.hurt(source, amount);
    }

    // --- grazing (EatBlockGoal broadcasts event 10) ---
    @Override public void handleEntityEvent(byte id) { if (id == 10) eatAnimation = 40; else super.handleEntityEvent(id); }
    @Override public void aiStep() { if (level().isClientSide) eatAnimation = Math.max(0, eatAnimation - 1); super.aiStep(); }
    public float grazing(float partial) {
        if (eatAnimation <= 0) return 0;
        float t = (40 - eatAnimation + partial) / 40;
        return Mth.clamp(Math.min(t * 5, (1 - t) * 5), 0, 1);
    }
    @Override public void ate() { heal(4); }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.HAY_BLOCK); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate6.ANKER.get().create(level); }

    /** Herds: about one in three of a herd is born young. */
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
        if (data == null) data = new AgeableMobGroupData(0.35F);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
    /** Plains and meadows, by day, on grass under the open sky. */
    public static boolean canSpawn(EntityType<AnkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) && level.canSeeSky(pos) && level.getLevel().isDay();
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag list = new ListTag();
        for (UUID id : trusted) list.add(NbtUtils.createUUID(id));
        tag.put("UcdmTrusted", list);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        trusted.clear();
        for (Tag id : tag.getList("UcdmTrusted", Tag.TAG_INT_ARRAY)) trusted.add(NbtUtils.loadUUID(id));
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.HOGLIN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.TURTLE_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 0.6F, 0.7F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 1.5F : 0.7F); }
    @Override public int getAmbientSoundInterval() { return 220; }
}
