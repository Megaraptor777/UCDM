package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.SlashVisualPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Scathrax, the Demon of Black Blood (Pentagon Demon): a beaked, antlered vampire whose wings hang closed like a cape. He claws,
 * pecks and beats whoever is at his back with his wings, and his black blood answers his will: spikes out of floors, walls and
 * ceilings, twin jets from his palms, pools he dives into and climbs out of, cuts, spears raised between his antlers (or fused into
 * a great one) that he pulls back through his prey, tentacles, a rain that defiles whoever it wets. He drinks his victims' pools or
 * raises them as dark red husks, drinks the living, shuts himself in his wings and gives back what he was dealt. While he works his
 * ribs open: a blow to the heart hurts twice, and enough of them break him off. Against whoever is stronger he fights from afar
 * ({@link ScathraxTactics}). Every blow happens where and when the model shows it (Recursos/scathrax, {@link ModelPaths}).
 */
public class ScathraxEntity extends Monster implements BloodCaster {
    /** Death: he falls on his back and sinks while the blood pours out (see BossDeath). */
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.SCATHRAX, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.SCATHRAX_DEATH.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(ScathraxEntity.class, EntityDataSerializers.INT), ATTACK = SynchedEntityData.defineId(ScathraxEntity.class, EntityDataSerializers.INT),
            DODGE = SynchedEntityData.defineId(ScathraxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FRENZIED = SynchedEntityData.defineId(ScathraxEntity.class, EntityDataSerializers.BOOLEAN), RAINING = SynchedEntityData.defineId(ScathraxEntity.class, EntityDataSerializers.BOOLEAN);
    /** The height of the pool he is going through: nothing of him is drawn past it. */
    private static final EntityDataAccessor<Float> MOUTH = SynchedEntityData.defineId(ScathraxEntity.class, EntityDataSerializers.FLOAT);

    // --- Skills ---
    public static final int SPIKES = 1, JET = 2, PORTAL = 3, SLASH = 4, SPEARS = 5, TENTACLES = 6, GREAT = 7, RECALL = 8, GLIDE = 9, RAIN = 10, RAISE = 11, DRAIN = 12, COCOON = 13, BURST = 14, FRENZY = 15,
            STAGGER = 16, ARRIVE = 17, PORTAL_OUT = 18, PORTAL_DIVE = 19, ABILITY_COUNT = 20;
    private static final String[] ANIMATION = {null, "skill_spikes", "skill_jet", "portal_in", "skill_slash", "skill_spears", "skill_tentacles", "skill_great", "skill_recall", "skill_glide", "skill_rain", "skill_raise", "skill_drain",
            "skill_cocoon", "skill_burst", "skill_frenzy", "stagger", "arrive", "portal_out", "portal_dive"};
    private static final int[] LENGTH = {0, 40, 70, 24, 36, 60, 40, 70, 22, 50, 44, 24, 94, 60, 24, 36, 50, 92, 24, 30};
    static final int BOND_TICKS = 200, PORTAL_SINK = 14, PORTAL_RISE = 14, EMERGE_TICKS = 60;
    static final int SPIKES_AT = 15, SPIKE_WARNING = 10, JET_START = 15, JET_END = 65, SPEARS_BORN = 5, SPEARS_THROW = 30, MERGE_START = 30, MERGE_END = 42, GREAT_THROW = 56, RECALL_AT = 9, TENTACLES_AT = 12,
            GLIDE_START = 12, GLIDE_END = 36, RAIN_AT = 20, RAIN_TICKS = 240, RAISE_AT = 14, DRAIN_GRAB = 10, DRAIN_START = 20, DRAIN_END = 84, COCOON_SHUT = 9, BURST_AT = 4, FRENZY_AT = 16;
    static final int[] SLASHES_AT = {8, 16, 26};
    static final double RAIN_RADIUS = 32, SCENT_RANGE = 48;
    static final int MAX_HUSKS = 4, RESERVED_TICKS = 100;
    public static final int HOP_BACK = 1, STEP_LEFT = 2, STEP_RIGHT = 3;
    private static final String[] DODGES = {null, "hop_back", "step_left", "step_right"};
    private static final int[] DODGE_LENGTH = {0, 14, 12, 12};
    private static final ModelPaths PATHS = new ModelPaths("scathrax");
    static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.06F), 1.8F);
    private static final ResourceLocation THIRST = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "scathrax_frenzy");

    // --- Physical attacks ---
    public static final int CLAW = 1, CLAWS = 2, PECK = 3, WINGS = 4;
    private static final int[] ATTACK_LENGTH = {0, 17, 22, 18, 20};
    static final int[] ATTACK_HIT = {0, 8, 11, 9, 9};
    /** How far from the middle of his body his claws, his beak and his wings reach. */
    public static final double CLAW_REACH = 4.5, PECK_REACH = 4, WING_REACH = 4.6;
    private final Set<Entity> struck = new HashSet<>();
    private int attackTicks, attackCooldown, wingCooldown;

    private final BodyPart head = new BodyPart(this, 1.5F, 1.7F);
    private final BodyPart[] parts = {head};
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    final ScathraxTactics tactics = new ScathraxTactics(this);
    private final int[] cooldowns = new int[ABILITY_COUNT];
    int globalCooldown = 40;
    private int castTicks, lastHurtSound = -100, dodgeTicks, dodgeCooldown, spearCount, rainTicks, rainCooldown, emergeTicks, lastLanded, lastFrenzyHeal = -100;
    private long nextBreak;
    private Vec3 dodgeVelocity = Vec3.ZERO;
    private final List<UUID> spears = new ArrayList<>(), stuck = new ArrayList<>();
    private UUID greatSpear, portalTarget, held;
    private final Vec3[] jetAim = new Vec3[2];
    private Vec3 portalStart, portalExit, emergeSurface, glideWay;
    private boolean portalAerial, cautious;
    private int cautiousUntil;
    /** What each foe has dealt him: since his ribs opened, since he seized his prey, lately, and into the cocoon. */
    private float heartDamage, drainDamage, pressure;
    private final Map<UUID, Absorbed> absorbed = new HashMap<>();
    private static final class Absorbed { float damage; int last; }

    public ScathraxEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setPersistenceRequired(); xpReward = 900; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after his own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1100).add(Attributes.ATTACK_DAMAGE, 85)
                .add(Attributes.ARMOR, 10).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 1.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(ATTACK, 0); builder.define(DODGE, 0); builder.define(FRENZIED, false); builder.define(RAINING, false); builder.define(MOUTH, 0F);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> free() && !cautious) {
            @Override protected void checkAndPerformAttack(LivingEntity target) {
                // goals are only weighed every other tick, so this one may still be running a tick into an attack or a skill
                if (flatDistance(target) < 2.6 + target.getBbWidth() / 2 && beside(target) && ahead(target) > 0.6) { getNavigation().stop(); turnTo(target, 12); }
                strikeNow(target);
            }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int attack() { return Math.abs(entityData.get(ATTACK)); }
    /** 1 when the attack goes as animated (the right claw), -1 mirrored. */
    public int side() { return entityData.get(ATTACK) < 0 ? -1 : 1; }
    public int dodgeKind() { return entityData.get(DODGE); }
    public boolean frenzied() { return entityData.get(FRENZIED); }
    public boolean raining() { return entityData.get(RAINING); }
    public float mouth() { return entityData.get(MOUTH); }
    /** Nothing keeps him from walking or striking. */
    boolean free() { return cast() == 0 && attack() == 0 && dodgeKind() == 0; }
    public int castTicks() { return level().isClientSide ? cast() == 0 ? 0 : tickCount - castStarted : castTicks; }
    static float skill(String name) { return Config.SCATHRAX.skill(name); }
    static boolean passive(String name) { return Config.SCATHRAX.passive(name); }

    // --- Where the model is ---
    /** The animation that moves the whole body, or null when none does: the name the renderer plays it by. */
    @Nullable public String acting() {
        if (dodgeKind() != 0) return DODGES[dodgeKind()];
        return switch (attack()) { case CLAW -> side() > 0 ? "attack_claw" : "attack_claw_m"; case CLAWS -> "attack_claws"; case PECK -> "attack_peck"; case WINGS -> "attack_wings"; default -> ANIMATION[cast()]; };
    }
    /** How far into the animation from {@link #acting()} he is, in ticks. */
    public int actingTicks() {
        if (dodgeKind() != 0) return level().isClientSide ? tickCount - dodgeStarted : DODGE_LENGTH[dodgeKind()] - dodgeTicks;
        return attack() != 0 ? level().isClientSide ? tickCount - attackStarted : attackTicks : castTicks();
    }
    private Vec3 onModel(String point) {
        String animation = acting();
        return animation != null ? PATHS.at(animation, point, actingTicks()) : PATHS.at("idle", point, tickCount);
    }
    Vec3 onWorld(String point) { Vec3 at = onModel(point); return local(at.x, at.y, at.z); }
    /** A point {@code right}, {@code up} and {@code forward} blocks from his feet, as his body is turned. */
    Vec3 local(double right, double up, double forward) { return position().add(BodyPart.offset(yBodyRot, right, up, forward)); }
    Vec3 palm(boolean right) { return onWorld(right ? "palma_d" : "palma_e"); }
    Vec3 chest() { return onWorld("coracao"); }
    /** Where a spear waits between his antlers ({@code slot} from -1, his left, to 1) and where its point looks: a fan like a crown of thorns. */
    Vec3 antlers(double slot) { Vec3 at = onModel("galhada"); return local(at.x + slot * 1.05, at.y + 0.95 - Math.abs(slot) * 0.3 + Math.sin(tickCount * 0.2 + slot * 3) * 0.06, at.z); }
    Vec3 thorn(double slot) { return BodyPart.offset(yBodyRot, slot * 0.45, 1, -0.12); }
    @Override public void aiStep() {
        super.aiStep();
        Vec3 at = onModel("cabeca"); head.place(at.x, at.y - 0.75, at.z);
    }

    // --- Summoning ---
    /** He starts under the pool, wrapped in his wings, climbs out of it over three seconds and opens them, already hunting whoever called him. */
    public void beginEmergence(LivingEntity victim) {
        emergeSurface = position(); emergeTicks = EMERGE_TICKS;
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO); mouth(emergeSurface.y);
        setPos(emergeSurface.add(0, -DEPTH, 0));
        entityData.set(CAST, ARRIVE); castTicks = 0;
        getPersistentData().putUUID("UcdmRevealedAggressor", victim.getUUID()); setTarget(victim);
    }
    /** How far down he has to be for the pool to cover his antlers. */
    private static final double DEPTH = 7.8;
    private void tickEmergence(ServerLevel server) {
        castTicks++; getNavigation().stop(); setDeltaMovement(Vec3.ZERO);
        setPos(emergeSurface.add(0, -DEPTH * --emergeTicks / EMERGE_TICKS, 0)); hurtMarked = true;
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, emergeSurface.x, emergeSurface.y + 0.3, emergeSurface.z, 25, 2.4, 0.3, 2.4, 0.05);
        server.sendParticles(BLOOD, emergeSurface.x, emergeSurface.y + 0.5, emergeSurface.z, 8, 2, 0.5, 2, 0);
        if (emergeTicks % 12 == 0) playSound(UCDM.SCATHRAX_PORTAL.get(), 4, 0.6F + random.nextFloat() * 0.2F);
        if (emergeTicks == 0) { setPos(emergeSurface); emergeSurface = null; noPhysics = false; setNoGravity(false); globalCooldown = 20; }
    }
    public boolean isEmerging() { return emergeTicks > 0; }

    // --- Physical attacks ---
    double flatDistance(Entity entity) { return Math.hypot(entity.getX() - getX(), entity.getZ() - getZ()); }
    /** Neither over his head nor under his feet. */
    boolean beside(Entity entity) { return entity.getY() < getY() + 5.5 && entity.getY() + entity.getBbHeight() > getY() - 1.5; }
    double ahead(Entity entity) {
        Vec3 to = entity.position().subtract(position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1e-4 ? 1 : BodyPart.offset(yBodyRot, 0, 0, 1).dot(to.normalize());
    }
    private double toTheRight(Entity entity) { return BodyPart.offset(yBodyRot, 1, 0, 0).dot(entity.position().subtract(position())); }
    void turnTo(Entity target, float step) {
        float yaw = (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90;
        setYRot(Mth.approachDegrees(yBodyRot, yaw, step)); yBodyRot = getYRot(); setYHeadRot(getYRot());
    }
    private List<LivingEntity> victims(double range, Predicate<LivingEntity> test) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range, 1, range), e -> BossTargeting.validVictim(this, e) && beside(e) && test.test(e));
    }
    /** Whoever stands up to that far ahead of him, no further to the side than {@code half}. */
    private List<LivingEntity> lane(double far, double half) {
        return victims(far, e -> { double w = e.getBbWidth() / 2, d = ahead(e) * flatDistance(e); return d >= -0.4 && d <= far + w && Math.abs(toTheRight(e)) <= half + w; });
    }
    boolean withinReach(LivingEntity target) { return beside(target) && flatDistance(target) <= CLAW_REACH - 0.4 + target.getBbWidth() / 2; }
    boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 2, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    /** Which attack suits where the target stands, or 0 when none reaches it. */
    private int chooseAttack(LivingEntity target) {
        if (!beside(target)) return 0;
        double half = target.getBbWidth() / 2, distance = flatDistance(target), ahead = ahead(target);
        if (ahead < 0.05 && wingCooldown == 0 && distance <= WING_REACH - 0.6 + half) return WINGS;
        if (ahead < 0.7 || distance > CLAW_REACH - 0.4 + half) return 0;
        int roll = random.nextInt(8);
        return roll < 2 && distance <= PECK_REACH - 0.4 + half ? PECK : roll < 4 ? CLAWS : CLAW;
    }
    /** Strikes with whatever reaches the target, or turns to it when it is near enough; true if a blow began. */
    boolean strikeNow(LivingEntity target) {
        if (!free() || attackCooldown > 0 || !BossTargeting.validVictim(this, target) || !withinReach(target) || !clearAttackPath(target)) return false;
        int kind = chooseAttack(target);
        if (kind == 0) { turnTo(target, 14); return false; }
        startAttack(kind, target); return true;
    }
    /** Begins a physical attack; one claw alone is the one on the side his target (if any) is. */
    void startAttack(int kind, @Nullable LivingEntity target) {
        attackTicks = 0; struck.clear(); getNavigation().stop();
        entityData.set(ATTACK, kind == CLAW && (target == null ? random.nextBoolean() : toTheRight(target) < 0 || Math.abs(toTheRight(target)) < 0.6 && random.nextBoolean()) ? -kind : kind);
        playSound(SoundEvents.PHANTOM_FLAP, 1.6F, 0.6F);
    }
    private void tickAttack(ServerLevel server) {
        int kind = attack(), hit = ATTACK_HIT[kind], t = ++attackTicks;
        LivingEntity target = getTarget();
        if (kind != WINGS && target != null && t < hit - 1) turnTo(target, 12);
        if (t == hit) switch (kind) {
            case CLAW -> {
                for (LivingEntity victim : lane(CLAW_REACH, 1.9)) wound(victim, 1, BodyPart.offset(yBodyRot, -0.3 * side(), 0, 0.15), 0.1);
                rip(server, side() > 0 ? "garra_d" : "garra_e");
            }
            case CLAWS -> {
                for (LivingEntity victim : lane(CLAW_REACH, 2.3)) wound(victim, 1.25F, BodyPart.offset(yBodyRot, 0, 0, 0.7), 0.25);
                rip(server, "garra_d"); rip(server, "garra_e");
            }
            case PECK -> {
                for (LivingEntity victim : lane(PECK_REACH, 1.1)) wound(victim, 1.15F, Vec3.ZERO, 0);
                Vec3 beak = onWorld("bico");
                server.sendParticles(ParticleTypes.CRIT, beak.x, beak.y, beak.z, 14, 0.25, 0.25, 0.25, 0.3); server.sendParticles(BLOOD, beak.x, beak.y, beak.z, 8, 0.2, 0.2, 0.2, 0);
                playSound(SoundEvents.EVOKER_FANGS_ATTACK, 2, 0.6F);
            }
            case WINGS -> {   // whoever is at his back is thrown away
                for (LivingEntity victim : victims(WING_REACH, e -> ahead(e) < 0.2 && flatDistance(e) <= WING_REACH + e.getBbWidth() / 2)) wound(victim, 0.6F, away(position(), victim).scale(1.5), 0.45);
                for (int i = -4; i <= 4; i++) { Vec3 gust = BodyPart.offset(yBodyRot + 180 + i * 17, 0, 0, 1); server.sendParticles(ParticleTypes.CLOUD, getX() + gust.x, getY() + 1.6 + random.nextDouble() * 1.6, getZ() + gust.z, 0, gust.x, 0.05, gust.z, 0.5); }
                playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.7F);
            }
            default -> { }
        }
        if (t < ATTACK_LENGTH[kind]) return;
        entityData.set(ATTACK, 0); attackTicks = 0; attackCooldown = frenzied() ? 2 : 5;
        if (kind == WINGS) wingCooldown = 40;
    }
    /** The five claws open the air where they pass. */
    private void rip(ServerLevel server, String claw) {
        Vec3 at = onWorld(claw);
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 2, 0.4, 0.4, 0.4, 0); server.sendParticles(BLOOD, at.x, at.y, at.z, 10, 0.4, 0.5, 0.4, 0);
        playSound(UCDM.SCATHRAX_SLASH.get(), 2, 1.15F + random.nextFloat() * 0.15F);
    }
    static Vec3 away(Vec3 from, Entity victim) {
        Vec3 out = victim.position().subtract(from).multiply(1, 0, 1);
        return out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
    }
    /** A share of his base damage, once per blow, and the throw that goes with it. */
    private void wound(LivingEntity victim, float share, Vec3 push, double up) {
        if (!struck.add(victim)) return;
        victim.invulnerableTime = 0;
        if (harm(victim, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * share) && (up > 0 || push.lengthSqr() > 0)) { victim.push(push.x, up, push.z); victim.hurtMarked = true; }
    }
    /** Every wound Scathrax deals binds the victim's regeneration to it (Contamination), and feeds him in his frenzy. */
    @Override public boolean harm(LivingEntity victim, float damage) {
        boolean hit = victim.hurt(damageSources().mobAttack(this), damage);
        if (!hit) return false;
        if (passive("contamination")) RegenerativeBondEffect.apply(victim, this, BOND_TICKS);
        lastLanded = tickCount;
        if (frenzied() && tickCount - lastFrenzyHeal >= 10) { lastFrenzyHeal = tickCount; heal(skill("frenzy_heal")); }   // twice a second at most, however fast his blows come
        if (level() instanceof ServerLevel server) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6, victim.getZ(), 8, 0.3, 0.4, 0.3, 0.1);
        return true;
    }
    @Override public boolean doHurtTarget(Entity target) { return target instanceof LivingEntity victim && BossTargeting.validVictim(this, victim) && harm(victim, (float) getAttributeValue(Attributes.ATTACK_DAMAGE)); }

    // --- Main loop ---
    @Override public void tick() {
        if (!free()) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
        if ((isCasting() || attack() != 0) && dodgeTicks == 0 && portalStart == null && cast() != GLIDE) setDeltaMovement(0, getDeltaMovement().y, 0);
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        if (emergeTicks > 0) { tickEmergence(server); return; }
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.SCATHRAX.regeneration());
        if (tickCount % 10 == 0) absorbPools(server);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        BossTargeting.validateCurrent(this);
        if (!isNoAi() && fall.lands(this, isInWater() || isInLava() || portalStart != null || cast() == GLIDE || dodgeTicks > 0) && cast() == 0) stamp(server);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        if (attackCooldown > 0) attackCooldown--;
        if (wingCooldown > 0) wingCooldown--;
        if (dodgeCooldown > 0) dodgeCooldown--;
        pressure = Math.max(0, pressure - getMaxHealth() * 0.002F);
        LivingEntity target = getTarget(); pursuit.update(this, target);
        tactics.watch(target);
        if (rainTicks > 0) tickRain(server);
        if (tickCount % 5 == 0) scent(server, target);
        tickFrenzy();
        if (BossTargeting.afraid(this)) { endCast(); entityData.set(ATTACK, 0); return; }
        tickDodge();
        if (attack() != 0) { tickAttack(server); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (target != null && outmatched(target) && !tactics.dying(target)) { cautious = true; cautiousUntil = tickCount + 60; }
        else if (target == null || tactics.dying(target) || tickCount >= cautiousUntil) cautious = false;
        if (target == null || isNoAi() || dodgeTicks > 0) return;
        if (cautious) { tactics.fight(server, target); if (!free()) return; } else breakthrough(server, target);
        if (passive("thirst_frenzy") && !frenzied() && getHealth() < getMaxHealth() * 0.3F && ready(FRENZY)) { begin(FRENZY, 1200); return; }
        if (globalCooldown > 0 || tickCount % (cautious ? 5 : 10) != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(server, target);
    }
    private void stamp(ServerLevel server) {
        BlockState ground = server.getBlockState(getOnPos());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.2, getZ(), 50, 1.4, 0.15, 1.4, 0.2);
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.6F);
    }

    // --- Fighting from afar (see ScathraxTactics) ---
    /**
     * Whether this opponent is plainly stronger than him: more health, more base damage, or wounds that are bleeding him out
     * faster than he can afford, whatever its attributes say.
     */
    boolean outmatched(LivingEntity target) {
        var damage = target.getAttribute(Attributes.ATTACK_DAMAGE);
        return target.getMaxHealth() > getMaxHealth() || damage != null && damage.getValue() > getAttributeValue(Attributes.ATTACK_DAMAGE) || tactics.dealt(target) > getMaxHealth() * 0.3F;
    }
    public boolean isCautious() { return cautious; }
    boolean canDodge() { return dodgeCooldown == 0 && dodgeTicks == 0 && attack() == 0 && !isCasting() && onGround(); }
    /** Whether there is room to leap that way without falling off somewhere. */
    boolean roomTo(Vec3 way, double distance) {
        if (!level().noCollision(this, getBoundingBox().move(way.scale(distance)).move(0, 0.6, 0).deflate(0.05))) return false;
        BlockPos under = BlockPos.containing(position().add(way.scale(distance)));
        for (int i = 0; i < 4; i++) if (!level().getBlockState(under.below(i)).getCollisionShape(level(), under.below(i)).isEmpty()) return true;
        return false;
    }
    void dodge(int kind) {
        Vec3 way = switch (kind) { case HOP_BACK -> BodyPart.offset(yBodyRot, 0, 0, -1); case STEP_LEFT -> BodyPart.offset(yBodyRot, -1, 0, 0); default -> BodyPart.offset(yBodyRot, 1, 0, 0); };
        entityData.set(DODGE, kind); dodgeTicks = DODGE_LENGTH[kind]; dodgeCooldown = dodgeTicks + (frenzied() || cautious ? 14 : 26); dodgeVelocity = way.scale(kind == HOP_BACK ? 0.72 : 0.58);
        getNavigation().stop(); playSound(SoundEvents.PHANTOM_FLAP, 2.5F, 0.6F);
    }
    private void tickDodge() {
        if (dodgeTicks <= 0) return;
        int elapsed = DODGE_LENGTH[dodgeKind()] - dodgeTicks;
        double push = elapsed < 2 ? 0.2 : elapsed < 10 ? 1 : 0.25;
        setDeltaMovement(dodgeVelocity.x * push, getDeltaMovement().y, dodgeVelocity.z * push); hurtMarked = true;
        if (--dodgeTicks == 0) { entityData.set(DODGE, 0); fallDistance = 0; }
    }

    // --- Choosing a skill ---
    boolean ready(int ability) { return cooldowns[ability] == 0; }
    /** Whether he has something to strike back with from afar. */
    boolean armed() { return globalCooldown < 20 && (ready(JET) || ready(SPEARS) || ready(SPIKES) || ready(TENTACLES) || ready(SLASH)); }
    private record Choice(int ability, int cooldown, float weight) { }
    private void chooseAbility(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target), safe = tactics.near(target);
        boolean visible = BossTargeting.canSee(this, target), gripped = tactics.gripped(target);
        boolean level = Math.abs(target.getY() - getY()) < 4; double time = cautious ? tactics.time(target) : 1000;   // he begins nothing he would have to give up
        int reserved = reserved(server).size(), husks = passive("husks") ? husks(server) : MAX_HUSKS;
        List<Choice> choices = new ArrayList<>();
        if (ready(PORTAL) && (cautious ? distance < safe - 2 : distance > 18 || !visible)) choices.add(new Choice(PORTAL, cautious ? 200 : 240, 4));
        if (ready(SLASH) && visible && distance <= 14 && time > 30) choices.add(new Choice(SLASH, 140, cautious ? 2 : 3.5F));
        if (ready(JET) && visible && distance <= 24 && time > 38) choices.add(new Choice(JET, 220, gripped ? 6 : 3));
        if (ready(SPIKES) && distance <= 20 && time > 18) choices.add(new Choice(SPIKES, 180, cautious ? 4 : 3));
        if (ready(TENTACLES) && distance <= 20 && !gripped && time > 14) choices.add(new Choice(TENTACLES, 260, cautious ? 4.5F : 2.5F));
        if (ready(SPEARS) && visible && distance >= 6 && distance <= 40) { if (time > 38) choices.add(new Choice(SPEARS, 240, 2.4F)); if (time > 56) choices.add(new Choice(GREAT, 240, gripped ? 5 : 1.2F)); }
        if (ready(RECALL) && stuck(server).size() >= 2 && time > 12) choices.add(new Choice(RECALL, 60, 7));
        if (ready(GLIDE) && visible && level && distance >= 6 && distance <= 26 && (!cautious || gripped || tactics.busy(target) || random.nextInt(4) == 0)) choices.add(new Choice(GLIDE, 200, cautious ? 3 : 3.5F));
        if (ready(RAIN) && rainTicks == 0 && time > 24 && distance <= 40 && wet(server, target)) choices.add(new Choice(RAIN, 900, 3));
        if (ready(RAISE) && time > 16 && reserved > 0 && husks < MAX_HUSKS) choices.add(new Choice(RAISE, 100, 9));
        if (ready(DRAIN) && drinkable(target) && distance <= 4.8 && ahead(target) > 0.5 && (!cautious || gripped)) choices.add(new Choice(DRAIN, 320, getHealth() < getMaxHealth() * 0.6F ? 7 : 4));
        if (ready(COCOON) && pressure > getMaxHealth() * 0.12F && distance <= 12) choices.add(new Choice(COCOON, 420, 8));
        if (choices.isEmpty() || random.nextFloat() > (frenzied() ? 0.95F : 0.75F)) return;
        float roll = 0; for (Choice choice : choices) roll += choice.weight;
        roll *= random.nextFloat();
        for (Choice choice : choices) if ((roll -= choice.weight) <= 0) {
            begin(choice.ability, choice.cooldown);
            if (choice.ability == SPEARS || choice.ability == GREAT) cooldowns[SPEARS] = cooldowns[GREAT] = choice.cooldown;
            return;
        }
    }
    void begin(int ability, int cooldown) {
        entityData.set(ATTACK, 0); entityData.set(DODGE, 0); attackTicks = dodgeTicks = 0;
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = frenzied() ? cooldown * 3 / 4 : cooldown;
        heartDamage = 0; struck.clear(); jetAim[0] = jetAim[1] = null;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
    }
    /** Whether he may give up this skill, half done, to get away from a stronger foe that is upon him. */
    private boolean breakable(int ability) { return ability != RECALL; }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = cast(), t = castTicks;
        switch (ability) {   // these go on whether he has a target or not
            case PORTAL, PORTAL_OUT, PORTAL_DIVE -> {
                // Underground his eyes are inside the ground, so the targeting loses sight of the prey: use the one he dived for.
                tickPortal(server, portalTarget != null && server.getEntity(portalTarget) instanceof LivingEntity remembered && remembered.isAlive() ? remembered : target); return;
            }
            case ARRIVE -> {
                if (t == 72) {
                    server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 3, getZ(), 120, 2, 2.2, 2, 0.35); server.sendParticles(BLOOD, getX(), getY() + 3.5, getZ(), 60, 2.6, 1.4, 2.6, 0);
                    playSound(UCDM.SCATHRAX_HURT.get(), 4, 0.5F); playSound(SoundEvents.ENDER_DRAGON_FLAP, 4, 0.5F);
                }
                if (t >= LENGTH[ARRIVE]) finish(20); return;
            }
            case STAGGER -> { if (t >= LENGTH[STAGGER]) finish(10); return; }
            case FRENZY -> { tickFrenzyCast(server); return; }
            case COCOON -> { tickCocoon(server); return; }
            case BURST -> { if (t == BURST_AT) burst(server); if (t >= LENGTH[BURST]) finish(15); return; }
            case GLIDE -> { tickGlide(server, target); return; }
            case DRAIN -> { tickDrain(server, target); return; }
            case RAISE -> { if (t < RAISE_AT) for (BloodPoolEntity pool : reserved(server)) pool.bubble(3); if (t == RAISE_AT) raise(server); if (t >= LENGTH[RAISE]) finish(15); return; }
            case RAIN -> {
                if (t < RAIN_AT) { gather(server, palm(true)); gather(server, palm(false)); }
                if (t == RAIN_AT) startRain(server);
                if (target != null) turnTo(target, 6);
            }
            case RECALL -> {
                if (t == RECALL_AT) recall(server);
                if (target != null) turnTo(target, 8);
            }
            default -> {
                if (target == null || !target.isAlive()) { endCast(); return; }
                if (cautious && breakable(ability) && tactics.time(target) < 9) { loose(server, target); endCast(); tactics.fight(server, target); return; }
                turnTo(target, ability == JET ? 9 : 14);
                switch (ability) {
                    case SPIKES -> {
                        if (t < SPIKES_AT) { gather(server, palm(true)); gather(server, palm(false)); }
                        if (t == SPIKES_AT) spikes(server, target);
                        if (t == SPIKES_AT + SPIKE_WARNING) playSound(UCDM.SCATHRAX_SPIKE.get(), 3, 0.8F);
                    }
                    case JET -> {
                        if (t < JET_START) { gather(server, palm(true)); gather(server, palm(false)); }
                        if (t == JET_START) playSound(UCDM.SCATHRAX_JET.get(), 3, 1);
                        if (t >= JET_START && t <= JET_END) jets(server, target);
                    }
                    case SLASH -> {
                        if (t == SLASHES_AT[0]) slash(server, target, onWorld("garra_d"), (float) -Math.PI / 4);
                        if (t == SLASHES_AT[1]) slash(server, target, onWorld("garra_e"), (float) Math.PI / 4);
                        if (t == SLASHES_AT[2]) { Vec3 middle = onWorld("garra_d").lerp(onWorld("garra_e"), 0.5); slash(server, target, middle, (float) Math.PI / 4); slash(server, target, middle, (float) -Math.PI / 4); }
                    }
                    case SPEARS, GREAT -> tickSpears(server, target);
                    case TENTACLES -> {
                        if (t < TENTACLES_AT) gather(server, chest());
                        if (t == TENTACLES_AT) tentacles(server, target);
                    }
                    default -> endCast();
                }
            }
        }
        if (cast() == ability && castTicks >= LENGTH[ability]) endCast();
    }
    /** The skill is over and nothing of it is left to undo. */
    private void finish(int rest) { entityData.set(CAST, 0); castTicks = 0; globalCooldown = frenzied() ? rest / 2 : rest; }
    void endCast() {
        if (!isCasting()) return;
        if (emergeTicks > 0) return;
        finishPortal(); dropSpears(); drop(); if (cast() == GLIDE) { setNoGravity(false); glideWay = null; }
        absorbed.clear(); finish(20);
    }
    private List<LivingEntity> victimsAround(ServerLevel server, LivingEntity target, double radius, int max) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= 48 * 48));
        list.sort((a, b) -> Double.compare(a.distanceToSqr(target), b.distanceToSqr(target)));
        list.add(0, target);
        return list.size() > max ? list.subList(0, max) : list;
    }
    /** Black blood spiralling into a point (the palms or the chest) while a skill charges. */
    private void gather(ServerLevel server, Vec3 at) {
        for (int i = 0; i < 3; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            Vec3 from = at.add(dir.scale(1.6)), v = dir.scale(-0.25);
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1);
        }
        server.sendParticles(BLOOD, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0);
    }
    @Nullable private BloodPoolEntity pool(ServerLevel server, Vec3 at, Direction normal, float radius, int life) {
        var pool = UCDM.BLOOD_POOL.get().create(server); if (pool == null) return null;
        pool.setup(normal, radius, life, false, this); pool.moveTo(at.x, at.y, at.z); server.addFreshEntity(pool); return pool;
    }
    /** A floor, ceiling or wall surface: its position just off the surface and its outward normal. */
    private record Surface(Vec3 at, Direction normal) { }
    private Surface surfaceNear(ServerLevel server, LivingEntity victim) {
        Vec3 center = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
        List<Surface> options = new ArrayList<>();
        Vec3 floor = BossMovement.nearbyLanding(server, victim, victim.position().add(random.nextGaussian() * 1.2, 0, random.nextGaussian() * 1.2));
        options.add(new Surface(floor != null ? floor.add(0, 0.05, 0) : victim.position().add(0, 0.05, 0), Direction.UP));
        for (Direction direction : new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            Vec3 probe = center.add(Vec3.atLowerCornerOf(direction.getNormal()).scale(8));
            BlockHitResult hit = server.clip(new ClipContext(center, probe, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, victim));
            if (hit.getType() == HitResult.Type.BLOCK) options.add(new Surface(hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.05)), hit.getDirection()));
        }
        return options.get(random.nextInt(options.size()));
    }

    // --- Black Blood Spikes ---
    /** Pools open and bubble for half a second, then the spikes come out: some where the prey is, some where it is heading. */
    void spikes(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 8, 4);
        int count = 4 + random.nextInt(6);
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            Vec3 heading = victim.position().add(tactics.velocity(victim).scale(SPIKE_WARNING + BloodSpikeEntity.RISE));
            boolean lead = i >= victims.size() && i % 2 == 1 && heading.distanceToSqr(victim.position()) > 1;
            Surface surface = lead ? new Surface(KingLurkerEntity.ground(server, heading).add(0, 0.05, 0), Direction.UP) : surfaceNear(server, victim);
            double spread = i < victims.size() ? 0.2 : 1.6;
            Vec3 at = lead ? surface.at.add(random.nextGaussian() * 0.5, 0, random.nextGaussian() * 0.5)
                    : surface.normal == Direction.UP ? new Vec3(victim.getX() + random.nextGaussian() * spread, surface.at.y, victim.getZ() + random.nextGaussian() * spread) : surface.at;
            spike(server, at, surface.normal, SPIKE_WARNING + i * 2, skill("blood_spikes"));
        }
        playSound(UCDM.SCATHRAX_PORTAL.get(), 2, 1.3F);
    }
    private void spike(ServerLevel server, Vec3 at, Direction normal, int delay, float damage) {
        var spike = UCDM.BLOOD_SPIKE.get().create(server); if (spike == null) return;
        spike.setup(this, normal, delay, damage); spike.moveTo(at.x, at.y, at.z); server.addFreshEntity(spike);
        var pool = pool(server, at, normal, 1.1F, delay + 42); if (pool != null) pool.bubble(delay);
    }

    // --- Black Blood Jets ---
    /** One jet from each palm, at one victim each or both at the same: they turn after their prey more slowly than it runs, so whoever crosses them gets out. */
    void jets(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 10, 2);
        if (victims.size() == 2 && toTheRight(victims.get(0)) < toTheRight(victims.get(1))) victims = List.of(victims.get(1), victims.get(0));   // each hand the one on its side
        Set<LivingEntity> soaked = new HashSet<>();
        for (int hand = 0; hand < 2; hand++) {
            LivingEntity victim = victims.get(Math.min(hand, victims.size() - 1));
            Vec3 from = palm(hand == 0), aim = victim.position().add(0, victim.getBbHeight() * 0.55, 0);
            jetAim[hand] = jetAim[hand] == null || jetAim[hand].distanceToSqr(aim) > 10 * 10 ? aim : jetAim[hand].lerp(aim, 0.13);
            Vec3 way = jetAim[hand].subtract(from), end = from.add(way.normalize().scale(28));
            BlockHitResult block = server.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
            LivingEntity hit = null; double nearest = from.distanceToSqr(end);
            for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), e -> BossTargeting.validVictim(this, e))) {
                AABB body = candidate.getBoundingBox().inflate(0.3); Vec3 at = body.contains(from) ? from : body.clip(from, end).orElse(null);
                if (at != null && from.distanceToSqr(at) <= nearest) { hit = candidate; nearest = from.distanceToSqr(at); }
            }
            if (hit != null) end = from.add(way.normalize().scale(Math.sqrt(nearest) + hit.getBbWidth() / 2));
            PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 128, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.BLOOD_JET,
                    hand == 0 ? ElectroniteArcPayload.RIGHT_HAND : ElectroniteArcPayload.LEFT_HAND, -1, from, end, 3));
            if (hit != null && soaked.add(hit) && !Jets.stopped(hit, from)) { hit.invulnerableTime = 0; harm(hit, skill("blood_jet")); }   // both jets on one body drench it once
            if (castTicks % 2 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, end.x, end.y, end.z, 6, 0.3, 0.3, 0.3, 0.15);
        }
    }

    // --- Black Blood Portal ---
    private void mouth(double y) { entityData.set(MOUTH, (float) y); }
    /** All of him is under a pool, or above the one he will fall from. */
    public boolean submerged() { return cast() == PORTAL && castTicks() >= PORTAL_SINK; }
    /** Going through a pool: nothing can touch him. */
    private boolean passing() { return emergeTicks > 0 || cast() == ARRIVE || portalStart != null && (cast() == PORTAL || castTicks <= PORTAL_RISE); }
    private void openPortal(ServerLevel server) {
        portalStart = position(); portalExit = null; portalTarget = getTarget() == null ? null : getTarget().getUUID();
        noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO); mouth(getY());
        pool(server, position().add(0, 0.05, 0), Direction.UP, 2.3F, PORTAL_SINK + 16);
        playSound(UCDM.SCATHRAX_PORTAL.get(), 3, 0.9F);
    }
    private void tickPortal(ServerLevel server, LivingEntity target) {
        if (cast() == PORTAL && castTicks == 1) openPortal(server);
        if (portalStart == null) { if (castTicks >= LENGTH[cast()]) finish(15); return; }   // out of the pool: he opens his wings
        setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        if (cast() == PORTAL) {
            if (castTicks <= PORTAL_SINK) {   // wrapped in his wings he sinks
                setPos(portalStart.add(0, -DEPTH * castTicks / PORTAL_SINK, 0));
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, portalStart.x, portalStart.y + 0.2, portalStart.z, 8, 1, 0.1, 1, 0.05);
            }
            if (castTicks == PORTAL_SINK) {   // the way out opens and bubbles before anything comes of it
                if (!choosePortalExit(server, target)) { portalExit = portalStart; portalAerial = false; }
                Vec3 mouth = portalAerial ? new Vec3(portalExit.x, portalExit.y + height, portalExit.z) : portalExit.add(0, 0.05, 0);
                var pool = pool(server, mouth, portalAerial ? Direction.DOWN : Direction.UP, 2.3F, LENGTH[PORTAL] - PORTAL_SINK + PORTAL_RISE + 16);
                if (pool != null) pool.bubble(LENGTH[PORTAL] - PORTAL_SINK);
                server.playSound(null, portalExit.x, portalExit.y, portalExit.z, UCDM.SCATHRAX_PORTAL.get(), SoundSource.HOSTILE, 3, 1.1F);
            }
            if (castTicks >= LENGTH[PORTAL]) {
                mouth(portalAerial ? portalExit.y + height : portalExit.y);
                setPos(portalAerial ? portalExit.add(0, height + 1.2, 0) : portalExit.add(0, -DEPTH, 0));
                if (target != null) { turnTo(target, 360); yRotO = getYRot(); }
                entityData.set(CAST, portalAerial ? PORTAL_DIVE : PORTAL_OUT); castTicks = 0; struck.clear();
            }
            return;
        }
        double fraction = Math.min(1, castTicks / (double) PORTAL_RISE);
        // From the ground he climbs out of the pool; from a pool open in the air above his prey he dives out of it, claws first.
        setPos(portalAerial ? portalExit.add(0, (height + 1.2) * (1 - fraction * fraction), 0) : portalExit.add(0, -DEPTH * (1 - fraction), 0));
        Vec3 mouth = portalAerial ? portalExit.add(0, height, 0) : portalExit;
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, mouth.x, mouth.y + 0.2, mouth.z, 8, 1, 0.1, 1, 0.05);
        if (target != null) turnTo(target, 12);
        if (castTicks < PORTAL_RISE) return;
        boolean dived = portalAerial;
        finishPortal();
        if (target != null && target.isAlive()) setTarget(target);
        if (dived) {   // claws and weight on whoever is under him
            for (LivingEntity victim : victims(3.4, e -> flatDistance(e) <= 3.2 + e.getBbWidth() / 2)) wound(victim, 1, away(position(), victim).scale(0.8), 0.35);
            stamp(server); server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 0.3, getZ(), 60, 1.8, 0.2, 1.8, 0.2);
        }
    }
    /** How high above the ground the pool he dives from is. */
    private double height;
    /** Behind, beside, in front of or above the target: anywhere a pool can open. */
    private boolean choosePortalExit(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) return false;
        if (cautious) {   // the farthest, freest place, never where the foe can already reach him
            Vec3 far = tactics.refuge(server, target, portalStart);
            if (far != null && far.distanceToSqr(portalStart) > 9) { portalExit = far; portalAerial = false; return true; }
        }
        Vec3 look = target.getLookAngle().multiply(1, 0, 1); look = look.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 side = new Vec3(-look.z, 0, look.x);
        // Fighting cautiously he surfaces well away from his prey; otherwise right at its back, sides or feet.
        double range = cautious ? 13 : 4;
        if (!cautious && random.nextFloat() < 0.3F) {   // above: a pool opens in the air and he dives out of it
            Vec3 landing = BossMovement.nearbyLanding(server, this, target.position().add(look.scale(0.5)));
            if (landing != null && Math.abs(landing.y - target.getY()) < 3) {
                BlockHitResult roof = server.clip(new ClipContext(landing.add(0, 1, 0), landing.add(0, 10, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                height = roof.getType() == HitResult.Type.MISS ? 10 : roof.getLocation().y - landing.y - 0.05;
                if (height >= 7.5) { portalExit = landing; portalAerial = true; return true; }
            }
        }
        Vec3[] offsets = cautious ? new Vec3[]{look.scale(-range), side.scale(range), side.scale(-range), look.scale(range)}
                : new Vec3[]{look.scale(-range), side.scale(range), side.scale(-range), look.scale(range), look.scale(1.5)};
        int first = random.nextInt(offsets.length);
        for (int attempt = 0; attempt < offsets.length; attempt++) {   // every side in turn, so a blocked one never strands him at the start
            Vec3 landing = BossMovement.nearbyLanding(server, this, target.position().add(offsets[(first + attempt) % offsets.length]));
            if (cautious && landing != null && !tactics.within(server, target, portalStart, landing)) continue;
            if (landing != null && landing.distanceToSqr(portalStart) > 9) { portalExit = landing; portalAerial = false; return true; }
        }
        return false;
    }
    private void finishPortal() {
        if (portalStart == null) return;
        setPos(portalExit != null && (cast() != PORTAL || castTicks > PORTAL_SINK) ? portalExit : portalStart); noPhysics = false; setNoGravity(false); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
        portalStart = null; portalExit = null; portalAerial = false; portalTarget = null;
    }

    // --- Black Blood Slashes ---
    void slash(ServerLevel server, LivingEntity target, boolean vertical, int sideOffset) { slash(server, target, sideOffset == 0 ? chest() : onWorld(sideOffset > 0 ? "garra_d" : "garra_e"), vertical ? (float) Math.PI / 2 : 0); }
    /** A blade of blood that leaves the claw that drew it, tilted as the claw went ({@code roll}, in radians from lying flat). */
    void slash(ServerLevel server, LivingEntity target, Vec3 origin, float roll) {
        Vec3 direction = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(origin);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        Vec3 sideways = direction.horizontalDistanceSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-direction.z, 0, direction.x).normalize(), up = direction.cross(sideways).normalize();
        double length = 15, halfWidth = 2.2;
        PacketDistributor.sendToPlayersNear(server, null, origin.x, origin.y, origin.z, 128, new SlashVisualPayload(origin, direction, (float) length, (float) halfWidth, false, false, SlashVisualPayload.BLOOD, roll));
        Vec3 blade = sideways.scale(Math.cos(roll)).add(up.scale(Math.sin(roll))), normal = up.scale(Math.cos(roll)).subtract(sideways.scale(Math.sin(roll)));
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin.add(direction.scale(length))).inflate(halfWidth + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(origin);
            double forward = offset.dot(direction), across = Math.abs(offset.dot(blade)), thick = Math.abs(offset.dot(normal));
            if (forward >= 0 && forward <= length && across <= halfWidth + victim.getBbWidth() / 2 && thick <= 1.2 + victim.getBbHeight() / 2) {
                victim.invulnerableTime = 0; harm(victim, skill("blood_slash"));
            }
        }
        int cut = 0;   // like Zasworder's cuts, the blade carves a thin slice through the terrain
        for (double d = 1; d <= length && cut < 60; d += 0.6)
            for (double a = -halfWidth; a <= halfWidth && cut < 60; a += 0.6) {
                BlockPos pos = BlockPos.containing(origin.add(direction.scale(d)).add(blade.scale(a)));
                if (!server.hasChunkAt(pos) || pos.getY() < Mth.floor(getY())) continue;
                BlockState state = server.getBlockState(pos);
                if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) cut++;
            }
        playSound(UCDM.SCATHRAX_SLASH.get(), 3, 0.9F + random.nextFloat() * 0.2F);
    }

    // --- Black Blood Spears ---
    private void tickSpears(ServerLevel server, LivingEntity target) {
        int t = castTicks;
        if (t == SPEARS_BORN) {
            spearCount = cast() == GREAT ? 5 : 3 + random.nextInt(3);
            for (int i = 0; i < spearCount; i++) {
                var spear = UCDM.BLOOD_SPEAR.get().create(server); if (spear == null) continue;
                spear.setup(this, skill("blood_spear"), false); spear.orbit(this, spearCount == 1 ? 0 : i * 2.0 / (spearCount - 1) - 1);
                server.addFreshEntity(spear); spears.add(spear.getUUID());
            }
            Vec3 crown = onWorld("galhada"); server.sendParticles(BloodPoolEntity.BLACK_BLOOD, crown.x, crown.y + 0.6, crown.z, 40, 0.8, 0.4, 0.8, 0.1);
            playSound(UCDM.SCATHRAX_SPEAR.get(), 2.5F, 0.7F);
        }
        if (cast() == GREAT) { tickGreat(server, target); return; }
        if (t < SPEARS_THROW || (t - SPEARS_THROW) % 5 != 0 || spears.isEmpty()) return;
        if (server.getEntity(spears.remove(spears.size() % 2 == 0 ? 0 : spears.size() - 1)) instanceof BloodSpearEntity spear) {   // from one side of his head and then the other
            LivingEntity prey = t == SPEARS_THROW ? tactics.weakPrey(server, target) : null;   // hurt, he spends one of them on an easy meal
            throwSpear(spear, prey == null ? target : prey);
        }
    }
    private void throwSpear(BloodSpearEntity spear, LivingEntity target) {
        Vec3 lead = tactics.velocity(target).scale(Math.min(12, spear.distanceTo(target) / 2) * (cautious ? 0.9 : 0.6));
        spear.launch(target.position().add(lead).add(0, target.getBbHeight() * 0.5, 0).subtract(spear.position()), target);
        playSound(UCDM.SCATHRAX_SPEAR.get(), 2, 1.1F);
    }
    /** The spears run together above his antlers, become one great homing spear, and he throws it. */
    private void tickGreat(ServerLevel server, LivingEntity target) {
        int t = castTicks; Vec3 crown = onWorld("galhada").add(0, 1.7, 0);
        if (t >= MERGE_START && t < MERGE_END) {
            for (UUID id : spears) if (server.getEntity(id) instanceof BloodSpearEntity spear) { spear.hold(); spear.moveHeld(spear.position().lerp(crown, 0.3)); }
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, crown.x, crown.y, crown.z, 6, 0.4, 0.4, 0.4, 0.05);
        }
        if (t == MERGE_END) {
            dropSpears();
            var great = UCDM.BLOOD_SPEAR.get().create(server);
            if (great != null) { great.setup(this, skill("great_spear"), true); great.hold(); great.moveTo(crown.x, crown.y, crown.z); server.addFreshEntity(great); greatSpear = great.getUUID(); }
            server.sendParticles(ParticleTypes.FLASH, crown.x, crown.y, crown.z, 1, 0, 0, 0, 0); playSound(UCDM.SCATHRAX_SPEAR.get(), 4, 0.4F);
        }
        if (greatSpear == null) return;
        if (!(server.getEntity(greatSpear) instanceof BloodSpearEntity great)) { greatSpear = null; begin(STAGGER, 0); return; }   // shattered over his own head
        Vec3 way = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(crown);
        great.setPos(crown); great.point(way);
        if (t >= GREAT_THROW) { great.launch(way, target); greatSpear = null; playSound(UCDM.SCATHRAX_SPEAR.get(), 4, 0.6F); }
    }
    /** Broken off with a stronger foe upon him, he lets fly whatever spears he had ready. */
    private void loose(ServerLevel server, LivingEntity target) {
        for (UUID id : spears) if (server.getEntity(id) instanceof BloodSpearEntity spear) throwSpear(spear, target);
        spears.clear();
        if (greatSpear != null && server.getEntity(greatSpear) instanceof BloodSpearEntity great) great.launch(target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(great.position()), target);
        greatSpear = null;
    }
    private void dropSpears() {
        if (level() instanceof ServerLevel server) {
            for (UUID id : spears) if (server.getEntity(id) instanceof BloodSpearEntity spear && spear.state() != BloodSpearEntity.FLYING) spear.discard();
            if (greatSpear != null && server.getEntity(greatSpear) instanceof BloodSpearEntity great && great.state() != BloodSpearEntity.FLYING) great.discard();
        }
        spears.clear(); greatSpear = null;
    }
    /** A spear of his stands in the ground: he may still call it back. */
    void stuck(BloodSpearEntity spear) { stuck.add(spear.getUUID()); }
    private List<BloodSpearEntity> stuck(ServerLevel server) {
        List<BloodSpearEntity> list = new ArrayList<>();
        stuck.removeIf(id -> { if (server.getEntity(id) instanceof BloodSpearEntity spear && spear.state() == BloodSpearEntity.STUCK) { if (spear.distanceToSqr(this) < 48 * 48) list.add(spear); return false; } return true; });
        return list;
    }
    private void recall(ServerLevel server) {
        for (BloodSpearEntity spear : stuck(server)) spear.recall();
        stuck.clear(); playSound(UCDM.SCATHRAX_SPEAR.get(), 3, 0.8F); playSound(UCDM.SCATHRAX_TENTACLE.get(), 2, 1.3F);
    }

    // --- Black Blood Tentacles ---
    void tentacles(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 8, 3);
        int count = Math.max(victims.size(), 2 + random.nextInt(3));
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            Surface surface = surfaceNear(server, victim);
            var tentacle = UCDM.BLOOD_TENTACLE.get().create(server); if (tentacle == null) continue;
            Vec3 at = surface.normal == Direction.UP ? surface.at.add(random.nextGaussian() * 1.5, 0, random.nextGaussian() * 1.5) : surface.at;
            tentacle.setup(this, victim, surface.normal, skill("tentacle_grab"));
            tentacle.moveTo(at.x, at.y, at.z); server.addFreshEntity(tentacle);
            pool(server, at, surface.normal, 1.3F, BloodTentacleEntity.LATCH + BloodTentacleEntity.HOLD + 10);
        }
        playSound(UCDM.SCATHRAX_TENTACLE.get(), 3, 0.7F);
    }

    // --- Glide: he leaps, opens his wings and rips his way through ---
    private void tickGlide(ServerLevel server, LivingEntity target) {
        int t = castTicks;
        if (t < GLIDE_START) { if (target != null) turnTo(target, 16); setDeltaMovement(0, getDeltaMovement().y, 0); return; }
        if (t == GLIDE_START) {
            Vec3 way = target == null ? BodyPart.offset(yBodyRot, 0, 0, 1) : target.position().add(tactics.velocity(target).scale(8)).subtract(position()).multiply(1, 0, 1);
            double length = Mth.clamp(way.length() + (cautious ? 13 : 7), 10, 32);
            glideWay = (way.lengthSqr() < 0.01 ? BodyPart.offset(yBodyRot, 0, 0, 1) : way.normalize()).scale(length / (GLIDE_END - GLIDE_START)); setNoGravity(true); struck.clear();
            playSound(SoundEvents.ENDER_DRAGON_FLAP, 4, 0.6F); playSound(UCDM.SCATHRAX_HURT.get(), 2, 0.7F);
        }
        if (t < GLIDE_END && glideWay != null) {
            if (target != null && t < GLIDE_START + 14 && !struck.contains(target)) {   // he corrects his line a little until he is upon it
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 9) glideWay = glideWay.scale(0.93).add(to.normalize().scale(glideWay.length() * 0.07)).normalize().scale(glideWay.length());
            }
            double floor = KingLurkerEntity.ground(server, position()).y, low = target != null && !struck.contains(target) && flatDistance(target) < 14 ? Math.max(floor, target.getY() + target.getBbHeight() * 0.4) : floor;
            setYRot((float) Math.toDegrees(Math.atan2(glideWay.z, glideWay.x)) - 90); yBodyRot = getYRot(); setYHeadRot(getYRot());
            setDeltaMovement(glideWay.x, Mth.clamp((low + 0.9 - getY()) * 0.35, -0.5, 0.5), glideWay.z); hurtMarked = true;
            Vec3 claws = onWorld("garra_d").lerp(onWorld("garra_e"), 0.5);
            AABB rake = new AABB(claws, claws).inflate(1.9, 1.7, 1.9).minmax(getBoundingBox().contract(0, 3, 0).inflate(0.4, 0, 0.4));
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, rake, e -> !struck.contains(e) && BossTargeting.validVictim(this, e))) {
                struck.add(victim); victim.invulnerableTime = 0;
                if (harm(victim, skill("glide"))) { victim.push(glideWay.x * 0.8, 0.45, glideWay.z * 0.8); victim.hurtMarked = true; }
                playSound(UCDM.SCATHRAX_SLASH.get(), 3, 0.8F); server.sendParticles(BLOOD, victim.getX(), victim.getY(0.6), victim.getZ(), 16, 0.4, 0.4, 0.4, 0);
            }
            BlockState ground = server.getBlockState(BlockPos.containing(getX(), floor - 0.5, getZ()));   // the claws furrow the ground under him
            if (getY() - floor < 2 && !ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), claws.x, floor + 0.1, claws.z, 8, 0.6, 0.05, 0.6, 0.1);
            if (horizontalCollision && t > GLIDE_START + 2) castTicks = GLIDE_END;   // a wall ends it
            return;
        }
        if (glideWay != null) { setNoGravity(false); setDeltaMovement(glideWay.scale(0.4)); hurtMarked = true; glideWay = null; fallDistance = 0; }
        if (t == GLIDE_END + 3) stamp(server);
        if (t >= LENGTH[GLIDE]) finish(12);
    }

    // --- Black Rain ---
    private void startRain(ServerLevel server) {
        rainTicks = RAIN_TICKS; entityData.set(RAINING, true);
        for (int i = 0; i < 40; i++) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX() + random.nextGaussian(), getY() + 5, getZ() + random.nextGaussian(), 0, random.nextGaussian() * 0.1, 1, random.nextGaussian() * 0.1, 1.4);
        playSound(UCDM.SCATHRAX_PORTAL.get(), 5, 0.5F); playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 6, 0.5F);
    }
    /** Whoever stands under the open sky near him is defiled; a roof is all it takes to stay clean. */
    private void tickRain(ServerLevel server) {
        if (--rainTicks == 0) { entityData.set(RAINING, false); return; }
        if (rainTicks % 10 != 0) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RAIN_RADIUS), e -> BossTargeting.validVictim(this, e) && flatDistance(e) <= RAIN_RADIUS && wet(server, e)))
            RegenerativeBondEffect.apply(victim, this, 100);
    }
    /** Nothing over its head: the same columns the rain is drawn in. */
    static boolean wet(ServerLevel server, LivingEntity victim) { return !victim.isInWater() && server.dimensionType().hasSkyLight() && victim.getY() + victim.getBbHeight() >= server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, victim.getBlockX(), victim.getBlockZ()); }

    // --- Husks: whoever dies to him may stand up again, dark red and his ---
    private List<BloodPoolEntity> reserved(ServerLevel server) { return server.getEntitiesOfClass(BloodPoolEntity.class, getBoundingBox().inflate(32), p -> p.absorbable() && p.victim() != null && p.reserved()); }
    int husks(ServerLevel server) { return server.getEntitiesOfClass(BloodHuskEntity.class, getBoundingBox().inflate(64), husk -> husk.isAlive() && husk.serves(this)).size(); }
    /** The pools of his victims stand up in their shape: each of them is one pool less for him to drink. */
    void raise(ServerLevel server) {
        int room = MAX_HUSKS - husks(server);
        for (BloodPoolEntity pool : server.getEntitiesOfClass(BloodPoolEntity.class, getBoundingBox().inflate(32), p -> p.absorbable() && p.victim() != null)) {
            if (room-- <= 0) break;
            var husk = UCDM.BLOOD_HUSK.get().create(server); if (husk == null) return;
            husk.setup(this, pool.victim()); husk.moveTo(pool.getX(), pool.getY(), pool.getZ(), random.nextFloat() * 360, 0); husk.yBodyRot = husk.yHeadRot = husk.getYRot();
            if (getTarget() != null) husk.setTarget(getTarget());
            server.addFreshEntity(husk); pool.discard();
            server.sendParticles(BLOOD, pool.getX(), pool.getY() + 0.5, pool.getZ(), 40, 0.5, 0.8, 0.5, 0);
        }
        playSound(UCDM.SCATHRAX_SUMMON.get(), 3, 1.3F); playSound(UCDM.SCATHRAX_SPLASH.get(), 3, 0.6F);
    }

    // --- Drain: he seizes the living, drives his beak in and drinks ---
    private boolean drinkable(LivingEntity target) { return target.getBbWidth() <= 1.8F && target.getBbHeight() <= 3.2F && BossCategory.of(target) == null && beside(target) && !target.isPassenger() && held == null; }
    private void tickDrain(ServerLevel server, LivingEntity target) {
        int t = castTicks;
        if (t < DRAIN_GRAB) { if (target != null) turnTo(target, 16); return; }
        if (t == DRAIN_GRAB) {
            LivingEntity prey = target != null && drinkable(target) && flatDistance(target) <= 4.8 + target.getBbWidth() / 2 && ahead(target) > 0.45 && clearAttackPath(target) ? target : null;
            rip(server, "garra_d"); rip(server, "garra_e");
            if (prey == null) { finish(15); return; }   // his hands close on nothing
            held = prey.getUUID(); drainDamage = 0; harm(prey, skill("drain"));
        }
        if (held == null) { if (t >= LENGTH[DRAIN]) finish(15); return; }
        if (!(server.getEntity(held) instanceof LivingEntity prey) || !prey.isAlive() || prey.level() != level() || prey.distanceToSqr(this) > 12 * 12) { held = null; finish(15); return; }
        Vec3 grip = palm(true).lerp(palm(false), 0.5).add(BodyPart.offset(yBodyRot, 0, 0, 0.15)).subtract(0, prey.getBbHeight() * 0.55, 0);
        carry(prey, prey.position().lerp(grip, t < DRAIN_GRAB + 6 ? 0.45 : 1));
        if (t >= DRAIN_START && t <= DRAIN_END && (t - DRAIN_START) % 10 == 0) {
            prey.invulnerableTime = 0; Vec3 beak = onWorld("bico");
            if (harm(prey, skill("drain"))) heal(skill("drain"));
            server.sendParticles(BLOOD, beak.x, beak.y, beak.z, 14, 0.2, 0.2, 0.2, 0); playSound(SoundEvents.HONEY_DRINK, 2.5F, 0.5F);
            Vec3 in = chest().subtract(beak).scale(0.12); for (int i = 0; i < 6; i++) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, beak.x, beak.y, beak.z, 0, in.x, in.y, in.z, 1);
        }
        if (t > DRAIN_END) {   // empty: he throws it away
            drop(); prey.setDeltaMovement(BodyPart.offset(yBodyRot, 0, 0.35, 1.2)); prey.hurtMarked = true; playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.6F);
        }
    }
    private static void carry(LivingEntity prey, Vec3 to) {
        if (prey instanceof ServerPlayer player) player.teleportTo(to.x, to.y, to.z); else prey.setPos(to);
        prey.setDeltaMovement(Vec3.ZERO); prey.fallDistance = 0; prey.hurtMarked = true;
    }
    private void drop() {
        if (held != null && level() instanceof ServerLevel server && server.getEntity(held) instanceof LivingEntity prey) prey.fallDistance = 0;
        held = null;
    }
    boolean holds(Entity entity) { return entity.getUUID().equals(held); }

    // --- Cocoon: shut in his wings he keeps every blow, and gives them back to whoever would not stop ---
    private void tickCocoon(ServerLevel server) {
        if (castTicks == COCOON_SHUT) playSound(SoundEvents.ENDER_DRAGON_FLAP, 2.5F, 0.4F);
        if (castTicks % 14 == 0) playSound(SoundEvents.WARDEN_HEARTBEAT, 2.5F, 0.7F + castTicks * 0.004F);
        if (castTicks < LENGTH[COCOON]) return;
        if (absorbed.isEmpty()) finish(15); else begin(BURST, 0);
    }
    private void absorb(DamageSource source, float damage) {
        if (source.getEntity() instanceof LivingEntity attacker && BossTargeting.validVictim(this, attacker)) {
            var kept = absorbed.computeIfAbsent(attacker.getUUID(), id -> new Absorbed()); kept.damage += damage; kept.last = tickCount;
        }
        if (level() instanceof ServerLevel server) server.sendParticles(BLOOD, getX(), getY() + 3, getZ(), 10, 1, 1.4, 1, 0);
        playSound(SoundEvents.HONEY_BLOCK_BREAK, 2, 0.5F);
    }
    /** The wings burst open: each one who was still striking at the end gets its own blows back as spikes. Whoever had stopped gets nothing. */
    private void burst(ServerLevel server) {
        for (var entry : absorbed.entrySet()) {
            Absorbed kept = entry.getValue();
            if (tickCount - kept.last > 30 + BURST_AT || !(server.getEntity(entry.getKey()) instanceof LivingEntity victim) || !victim.isAlive() || victim.distanceToSqr(this) > 48 * 48) continue;
            float damage = Math.min(kept.damage, skill("cocoon_return")) / 2; Vec3 velocity = tactics.velocity(victim);
            for (int i = 0; i < 4; i++) {
                Vec3 at = victim.position().add(velocity.scale(i * 4)).add(i == 0 ? Vec3.ZERO : new Vec3(random.nextGaussian() * 0.8, 0, random.nextGaussian() * 0.8));
                spike(server, KingLurkerEntity.ground(server, at).add(0, 0.05, 0), Direction.UP, 6 + i * 3, Math.max(20, damage));
            }
        }
        absorbed.clear();
        for (LivingEntity victim : victims(5, e -> flatDistance(e) <= 5 + e.getBbWidth() / 2)) { Vec3 out = away(position(), victim).scale(1.2); victim.push(out.x, 0.4, out.z); victim.hurtMarked = true; }
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 3, getZ(), 120, 1.4, 1.6, 1.4, 0.4);
        playSound(UCDM.SCATHRAX_SPLASH.get(), 4, 0.5F); playSound(UCDM.SCATHRAX_SPIKE.get(), 3, 0.8F);
    }

    // --- Frenzy of Thirst: faster and fed by every wound, but he withers when nothing bleeds ---
    private void tickFrenzyCast(ServerLevel server) {
        if (castTicks == FRENZY_AT) {
            entityData.set(FRENZIED, true); lastLanded = tickCount;
            var speed = getAttribute(Attributes.MOVEMENT_SPEED); if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(THIRST, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            server.sendParticles(BLOOD, getX(), getY() + 4, getZ(), 120, 1.4, 1.8, 1.4, 0); server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 4, getZ(), 80, 0.6, 0.8, 0.6, 0.5);
            for (LivingEntity victim : victims(5, e -> flatDistance(e) <= 5 + e.getBbWidth() / 2)) { Vec3 out = away(position(), victim); victim.push(out.x, 0.35, out.z); victim.hurtMarked = true; }
            playSound(UCDM.SCATHRAX_DEATH.get(), 4, 1.5F); playSound(SoundEvents.WARDEN_HEARTBEAT, 4, 1);
        }
        if (castTicks >= LENGTH[FRENZY]) finish(5);
    }
    private void tickFrenzy() {
        if (!frenzied()) return;
        if (getHealth() > getMaxHealth() * 0.5F || !passive("thirst_frenzy")) { calm(); return; }   // sated
        int dry = tickCount - lastLanded;
        if (dry > 100 && dry % 10 == 0 && getTarget() != null && emergeTicks == 0) setHealth(Math.max(1, getHealth() - getMaxHealth() * 0.01F));
    }
    private void calm() {
        entityData.set(FRENZIED, false);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED); if (speed != null) speed.removeModifier(THIRST);
    }

    // --- Scent of Blood ---
    /** Whoever is under half its health near him smells of blood: no wall hides it. */
    boolean scents(Entity entity) { return passive("blood_scent") && entity instanceof LivingEntity victim && victim.isAlive() && victim.getHealth() < victim.getMaxHealth() * 0.5F && victim.level() == level() && distanceToSqr(victim) <= SCENT_RANGE * SCENT_RANGE; }
    /** The hunted hear their own hearts, faster the nearer he is. */
    private void scent(ServerLevel server, LivingEntity target) {
        if (isNoAi() || !passive("blood_scent")) return;
        for (ServerPlayer player : server.players()) {
            if (!scents(player) || !BossTargeting.validVictim(this, player)) continue;
            double distance = distanceTo(player); int beat = distance < 12 ? 15 : distance < 26 ? 25 : 35;
            if (tickCount % beat == 0) player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.6F, distance < 12 ? 1.1F : 0.9F);
        }
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target) || scents(target); }

    // --- Black Blood Absorption ---
    /** Victims' pools within 24 blocks are drained: their blood streams into Scathrax and heals him. */
    private void absorbPools(ServerLevel server) {
        if (!passive("black_blood_absorption") || passing()) return;
        Vec3 into = chest();
        for (BloodPoolEntity pool : server.getEntitiesOfClass(BloodPoolEntity.class, getBoundingBox().inflate(24), p -> p.absorbable() && !p.reserved() && p.distanceToSqr(this) <= 24 * 24)) {
            heal(skill("pool_absorption") / 2);
            for (int i = 0; i < 6; i++) {
                Vec3 from = pool.position().add(random.nextGaussian() * pool.radius() * 0.4, 0.2, random.nextGaussian() * pool.radius() * 0.4), v = into.subtract(from).scale(0.08);
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1);
            }
            pool.shrink(0.85F);
        }
    }
    /** Every victim of Scathrax or of his husks melts into a pool of black blood, which he keeps a while to raise unless he needs to drink it now. */
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity(); Entity killer = event.getSource().getEntity();
        if (!(victim.level() instanceof ServerLevel server) || victim instanceof ScathraxEntity || victim instanceof BloodHuskEntity) return;
        ScathraxEntity scathrax = killer instanceof ScathraxEntity boss ? boss : killer instanceof BloodHuskEntity husk ? husk.master(server) : null;
        if (scathrax == null) return;
        var pool = UCDM.BLOOD_POOL.get().create(server); if (pool == null) return;
        Vec3 at = BossMovement.nearbyLanding(server, victim, victim.position());
        at = at == null ? victim.position() : at;
        pool.setup(Direction.UP, Math.max(1F, victim.getBbWidth() * 0.9F + 0.6F), 1200, true, scathrax);
        if (passive("husks") && BossCategory.of(victim) == null && victim.getBbHeight() <= 4.5F) {
            boolean thirsty = scathrax.getHealth() < scathrax.getMaxHealth() * 0.4F && !scathrax.cautious;
            pool.remember(victim, !scathrax.isNoAi() && !thirsty && scathrax.husks(server) < MAX_HUSKS ? RESERVED_TICKS : 0);
        }
        pool.moveTo(at.x, at.y + 0.05, at.z); server.addFreshEntity(pool);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 40, victim.getBbWidth() * 0.5, victim.getBbHeight() * 0.4, victim.getBbWidth() * 0.5, 0.1);
    }

    // --- Reaching the target ---
    /** A quick swipe of one arm, then the other, without breaking his stride: what stands in the way gives as the claw goes through it. */
    static final byte CLEAR_EVENT = 91, CLEAR_LEFT_EVENT = 92;
    static final int CLEAR_AT = 4, CLEAR_EVERY = 8;
    private int clearing;
    private boolean clearSide;
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (clearing > 0) { if (--clearing == 0) clear(server, target); return; }
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        if (server.noCollision(this, ahead.deflate(0.00001)) && (clearAttackPath(target) || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + CLEAR_EVERY; clearing = CLEAR_AT; clearSide = !clearSide;
        level().broadcastEntityEvent(this, clearSide ? CLEAR_EVENT : CLEAR_LEFT_EVENT); playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
    }
    private void clear(ServerLevel server, LivingEntity target) {
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB cut = getBoundingBox().expandTowards(direction.scale(2)).inflate(0.3, 0, 0.3);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 40) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) broken++;
        }
        if (broken > 0) { Vec3 at = position().add(direction.scale(2)); server.sendParticles(BloodPoolEntity.BLACK_BLOOD, at.x, at.y + 3, at.z, 20, 1, 1, 1, 0.1); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.4F, 0.5F); }
    }

    // --- The heart, damage, passives and sounds ---
    /** Whether his ribs are open now, with the heart beating between them. */
    public boolean heartBare() {
        int t = castTicks();
        return switch (cast()) {
            case JET -> t > 10 && t < JET_END; case SPEARS -> t > 10 && t < 52; case GREAT -> t > 10 && t < GREAT_THROW; case TENTACLES -> t > 8 && t < 32; case RAIN -> t > 14 && t < 36;
            case DRAIN -> t > DRAIN_START && t < DRAIN_END; case FRENZY -> t > 4 && t < 30; case STAGGER -> t > 6 && t < 44; default -> false;
        };
    }
    /** Whether that blow went between his open ribs: what the attacker was looking at, or where the projectile was going. */
    private boolean piercesHeart(DamageSource source) {
        if (!heartBare() || !(source.getDirectEntity() instanceof Entity direct)) return false;
        Vec3 from, way;
        if (direct instanceof Projectile projectile) { way = projectile.getDeltaMovement(); if (way.lengthSqr() < 1e-4) return false; way = way.normalize(); from = projectile.position().subtract(way.scale(3)); }
        else if (direct == source.getEntity() && direct instanceof LivingEntity attacker) { from = attacker.getEyePosition(); way = attacker.getViewVector(1); }
        else return false;
        Vec3 to = chest().subtract(from); double along = to.dot(way);
        return along > 0 && along < 9 && to.subtract(way.scale(along)).lengthSqr() < 0.65 * 0.65;
    }
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, damage);
        if (passing()) return false;   // inside the pool
        Entity attacker = source.getEntity();
        if (attacker instanceof BloodHuskEntity husk && husk.serves(this)) return false;
        if (passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL)
                || source.is(DamageTypes.CACTUS) || attacker instanceof ScathraxEntity || source.getDirectEntity() instanceof BloodSpearEntity)) return false;
        if (level().isClientSide) return super.hurt(source, damage);
        if (cast() == COCOON && castTicks >= COCOON_SHUT && attacker != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) { absorb(source, damage); return false; }
        boolean heart = piercesHeart(source); float before = getHealth();
        if (!super.hurt(source, heart ? damage * 2 : damage)) return false;
        BossTargeting.revealAggressor(this, source);
        float lost = before - getHealth(); pressure += lost;
        if (attacker instanceof LivingEntity foe) tactics.suffered(foe, source, lost);
        if (!isAlive()) return true;
        if (heart) {
            Vec3 at = chest();
            if (level() instanceof ServerLevel server) { server.sendParticles(BLOOD, at.x, at.y, at.z, 30, 0.25, 0.25, 0.25, 0); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.4); }
            playSound(SoundEvents.WARDEN_HEARTBEAT, 3, 1.5F); playSound(SoundEvents.PLAYER_ATTACK_CRIT, 2, 0.6F);
            if (cast() != STAGGER && (heartDamage += lost) >= skill("heart_break")) { stagger(); return true; }
        }
        if (held != null && (drainDamage += lost) >= skill("drain_break")) stagger();   // it hurt too much to go on drinking
        return true;
    }
    private void stagger() {
        endCast(); begin(STAGGER, 0); playSound(UCDM.SCATHRAX_HURT.get(), 4, 0.6F);
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public boolean isPushable() { return !isCasting() && super.isPushable(); }
    @Override protected SoundEvent getAmbientSound() { return UCDM.SCATHRAX_AMBIENT.get(); }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected float getSoundVolume() { return 2.2F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.SCATHRAX_HURT.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // his steps sound when the feet come down
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 25) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "scathrax"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void die(DamageSource source) {
        if (!level().isClientSide) { emergeTicks = 0; endCast(); rainTicks = 0; entityData.set(RAINING, false); entityData.set(ATTACK, 0); entityData.set(DODGE, 0); dodgeTicks = 0; }
        super.die(source);
    }
    @Override public void remove(RemovalReason reason) { pursuit.clear(); if (reason.shouldDestroy()) { finishPortal(); dropSpears(); } bossBar.removeAllPlayers(); super.remove(reason); }

    // --- Client: what the renderer needs to keep the feet where the ground is ---
    public int castStarted = -100, attackStarted = -100, dodgeStarted = -100, landStarted = -100;
    final BossFall fall = new BossFall();
    private static final float WALK_STRIDE = PATHS.stride("walk"), RUN_STRIDE = PATHS.stride("run");
    private float stride, strideO, gait, gaitO, pace, paceO, acting, actingO, falling, fallingO, fury, furyO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float falling(float partial) { return Mth.lerp(partial, fallingO, falling); }
    /** How much the blood all over him burns with his frenzy. */
    public float fury(float partial) { return Mth.lerp(partial, furyO, fury); }
    private void animateSteps() {
        strideO = stride; gaitO = gait; paceO = pace; actingO = acting; fallingO = falling; furyO = fury;
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo);
        boolean busy = acting() != null, grounded = onGround() || isNoGravity() || isInWater() || isInLava();
        if (moved > 3) moved = 0;
        fall.track(getY(), busy || grounded);
        if (fall.strikes(grounded && !busy)) landStarted = tickCount;
        acting = Mth.approach(acting, busy ? 1 : 0, busy ? 0.34F : 0.2F);
        falling = Mth.approach(falling, fall.seen() ? 1 : 0, 0.34F);
        fury = Mth.approach(fury, frenzied() ? 1 : 0, 0.1F);
        pace = Mth.approach(pace, Math.min(1, moved / 0.05F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.17F : 0.22F) ? 1 : 0, 0.2F);
        float before = stride;
        stride += moved / Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        if (grounded && !busy && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) {   // a clawed foot comes down
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.SCULK_BLOCK_STEP, SoundSource.HOSTILE, 1.4F, 0.5F, false);
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 0.5F, 0.8F, false);
        }
    }
    /** When he last swiped at what was in his way, and with which arm. */
    public int clearStarted = -100;
    public boolean clearsLeft;
    @Override public void handleEntityEvent(byte id) {
        if (id == BossFall.EVENT) fall.announce();
        else if (id == CLEAR_EVENT || id == CLEAR_LEFT_EVENT) { clearStarted = tickCount; clearsLeft = id == CLEAR_LEFT_EVENT; }
        else super.handleEntityEvent(id);
    }
    /** From one pool to another he is never seen on the way, and inside one he follows it without delay. */
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        if (distanceToSqr(x, y, z) > 25) moveTo(x, y, z, yaw, pitch);
        int cast = cast();
        super.lerpTo(x, y, z, yaw, pitch, cast == PORTAL || cast == PORTAL_OUT || cast == PORTAL_DIVE || cast == ARRIVE ? 1 : steps);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && cast() != 0) castStarted = tickCount;
        if (ATTACK.equals(key) && attack() != 0) attackStarted = tickCount;
        if (DODGE.equals(key) && dodgeKind() != 0) dodgeStarted = tickCount;
    }
    private void clientTick() {
        animateSteps();
        if (submerged()) return;
        // Black blood forever seeping from him: from his beak, his claws and the hem of his wings.
        if (random.nextInt(3) == 0) drip(random.nextInt(3) == 0 ? "bico" : random.nextBoolean() ? "garra_d" : "garra_e", BloodPoolEntity.BLACK_BLOOD);
        if (random.nextInt(4) == 0) { Vec3 hem = onWorld(random.nextBoolean() ? "asa_d" : "asa_e"); level().addParticle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, hem.x + random.nextGaussian() * 0.3, hem.y - random.nextDouble(), hem.z + random.nextGaussian() * 0.3, 0, 0, 0); }
        if (frenzied()) for (int i = 0; i < 2; i++) level().addParticle(BLOOD, getRandomX(0.6), getY() + 1 + random.nextDouble() * 5, getRandomZ(0.6), 0, 0.06, 0);
        if (heartBare()) {
            if (castTicks() % 12 == 0) level().playLocalSound(getX(), getY() + 4, getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.6F, 1.3F, false);
            if (random.nextInt(2) == 0) drip("coracao", BLOOD);
        }
        if (cast() == GLIDE && castTicks() > GLIDE_START && castTicks() < GLIDE_END) for (String wing : new String[]{"asa_d", "asa_e"}) drip(wing, BloodPoolEntity.BLACK_BLOOD);
    }
    private void drip(String point, DustParticleOptions blood) { Vec3 at = onWorld(point); level().addParticle(blood, at.x + random.nextGaussian() * 0.12, at.y + random.nextGaussian() * 0.12, at.z + random.nextGaussian() * 0.12, 0, -0.05, 0); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        if (frenzied()) tag.putBoolean("Frenzied", true);
        if (emergeSurface != null) { tag.putInt("EmergeTicks", emergeTicks); tag.putDouble("EmergeX", emergeSurface.x); tag.putDouble("EmergeY", emergeSurface.y); tag.putDouble("EmergeZ", emergeSurface.z); }
        if (portalStart != null) {   // saved inside a portal: come back out on solid ground
            Vec3 safe = portalExit != null && (cast() != PORTAL || castTicks > PORTAL_SINK) ? portalExit : portalStart;
            tag.putDouble("PortalSafeX", safe.x); tag.putDouble("PortalSafeY", safe.y); tag.putDouble("PortalSafeZ", safe.z);
        }
        if (cast() == GLIDE) tag.putBoolean("Gliding", true);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        if (tag.getBoolean("Frenzied")) {
            entityData.set(FRENZIED, true); var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(THIRST, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        if (tag.contains("EmergeX")) {   // saved mid-emergence: finish climbing out of the pool
            emergeTicks = tag.getInt("EmergeTicks"); emergeSurface = new Vec3(tag.getDouble("EmergeX"), tag.getDouble("EmergeY"), tag.getDouble("EmergeZ"));
            if (emergeTicks > 0) { noPhysics = true; setNoGravity(true); mouth(emergeSurface.y); entityData.set(CAST, ARRIVE); castTicks = EMERGE_TICKS - emergeTicks; } else { setPos(emergeSurface); emergeSurface = null; }
        }
        if (tag.contains("PortalSafeX")) { setPos(tag.getDouble("PortalSafeX"), tag.getDouble("PortalSafeY"), tag.getDouble("PortalSafeZ")); setNoGravity(false); noPhysics = false; }
        if (tag.getBoolean("Gliding")) setNoGravity(false);
    }
}
