package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Ulliemurus: a long-necked giant of the plains and savannas, out by day in herds with its young. It is neutral: it
 * only fights those who provoke it, and then the whole herd turns on them; it cannot be tamed. It browses on the
 * leaves of trees (without stripping them), and hay bales make two of them breed. It strikes with its neck, or rears up
 * on its hind legs and brings its front feet crashing down: 50 damage to everything around (never another Ulliemurus),
 * flung into the air, and the ground shakes. Drops Ulliemurus scales, raw meat and bones.
 */
public class UlliemurusEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "ulliemurus_biomes"));
    public static final double GIVE_UP = 40, STOMP_RADIUS = 9;
    public static final float STOMP_DAMAGE = 50;
    public static final int STOMP_TICKS = 40, STOMP_HIT = 24, STOMP_COOLDOWN = 90, BROWSE_TICKS = 80;
    private static final byte BROWSE_EVENT = 73;
    /** Ticks left in the stomp (0: none). */
    private static final EntityDataAccessor<Integer> STOMP = SynchedEntityData.defineId(UlliemurusEntity.class, EntityDataSerializers.INT);
    private int stompCooldown = 40, browseTicks;

    public UlliemurusEntity(EntityType<? extends Animal> type, Level level) { super(type, level); xpReward = 30; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.ATTACK_DAMAGE, 40).add(Attributes.ARMOR, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(STOMP, 0); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new StompGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) { @Override public boolean canUse() { return !isBaby() && super.canUse(); } });
        goalSelector.addGoal(3, new BigBreedGoal(this, 0.8));
        goalSelector.addGoal(4, new TemptGoal(this, 0.9, stack -> stack.is(Items.HAY_BLOCK), false));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(6, new BrowseGoal());
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendTheHerdGoal());
    }

    /** Hurt, it turns on the attacker, and so does the rest of the herd. */
    class DefendTheHerdGoal extends TargetGoal {
        private int lastHurt;
        DefendTheHerdGoal() { super(UlliemurusEntity.this, true); setFlags(EnumSet.of(Flag.TARGET)); }
        @Override public boolean canUse() {
            LivingEntity attacker = getLastHurtByMob();
            return attacker != null && !(attacker instanceof UlliemurusEntity) && getLastHurtByMobTimestamp() != lastHurt && canAttack(attacker, TargetingConditions.DEFAULT.ignoreLineOfSight());
        }
        @Override public void start() {
            LivingEntity attacker = getLastHurtByMob();
            lastHurt = getLastHurtByMobTimestamp();
            setTarget(attacker);
            for (UlliemurusEntity member : level().getEntitiesOfClass(UlliemurusEntity.class, getBoundingBox().inflate(24), a -> a != UlliemurusEntity.this && !a.isBaby() && a.getTarget() == null))
                member.setTarget(attacker);
            super.start();
        }
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (stompCooldown > 0) stompCooldown--;
        if (browseTicks > 0) browseTicks--;
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
    }

    // --- the stomp ---
    /** With its target near, it rears up and crashes its front feet down. */
    class StompGoal extends Goal {
        private int ticks;
        StompGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || isBaby() || stompCooldown > 0) return false;
            double reach = STOMP_RADIUS + getBbWidth() / 2;
            return distanceToSqr(target) <= reach * reach && (victims().size() >= 2 || random.nextInt(3) == 0);
        }
        @Override public boolean canContinueToUse() { return ticks < STOMP_TICKS; }
        @Override public void start() { ticks = 0; entityData.set(STOMP, STOMP_TICKS); getNavigation().stop(); playSound(SoundEvents.RAVAGER_ROAR, 2.5F, 0.4F); }
        @Override public void stop() { entityData.set(STOMP, 0); stompCooldown = STOMP_COOLDOWN + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ticks++;
            entityData.set(STOMP, STOMP_TICKS - ticks);
            LivingEntity target = getTarget();
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            if (ticks == STOMP_HIT && level() instanceof ServerLevel server) stomp(server);
        }
    }
    /** Where the front feet come down. */
    public Vec3 feet() {
        float s = MonsterUpdate8.ULLIEMURUS_SCALE / 16 * (isBaby() ? 0.5F : 1);
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(4 * s));
    }
    /** Everything the stomp reaches: anything alive within 9 blocks of its front feet but another Ulliemurus. */
    public java.util.List<LivingEntity> victims() {
        Vec3 c = feet();
        return level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(STOMP_RADIUS + 2, 4, STOMP_RADIUS + 2),
                e -> e != this && e.isAlive() && !(e instanceof UlliemurusEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                        && e.position().subtract(c).horizontalDistanceSqr() < Math.pow(STOMP_RADIUS + e.getBbWidth() / 2, 2));
    }
    /** The front feet crash down: 50 damage to everything around, flung into the air; the ground shakes. */
    public int stomp(ServerLevel server) {
        int hit = 0;
        Vec3 c = feet();
        for (LivingEntity victim : victims()) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), STOMP_DAMAGE)) {
                hit++;
                Vec3 away = victim.position().subtract(c).multiply(1, 0, 1).normalize().scale(1.2);
                victim.push(away.x, 0.8, away.z); victim.hurtMarked = true;
                if (victim instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            }
        }
        BlockState ground = level().getBlockState(BlockPos.containing(c).below());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, getY() + 0.3, c.z, 120, STOMP_RADIUS * 0.5, 0.3, STOMP_RADIUS * 0.5, 0.3);
        server.sendParticles(ParticleTypes.EXPLOSION, c.x, getY() + 0.5, c.z, 6, 3, 0.2, 3, 0);
        server.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 2.5F, 0.5F);
        server.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 1.5F, 0.4F);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 48, new net.megonha.ucdm.network.PyrotitanShakePayload(c, 28, 0.6F, 14));
        return hit;
    }
    public float stomp(float partial) {
        int left = entityData.get(STOMP);
        return left == 0 ? 0 : Mth.clamp((STOMP_TICKS - left + partial) / STOMP_TICKS, 0, 1);
    }
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) {
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
            victim.knockback(1.8, -away.x, -away.z); victim.hurtMarked = true;
            playSound(SoundEvents.RAVAGER_ATTACK, 1.6F, 0.5F);
        }
        return hit;
    }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    // --- browsing on leaves ---
    /** Now and then, out of a fight, it walks up to a treetop within reach of its head and browses on the leaves. */
    class BrowseGoal extends Goal {
        private BlockPos leaves;
        private int ticks;
        private boolean browsing;
        BrowseGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            if (getTarget() != null || random.nextInt(isBaby() ? 300 : 160) != 0) return false;
            leaves = findLeaves();
            return leaves != null;
        }
        @Override public boolean canContinueToUse() {
            return getTarget() == null && leaves != null && (browsing ? browseTicks > 0 : ticks < 200) && level().getBlockState(leaves).is(BlockTags.LEAVES);
        }
        @Override public void start() { ticks = 0; browsing = false; getNavigation().moveTo(leaves.getX() + 0.5, getY(), leaves.getZ() + 0.5, 0.7); }
        @Override public void stop() { getNavigation().stop(); leaves = null; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ticks++;
            getLookControl().setLookAt(leaves.getX() + 0.5, leaves.getY() + 0.5, leaves.getZ() + 0.5);
            if (!browsing) {
                if (inReach(leaves)) { getNavigation().stop(); startBrowsing(); browsing = true; }
                else if (getNavigation().isDone()) getNavigation().moveTo(leaves.getX() + 0.5, getY(), leaves.getZ() + 0.5, 0.7);
                return;
            }
            if (browseTicks % 20 == 10 && level() instanceof ServerLevel server) munch(server, leaves);
        }
    }
    /** Its head's reach: the height it browses at, from its feet, and how far out in front of it. */
    double reachHeight() { return getBbHeight() * 0.85; }
    boolean inReach(BlockPos pos) {
        double dy = pos.getY() + 0.5 - getY();
        return dy >= getBbHeight() * 0.35 && dy <= getBbHeight() * 1.15 && Vec3.atCenterOf(pos).subtract(position()).horizontalDistance() <= getBbWidth() / 2 + 3.5;
    }
    /** The nearest leaves up in a tree, at the height of its head, within 14 blocks. */
    public BlockPos findLeaves() {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        int low = Mth.floor(getBbHeight() * 0.4), high = Mth.ceil(getBbHeight() * 1.1);
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-14, low, -14), blockPosition().offset(14, high, 14))) {
            if (!level().getBlockState(pos).is(BlockTags.LEAVES)) continue;
            double d = pos.distSqr(blockPosition().above(Mth.floor(reachHeight())));
            if (d < bestDistance) { bestDistance = d; best = pos.immutable(); }
        }
        return best;
    }
    public void startBrowsing() {
        browseTicks = BROWSE_TICKS;
        level().broadcastEntityEvent(this, BROWSE_EVENT);
    }
    /** A mouthful of leaves: their particles and rustle (the tree keeps them), and a little health. */
    void munch(ServerLevel server, BlockPos pos) {
        BlockState state = server.getBlockState(pos);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.05);
        server.playSound(null, pos, SoundEvents.CAMEL_EAT, SoundSource.NEUTRAL, 1.2F, 0.6F);
        heal(3);
        if (isBaby()) ageUp(60);
    }
    @Override public void handleEntityEvent(byte id) { if (id == BROWSE_EVENT) browseTicks = BROWSE_TICKS; else super.handleEntityEvent(id); }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide && browseTicks > 0) browseTicks--;
    }
    /** For the model: how much it is stretched up browsing (0 to 1). */
    public float browsing(float partial) {
        if (browseTicks <= 0) return 0;
        float t = (BROWSE_TICKS - browseTicks + partial) / BROWSE_TICKS;
        return Mth.clamp(Math.min(t * 6, (1 - t) * 6), 0, 1);
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.HAY_BLOCK); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate8.ULLIEMURUS.get().create(level); }

    /** Herds: about one in three of a herd is born young. */
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
        if (data == null) data = new AgeableMobGroupData(0.35F);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
    /** Plains and savannas, by day, on grass under the open sky. */
    public static boolean canSpawn(EntityType<UlliemurusEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) && level.canSeeSky(pos) && level.getLevel().isDay();
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SNIFFER_IDLE; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SNIFFER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SNIFFER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 1.1F, 0.4F); }
    @Override protected float getSoundVolume() { return 2; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 0.9F : 0.45F); }
    @Override public int getAmbientSoundInterval() { return 260; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    /** Its blows land well past its narrow body. */
    @Override protected net.minecraft.world.phys.AABB getAttackBoundingBox() { return super.getAttackBoundingBox().inflate(2, 0, 2); }
}
