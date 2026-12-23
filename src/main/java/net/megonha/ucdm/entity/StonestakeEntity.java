package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Stonestake: a rhinoceros of living stone from the savannas, out by day, alone or in pairs, sometimes with young.
 * It tolerates nothing but its own kind: players, monsters, animals, villagers, even trees when the mood takes it. It
 * charges like the Morangoceratops (a still moment pawing the ground, then a straight run), but its horn smashes
 * through everything in the way, from leaves to stone and deepslate, felling trees, and whatever it hits is flung
 * away absurdly hard. Provoked, it stops and makes its nasal horn swell, up to three times its length and white-hot:
 * 1.5 times the damage at twice the size, double at three times, and it smashes and flings even harder. Projectiles
 * bounce off its stone hide. Hay bales make two of them breed. Drops cobblestone, bones and sometimes horn shards.
 */
public class StonestakeEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "stonestake_biomes"));
    public static final int CALM = 0, WINDUP = 1, CHARGE = 2, GROW = 3;
    public static final int WINDUP_TICKS = 25, CHARGE_TICKS = 50, GROW_TICKS = 30, CHARGE_COOLDOWN = 120, CALM_DOWN = 1200, MAX_HORN = 3;
    public static final double CHARGE_SPEED = 0.8, CHARGE_MIN = 4, CHARGE_MAX = 24, KNOCKBACK = 2.6;
    /** The hardest block its horn breaks: everything up to stone, deepslate and ores, but not obsidian and the like. */
    public static final float BREAKABLE = 10;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(StonestakeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HORN = SynchedEntityData.defineId(StonestakeEntity.class, EntityDataSerializers.INT);
    private int chargeCooldown = 40, calmTicks, stateTicks;
    private boolean growPending;
    private Vec3 chargeDirection = Vec3.ZERO;
    private BlockPos treeTarget;
    private float hornShown = 1, hornShownO = 1;

    public StonestakeEntity(EntityType<? extends Animal> type, Level level) { super(type, level); xpReward = 15; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 110).add(Attributes.ATTACK_DAMAGE, 20).add(Attributes.ARMOR, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.37).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(STATE, CALM); builder.define(HORN, 1); }
    public int state() { return entityData.get(STATE); }
    void state(int state) { entityData.set(STATE, state); stateTicks = 0; }
    /** The horn's size: 1, 2 or 3 times its normal length. */
    public int horn() { return entityData.get(HORN); }
    public void horn(int level) { entityData.set(HORN, Mth.clamp(level, 1, MAX_HORN)); }
    /** Damage multiplier of the horn: 1, 1.5 at twice the size, 2 at three times. */
    public float hornDamage() { return horn() == 3 ? 2F : horn() == 2 ? 1.5F : 1F; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new GrowGoal());
        goalSelector.addGoal(2, new ChargeGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true) { @Override public boolean canUse() { return !isBaby() && state() == CALM && super.canUse(); } });
        goalSelector.addGoal(4, new BigBreedGoal(this, 0.8));
        goalSelector.addGoal(5, new TemptGoal(this, 0.9, stack -> stack.is(Items.HAY_BLOCK), false));
        goalSelector.addGoal(6, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(7, new EatBlockGoal(this));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, StonestakeEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, this::intolerable));
    }
    /** Anything alive but its own kind (and bosses, and players in creative mode). */
    public boolean intolerable(LivingEntity entity) {
        return !isBaby() && !(entity instanceof StonestakeEntity) && !(entity instanceof ArmorStand) && BossCategory.of(entity) == null
                && !(entity instanceof Player player && (player.isCreative() || player.isSpectator())) && distanceToSqr(entity) < 16 * 16;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (chargeCooldown > 0) chargeCooldown--;
        stateTicks++;
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > 32 * 32 || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
        // Calm for a minute, the horn shrinks back.
        if (getTarget() == null && state() == CALM) { if (++calmTicks >= CALM_DOWN && horn() > 1) { horn(1); calmTicks = 0; } }
        else calmTicks = 0;
        // Now and then, with nothing else to do, it takes it out on a tree.
        if (getTarget() == null && treeTarget == null && !isBaby() && state() == CALM && chargeCooldown == 0 && random.nextInt(900) == 0) treeTarget = findTree();
    }
    private BlockPos findTree() {
        for (BlockPos pos : BlockPos.withinManhattan(blockPosition().above(), 10, 3, 10))
            if (level().getBlockState(pos).is(BlockTags.LOGS) && distanceToSqr(Vec3.atCenterOf(pos)) > CHARGE_MIN * CHARGE_MIN) return pos.immutable();
        return null;
    }

    /** Hurt by someone, it stops to grow its horn a size bigger (if it can still grow). */
    @Override public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            if (!level().isClientSide) playSound(SoundEvents.STONE_HIT, 1.2F, 0.6F);
            return false;
        }
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && source.getEntity() instanceof LivingEntity && horn() < MAX_HORN && !isBaby()) growPending = true;
        return hit;
    }

    /** A still moment, head thrown up, while the horn swells one size. */
    class GrowGoal extends Goal {
        GrowGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return growPending && state() == CALM && onGround(); }
        @Override public boolean canContinueToUse() { return state() == GROW && stateTicks < GROW_TICKS; }
        @Override public void start() { growPending = false; state(GROW); getNavigation().stop(); playSound(SoundEvents.RAVAGER_ROAR, 1.6F, 0.6F); }
        @Override public void stop() {
            if (state() == GROW) {
                if (stateTicks >= GROW_TICKS) grow();
                state(CALM);
            }
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            if (level() instanceof ServerLevel server && stateTicks % 5 == 0) {
                Vec3 tip = hornTip();
                server.sendParticles(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 4, 0.3, 0.3, 0.3, 0.02);
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()), tip.x, tip.y, tip.z, 6, 0.3, 0.3, 0.3, 0.1);
            }
        }
    }
    /** The horn grows one size, white and glowing. */
    public void grow() {
        horn(horn() + 1);
        if (level() instanceof ServerLevel server) {
            Vec3 tip = hornTip();
            server.sendParticles(ParticleTypes.FLASH, tip.x, tip.y, tip.z, 1, 0, 0, 0, 0);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 2, 0.5F);
        }
    }
    private Vec3 hornTip() {
        float scale = isBaby() ? 0.5F : 1;
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale((3.5 + horn() * 0.6) * scale)).add(0, 3.2 * scale, 0);
    }

    /** Pawing the ground, then a straight run with the horn levelled at its target (or at a tree). */
    class ChargeGoal extends Goal {
        ChargeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        private Vec3 aim() {
            LivingEntity target = getTarget();
            if (target != null && target.isAlive()) return target.position();
            return treeTarget != null ? Vec3.atBottomCenterOf(treeTarget) : null;
        }
        @Override public boolean canUse() {
            Vec3 aim = aim();
            if (aim == null || isBaby() || chargeCooldown > 0 || state() != CALM || !onGround() || growPending) return false;
            double distance = Math.sqrt(distanceToSqr(aim));
            return distance >= CHARGE_MIN && distance <= CHARGE_MAX && (getTarget() == null || hasLineOfSight(getTarget()));
        }
        @Override public boolean canContinueToUse() { return state() == WINDUP || state() == CHARGE; }
        @Override public void start() { state(WINDUP); getNavigation().stop(); playSound(SoundEvents.RAVAGER_ROAR, 1.4F, 0.8F); }
        @Override public void stop() { if (state() == WINDUP || state() == CHARGE) state(CALM); chargeCooldown = CHARGE_COOLDOWN; treeTarget = null; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            Vec3 aim = aim();
            if (state() == WINDUP) {
                if (aim != null) face(aim);
                if (stateTicks % 6 == 0 && level() instanceof ServerLevel server) {
                    BlockState ground = level().getBlockState(blockPosition().below());
                    Vec3 front = position().add(Vec3.directionFromRotation(0, getYRot()).scale(getBbWidth() * 0.5));
                    if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), front.x, getY() + 0.1, front.z, 12, 0.4, 0.1, 0.4, 0.15);
                    playSound(SoundEvents.RAVAGER_STEP, 1.2F, 0.6F);
                }
                if (stateTicks >= WINDUP_TICKS) {
                    Vec3 to = aim != null ? aim.subtract(position()) : Vec3.directionFromRotation(0, getYRot());
                    chargeDirection = new Vec3(to.x, 0, to.z).normalize();
                    hitThisCharge.clear();
                    state(CHARGE);
                    playSound(SoundEvents.RAVAGER_ROAR, 2, 0.7F);
                }
                return;
            }
            charge(chargeDirection);
            if (stateTicks >= CHARGE_TICKS || horizontalCollision && !smashedThisTick) state(CALM);
        }
        private void face(Vec3 aim) {
            Vec3 to = aim.subtract(position());
            setYRot((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90); yBodyRot = getYRot(); yHeadRot = getYRot();
        }
    }
    private boolean smashedThisTick;
    /** Each victim is hit once per charge. */
    private final java.util.Set<java.util.UUID> hitThisCharge = new java.util.HashSet<>();
    /** One tick of the charge: run on, smash what is ahead, fling whatever it hits. */
    public void charge(Vec3 direction) {
        setYRot((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90); yBodyRot = getYRot(); yHeadRot = getYRot();
        setDeltaMovement(direction.x * CHARGE_SPEED, getDeltaMovement().y, direction.z * CHARGE_SPEED);
        if (!(level() instanceof ServerLevel server)) return;
        smashedThisTick = smash(server, direction);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, ahead(direction, 0.6), e -> e != this && e.isAlive() && !(e instanceof StonestakeEntity)
                && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))))
            impale(victim, direction);
        if (tickCount % 2 == 0) server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 3, getBbWidth() * 0.3, 0.1, getBbWidth() * 0.3, 0.02);
    }
    /** The space just ahead of it, taller and wider the bigger its horn. */
    private AABB ahead(Vec3 direction, double extra) {
        double reach = getBbWidth() * 0.5 + 0.8 + horn() * 0.5 * (isBaby() ? 0.5 : 1);
        return getBoundingBox().move(direction.x * reach, 0, direction.z * reach).inflate(extra + (horn() - 1) * 0.5, (horn() - 1) * 0.5, extra + (horn() - 1) * 0.5);
    }
    /** Breaks every block in its way that is no harder than deepslate, felling any tree it hits. Returns whether it broke any. */
    public boolean smash(ServerLevel server, Vec3 direction) {
        if (!server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return false;
        AABB box = ahead(direction, 0.1).setMinY(getY() + 0.5);
        boolean broke = false;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = server.getBlockState(pos);
            if (state.isAir() || state.getCollisionShape(server, pos).isEmpty() && !state.is(BlockTags.LEAVES)) continue;
            float hardness = state.getDestroySpeed(server, pos);
            // Never a block with contents, like every other beast that breaks walls.
            if (hardness < 0 || hardness > BREAKABLE || state.hasBlockEntity()) continue;
            if (state.is(BlockTags.LOGS)) fell(server, pos.immutable());
            server.destroyBlock(pos, true, this);
            broke = true;
        }
        if (broke) server.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.6F, 1.5F);
        return broke;
    }
    /** A tree it rams comes down: the logs above the one it hit, up to the crown. */
    private void fell(ServerLevel server, BlockPos hit) {
        BlockPos.MutableBlockPos pos = hit.mutable();
        for (int i = 0; i < 24; i++) {
            pos.move(0, 1, 0);
            if (!server.getBlockState(pos).is(BlockTags.LOGS)) break;
            server.destroyBlock(pos.immutable(), true, this);
        }
    }
    /** Run through by the horn: its damage (times the horn's), flung away absurdly hard. */
    public void impale(LivingEntity victim, Vec3 direction) {
        if (!hitThisCharge.add(victim.getUUID())) return;
        victim.invulnerableTime = 0;
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * hornDamage();
        if (!victim.hurt(damageSources().mobAttack(this), damage)) return;
        fling(victim, direction, KNOCKBACK * (1 + (horn() - 1) * 0.5));
        playSound(SoundEvents.TRIDENT_HIT, 1.5F, 0.6F);
    }
    /** Knocked away hard, in the given direction and up. */
    static void fling(LivingEntity victim, Vec3 direction, double strength) {
        double resist = 1 - Math.min(0.8, victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        victim.setDeltaMovement(direction.x * strength * resist, 0.6 + 0.35 * strength * resist, direction.z * strength * resist);
        victim.hurtMarked = true; victim.hasImpulse = true;
        if (victim instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
    }

    /** The gore up close: its damage (times the horn's), and the victim flung away. */
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim)) return super.doHurtTarget(target);
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * hornDamage();
        boolean hit = victim.hurt(damageSources().mobAttack(this), damage);
        if (hit) {
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
            fling(victim, away.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, getYRot()) : away.normalize(), KNOCKBACK * (1 + (horn() - 1) * 0.5));
            playSound(SoundEvents.RAVAGER_ATTACK, 1.2F, 0.7F);
            setLastHurtMob(victim);
        }
        return hit;
    }

    /** For the model: the horn's length, easing toward its size. */
    public float hornScale(float partial) { return Mth.lerp(partial, hornShownO, hornShown); }
    @Override public void tick() {
        super.tick();
        hornShownO = hornShown;
        hornShown += (horn() - hornShown) * 0.15F;
        if (level().isClientSide && horn() > 1 && random.nextInt(4) == 0) {
            Vec3 tip = hornTip();
            level().addParticle(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 0, 0.02, 0);
        }
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.HAY_BLOCK); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate6.STONESTAKE.get().create(level); }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
        if (data == null) data = new AgeableMobGroupData(0.25F);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
    /** Savannas, by day, on grass or dirt under the open sky. */
    public static boolean canSpawn(EntityType<StonestakeEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.isSpawner(reason)) return true;
        BlockState below = level.getBlockState(pos.below());
        return (below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(BlockTags.DIRT)) && level.canSeeSky(pos) && level.getLevel().isDay();
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("UcdmHorn", horn()); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); horn(Math.max(1, tag.getInt("UcdmHorn"))); hornShown = hornShownO = horn(); }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.STONE_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.STONE_BREAK; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.STONE_STEP, 0.8F, 0.6F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 1.4F : 0.85F); }
    @Override public int getAmbientSoundInterval() { return 200; }
}
