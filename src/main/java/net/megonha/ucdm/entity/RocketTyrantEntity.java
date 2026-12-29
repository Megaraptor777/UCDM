package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Rocket Tyrant, the necromancer sealed for millennia in a rock of blackstone by four mages of enemy clans, so that his
 * power would not lay the continent waste. Touch the rock and the seal breaks. He is the Common Boss, the first step of
 * the cosmic hierarchy of UCDM.
 * <p>
 * His fight always runs in the same order, and everything in it is announced:
 * <ol>
 *   <li>Three blows, struck on the run: right, left and, after holding it back, a stronger one with both hands.</li>
 *   <li>Negative Pulse: he curls up for a moment and lets go a ring that runs along the ground ({@link NegativePulseEntity}).</li>
 *   <li>Hands of the Grave, below half his health: the ground under his prey ({@link GraveHandsEntity}).</li>
 *   <li>Absorption Ray: he gathers it for a moment, then sweeps a black and purple beam slowly after his prey; whoever it
 *   touches is drained, and he heals by part of it. Running aside escapes it.</li>
 *   <li>Necromancy: with none of his dead left he raises a wall of bones before him ({@link BoneRibEntity}) and then four
 *   more of them (see {@link RocketNecromancy}). A blow while he calls them breaks the spell.</li>
 *   <li>Offering, below half his health: for two seconds he draws the soul out of one of his dead, and heals. Kill it
 *   first and he is left spent.</li>
 *   <li>Negative Orb, below half his health: it drifts after his prey, and a blow sends it back ({@link NegativeOrbEntity}).</li>
 *   <li>Rest: he bends over, spent, for three seconds. That is the time to strike.</li>
 * </ol>
 * The Shadow Portal only cuts in when his prey is far or hidden: the pool he will rise from opens behind them a second
 * before he does. Below half his health the order is the same, with quicker blows; below 30% they are
 * quicker still and he rests for less time. Whoever eats in his face is struck at once (see {@link Onslaught}).
 * <p>
 * One of the players he killed comes back at the start of the next fight (see {@link DoppelgangerEntity}). Prey that
 * runs too far from his totem is given up: he goes back to it and heals. He is immune to potions, falls, cacti and his
 * own skills.
 */
public class RocketTyrantEntity extends Monster {
    public final AnimationState deathAnimation = new AnimationState();
    /** On his knees, he is dragged down into a portal of his own. */
    @Override protected void tickDeath() {
        if (!level().isClientSide && BossDeath.ticks(this) == DEATH_POOL) ShadowPortalEntity.open((ServerLevel) level(), position(), BossDeath.TICKS - DEATH_POOL + 8);
        BossDeath.tick(this, BossDeath.Style.ROCKET_TYRANT, deathAnimation);
    }
    public static final int DEATH_POOL = 16;

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(RocketTyrantEntity.class, EntityDataSerializers.INT);
    /** How much of a hurry the move he is in is done in: 0 at first, 1 in the second half of the fight, 2 when he is about to fall. */
    private static final EntityDataAccessor<Integer> HASTY = SynchedEntityData.defineId(RocketTyrantEntity.class, EntityDataSerializers.INT);
    /** From where he stands to the rock he is stepping out of. */
    private static final EntityDataAccessor<Vector3f> ROCK = SynchedEntityData.defineId(RocketTyrantEntity.class, EntityDataSerializers.VECTOR3);
    /** The one of his dead whose soul he is drawing, 0 for none. */
    private static final EntityDataAccessor<Integer> OFFERED = SynchedEntityData.defineId(RocketTyrantEntity.class, EntityDataSerializers.INT);
    public static final int NECROMANCY = 1, RAY = 2, PORTAL = 3, BLOWS = 4, REST = 5, EMERGE = 6, BROKEN = 7, HANDS = 8, WALL = 9, OFFERING = 10, ORB = 11, PULSE = 12, SNATCH = 13;
    /** The order of the fight, always the same; the hands, the offering and the orb join it below half his health. */
    private static final int[] ORDER = {BLOWS, PULSE, HANDS, RAY, WALL, NECROMANCY, OFFERING, ORB, REST};
    /** Ticks of warning before each thing lands (a fifth less in the second half, but never under 0.7 seconds for a skill), and how long each lasts after it. */
    public static final int BLOW_PREP = 9, HEAVY_PREP = 18, BLOW_AFTER = 4, HEAVY_AFTER = 14, SHORTEST = 14;
    /** The blow for whoever eats before him: the tick he leaps, and the one it lands. */
    public static final int SNATCH_GO = Onslaught.ALARM_TICKS, SNATCH_AT = SNATCH_GO + 7;
    /** How near he gets to strike, and how far aside of straight ahead his fists still reach: the quick blows, and the heavy one. */
    private static final double ARMS_LENGTH = 1.4, LANE = 0.7, HEAVY_LANE = 0.95, OPENS = 4;
    public static final int RAY_PREP = 14, RAY_LOCK = 6, RAY_FIRE = 40, RAY_PULSE = 5, RAY_AFTER = 8;
    public static final int NECRO_PREP = 40, NECRO_AFTER = 14;
    public static final int PORTAL_SINK = 8, PORTAL_EXIT = 12, PORTAL_UNDER = 20, PORTAL_JUMP = 28, PORTAL_RISE = 32, PORTAL_CAST = 46;
    public static final int EMERGE_CAST = 40, BROKEN_CAST = 16;
    public static final int PULSE_PREP = 14, PULSE_AFTER = 12, HANDS_PREP = GraveHandsEntity.WARNING, HANDS_AFTER = 18, WALL_PREP = 10, WALL_AFTER = 10;
    public static final int OFFERING_DRAW = 40, OFFERING_AFTER = 10, ORB_PREP = 17, ORB_AFTER = 12;
    /** He breathes this long between two moves, and holds back this long after rising from a portal. */
    static final int BREATH = Onslaught.BREATH, AFTER_PORTAL = 20;
    /** A step he cannot carry out (prey out of reach) is skipped after this long. */
    private static final int STEP_LIMIT = 160;
    static final int PORTAL_COOLDOWN = 160, FLED_AFTER = 100;
    /** How fast the ray follows its prey: so many degrees per tick at most, and never more blocks per tick than this where they are. Running aside is faster. */
    static final float RAY_TURN = 1; static final double RAY_SWEEP = 0.17;
    public static final double TRACKING = 128, RAY_RANGE = 32;
    public static final int MAX_DOPPELGANGERS = 8;

    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private int castTicks, pause = 30, step, stepTicks, portalCooldown, hiddenTicks, fightIdle = 100, strayTicks, snatchCooldown;
    private final Lead lead = new Lead();
    /** The totem (or wherever he first stood): he does not stray far from it. */
    private Vec3 home;
    /** The pool he will rise from. */
    private Vec3 exit;
    private boolean returning, recovering, shadowReady;
    @Nullable private Mob offered;
    @Nullable private NegativeOrbEntity orb;
    /** What the client was drawing before the present move, to blend from it. */
    private int drawnCast, formerCast, formerTicks, sinceChange = 100;
    /** The players he has killed, remembered with what they wore and held. */
    private final List<CompoundTag> fallen = new ArrayList<>();

