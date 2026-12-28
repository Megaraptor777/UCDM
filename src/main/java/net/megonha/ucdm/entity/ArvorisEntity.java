package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Arvoris: the smaller, leaf-green cousin of the Arkarnis, with the animations of its own model (Recursos/arvoris), hunting forests,
 * groves and jungles at night in packs of up to four. It turns into a bush in the undergrowth, eyes all but shut, and waits there until
 * its prey is near; then it springs at it, if there is room to, and pins it down for a moment. In the open the pack surrounds its prey
 * and takes turns at it: a bite, a kick of its sickle claw at whoever is right against it, a short charge through everyone in the way.
 * Its whole body can be hurt; its antlers and leaves cannot. It is utterly afraid of the Arkarnis and takes no fall damage.
 * <p>
 * Only the young can be tamed, with raw chicken. Tamed ones follow, sit or patrol (sneak + empty hand) and fight
 * whatever their owner fights or whatever hurts their owner. Arvoris do not breed on food: after a hunt there is a 15%
 * chance a little one is born.
 */
public class ArvorisEntity extends TamableAnimal {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "arvoris_biomes"));
    public static final int FOLLOW = 0, PATROL = 1, SIT = 2;
    public static final float BIRTH_CHANCE = 0.15F, TAME_CHANCE = 0.34F;
    static final double PACK_RANGE = 24, PATROL_RADIUS = 14;
    /** How near its prey must come to its hiding place, in blocks. */
    public static final double AMBUSH_RANGE = 14;
    /** How many of the packs in the wild come with a little one. */
    static final float YOUNG_CHANCE = 0.3F;
    /** Of the damage of its bite: its sickle claw, and its charge. Its leap does as much as a bite. */
    public static final float KICKED = 0.75F, CHARGED = 0.75F;
    /** Ticks. A bite: it stops aiming, the jaws shut, it is over. */
    public static final int BITE_LOCK = 3, BITE_HIT = 6, BITE_TICKS = 15;
    /** Ticks. The kick: it stops aiming, the claw comes down, it is over; and how long until the next one. */
    public static final int KICK_LOCK = 5, KICK_HIT = 9, KICK_TICKS = 20, KICK_COOLDOWN = 50;
    /** Ticks. The leap: it coils, no longer aims; it lands; and how long whoever it lands on is slowed. */
    public static final int COIL_LOCK = 6, COIL_TICKS = 8, LAND_TICKS = 14, PINNED = 50;
    /** Ticks. Its charge: it lowers its head, no longer aims, is off, for so long at the most; it brakes; and how long until the next one. */
    public static final int CROUCH_LOCK = 8, CROUCH_TICKS = 12, DASH_TICKS = 13, BRAKE_TICKS = 12, DASH_COOLDOWN = 120;
    /** From how near and from how far it charges, in blocks; and how fast, in blocks a tick. */
    public static final double DASH_NEAR = 4, DASH_FAR = 10, DASH_SPEED = 0.95;
    /** Ticks: it eats, it shakes its leaves. */
    static final int EAT_TICKS = 24, SHAKE_TICKS = 24;
    /** Ticks: its body hits the ground, it falls on its side, its eyes shut, and it is gone; and its leaves come off from the one to the other. */
    public static final int CHEST = 19, FALLS = 30, SHUT = 34, DEATH_TICKS = 52, SHED_FROM = 12, SHED_TO = 40;
    /** How long each turn of the pack at its prey is, in ticks, and how far from it the others wait. */
    static final int TURN_TICKS = 30;
    static final double RING = 3.6;
    /** How much it turns as it hunts, in degrees a tick. */
    private static final float TURN = 20;
    /** How low, how far and how high its jaws shut, from its feet; and how near a thing must be to be bitten. */
    static final double BITE_LOW = 0.2, BITE_MID = 0.6, BITE_HIGH = 2.12, JAWS = 0.7;
    /** How far ahead of its feet its antlers go as it charges, and how high. */
    static final double SNOUT = 1.6, LOW = 0.8;
    /** What it is doing. */
    public static final int NONE = 0, BITE = 1, EAT = 2, SHAKE = 3, KICK = 4, COIL = 5, LEAP = 6, LAND = 7, CROUCH = 8, DASH = 9, BRAKE = 10;
    private static final int[] LENGTHS = {0, BITE_TICKS, EAT_TICKS, SHAKE_TICKS, KICK_TICKS, COIL_TICKS, 0, LAND_TICKS, CROUCH_TICKS, 0, BRAKE_TICKS};
    private static final String[] CLIPS = {null, null, "eat", "shake", "kick", "coil", "leap", "land", "crouch", "dash", "brake"};
    private static final ModelPaths PATHS = new ModelPaths("arvoris");
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(ArvorisEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HIDING = SynchedEntityData.defineId(ArvorisEntity.class, EntityDataSerializers.BOOLEAN);
    /** Whether it is running from an Arkarnis. */
    private static final EntityDataAccessor<Boolean> AFRAID = SynchedEntityData.defineId(ArvorisEntity.class, EntityDataSerializers.BOOLEAN);
    /** How high it bites: 0 at its feet, 1 ahead of its chest, 2 as high as it reaches. Before the action: the client must have it as it begins. */
    private static final EntityDataAccessor<Float> BITE_AIM = SynchedEntityData.defineId(ArvorisEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(ArvorisEntity.class, EntityDataSerializers.INT);

    private static final String[] PART_AT = {"cabeca", "boca", "nuca", "peito", "cauda1", "cauda2", "cauda3", "cauda4"};
    private final BodyPart[] parts = {new BodyPart(this, 0.55F, 0.5F), new BodyPart(this, 0.4F, 0.4F), new BodyPart(this, 0.45F, 0.65F), new BodyPart(this, 0.7F, 0.75F),
            new BodyPart(this, 0.55F, 0.5F), new BodyPart(this, 0.5F, 0.4F), new BodyPart(this, 0.45F, 0.35F), new BodyPart(this, 0.45F, 0.3F)};
    @Nullable private UUID packId;
    @Nullable private BlockPos patrolCenter;
    private int dashCooldown, kickCooldown, strikeCooldown, hideCooldown = 100, hideTime, hurried, shakeIn = 200, actionTicks, run;
    private float lockedYaw;
    private Vec3 from = Vec3.ZERO;
    /** Its leap: where to, in how many ticks, and how fast it goes up. */
    @Nullable private Arc arc;
    /** Whom this charge, or this leap, has already hit. */
    private final Set<LivingEntity> struck = new HashSet<>();

    public ArvorisEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level); xpReward = 10;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, FOLLOW).define(HIDING, false).define(AFRAID, false).define(BITE_AIM, 1F).define(ACTION, NONE);
    }

    public int mode() { return entityData.get(MODE); }
    public boolean hiding() { return entityData.get(HIDING); }
    private boolean wild() { return !isTame(); }
    public boolean afraid() { return entityData.get(AFRAID); }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    /** Whether all of its body is at it; it bites, eats and shakes its leaves as it walks. */
    public static boolean whole(int action) { return action >= KICK; }
    public static int length(int action) { return LENGTHS[action]; }
    public static String clip(int action) { return CLIPS[action]; }
    /** How big it is: a little one, half as big. */
    private float size() { return getAgeScale() * getScale(); }
    /** For how long it hides, or that it no longer does. */
    void hide(int ticks) {
        if (hiding() == ticks > 0) return;
        entityData.set(HIDING, ticks > 0); hideTime = ticks; if (ticks == 0) hideCooldown = 200; else halt();
        playSound(UCDM.ARVORIS_RUSTLE.get(), 0.9F, pitch());
    }
    /** A bush is no one's enemy. */
    @Override public boolean canBeSeenAsEnemy() { return !hiding() && super.canBeSeenAsEnemy(); }
    public void setMode(int mode) {
        entityData.set(MODE, mode);
        setOrderedToSit(mode == SIT); setInSittingPose(mode == SIT);
        if (mode == SIT) { getNavigation().stop(); setTarget(null); if (action() != NONE && action() != LEAP) act(NONE); }
        if (mode == PATROL) patrolCenter = blockPosition();
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, ArkarnisEntity.class, 24, 1.3, 1.7) {
            @Override public boolean canUse() { return action() != LEAP && !isInSittingPose() && super.canUse(); }
            @Override public void start() { hide(0); if (action() != NONE) act(NONE); setTarget(null); entityData.set(AFRAID, true); playSound(UCDM.ARVORIS_FEAR.get(), 1, pitch()); super.start(); }
            @Override public void stop() { entityData.set(AFRAID, false); super.stop(); }
        });
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(3, new HideGoal());
        goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 10, 3) { @Override public boolean canUse() { return mode() == FOLLOW && super.canUse(); } });
        goalSelector.addGoal(4, new PatrolGoal());
        goalSelector.addGoal(5, new FollowParentGoal(this, 0.9) { @Override public boolean canUse() { return wild() && super.canUse(); } });
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.55) { @Override public boolean canUse() { return !(isTame() && mode() == PATROL) && !hiding() && super.canUse(); } });
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(3, new HurtByTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, true) { @Override public boolean canUse() { return wild() && !isBaby() && super.canUse(); } });
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true) { @Override public boolean canUse() { return wild() && !isBaby() && super.canUse(); } });
        targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, ArvorisEntity::prey) { @Override public boolean canUse() { return wild() && super.canUse(); } });
        targetSelector.addGoal(7, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, this::guardTarget) {
            @Override public boolean canUse() { return isTame() && mode() != SIT && super.canUse(); }
        });
    }
    static boolean prey(LivingEntity entity) { return MonsterUpdate.isPrey(entity) && !(entity instanceof ArvorisEntity); }
    private boolean guardTarget(LivingEntity entity) {
        if (!(entity instanceof Enemy) || entity instanceof Creeper || entity instanceof ArkarnisEntity) return false;
        if (mode() == PATROL) return patrolCenter != null && entity.distanceToSqr(Vec3.atCenterOf(patrolCenter)) <= PATROL_RADIUS * PATROL_RADIUS;
        return entity instanceof Mob mob && getOwner() != null && mob.getTarget() == getOwner();
    }
    @Override public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof ArkarnisEntity) return false;
        if (target instanceof ArvorisEntity other && other.isTame() && other.getOwner() == owner) return false;
        return !(target instanceof Player player && owner instanceof Player ownerPlayer && !ownerPlayer.canHarmPlayer(player));
    }
    /** Never picks a fight with an Arkarnis, and drops one it was given. */
    @Override public void setTarget(@Nullable LivingEntity target) { super.setTarget(target instanceof ArkarnisEntity || target instanceof ArvorisEntity other && wild() && other.wild() ? null : target); }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) { if (isAlive()) actionTick(server); } else clientTick();
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]); parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2 / size(), at.z); }
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (dashCooldown > 0) dashCooldown--;
        if (kickCooldown > 0) kickCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        if (hideCooldown > 0) hideCooldown--;
        if (hurried > 0) hurried--;
        if (isTame() || isInWater()) hide(0);
        if (action() == NONE && !hiding() && !afraid() && getTarget() == null && --shakeIn <= 0) { shakeIn = (isInWaterOrRain() ? 80 : 400) + random.nextInt(400); act(SHAKE); }
    }

    // --- the hunt ---
    /** Whether its prey has come near enough to its hiding place, and it sees it. */
    private boolean ready() { LivingEntity target = getTarget(); return target != null && target.isAlive() && distanceTo(target) <= AMBUSH_RANGE && getSensing().hasLineOfSight(target); }
    class HuntGoal extends Goal {
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return hiding() ? ready() : whole(action()) || mode() != SIT && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() {
            setAggressive(true); LivingEntity target = getTarget();
            if (target == null || !hiding()) return;
            Arc leap = plan(target); hide(0);
            if (!isTame() && packId != null) for (ArvorisEntity mate : level().getEntitiesOfClass(ArvorisEntity.class, getBoundingBox().inflate(PACK_RANGE), a -> a != ArvorisEntity.this && packId.equals(a.packId) && !a.isBaby() && a.getTarget() == null)) mate.setTarget(target);
            if (leap != null) act(COIL);
        }
        @Override public void stop() { getNavigation().stop(); setAggressive(false); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || whole(action()) || locked()) { halt(); return; }
            Vec3 to = target.position().subtract(position()), at = local(target.getBoundingBox().getCenter());
            double size = size(), wide = target.getBbWidth() / 2 / size, far = to.horizontalDistance() / size - wide, distance = distanceTo(target);
            if (wild() && !isBaby() && distance > AMBUSH_RANGE + 2 && hideCooldown <= 0 && hurried <= 0 && onGround() && tickCount % 10 == 0 && inCover()) { hide(200 + random.nextInt(400)); return; }
            if (tickCount % 20 == 0) scare();
            boolean sees = getSensing().hasLineOfSight(target), free = action() == NONE, firm = onGround() || isInWater(), mine = myTurn(target);
            getLookControl().setLookAt(target, 40, 30);
            if (!mine && distance < 12) { circle(target); return; }
            if (free && sees && onGround() && !isBaby() && dashCooldown <= 0 && distance >= DASH_NEAR && distance <= DASH_FAR && off(to) < 30 && Math.abs(to.y) < 2 && random.nextInt(15) == 0) { act(CROUCH); return; }
            if (far > (free ? 1.15 : 1.35)) close(target, free ? 1.25 : 0.8); else { halt(); face(to, TURN); }
            if (!free || strikeCooldown > 0 || !sees || !firm) return;
            boolean kicks = !isBaby() && kickCooldown <= 0 && onGround() && at.z - wide < 1.05 && at.z > 0.2 && at.y < 1.7 && at.y > 0 && Math.abs(at.x) - wide < 0.5;
            boolean bites = at.z - wide < 1.75 && at.z > 0.3 && at.y > -0.7 && at.y < BITE_HIGH + 0.6 && Math.abs(at.x) - wide < 0.5;
            if (kicks && (!bites || random.nextInt(5) < 3)) act(KICK); else if (bites) act(BITE);
        }
        private void close(LivingEntity target, double speed) {
            if (CloseIn.straight(ArvorisEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed); return; }
            if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, speed); else getNavigation().setSpeedModifier(speed);
        }
        /** Round its prey, as far from the others as the ring allows. */
        private void circle(LivingEntity target) {
            List<ArvorisEntity> pack = pack(target); ArvorisEntity first = pack.get(0); double base = angle(first, target), mine = Mth.positiveModulo(angle(ArvorisEntity.this, target) - base, Math.PI * 2); int before = 0;
            for (ArvorisEntity mate : pack) if (mate != ArvorisEntity.this && mate != first && Mth.positiveModulo(angle(mate, target) - base, Math.PI * 2) < mine) before++;
            double slot = first == ArvorisEntity.this ? base + 0.3 : base + Math.PI * 2 * (before + 1) / pack.size(), far = RING * size() + target.getBbWidth() / 2;
            Vec3 spot = target.position().add(Math.cos(slot) * far, 0, Math.sin(slot) * far);
            if (spot.subtract(position()).horizontalDistance() < 0.8) { halt(); face(target.position().subtract(position()), TURN); }
            else if (getNavigation().isDone() || tickCount % 6 == 0) getNavigation().moveTo(spot.x, spot.y, spot.z, 0.9);
        }
        private static double angle(ArvorisEntity a, LivingEntity target) { return Math.atan2(a.getZ() - target.getZ(), a.getX() - target.getX()); }
    }
    /** Those of its pack hunting the same prey in the open, itself among them, always in the same order. */
    List<ArvorisEntity> pack(LivingEntity target) {
        UUID mine = isTame() ? getOwnerUUID() : packId;
        if (mine == null || isBaby()) return List.of(this);
        List<ArvorisEntity> pack = level().getEntitiesOfClass(ArvorisEntity.class, target.getBoundingBox().inflate(12),
                a -> a == this || a.isAlive() && !a.isBaby() && !a.hiding() && !a.afraid() && a.isTame() == isTame() && mine.equals(a.isTame() ? a.getOwnerUUID() : a.packId) && a.getTarget() == target);
        if (!pack.contains(this)) return List.of(this);
        pack.sort(Comparator.comparingInt(Entity::getId)); return pack;
    }
    /** They take turns, half of them at a time; but it does not wait to answer a blow. */
    boolean myTurn(LivingEntity target) {
        if (action() != NONE || getLastHurtByMob() == target && tickCount - getLastHurtByMobTimestamp() < 40) return true;
        List<ArvorisEntity> pack = pack(target); int n = pack.size(), at = Math.max(1, n / 2);
        return Math.floorMod(pack.indexOf(this) - (int) (level().getGameTime() / TURN_TICKS % 1000) * at, n) < at;
    }
    /** The animals that see it coming run; those near a bush do not know. */
    private void scare() {
        if (isTame()) return;
        for (Animal animal : level().getEntitiesOfClass(Animal.class, getBoundingBox().inflate(8), a -> a.isAlive() && prey(a) && a.hasLineOfSight(this))) {
            Vec3 away = DefaultRandomPos.getPosAway(animal, 12, 6, position());
            if (away != null) animal.getNavigation().moveTo(away.x, away.y, away.z, 1.5);
        }
    }

    private void halt() { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
    /** How many degrees it is from facing that way; and turns its whole body so, at most so many. */
    private float off(Vec3 to) { return Mth.degreesDifferenceAbs(yBodyRot, yaw(to)); }
    private void face(Vec3 to, float most) { yBodyRot = Mth.approachDegrees(yBodyRot, yaw(to), most); setYRot(yBodyRot); lockedYaw = yBodyRot; }
    private static float yaw(Vec3 to) { return (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90; }
    /** Its bite is on its way: it no longer turns after its prey. */
    private boolean locked() { return action() == BITE && ticks() > BITE_LOCK && ticks() <= BITE_HIT + 1; }

    public void act(int action) {
        lockedYaw = yBodyRot; actionTicks = 0;
        if (action != NONE) hide(0);
        switch (action) {
            case BITE -> { aimBite(getTarget()); playSound(UCDM.ARVORIS_OPEN.get(), 0.8F, pitch()); }
            case SHAKE -> playSound(UCDM.ARVORIS_RUSTLE.get(), 0.8F, 1.1F * pitch());
            case KICK, COIL -> halt();
            case LEAP -> { struck.clear(); playSound(UCDM.ARVORIS_LEAP.get(), 1.6F, pitch()); playSound(UCDM.ARVORIS_RUSTLE.get(), 1.4F, 0.85F * pitch()); }
            case LAND -> playSound(UCDM.ARVORIS_FALL.get(), 1, 1.2F * pitch());
            case CROUCH -> { halt(); dashCooldown = DASH_COOLDOWN; run = DASH_TICKS; playSound(UCDM.ARVORIS_CHARGE.get(), 1.3F, pitch()); }
            case DASH -> { struck.clear(); from = position(); playSound(UCDM.ARVORIS_DASH.get(), 1.2F, pitch()); playSound(UCDM.ARVORIS_RUSTLE.get(), 1.2F, 1.2F * pitch()); }
            default -> { }
        }
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        int action = action();
        if (action == NONE) return;
        actionTicks++;
        LivingEntity target = getTarget();
        Vec3 to = target == null || !target.isAlive() ? null : target.position().subtract(position());
        switch (action) {
            case BITE -> {
                if (to != null && actionTicks <= BITE_LOCK) { face(to, TURN); aimBite(target); }
                if (actionTicks == BITE_HIT) {
                    playSound(UCDM.ARVORIS_BITE.get(), 1, pitch());
                    for (LivingEntity victim : within(server, JAWS, point("boca"), point("goela"))) { victim.invulnerableTime = 0; doHurtTarget(victim); }
                }
                if (actionTicks >= BITE_TICKS) { strikeCooldown = 4; act(NONE); }
            }
            case KICK -> {
                if (to != null && actionTicks <= KICK_LOCK) face(to, TURN);
                if (actionTicks == KICK_HIT) {
                    playSound(UCDM.ARVORIS_KICK.get(), 1, pitch());
                    for (LivingEntity victim : within(server, 0.6, point("foice_d"), new Vec3(0, 0.6, 1.0))) if (strike(victim, KICKED)) {
                        shove(victim, BodyPart.offset(yBodyRot, 0, 0, 1), 0.45, 0.2);
                        server.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY(0.6), victim.getZ(), 1, 0, 0, 0, 0);
                    }
                }
                if (actionTicks >= KICK_TICKS) { kickCooldown = KICK_COOLDOWN; strikeCooldown = 4; act(NONE); }
            }
            case COIL -> {
                if (to != null && actionTicks <= COIL_LOCK) face(to, 40);
                if (actionTicks >= COIL_TICKS) { arc = target == null || !target.isAlive() ? null : plan(target); act(arc == null ? NONE : LEAP); if (arc != null) fly(1); }
            }
            case LEAP -> leapTick(server);
            case LAND -> { if (actionTicks <= 3 && struck.isEmpty()) pounce(server); if (actionTicks >= LAND_TICKS) { strikeCooldown = 6; act(NONE); } }
            case CROUCH -> {
                if (to != null && actionTicks <= CROUCH_LOCK) { face(to, 14); run = Mth.clamp(Mth.ceil((to.horizontalDistance() + 2) / DASH_SPEED), 4, DASH_TICKS); }
                if (actionTicks >= CROUCH_TICKS) act(DASH);
            }
            case DASH -> dashTick(server);
            default -> { if (actionTicks >= LENGTHS[action]) act(NONE); }
        }
    }

    // --- its blows ---
    /** Whom it never hurts: its kind (its owner and whatever is not a threat, once tamed). */
    private boolean spared(LivingEntity e) {
        if (e == this || e instanceof Player p && (p.isCreative() || p.isSpectator())) return true;
        if (e == getTarget()) return false;
        return isTame() ? !(e instanceof Enemy) || e instanceof ArvorisEntity || !wantsToAttack(e, getOwner() == null ? this : getOwner()) : e instanceof ArvorisEntity;
    }
    private boolean strike(LivingEntity victim, float part) {
        victim.invulnerableTime = 0; setLastHurtMob(victim);
        return victim.hurt(damageSources().mobAttack(this), part * (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    private void aimBite(@Nullable LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, 1F); return; }
        double y = local(target.getBoundingBox().getCenter()).y;
        entityData.set(BITE_AIM, (float) (y < BITE_MID ? Mth.clamp((y - BITE_LOW) / (BITE_MID - BITE_LOW), 0, 1) : 1 + Mth.clamp((y - BITE_MID) / (BITE_HIGH - BITE_MID), 0, 1)));
    }
    private static void shove(LivingEntity victim, Vec3 way, double far, double up) {
        double k = 1 - Mth.clamp(victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        if (k <= 0) return;
        victim.setDeltaMovement(way.x * far * k, up * k, way.z * far * k); victim.hasImpulse = true; victim.hurtMarked = true; victim.setOnGround(false);
    }

    // --- the leap ---
    private record Arc(int ticks, double up) { }
    private static final double FALLING = 0.08;
    /** How to land right on it, if nothing is in the way of its body and its antlers: no wall, no branch, no ceiling. */
    @Nullable private Arc plan(LivingEntity target) {
        if (!onGround()) return null;
        Vec3 to = aim(target); double far = to.horizontalDistance();
        if (far < 1.2 || far > AMBUSH_RANGE + 1 || Math.abs(to.y) > 6) return null;
        for (double speed : new double[]{0.72, 0.55, 1.05}) {
            int ticks = Mth.clamp((int) Math.round(far / speed), 7, 20); double up = (to.y + 0.2) / ticks + FALLING / 2 * ticks; boolean open = true;
            for (int t = 1; t < ticks && open; t++) open = level().noCollision(this, getBoundingBox().deflate(0.05).expandTowards(0, 0.6 * size(), 0).move(to.x * t / ticks, up * t - FALLING / 2 * t * t, to.z * t / ticks));
            if (open) return new Arc(ticks, up);
        }
        return null;
    }
    /** From its feet to where it means to land: a little short of the middle of its prey. */
    private Vec3 aim(LivingEntity target) {
        Vec3 to = target.position().subtract(position()); double far = to.horizontalDistance(), k = far < 1e-3 ? 0 : Math.max(0, far - 0.6) / far;
        return new Vec3(to.x * k, to.y, to.z * k);
    }
    /** Its speed on that tick of its leap, bending a little after its prey. */
    private void fly(int t) {
        LivingEntity target = getTarget(); Vec3 v = getDeltaMovement(), way = new Vec3(v.x, 0, v.z);
        if (target != null && struck.isEmpty() && t <= arc.ticks) {
            Vec3 to = aim(target).multiply(1, 0, 1).scale(1.0 / Math.max(1, arc.ticks - t + 1)), more = to.subtract(way);
            if (t > 1 && more.length() > 0.12) more = more.normalize().scale(0.12);
            way = way.add(more); if (way.length() > 1.3) way = way.normalize().scale(1.3);
        }
        setDeltaMovement(way.x, arc.up - FALLING * (t - 0.5), way.z); hasImpulse = true;
        if (way.lengthSqr() > 0.01) { yBodyRot = lockedYaw = yaw(way); setYRot(yBodyRot); }
    }
    private void leapTick(ServerLevel server) {
        if (arc == null) { act(NONE); return; }
        if (struck.isEmpty() && actionTicks >= arc.ticks - 3 && pounce(server)) setDeltaMovement(getDeltaMovement().multiply(0.8, 1, 0.8));
        if (actionTicks > 2 && (onGround() || horizontalCollision) || isInWater() || actionTicks > arc.ticks + 30) { setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2)); act(LAND); return; }
        fly(actionTicks + 1);
        if (!struck.isEmpty()) setDeltaMovement(getDeltaMovement().multiply(0.75, 1, 0.75));
    }
    /** Both feet and both hands on it: it hurts, and holds it there for a moment. */
    private boolean pounce(ServerLevel server) {
        for (LivingEntity victim : within(server, 0.6, new Vec3(0, 0.3, 0.5), new Vec3(0, 0.9, 0.7))) if (struck.add(victim) && strike(victim, 1)) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PINNED, 3), this);
            victim.setDeltaMovement(0, Math.min(0, victim.getDeltaMovement().y), 0); victim.hurtMarked = true;
            playSound(UCDM.ARVORIS_KICK.get(), 1.2F, 0.85F * pitch());
        }
        return !struck.isEmpty();
    }

    // --- the charge ---
    /** In a straight line, through everyone; it stops at a wall, and short of a cliff. */
    private void dashTick(ServerLevel server) {
        Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1); double size = size(), speed = DASH_SPEED * Math.sqrt(size), gone = position().subtract(from).dot(ahead);
        for (LivingEntity victim : inTheWay(server, gone)) if (struck.add(victim) && strike(victim, CHARGED)) shove(victim, BodyPart.offset(yBodyRot, local(victim.position()).x < 0 ? -0.5 : 0.5, 0, 0.8), 0.7, 0.3);
        double room = room(ahead, speed);
        if (room < 0.1 || actionTicks > 1 && horizontalCollision && gone < speed * 0.4) { setDeltaMovement(ahead.scale(-0.15).add(0, getDeltaMovement().y, 0)); playSound(UCDM.ARVORIS_FALL.get(), 1, 1.3F * pitch()); act(BRAKE); return; }
        if (actionTicks > run || !firm(ahead, speed)) { setDeltaMovement(getDeltaMovement().multiply(0.1, 1, 0.1)); act(BRAKE); return; }
        from = position(); speed = Math.min(speed, room);
        setDeltaMovement(ahead.x * speed, Math.min(getDeltaMovement().y, 0.1), ahead.z * speed); hasImpulse = true;
    }
    /** How far it can still go before its antlers are against a wall, up to that much. */
    private double room(Vec3 ahead, double speed) {
        Vec3 chest = onWorld(new Vec3(0, LOW + 0.45, 0)); double snout = SNOUT * size();   // over a step: it climbs those
        HitResult hit = level().clip(new ClipContext(chest, chest.add(ahead.scale(snout + speed)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().distanceTo(chest) - snout : speed;
    }
    /** Whoever stands from its hips to its antlers, as wide as it is, counting what it has just run across. */
    private List<LivingEntity> inTheWay(ServerLevel server, double gone) {
        double size = size(), back = Math.max(0, gone) / size;
        return server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate((SNOUT + 1) * size), e -> {
            if (!e.isAlive() || spared(e)) return false;
            Vec3 at = local(e.position()); double wide = e.getBbWidth() / 2 / size;
            return Math.abs(at.x) - wide < 0.55 && at.z + wide > -back && at.z - wide < SNOUT && at.y < 1.5 && at.y + e.getBbHeight() / size > -0.3 && !Breath.walled(this, onWorld(new Vec3(0, LOW, 0)), e);
        });
    }
    /** Ground, no more than three blocks below, all the way to where it is about to be. */
    private boolean firm(Vec3 ahead, double speed) {
        for (double far = 0.6; far <= speed + size(); far += 0.6) {
            BlockPos.MutableBlockPos pos = BlockPos.containing(position().add(ahead.scale(far)).add(0, 1.1, 0)).mutable(); boolean ground = false;
            for (int down = 0; down < 5 && !ground; down++, pos.move(Direction.DOWN)) {
                BlockState state = level().getBlockState(pos);
                if (!state.getFluidState().isEmpty()) break;
                ground = !state.getCollisionShape(level(), pos).isEmpty();
            }
            if (!ground) return false;
        }
        return true;
    }

    // --- where things are ---
    private Vec3 onWorld(Vec3 at) { Vec3 to = at.scale(size()); return position().add(BodyPart.offset(yBodyRot, to.x, to.y, to.z)); }
    /** The other way round: where a point of the world is for its model. */
    private Vec3 local(Vec3 at) {
        Vec3 to = at.subtract(position()).scale(1 / size());
        return new Vec3(to.dot(BodyPart.offset(yBodyRot, 1, 0, 0)), to.y, to.dot(BodyPart.offset(yBodyRot, 0, 0, 1)));
    }
    /** What is that near to any of those points of its model, and not behind a wall. */
    private List<LivingEntity> within(ServerLevel server, double reach, Vec3... points) {
        double near = Math.max(0.4, reach * size()); AABB around = null; Vec3[] at = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) { at[i] = onWorld(points[i]); around = around == null ? new AABB(at[i], at[i]) : around.minmax(new AABB(at[i], at[i])); }
        return server.getEntitiesOfClass(LivingEntity.class, around.inflate(near), e -> {
            if (!e.isAlive() || spared(e)) return false;
            for (Vec3 point : at) if (e.getBoundingBox().distanceToSqr(point) <= near * near) return !Breath.walled(this, onWorld(new Vec3(0, 1.1, 0.1)), e);
            return false;
        });
    }
    /** Where that point of its model is now: to its right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action(), t = ticks();
        if (action == BITE) { float aim = entityData.get(BITE_AIM); return aim < 1 ? PATHS.at("bite_near", name, t).lerp(PATHS.at("bite_far", name, t), aim) : PATHS.at("bite_far", name, t).lerp(PATHS.at("bite_up", name, t), aim - 1); }
        if (whole(action)) return PATHS.at(CLIPS[action], name, t);
        if (hiding()) return PATHS.at("hidden", name, tickCount);
        if (isInSittingPose()) return PATHS.at("sit", name, tickCount);
        double moved = getDeltaMovement().horizontalDistanceSqr();
        return PATHS.at(moved > 0.03 ? afraid() ? "flee" : "run" : moved > 0.002 ? "walk" : "idle", name, tickCount);
    }

    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (isDeadOrDying()) return;   // it falls as it was
                if (level().isClientSide) { if (isAggressive() || whole(action()) || action() == BITE) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), TURN + 2); else super.clientTick(); }   // on the hunt, just as the server turned it
                else if (whole(action()) || locked()) { yBodyRot = lockedYaw; setYRot(yBodyRot); }
                else if (hiding()) setYRot(yBodyRot);
                else if (isAggressive()) { yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), TURN); setYRot(yBodyRot); }
                else super.clientTick();
            }
        };
    }

    // --- client: what the renderer needs ---
    public int actionStarted = -100, hurtStarted = -100, hidSince = -100;
    private int shown, body, bodyStarted = -100, blink = 40;
    private float stride, strideO, pace, paceO, gait, gaitO, fear, fearO, hidden, hiddenO, sit, sitO, aim, aimO, whole, wholeO;
    /** How far along its step it is. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving; 0 walking, 1 running; 1 running for its life; 1 a bush; 1 sitting; 1 with all of its body at something. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float fear(float partial) { return Mth.lerp(partial, fearO, fear); }
    public float hidden(float partial) { return Mth.lerp(partial, hiddenO, hidden); }
    public float sit(float partial) { return Mth.lerp(partial, sitO, sit); }
    public float whole(float partial) { return Mth.lerp(partial, wholeO, whole); }
    /** How high it is biting: 0 to 2. */
    public float aim(float partial) { return Mth.lerp(partial, aimO, aim); }
    /** How much of its leaves are left as it dies: 1 to 0. */
    public float leaves(float partial) { return !isDeadOrDying() ? 1 : 1 - Mth.clamp((deathTime + partial - SHED_FROM) / (SHED_TO - SHED_FROM), 0, 1); }
    public boolean blinks() { return isDeadOrDying() ? deathTime >= SHUT : blink < 3 || tickCount - hurtStarted < 4 && tickCount >= hurtStarted; }
    /** What it is doing with its head, or did last; and with all of its body, and since when. */
    public int shown() { return shown; }
    public int body() { return body; }
    public int bodyStarted() { return bodyStarted; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide) return;
        if (HIDING.equals(key)) { if (hiding()) hidSince = tickCount <= 2 ? -100 : tickCount; if (tickCount > 2) leaves(18, 0.12); }
        if (!ACTION.equals(key) || action() == NONE) return;
        shown = action(); actionStarted = tickCount;
        if (whole(shown)) { body = shown; bodyStarted = tickCount; }
        if (shown == BITE) aim = aimO = entityData.get(BITE_AIM);
        if (shown == LEAP) leaves(30, 0.3);
    }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; leaves(4, 0.1); }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; fearO = fear; hiddenO = hidden; sitO = sit; aimO = aim; wholeO = whole;
        int action = action(), t = ticks(); boolean all = whole(action);
        if (action == BITE) aim = Mth.approach(aim, entityData.get(BITE_AIM), 0.3F);
        if (--blink < 0) blink = random.nextInt(5) == 0 ? 7 : 40 + random.nextInt(90);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size(); if (moved > 3 / size()) moved = 0;
        whole = Mth.approach(whole, all ? 1 : 0, 0.25F);
        hidden = Mth.approach(hidden, hiding() && isAlive() ? 1 : 0, hiding() ? 0.34F : 0.2F);   // its own animation does the rest
        sit = Mth.approach(sit, isInSittingPose() ? 1 : 0, 0.12F); fear = Mth.approach(fear, afraid() ? 1 : 0, 0.12F);
        pace = Mth.approach(pace, all ? 0 : onGround() || isInWater() ? Math.min(1, moved / 0.03F) : pace, 0.15F); gait = Mth.approach(gait, moved > 0.2F ? 1 : 0, 0.12F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        float step = Math.min(moved / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run")), 0.17F);
        if (!all) stride += back ? -step : step;
        if (!isAlive()) return;
        if (action == DASH) leaves(4, 0.05);
        if (action == LEAP && t % 2 == 0) leaves(2, 0.05);
        if (action == SHAKE && t > 2 && t < 18) leaves(2, 0.16);
        if (afraid() && tickCount % 4 == 0) leaves(1, 0.05);
        if (action == LAND && t == 1 || action == CROUCH && (t == 5 || t == 9) || action == BRAKE && t < 5) dust();
    }
    /** Leaves off its body, blown that far apart. */
    private void leaves(int count, double wind) {
        BlockParticleOption leaf = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState());
        for (int i = 0; i < count; i++) { Vec3 at = onWorld(new Vec3(random.nextGaussian() * 0.25, 0.5 + random.nextDouble() * 1.1, random.nextGaussian() * 0.7)); level().addParticle(leaf, at.x, at.y, at.z, random.nextGaussian() * wind, 0.1 + random.nextDouble() * wind, random.nextGaussian() * wind); }
    }
    private void dust() {
        BlockState under = getBlockStateOn(); if (under.isAir() || !under.getFluidState().isEmpty()) return;
        for (int i = 0; i < 8; i++) { double a = random.nextDouble() * Math.PI * 2, r = 0.5 * size(); level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), getX() + Math.cos(a) * r, getY() + 0.1, getZ() + Math.sin(a) * r, Math.cos(a) * 0.12, 0.1, Math.sin(a) * 0.12); }
    }
    /** It throws its head back, its legs give way and it falls on its side; and its leaves come off it, one after another. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide) {
            if (deathTime == CHEST || deathTime == FALLS) level().playLocalSound(getX(), getY(), getZ(), UCDM.ARVORIS_FALL.get(), SoundSource.HOSTILE, 1, (deathTime == CHEST ? 1.1F : 0.95F) * pitch(), false);
            if (deathTime >= SHED_FROM && deathTime < SHED_TO) { leaves(3, 0.06); if (deathTime % 7 == 0) level().playLocalSound(getX(), getY(), getZ(), UCDM.ARVORIS_RUSTLE.get(), SoundSource.HOSTILE, 0.6F, pitch(), false); }
        }
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    /** A wild one that is hurt calls its pack. */
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && wild()) {
            hide(0); hurried = 200;
            if (source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof ArvorisEntity) && !(attacker instanceof ArkarnisEntity)
                    && !(attacker instanceof Player player && (player.isCreative() || player.isSpectator())))
                for (ArvorisEntity member : level().getEntitiesOfClass(ArvorisEntity.class, getBoundingBox().inflate(PACK_RANGE), a -> a != this && a.wild() && !a.isBaby() && a.isAlive())) { member.hurried = 200; member.hide(0); member.setTarget(attacker); }
        }
        return hit;
    }

    /** After a hunt, one time in seven or so, a little one is born. */
    @Override public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        boolean result = super.killedEntity(level, victim);
        if (!isBaby() && random.nextFloat() < BIRTH_CHANCE) birth(level);
        return result;
    }
    void birth(ServerLevel level) {
        ArvorisEntity baby = MonsterUpdate3.ARVORIS.get().create(level);
        if (baby == null) return;
        baby.setBaby(true);
        baby.moveTo(getX(), getY(), getZ(), getYRot(), 0);
        if (isTame() && getOwnerUUID() != null) { baby.setOwnerUUID(getOwnerUUID()); baby.setTame(true, true); baby.setMode(FOLLOW); }
        baby.packId = packId;
        level.addFreshEntityWithPassengers(baby);
        level.sendParticles(ParticleTypes.HEART, getX(), getY(1), getZ(), 5, 0.5, 0.3, 0.5, 0);
        playSound(SoundEvents.SLIME_SQUISH, 1, 0.7F);
        baby.playSound(UCDM.ARVORIS_IDLE.get(), 0.7F, 1.4F);
    }

    // --- taming and orders ---
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isTame()) {
            if (!stack.is(Items.CHICKEN)) return super.mobInteract(player, hand);
            if (!isBaby()) {
                if (!level().isClientSide) player.displayClientMessage(Component.translatable("entity.ucdm.arvoris.too_old"), true);
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            if (level().isClientSide) return InteractionResult.CONSUME;
            eat(stack); stack.consume(1, player);
            if (random.nextFloat() < TAME_CHANCE && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
                tame(player); setTarget(null); getNavigation().stop(); setMode(FOLLOW); packId = null;
                level().broadcastEntityEvent(this, (byte) 7);
                player.displayClientMessage(Component.translatable("entity.ucdm.arvoris.tamed"), true);
            } else level().broadcastEntityEvent(this, (byte) 6);
            return InteractionResult.SUCCESS;
        }
        if (!isOwnedBy(player)) return InteractionResult.PASS;
        if (stack.is(Items.CHICKEN) && getHealth() < getMaxHealth()) {
            if (!level().isClientSide) { eat(stack); stack.consume(1, player); heal(8); }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (stack.isEmpty() && player.isSecondaryUseActive()) {
            if (!level().isClientSide) {
                setMode((mode() + 1) % 3);
                player.displayClientMessage(Component.translatable("entity.ucdm.arvoris.mode." + mode()), true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }
    /** Out of the hand of whoever feeds it. */
    private void eat(ItemStack stack) {
        if (action() == NONE) act(EAT);
        playSound(SoundEvents.GENERIC_EAT, 1, 1.25F); Vec3 mouth = onWorld(point("boca"));
        if (level() instanceof ServerLevel server) server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)), mouth.x, mouth.y, mouth.z, 8, 0.1, 0.1, 0.1, 0.05);
    }
    @Nullable @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate3.ARVORIS.get().create(level); }
    @Override public boolean canMate(Animal other) { return false; }

    /** Leaves, grass and flowers close by: good cover. */
    boolean inCover() {
        int cover = 0;
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-2, -1, -2), blockPosition().offset(2, 2, 2))) {
            BlockState state = level().getBlockState(pos);
            if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
                    || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN) || state.is(BlockTags.SAPLINGS)) cover++;
            if (cover >= 3) return true;
        }
        return false;
    }

    /** A wild one becomes a bush, and waits; nothing far away makes it move. */
    class HideGoal extends Goal {
        HideGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() {
            if (hiding()) return !ready();
            return wild() && !isBaby() && !afraid() && action() == NONE && getTarget() == null && hideCooldown <= 0 && onGround() && random.nextInt(40) == 0 && inCover();
        }
        @Override public boolean canContinueToUse() { return hiding() && hideTime > 0 && !ready(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { halt(); if (!hiding()) hide(200 + random.nextInt(400)); }
        @Override public void tick() { hideTime--; halt(); }
        @Override public void stop() { if (!ready()) hide(0); }
    }

    /** Tamed and told to patrol: keeps to its area, and the guard target goal fights intruders. */
    class PatrolGoal extends Goal {
        PatrolGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            return isTame() && mode() == PATROL && patrolCenter != null && getTarget() == null
                    && (distanceToSqr(Vec3.atCenterOf(patrolCenter)) > PATROL_RADIUS * PATROL_RADIUS || random.nextInt(80) == 0);
        }
        @Override public void start() {
            BlockPos pos = patrolCenter.offset(random.nextInt(17) - 8, 0, random.nextInt(17) - 8);
            getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.9);
        }
        @Override public boolean canContinueToUse() { return !getNavigation().isDone() && getTarget() == null && mode() == PATROL; }
    }

    // --- spawning: packs of up to four ---
    static final class PackData extends AgeableMob.AgeableMobGroupData {
        final UUID packId;
        PackData(UUID packId) { super(false); this.packId = packId; }
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        if (data instanceof PackData pack) { packId = pack.packId; return super.finalizeSpawn(level, difficulty, reason, data); }
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
            packId = UUID.randomUUID(); setBaby(false);
            int members = random.nextInt(4), young = random.nextFloat() < YOUNG_CHANCE ? 1 : 0;   // up to four in all, and sometimes a little one
            for (int i = 0; i < members + young; i++) {
                ArvorisEntity member = MonsterUpdate3.ARVORIS.get().create(level.getLevel());
                if (member == null) continue;
                double angle = random.nextDouble() * Math.PI * 2, distance = 1.5 + random.nextDouble() * 2.5;
                int x = Mth.floor(getX() + Math.cos(angle) * distance), z = Mth.floor(getZ() + Math.sin(angle) * distance);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - getY()) > 4) y = Mth.floor(getY());
                member.moveTo(x + 0.5, y, z + 0.5, random.nextFloat() * 360, 0);
                member.finalizeSpawn(level, difficulty, reason, new PackData(packId));
                member.setBaby(i >= members);
                level.addFreshEntityWithPassengers(member);
            }
        }
        return result;
    }
    public static boolean canSpawn(EntityType<ArvorisEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        return MobSpawnType.isSpawner(reason) || Monster.isDarkEnoughToSpawn(level, pos, random) && level.getBiome(pos).is(BIOMES);
    }
    @Override public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) { return true; }
    @Override public boolean removeWhenFarAway(double distance) { return !isTame() && !hasCustomName(); }
    @Override public boolean requiresCustomPersistence() { return isTame() || super.requiresCustomPersistence(); }
    @Override protected boolean shouldDespawnInPeaceful() { return !isTame(); }

    // A hoarse voice, and the rustle of its leaves.
    private float pitch() { return isBaby() ? 1.35F : 1; }
    @Override protected SoundEvent getAmbientSound() { return hiding() || afraid() || action() != NONE ? null : UCDM.ARVORIS_IDLE.get(); }
    @Override public int getAmbientSoundInterval() { return 160; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.ARVORIS_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.ARVORIS_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(UCDM.ARVORIS_STEP.get(), 0.35F, pitch() * (0.92F + random.nextFloat() * 0.16F)); }
    @Override protected float getSoundVolume() { return 0.9F; }
    @Override public float getVoicePitch() { return pitch() * (0.94F + random.nextFloat() * 0.12F); }
    /** Its head and its tail reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1.8 * size(), 0.9 * size(), 1.8 * size()); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Task", mode());
        if (packId != null) tag.putUUID("Pack", packId);
        if (hiding()) tag.putInt("Hiding", Math.max(1, hideTime));
        if (patrolCenter != null) tag.put("PatrolCenter", NbtUtils.writeBlockPos(patrolCenter));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(MODE, tag.getInt("Task"));
        if (tag.contains("Hiding")) { hideTime = tag.getInt("Hiding"); entityData.set(HIDING, true); }
        packId = tag.hasUUID("Pack") ? tag.getUUID("Pack") : null;
        patrolCenter = NbtUtils.readBlockPos(tag, "PatrolCenter").orElse(null);
    }
}
