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
 * a player has fed it hay, which it remembers. Up close it rams with its head (its base damage, and a hard shove back)
 * or rakes with a forepaw; at its sides and back it swings the club on its tail, slams it down behind itself or whirls
 * right round with it (30 damage). A blow lands when the model's own animation does, on what the club, head or paw
 * reaches. Its head and tail have hitboxes of their own. Arrows and other projectiles bounce off its armour. Hay bales
 * make two of them breed. Drops raw beef, bones and, sometimes, fragments of its club.
 */
public class AnkerEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "anker_biomes"));
    /** Reaches, from the middle of its body, of the club, the head and a forepaw as the model moves them. */
    public static final double TOO_CLOSE = 5, GIVE_UP = 24, TAIL_REACH = 8.5, HEAD_REACH = 5.6, CLAW_REACH = 3.6, SMASH_RADIUS = 3;
    public static final float TAIL_DAMAGE = 30;
    public static final int HEADBUTT = 1, CLAW = 2, SWIPE = 3, SMASH = 4, SPIN = 5;
    /** Length of each attack's animation, and the first and last ticks in which it hits. */
    private static final int[] LENGTH = {0, 22, 22, 26, 38, 36}, FIRST_HIT = {0, 12, 12, 13, 21, 13}, LAST_HIT = {0, 12, 12, 16, 21, 25};
    public static final int TAIL_COOLDOWN = 70, FRONT_COOLDOWN = 8;
    /** The attack under way (0: none), negative when mirrored: to its left instead of its right. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(AnkerEntity.class, EntityDataSerializers.INT);
    private final Set<UUID> trusted = new HashSet<>();
    private final Set<Entity> struck = new HashSet<>();
    private int tailCooldown = 40, frontCooldown, attackTicks, eatAnimation;
    private boolean shove = true;
    /** Client: when the attack or the jump under way began, in ticks of its own life. */
    public int attackStarted = -100, jumpStarted = -100;
    private boolean grounded = true;
    private final BodyPart head = new BodyPart(this, 2, 2.2F), tail = new BodyPart(this, 2.2F, 2), tailEnd = new BodyPart(this, 1.7F, 1.7F), club = new BodyPart(this, 2.8F, 2.6F);
    private final BodyPart[] parts = {head, tail, tailEnd, club};

    public AnkerEntity(EntityType<? extends Animal> type, Level level) {
        super(type, level);
        xpReward = 15;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    /** The head before it, and the tail behind, with the club wherever the attack under way takes it. */
    private void placeParts() {
        int kind = Math.abs(entityData.get(ATTACK)), ticks = level().isClientSide ? tickCount - attackStarted : attackTicks;
        float[] path = path(kind);
        double x = 0, y = 4.4, z = -6.7;
        if (path != null) {
            int at = Mth.clamp(ticks, 0, path.length / 3 - 1) * 3;
            x = path[at] * side(); y = path[at + 1]; z = path[at + 2];
        }
        // Whirling, the whole body turns with the club, the head always opposite to it.
        double turn = kind == SPIN ? Math.atan2(x, -z) : 0, sin = Math.sin(turn), cos = Math.cos(turn);
        head.place(-sin * 4.2, 1.4, cos * 4.2);
        tail.place(sin * 3, 1.9, -cos * 3);
        club.place(x, y - 1.3, z);
        tailEnd.place(x * 0.6, (y + 2.6) / 2 - 0.85, z * 0.72);
    }
    private static float[] path(int kind) { return switch (kind) { case SWIPE -> AnkerClub.SWIPE; case SMASH -> AnkerClub.SMASH; case SPIN -> AnkerClub.SPIN; default -> null; }; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 140).add(Attributes.ATTACK_DAMAGE, 21).add(Attributes.ARMOR, 30)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ATTACK, 0); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AttackGoal());
        goalSelector.addGoal(2, new CloseInGoal());
        goalSelector.addGoal(3, new BigBreedGoal(this, 0.8));
        goalSelector.addGoal(4, new TemptGoal(this, 0.9, stack -> stack.is(Items.HAY_BLOCK), false));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(6, new EatBlockGoal(this));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.5));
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
        if (frontCooldown > 0) frontCooldown--;
        if (attackTicks > 0 || attack() != 0) tickAttack();
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
    }

    // --- the attacks ---
    /** The attack under way: one of the constants above, or 0. */
    public int attack() { return Math.abs(entityData.get(ATTACK)); }
    /** 1 when it goes as animated (the right paw, the tail toward its right), -1 mirrored. */
    public int side() { return entityData.get(ATTACK) < 0 ? -1 : 1; }

    /** Which attack suits where the target stands, or 0 when none reaches it (or it still rests from the last one). */
    private int choose(LivingEntity target) {
        double half = target.getBbWidth() / 2, distance = Math.sqrt(distanceToSqr(target.getX(), getY(), target.getZ()));
        if (target.getY() > getY() + getBbHeight() + 1 || target.getY() + target.getBbHeight() < getY() - 1) return 0;
        double ahead = ahead(target);
        boolean front = frontCooldown == 0 && ahead > 0.6 && distance <= HEAD_REACH + half;
        if (tailCooldown == 0 && distance <= TAIL_REACH + half) {
            int crowd = victims().size();
            if (crowd >= 3 || crowd == 2 && random.nextBoolean()) return SPIN;
            if (ahead < -0.75 && distance > 4.5) return SMASH;
            if (ahead < 0.35) return SWIPE;
            if (front && random.nextInt(4) == 0) return SPIN;
        }
        if (!front) return 0;
        return distance <= CLAW_REACH + half && random.nextBoolean() ? CLAW : HEADBUTT;
    }
    /** 1 when it is straight ahead of the body, 0 at its side, -1 behind it. */
    private double ahead(Entity entity) {
        Vec3 to = entity.position().subtract(position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1e-4 ? 1 : BodyPart.offset(yBodyRot, 0, 0, 1).dot(to.normalize());
    }
    private double toTheRight(Entity entity) { return BodyPart.offset(yBodyRot, 1, 0, 0).dot(entity.position().subtract(position())); }

    /** Begins an attack, toward the side the target (if any) is on. */
    public void startAttack(int kind, LivingEntity target) {
        attackTicks = 0;
        struck.clear();
        entityData.set(ATTACK, target != null && toTheRight(target) < 0 ? -kind : kind);
        getNavigation().stop();
        playSound(kind >= SWIPE ? SoundEvents.RAVAGER_ROAR : SoundEvents.RAVAGER_AMBIENT, 1, kind >= SWIPE ? 1.3F : 1.1F);
    }
    private void tickAttack() {
        int kind = attack();
        attackTicks++;
        LivingEntity target = getTarget();
        if (kind <= CLAW && target != null && attackTicks < FIRST_HIT[kind]) turnTo(target, 6);
        if (attackTicks == FIRST_HIT[kind] - 1 && kind >= SWIPE) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.4F);
        if (attackTicks >= FIRST_HIT[kind] && attackTicks <= LAST_HIT[kind] && level() instanceof ServerLevel server) switch (kind) {
            case HEADBUTT, CLAW -> strikeAhead(target, kind == HEADBUTT);
            case SMASH -> smash(server);
            default -> sweep(server, path(kind));
        }
        if (attackTicks < LENGTH[kind]) return;
        entityData.set(ATTACK, 0);
        attackTicks = 0;
        if (kind >= SWIPE) tailCooldown = TAIL_COOLDOWN; else frontCooldown = FRONT_COOLDOWN;
    }
    private void turnTo(LivingEntity target, float step) {
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(yBodyRot, yaw, step));
        yBodyRot = getYRot();
    }

    /** Holds its ground while an attack lasts, and picks the next one. */
    class AttackGoal extends Goal {
        AttackGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (attack() != 0) return true;
            if (target == null || !target.isAlive() || isBaby()) return false;
            int kind = choose(target);
            if (kind != 0) startAttack(kind, target);
            return kind != 0;
        }
        @Override public boolean canContinueToUse() { return attack() != 0; }
        @Override public void start() { getNavigation().stop(); }
        @Override public void tick() { if (attack() <= CLAW && getTarget() != null) getLookControl().setLookAt(getTarget(), 20, 30); }
    }
    /** Charges at its target until the head reaches it, then turns to face it. */
    class CloseInGoal extends Goal {
        private int repath;
        CloseInGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return !isBaby() && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() { repath = 0; }
        @Override public void stop() { getNavigation().stop(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 20, 30);
            double near = CLAW_REACH - 0.3 + target.getBbWidth() / 2;
            if (distanceToSqr(target.getX(), getY(), target.getZ()) <= near * near && Math.abs(target.getY() - getY()) < getBbHeight()) {
                getNavigation().stop();
                turnTo(target, 5);
            } else if (--repath <= 0) {
                repath = 8;
                getNavigation().moveTo(target, 1.25);
            }
        }
    }

    private boolean spares(LivingEntity e) { return e == this || !e.isAlive() || e instanceof AnkerEntity || e instanceof Player p && (p.isCreative() || p.isSpectator()); }
    /** Everything the club can reach: anything alive within 8.5 blocks that is not an Anker. */
    public java.util.List<LivingEntity> victims() {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TAIL_REACH, 1, TAIL_REACH),
                e -> !spares(e) && distanceToSqr(e.getX(), getY(), e.getZ()) < (TAIL_REACH + e.getBbWidth() / 2) * (TAIL_REACH + e.getBbWidth() / 2));
    }
    /** The head rams, or the paw rakes, the target, if it is still before it. */
    private void strikeAhead(LivingEntity target, boolean ram) {
        double reach = ram ? HEAD_REACH : CLAW_REACH;
        if (target == null || spares(target) || ahead(target) < 0.5 || Math.abs(target.getY() - getY()) > getBbHeight()) return;
        reach += target.getBbWidth() / 2 + 0.4;
        if (distanceToSqr(target.getX(), getY(), target.getZ()) > reach * reach) return;
        shove = ram;
        doHurtTarget(target);
        shove = true;
    }
    /** This tick's stretch of the club's way round: whoever stands in it is hit, once each attack. */
    private void sweep(ServerLevel server, float[] path) {
        int at = attackTicks * 3;
        double before = Math.atan2(path[at - 3] * side(), path[at - 1]), now = Math.atan2(path[at] * side(), path[at + 2]);
        double turn = Mth.wrapDegrees((now - before) * Mth.RAD_TO_DEG);
        for (LivingEntity victim : victims()) {
            Vec3 to = victim.position().subtract(position());
            double angle = Math.atan2(toTheRight(victim), to.dot(BodyPart.offset(yBodyRot, 0, 0, 1)));
            double off = Mth.wrapDegrees((angle - before) * Mth.RAD_TO_DEG), margin = 18 + 60 / Math.max(2, to.horizontalDistance());
            if ((turn >= 0 ? off > -margin && off < turn + margin : off < margin && off > turn - margin) && struck.add(victim))
                fling(victim, to.multiply(1, 0, 1).normalize().scale(1.4), 0.45);
        }
        Vec3 tip = position().add(BodyPart.offset(yBodyRot, path[at] * side(), path[at + 1], path[at + 2]));
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 2, 0.6, 0.4, 0.6, 0);
        dust(server, tip, 6, 0.8);
    }
    /** The club comes down behind it: everything within 3 blocks of where it lands is hit and thrown up. */
    private void smash(ServerLevel server) {
        float[] path = AnkerClub.SMASH;
        int at = attackTicks * 3;
        Vec3 where = position().add(BodyPart.offset(yBodyRot, path[at] * side(), 0, path[at + 2]));
        for (LivingEntity victim : victims()) {
            Vec3 away = victim.position().subtract(where).multiply(1, 0, 1);
            double reach = SMASH_RADIUS + victim.getBbWidth() / 2;
            if (away.lengthSqr() < reach * reach && struck.add(victim)) fling(victim, away.lengthSqr() < 1e-4 ? Vec3.ZERO : away.normalize().scale(0.7), 0.85);
        }
        dust(server, where, 60, 1.8);
        server.sendParticles(ParticleTypes.EXPLOSION, where.x, getY() + 0.5, where.z, 2, 0.6, 0.1, 0.6, 0);
        server.playSound(null, where.x, getY(), where.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 1.6F, 0.7F);
    }
    /** The club hits: 30 damage, and the victim goes flying. */
    private void fling(LivingEntity victim, Vec3 push, double up) {
        victim.invulnerableTime = 0;
        if (!victim.hurt(damageSources().mobAttack(this), TAIL_DAMAGE)) return;
        victim.push(push.x, up, push.z); victim.hurtMarked = true;
        if (victim instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
        level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.9F, 0.5F);
    }
    private void dust(ServerLevel server, Vec3 where, int count, double spread) {
        BlockState ground = level().getBlockState(BlockPos.containing(where.x, getY() - 0.5, where.z));
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), where.x, getY() + 0.2, where.z, count, spread, 0.1, spread, 0.2);
    }

    /** The headbutt: its base damage and a hard shove back. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !shove) playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, 0.6F);
        if (hit && shove && target instanceof LivingEntity victim) {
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
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ATTACK.equals(key) && attack() != 0) attackStarted = tickCount;
    }
    @Override public void aiStep() {
        if (level().isClientSide) {
            eatAnimation = Math.max(0, eatAnimation - 1);
            if (grounded && !onGround() && getY() - yo > 0.2 && !isInWater()) jumpStarted = tickCount;
            grounded = onGround();
        }
        super.aiStep();
        placeParts();
    }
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
        if (MobSpawnType.isSpawner(reason)) return true;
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