    public RocketTyrantEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 400; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.42).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, TRACKING).add(Attributes.ENTITY_INTERACTION_RANGE, 1.5).add(Attributes.STEP_HEIGHT, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(HASTY, 0); builder.define(ROCK, new Vector3f()); builder.define(OFFERED, 0); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        // He only walks up to his prey here: his blows are moves of their own, announced like the rest.
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0) { @Override protected void checkAndPerformAttack(LivingEntity target) { } });
    }
    public int cast() { return entityData.get(CAST); }
    public int castTicks() { return castTicks; }
    private int haste() { return entityData.get(HASTY); }
    public Vector3f rock() { return entityData.get(ROCK); }
    public int formerCast() { return formerCast; }
    public int formerTicks() { return formerTicks; }
    public int sinceChange() { return sinceChange; }
    /** A warning of that many ticks, as long as it is in the move he is in. */
    public int prep(int ticks) { return haste() > 0 ? Math.max(Math.min(ticks, SHORTEST), Math.round(ticks * 0.8F)) : ticks; }
    /** And so many ticks of preparing a blow. */
    public int windup(int ticks) { return Math.round(ticks * switch (haste()) { case 0 -> 1; case 1 -> 0.8F; default -> 0.65F; }); }
    /** The tick each of his three blows lands. */
    public int blow(int index) {
        int at = windup(BLOW_PREP);
        if (index > 0) at += BLOW_AFTER + windup(BLOW_PREP);
        if (index > 1) at += BLOW_AFTER + windup(HEAVY_PREP);
        return at;
    }
    /** Whether the second half of the fight has begun. */
    private boolean wounded() { return getHealth() <= getMaxHealth() / 2; }
    /** Whom his skills may touch: his prey and any other player. */
    boolean prey(LivingEntity victim) { return victim != this && (victim == getTarget() || victim instanceof Player) && BossTargeting.validVictim(this, victim); }
    /** Between his hands, held out before his chest. */
    public Vec3 palms() { return position().add(0, 1.3, 0).add(Vec3.directionFromRotation(0, yBodyRot).scale(0.95)); }
    /** The one of his dead whose soul he is drawing. */
    @Nullable public Entity offeredSoul() { int id = entityData.get(OFFERED); return cast() == OFFERING && id != 0 ? level().getEntity(id) : null; }
    public int restTicks() { return Onslaught.rest(skill("rest_seconds"), Onslaught.pressed(this)); }
    /** How deep in his portal he is, 0 to 1. */
    public static float sunk(float t) {
        if (t < PORTAL_SINK || t >= PORTAL_RISE + 12) return 0;
        if (t < PORTAL_UNDER) return (t - PORTAL_SINK) / (PORTAL_UNDER - PORTAL_SINK);
        return t < PORTAL_RISE ? 1 : 1 - (t - PORTAL_RISE) / 12F;
    }
    /** Under the ground, or still coming out of the rock: nothing touches him. */
    public boolean untouchable() { return cast() == EMERGE || cast() == PORTAL && sunk(castTicks) > 0.5F; }
    float skill(String name) { return Config.ROCKET_TYRANT.skill(name); }

    // --- Main loop ---
    @Override public void tick() {
        if (cast() != 0) { getNavigation().stop(); if (cast() != BLOWS && cast() != SNATCH) setDeltaMovement(0, getDeltaMovement().y, 0); }
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) return;
        ServerLevel server = (ServerLevel) level();
        if (home == null) home = position();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.ROCKET_TYRANT.regeneration());
        if (portalCooldown > 0) portalCooldown--;
        if (snatchCooldown > 0) snatchCooldown--;
        if (tickCount % 20 == 0 && !isNoAi() && cast() != EMERGE && !returning) hunt(server);
        LivingEntity target = getTarget();
        if (target != null && !isNoAi() && fled(target)) { giveUp(server); target = null; }
        if (target != null && (!target.isAlive() || !BossTargeting.validVictim(this, target) || distanceTo(target) > TRACKING)) { setTarget(null); target = null; }
        if (target == null) { alone(server); return; }
        recovering = false; lead.watch(target, tickCount);
        if (fightIdle >= 100 && shadowReady && cast() != EMERGE && spawnDoppelgangers(server, target) > 0) shadowReady = false;   // a new fight: one of the fallen comes back
        fightIdle = 0;
        hiddenTicks = hasLineOfSight(target) ? 0 : hiddenTicks + 1;
        if (cast() != 0) { castTicks++; tickCast(server, target); return; }
        if (isNoAi()) return;
        if (snatchCooldown == 0 && pause <= BREATH && Onslaught.feeds(this, target, skill("punish_range"))) { begin(SNATCH); return; }   // nobody eats in his face
        if (pause > 0) { pause--; return; }
        stepTicks++;
        if (portalCooldown == 0 && (distanceTo(target) > skill("portal_distance") || hiddenTicks > 60)) { begin(PORTAL); return; }
        switch (ORDER[step]) {
            case BLOWS -> { if (within(target, OPENS) && hiddenTicks == 0) begin(BLOWS); else if (stepTicks > STEP_LIMIT) next(); }
            case RAY -> { if (hiddenTicks == 0) begin(RAY); else if (stepTicks > STEP_LIMIT) next(); }
            case WALL, NECROMANCY -> { if (minions(server) == 0) begin(ORDER[step]); else next(); }   // only once the last of them has fallen
            case PULSE -> begin(PULSE);
            case HANDS, ORB -> { if (!wounded() || stepTicks > STEP_LIMIT) next(); else if (hiddenTicks == 0) begin(ORDER[step]); }
            case OFFERING -> {   // the risen need a moment to stand up
                if (!wounded() || stepTicks > STEP_LIMIT || minions(server) == 0) { next(); return; }
                offer(server, target);
            }
            default -> begin(REST);
        }
    }
    private void next() { step = (step + 1) % ORDER.length; stepTicks = 0; }
    /** Nobody to fight: he finishes what needs no prey, goes back to his totem and, if they ran from him, heals there. */
    private void alone(ServerLevel server) {
        fightIdle++; strayTicks = 0;
        if (cast() == PORTAL || cast() == REST || cast() == EMERGE || cast() == BROKEN) { castTicks++; tickCast(server, null); return; }
        if (cast() != 0) endCast();
        if (isNoAi()) return;
        if (pause > 0) pause--;
        else if ((recovering || fightIdle > 200) && position().distanceTo(home) > 4 && portalCooldown == 0) { returning = true; begin(PORTAL); return; }
        if (recovering && tickCount % 20 == 0) {
            heal(getMaxHealth() * 0.1F);
            server.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1, getZ(), 6, 0.4, 0.7, 0.4, 0.02);
            if (getHealth() >= getMaxHealth()) recovering = false;
        }
    }
    /** Whether his prey has been too far from the totem for five seconds, or left this world altogether. */
    private boolean fled(LivingEntity target) {
        if (!target.isAlive()) return false;
        if (target.level() != level() || distanceTo(target) > TRACKING) return true;
        strayTicks = target.position().distanceTo(home) > skill("leash") ? strayTicks + 1 : 0;
        return strayTicks >= FLED_AFTER;
    }
    /** They ran: his dead are dismissed, and he goes back to the totem to heal. The next fight starts from the beginning. */
    void giveUp(ServerLevel server) {
        setTarget(null); getPersistentData().remove("UcdmRevealedAggressor");
        for (Mob mob : server.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(TRACKING), mob -> mob.isAlive() && DryoskelRules.serves(mob, this))) RocketNecromancy.vanish(mob, server);
        if (cast() != 0 && cast() != PORTAL) endCast();
        recovering = true; step = 0; stepTicks = 0; strayTicks = 0; fightIdle = 100; portalCooldown = 0; shadowReady = !fallen.isEmpty();
    }
    /** The count starts over as soon as the client learns of a new move, so that no frame is drawn with the old one. */
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!CAST.equals(key) || !level().isClientSide || cast() == drawnCast) return;
        formerCast = drawnCast; formerTicks = castTicks; drawnCast = cast(); castTicks = 0; sinceChange = 0;
    }
    private void clientTick() {
        castTicks++; sinceChange++;   // the client keeps its own count, for the poses
        if (cast() == NECROMANCY && castTicks < prep(NECRO_PREP)) {
            double a = random.nextDouble() * Math.PI * 2, r = 1.4 + random.nextDouble();
            level().addParticle(ParticleTypes.SOUL, getX() + Math.cos(a) * r, getY() + 0.1, getZ() + Math.sin(a) * r, -Math.cos(a) * 0.04, 0.08, -Math.sin(a) * 0.04);
        }
        if (cast() == RAY && castTicks < prep(RAY_PREP)) {   // the dark gathering in his hand
            Vec3 hand = hand(), off = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(1.2);
            level().addParticle(ParticleTypes.REVERSE_PORTAL, hand.x + off.x, hand.y + off.y, hand.z + off.z, -off.x * 0.09, -off.y * 0.09, -off.z * 0.09);
        }
        if (cast() == REST && castTicks % 14 == 4) {
            Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
            for (int i = 0; i < 3; i++) level().addParticle(ParticleTypes.WHITE_SMOKE, getX() + ahead.x * 0.6, getY() + 1.35, getZ() + ahead.z * 0.6, ahead.x * 0.05, -0.02, ahead.z * 0.05);
        }
        if (random.nextInt(5) == 0 && !untouchable()) level().addParticle(ParticleTypes.SMOKE, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0.02, 0);
    }
    /** Players first, those near his totem; whoever provokes him otherwise. */
    private void hunt(ServerLevel server) {
        LivingEntity current = getTarget();
        if (current instanceof Player && current.isAlive()) return;
        Player best = null; double bestDistance = TRACKING * TRACKING, leash = skill("leash");
        for (Player player : server.players()) {
            if (player.level() != server || !BossTargeting.validVictim(this, player) || home != null && player.position().distanceTo(home) > leash) continue;
            double d = distanceToSqr(player);
            if (d < bestDistance && (d < 24 * 24 || hasLineOfSight(player))) { bestDistance = d; best = player; }
        }
        if (best != null) setTarget(best);
    }
    /** How many of the dead he raised still stand (the shadows of players are counted apart). */
    int minions(ServerLevel server) {
        return server.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(64), mob -> mob.isAlive() && !(mob instanceof DoppelgangerEntity) && DryoskelRules.serves(mob, this)).size();
    }
    private boolean within(LivingEntity target, double reach) { return getBoundingBox().inflate(reach, 1, reach).intersects(target.getBoundingBox()); }
    void begin(int ability) {
        if (cast() == OFFERING) free();
        entityData.set(HASTY, Onslaught.pressed(this) ? 2 : wounded() ? 1 : 0);
        entityData.set(CAST, ability); castTicks = 0; exit = null;
        getNavigation().stop();
        switch (ability) {
            case NECROMANCY -> playSound(SoundEvents.EVOKER_CAST_SPELL, 3, 0.5F);
            case RAY -> playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2.5F, 0.5F);
            case PORTAL -> { portalCooldown = PORTAL_COOLDOWN; playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.4F); }
            case REST -> playSound(SoundEvents.HUSK_AMBIENT, 1.5F, 0.5F);
            case PULSE -> playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 2.5F, 0.5F);
            case HANDS -> playSound(SoundEvents.EVOKER_CAST_SPELL, 3, 0.4F);
            case WALL -> playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 2, 0.45F);
            case OFFERING -> playSound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.45F);
            case ORB -> playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 2.5F, 0.7F);
            case SNATCH -> { snatchCooldown = Onslaught.SNATCH_EVERY; if (level() instanceof ServerLevel server) Onslaught.alarm(server, this); playSound(SoundEvents.HUSK_HURT, 2.5F, 0.45F); }
            case BROKEN -> { playSound(SoundEvents.EVOKER_HURT, 2.5F, 0.45F); playSound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.5F); }
            default -> { }
        }
    }
    void endCast() {
        int ended = cast();
        if (ended == RAY) EnergyBeams.stopSound(this);
        if (ended == OFFERING) free();
        entityData.set(CAST, 0); castTicks = 0; pause = ended == PORTAL ? AFTER_PORTAL : BREATH;
        if (ended == PORTAL) { returning = false; hiddenTicks = 0; }
        else if (ended == BROKEN) { step = ORDER.length - 1; stepTicks = 0; pause = 0; }   // a broken spell leaves him spent at once
        else if (ended == ORDER[step]) next();
        setXRot(0);
    }
    private void tickCast(ServerLevel server, @Nullable LivingEntity target) {
        switch (cast()) {
            case BLOWS -> tickBlows(server, target);
            case SNATCH -> {
                if (castTicks <= SNATCH_AT) lunge(target, SNATCH_AT - castTicks, false, castTicks < SNATCH_GO ? 0 : Onslaught.SNATCH); else setDeltaMovement(0, getDeltaMovement().y, 0);
                if (castTicks == SNATCH_AT) strike(server, 2);
                if (castTicks >= SNATCH_AT + HEAVY_AFTER) endCast();
            }
            case RAY -> tickRay(server, target);
            case NECROMANCY -> {
                turn(target.getBoundingBox().getCenter(), getEyePosition(), 6);
                int raise = prep(NECRO_PREP);
                if (castTicks < raise && castTicks % 4 == 0) server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.1, getZ(), 5, 1.2, 0.05, 1.2, 0.01);
                if (castTicks == raise) RocketNecromancy.raise(this, server, target);
                if (castTicks >= raise + NECRO_AFTER) endCast();
            }
            case PORTAL -> tickPortal(server, target);
            case PULSE -> {
                int release = prep(PULSE_PREP);
                if (castTicks < release - 4) turn(target.getBoundingBox().getCenter(), getEyePosition(), 6);
                if (castTicks == release) {
                    server.addFreshEntity(RocketSpellEntity.cast(BossUpdate.NEGATIVE_PULSE.get(), this, position(), 0, NegativePulseEntity.RUN + NegativePulseEntity.FADE));
                    playSound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 3, 0.5F); playSound(SoundEvents.WITHER_SHOOT, 1.2F, 0.4F);
                }
                if (castTicks >= release + PULSE_AFTER) endCast();
            }
            case HANDS -> tickHands(server, target);
            case WALL -> {
                if (castTicks < WALL_PREP - 2) turn(target.getBoundingBox().getCenter(), getEyePosition(), 25);
                if (castTicks == WALL_PREP && BoneRibEntity.raise(this, server, getYRot()) > 0) { playSound(SoundEvents.BONE_BLOCK_PLACE, 3, 0.5F); playSound(SoundEvents.SKELETON_AMBIENT, 2, 0.5F); }
                if (castTicks >= WALL_PREP + WALL_AFTER) endCast();
            }
            case OFFERING -> tickOffering(server);
            case ORB -> {
                turn(target.getBoundingBox().getCenter(), getEyePosition(), 10);
                if (castTicks == 2) {
                    orb = RocketSpellEntity.cast(BossUpdate.NEGATIVE_ORB.get(), this, palms().subtract(0, 0.4, 0), 0, ORB_PREP + 20);
                    if (orb != null) server.addFreshEntity(orb);
                }
                if (castTicks == ORB_PREP && orb != null && orb.isAlive()) { orb.release(target, lead.in(target, 20)); orb = null; playSound(SoundEvents.WITHER_SHOOT, 1.5F, 0.5F); }
                if (castTicks >= ORB_PREP + ORB_AFTER) endCast();
            }
            case REST -> { if (castTicks >= restTicks()) endCast(); }
            case BROKEN -> { if (castTicks >= BROKEN_CAST) endCast(); }
            case EMERGE -> tickEmerge(server);
            default -> endCast();
        }
    }
    /** Turns body and head towards that point, as seen from there, by no more than so many degrees. */
    private void turn(Vec3 point, Vec3 from, float most) {
        Vec3 d = point.subtract(from);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90, pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        yaw = Mth.approachDegrees(getYRot(), yaw, most);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw); setXRot(Mth.clamp(Mth.approachDegrees(getXRot(), pitch, most), -80, 80));
    }

    // --- Mãos da Cova ---
    /** They come out where his prey stood when he began, on the ground under its feet. */
    private void tickHands(ServerLevel server, LivingEntity target) {
        turn(target.getBoundingBox().getCenter(), getEyePosition(), 8);
        if (castTicks == 1) {
            Vec3 feet = target.position();
            var floor = server.clip(new ClipContext(feet.add(0, 0.5, 0), feet.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (floor.getType() != net.minecraft.world.phys.HitResult.Type.MISS)
                server.addFreshEntity(RocketSpellEntity.cast(BossUpdate.GRAVE_HANDS.get(), this, floor.getLocation(), random.nextFloat() * 360,
                        GraveHandsEntity.WARNING + Math.round(skill("grave_hands_hold") * 20) + GraveHandsEntity.SINK));
        }
        if (castTicks >= HANDS_PREP + HANDS_AFTER) endCast();
    }

    // --- Oferenda ---
    /** The standing one of his dead that is nearest to his prey, for them to have a chance to stop him. */
    @Nullable private Mob soul(ServerLevel server, LivingEntity target) {
        return server.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(64), mob -> mob.isAlive() && !(mob instanceof DoppelgangerEntity) && DryoskelRules.serves(mob, this) && RocketNecromancy.rising(mob) == 0)
                .stream().min(java.util.Comparator.comparingDouble(mob -> mob.distanceToSqr(target))).orElse(null);
    }
    /** Begins to draw the soul of the one nearest to that prey, if any of his dead stands. */
    void offer(ServerLevel server, LivingEntity target) {
        Mob one = soul(server, target);
        if (one == null) return;
        if (cast() == OFFERING) free();
        begin(OFFERING); offered = one; one.setNoAi(true); entityData.set(OFFERED, one.getId());
    }
    private void free() {
        if (offered != null && offered.isAlive()) offered.setNoAi(false);
        offered = null; entityData.set(OFFERED, 0);
    }
    /** For two seconds the soul leaves that body for his hand. Whoever kills it before that leaves him with nothing. */
    private void tickOffering(ServerLevel server) {
        if (castTicks <= OFFERING_DRAW) {
            if (offered == null || !offered.isAlive()) { begin(BROKEN); return; }
            Vec3 soul = offered.getBoundingBox().getCenter(), way = palms().subtract(soul);
            turn(soul, getEyePosition(), 15);
            if (castTicks % 2 == 0) server.sendParticles(ParticleTypes.SOUL, soul.x, soul.y, soul.z, 0, way.x, way.y, way.z, 0.045);
            if (castTicks == OFFERING_DRAW) {
                RocketNecromancy.vanish(offered, server); offered = null; entityData.set(OFFERED, 0);
                heal(skill("offering_heal"));
                server.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.2, getZ(), 16, 0.4, 0.6, 0.4, 0.04);
                playSound(SoundEvents.EVOKER_CAST_SPELL, 2, 0.45F);
            }
        }
        if (castTicks >= OFFERING_DRAW + OFFERING_AFTER) endCast();
    }

    // --- Saída da rocha ---
    /** Freed: he pushes his way out of that rock and stands before whoever broke the seal, without striking yet. */
    public void emerge(Vec3 rock) {
        home = position();
        Vec3 off = rock.subtract(position());
        entityData.set(ROCK, new Vector3f((float) off.x, (float) off.y, (float) off.z));
        begin(EMERGE);
    }
    private void tickEmerge(ServerLevel server) {
        Vector3f off = rock();
        if (castTicks <= 24 && castTicks % 3 == 0) {
            server.sendParticles(ParticleTypes.SQUID_INK, getX() + off.x, getY() + off.y + 0.6, getZ() + off.z, 8, 0.4, 0.5, 0.4, 0.04);
            server.sendParticles(ParticleTypes.SOUL, getX() + off.x, getY() + off.y + 0.6, getZ() + off.z, 3, 0.4, 0.5, 0.4, 0.05);
        }
        if (castTicks == 28) playSound(SoundEvents.EVOKER_AMBIENT, 3, 0.45F);
        if (castTicks >= EMERGE_CAST) { endCast(); pause = AFTER_PORTAL; }
    }

    // --- Os três golpes ---
    private void tickBlows(ServerLevel server, LivingEntity target) {
        for (int i = 0; i < 3; i++) {
            int lands = blow(i);
            if (castTicks > lands) continue;
            lunge(target, lands - castTicks, i == 2, i > 0 && castTicks <= blow(i - 1) + BLOW_AFTER ? 0 : Onslaught.STRIDE);
            if (castTicks == lands) strike(server, i);
            return;
        }
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (castTicks >= blow(2) + HEAVY_AFTER) endCast();
    }
    /** He runs into his blows, and turns after his prey less and less until, for the last moment, he does not any more. */
    private void lunge(LivingEntity target, int left, boolean heavy, double speed) {
        float turn = Onslaught.turn(left, heavy); if (turn > 0) turn(target.getBoundingBox().getCenter(), getEyePosition(), turn);
        Vec3 step = left <= 0 || speed == 0 || isNoAi() ? Vec3.ZERO : Onslaught.advance(this, target, ARMS_LENGTH + target.getBbWidth() / 2, speed);
        setDeltaMovement(step.x, getDeltaMovement().y, step.z);
    }
    /** One blow lands on whoever stands before him; the third one is the heavy one. Returns how many it struck. */
    int strike(ServerLevel server, int index) {
        boolean heavy = index == 2;
        float damage = heavy ? skill("heavy_blow") : (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        double reach = getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) + 0.3;
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        int struck = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 0.8, reach),
                victim -> prey(victim) && hasLineOfSight(victim))) {
            if (!Onslaught.before(this, victim, reach + getBbWidth() / 2, heavy ? HEAVY_LANE : LANE)) continue;
            if (!victim.hurt(damageSources().mobAttack(this), damage)) continue;
            victim.knockback(heavy ? 0.9 : 0.35, -ahead.x, -ahead.z); struck++;
        }
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, heavy ? 0.5F : 0.7F);
        if (heavy) {
            Vec3 at = position().add(ahead.scale(1.3));
            playSound(SoundEvents.PLAYER_ATTACK_STRONG, 2, 0.5F);
            server.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.2, at.z, 14, 0.5, 0.1, 0.5, 0.05);
            server.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.4, at.z, 5, 0.4, 0.2, 0.4, 0.03);
        }
        return struck;
    }

    // --- Raio da Absorção ---
    /** Where the beam leaves his raised right hand. */
    public Vec3 hand() {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), right = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(0, 1.4, 0).add(ahead.scale(0.55)).add(right.scale(0.35));
    }
    /** He gathers it for a second, aims, and then only follows his prey as slowly as RAY_TURN lets him. */
    private void tickRay(ServerLevel server, LivingEntity target) {
        int fire = prep(RAY_PREP), t = castTicks - fire;
        Vec3 centre = target.getBoundingBox().getCenter();
        if (t < -RAY_LOCK) turn(centre, hand(), 20);
        else if (t >= 0 && t <= RAY_FIRE) {
            if (t == 0) EnergyBeams.startSound(this, 0.6F);
            turn(centre, hand(), (float) Math.min(RAY_TURN, Math.toDegrees(RAY_SWEEP / Math.max(1, centre.distanceTo(hand())))));
            ray(server, t % RAY_PULSE == 0);
        }
        if (t == RAY_FIRE + 1) EnergyBeams.stopSound(this);
        if (t >= RAY_FIRE + RAY_AFTER) endCast();
    }
    /**
     * One tick of the Absorption Ray, straight ahead from his hand up to the first wall. On its pulses it hurts whoever it
     * crosses, through invulnerability, and heals him by part of what it took. Returns the health drained.
     */
    float ray(ServerLevel server, boolean pulse) {
        Vec3 from = hand(), to = from.add(Vec3.directionFromRotation(getXRot(), getYRot()).scale(RAY_RANGE));
        to = server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 96,
                new ElectroniteArcPayload(getId(), ElectroniteArcPayload.ABSORB_BEAM, ElectroniteArcPayload.ROCKET_HAND, -1, from, to, 3));
        if (!pulse) return 0;
        float drained = 0;
        final Vec3 end = to;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1), this::prey)) {
            AABB body = victim.getBoundingBox().inflate(0.2);
            if (!body.contains(from) && body.clip(from, end).isEmpty()) continue;
            float before = victim.getHealth();
            EnergyBeams.hit(this, victim, from, skill("absorption_ray"), 0);
            drained += Math.max(0, before - victim.getHealth());
            Vec3 at = victim.getBoundingBox().getCenter(), back = from.subtract(at).normalize().scale(0.4);   // their life flowing back along the beam
            server.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 0, back.x, back.y, back.z, 1);
            server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0);
        }
        if (drained > 0) heal(drained * skill("absorption_heal_percent") / 100);
        return drained;
    }

    // --- Portal de Sombra ---
    /**
     * He sinks into a portal at his feet. Another opens behind his prey (or at his totem, when he goes back), and he rises
     * from it a second later, where it opened: whoever sees it has time to turn round or to walk away.
     */
    private void tickPortal(ServerLevel server, @Nullable LivingEntity target) {
        if (castTicks == 1) ShadowPortalEntity.open(server, position(), PORTAL_JUMP + 4);
        if (castTicks == PORTAL_EXIT) {
            exit = position();
            if (returning || target == null) { if (home != null && (returning || recovering)) exit = home; }
            else {
                Vec3 behind = target.getLookAngle().multiply(1, 0, 1);
                behind = behind.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : behind.normalize();
                Vec3 landing = BossMovement.nearbyLanding(server, this, target.position().subtract(behind.scale(3)));
                if (landing == null) landing = BossMovement.nearbyLanding(server, this, target.position());
                if (landing != null) exit = landing;
            }
            ShadowPortalEntity.open(server, exit, PORTAL_CAST - PORTAL_EXIT + 4);
            server.playSound(null, exit.x, exit.y, exit.z, SoundEvents.ENDERMAN_TELEPORT, getSoundSource(), 1.5F, 0.4F);
        }
        if (exit != null && castTicks > PORTAL_EXIT && castTicks < PORTAL_RISE) {
            if (castTicks % 3 == 0) server.sendParticles(ParticleTypes.SQUID_INK, exit.x, exit.y + 0.1, exit.z, 1, 0.6, 0.05, 0.6, 0.02);
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, exit.x, exit.y + 0.6, exit.z, 6, 0.3, 0.5, 0.3, 0.05);
        }
        if (castTicks == PORTAL_JUMP && exit != null) teleportTo(exit.x, exit.y, exit.z);   // while he is out of sight
        if (castTicks > PORTAL_JUMP && target != null) turn(target.getBoundingBox().getCenter(), getEyePosition(), castTicks < PORTAL_RISE ? 180 : 10);
        if (castTicks == PORTAL_RISE) playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.6F);
        if (castTicks >= PORTAL_CAST) endCast();
    }

    // --- Doppelganger ---
    /** Remembers a player he killed: their name, their face and what they wore and held when they fell. */
    public void remember(ServerPlayer player) {
        if (!(level() instanceof ServerLevel server)) return;
        CompoundTag record = new CompoundTag();
        record.putUUID("Id", player.getUUID());
        record.putString("Name", player.getGameProfile().getName());
        ListTag items = new ListTag();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) continue;
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            CompoundTag item = new CompoundTag();
            item.putString("Slot", slot.getName());
            item.put("Item", stack.copy().save(server.registryAccess()));
            items.add(item);
        }
        record.put("Items", items);
        fallen.removeIf(tag -> tag.getUUID("Id").equals(player.getUUID()));
        fallen.add(record);
        while (fallen.size() > MAX_DOPPELGANGERS) fallen.remove(0);
        shadowReady = true;
        playSound(SoundEvents.SOUL_ESCAPE.value(), 2, 0.4F);
        server.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1, player.getZ(), 30, 0.4, 0.6, 0.4, 0.05);
    }
    public int remembered() { return fallen.size(); }
    /**
     * At the start of a fight, one of those he killed comes back at his side as a dark copy: that of the player he is
     * fighting or, failing that, the last one he killed who is not around. Only one, once per fight.
     */
    int spawnDoppelgangers(ServerLevel server, LivingEntity target) {
        if (!server.getEntitiesOfClass(DoppelgangerEntity.class, getBoundingBox().inflate(TRACKING), copy -> copy.isAlive() && DryoskelRules.serves(copy, this)).isEmpty()) return 0;
        List<CompoundTag> order = new ArrayList<>(fallen); java.util.Collections.reverse(order);
        order.sort(java.util.Comparator.comparing(record -> !record.getUUID("Id").equals(target.getUUID())));   // their own shadow first
        for (CompoundTag record : order) {
            UUID id = record.getUUID("Id");
            Player original = server.getPlayerByUUID(id);
            boolean theirFight = target.getUUID().equals(id), absent = original == null || original.distanceToSqr(this) > TRACKING * TRACKING;
            if (!theirFight && !absent) continue;
            var copy = BossUpdate.DOPPELGANGER.get().create(server);
            if (copy == null) continue;
            double angle = random.nextDouble() * Math.PI * 2;
            Vec3 around = position().add(Math.cos(angle) * 2.5, 0, Math.sin(angle) * 2.5);
            Vec3 spot = BossMovement.nearbyLanding(server, copy, around);
            if (spot == null) spot = position();
            copy.moveTo(spot.x, spot.y, spot.z, getYRot(), 0);
            copy.setup(record, server.registryAccess());
            copy.getPersistentData().putUUID(DryoskelRules.MASTER, getUUID());
            copy.forceAddEffect(new MobEffectInstance(BossUpdate.NECROMANCY, MobEffectInstance.INFINITE_DURATION, 0, false, false), this);
            copy.setTarget(target); RocketNecromancy.rise(copy, server);
            server.addFreshEntity(copy);
            playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 3, 0.4F);
            return 1;
        }
        return 0;
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        if (attacker == this || direct instanceof ShadowPortalEntity || untouchable()) return false;
        if (Config.ROCKET_TYRANT.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        boolean hit = super.hurt(source, damage);
        if (hit) BossTargeting.revealAggressor(this, source);
        if (hit && isAlive() && !level().isClientSide && attacker instanceof LivingEntity && cast() == NECROMANCY && castTicks < prep(NECRO_PREP)) begin(BROKEN);   // the dead go back to sleep
        return hit;
    }
    @Override public boolean isPickable() { return super.isPickable() && !untouchable(); }
    @Override public boolean isPushable() { return super.isPushable() && !untouchable(); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.ROCKET_TYRANT.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.ROCKET_TYRANT.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    /** An evoker's voice, much deeper. */
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.EVOKER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.EVOKER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.EVOKER_DEATH; }
    @Override public float getVoicePitch() { return 0.55F + random.nextFloat() * 0.05F; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "rocket_tyrant"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { bossBar.removeAllPlayers(); super.remove(reason); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putInt("Step", step); tag.putBoolean("ShadowReady", shadowReady); tag.putBoolean("Recovering", recovering);
        if (home != null) { tag.putDouble("HomeX", home.x); tag.putDouble("HomeY", home.y); tag.putDouble("HomeZ", home.z); }
        ListTag list = new ListTag(); list.addAll(fallen); tag.put("Fallen", list);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        step = Mth.clamp(tag.getInt("Step"), 0, ORDER.length - 1); recovering = tag.getBoolean("Recovering");
        if (tag.contains("HomeX")) home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        fallen.clear();
        for (Tag record : tag.getList("Fallen", Tag.TAG_COMPOUND)) fallen.add((CompoundTag) record);
        shadowReady = tag.contains("ShadowReady") ? tag.getBoolean("ShadowReady") : !fallen.isEmpty();
    }
}
