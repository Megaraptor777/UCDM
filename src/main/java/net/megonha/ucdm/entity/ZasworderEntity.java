package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.RustPortalPayload;
import net.megonha.ucdm.network.DreadLookPayload;
import net.megonha.ucdm.network.SlashVisualPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Zasworder, the Primordial Demon of the Rusted Blade. Each attack and skill has its own animation (Recursos/zasworder) and acts
 * on the beat of it: the blades hurt when they pass, the cuts leave from them. At 40% of his life rust begins to run down his
 * body: he moves faster and his cuts come in pairs.
 */
public class ZasworderEntity extends Monster implements Releases.Caster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.ZASWORDER, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.ZASWORDER_DEATH.get(); }

    /** The renderer draws the model 1.65 times its size: 6 blocks up to the horns, 9 from the snout to the tip of the tail. */
    public static final float SCALE = 1.65F;
    private static final ModelPaths PATHS = new ModelPaths("zasworder");

    // --- Skills ---
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(ZasworderEntity.class, EntityDataSerializers.INT);
    /** Which of a skill's two animations plays: the upright Rust Slash, the double Primordial Slash. */
    private static final EntityDataAccessor<Boolean> VARIANT = SynchedEntityData.defineId(ZasworderEntity.class, EntityDataSerializers.BOOLEAN);
    static final int TELEPORT = 1, SLASH = 2, DREAD = 3, JUMP = 4, PRIMORDIAL = 5, HARVEST = 7, COUNTER = 8, MAGNET = 9, RUSH = 10, PHASE = 11, RIPOSTE = 12, STUNNED = 13;
    /** Summoning: he tears himself out of the rusted golem over EMERGE_TICKS (not a regular, cooled-down skill). */
    static final int EMERGE = 6, EMERGE_TICKS = 80;
    private static final int ABILITIES = 14;
    /** Ticks each skill's animation lasts (the leap ends JUMP_RECOVERY ticks after it lands). */
    private static final int[] CAST_LENGTH = {0, 50, 40, 62, Integer.MAX_VALUE, 84, EMERGE_TICKS, 42, 34, 60, 48, 46, 18, 40};
    static final float PORTAL_RADIUS = 3.3F;
    static final int PORTAL_SUNK = 20, PORTAL_RISE = 24, PORTAL_CUT = 34, SLASH_LOCK = 8, DREAD_ROAR = 20, DREAD_DASH = 40, DREAD_CUT = 46, JUMP_LAUNCH = 20, JUMP_FLIGHT = 40, JUMP_RECOVERY = 22,
            PRIMORDIAL_RELEASE = 60, PRIMORDIAL_SECOND = 76, HARVEST_STAB = 14, HARVEST_BURST = 25, GUARD_START = 4, RIPOSTE_CUT = 4, PHASE_ROAR = 24, MAGNET_START = 10, MAGNET_END = 52;
    static final int[] SLASHES = {20, 30}, RUSH_CUTS = {12, 17, 22, 27, 32, 37};
    /** The landing animation begins with him still in the air: the blades bite the ground two ticks into it. */
    public static final int LAND_CONTACT = 2;
    // Destructive reach of the Rust Slash, of each Super Jump slash and of the cut out of the portal; the blade cuts
    // BLADE_HALF_WIDTH to each side and CUT_HALF_THICKNESS above/below its plane.
    static final int SLASH_REACH = 28, JUMP_SLASH_REACH = 14, RISING_REACH = 14, RUSH_REACH = 40, RUSH_TARGETS = 4, HARVEST_RANGE = 48, MAGNET_RANGE = 24;
    static final double BLADE_HALF_WIDTH = 4, CUT_HALF_THICKNESS = 1, HARVEST_RADIUS = 2;
    static final int PRIMORDIAL_RADIUS = 50, MAX_SCARS = 96;
    /** The Primordial ring hurts only what crosses this band above his feet: jump over it, or duck in a ditch two blocks deep. */
    static final double RING_LOW = 0.3, RING_HIGH = 1.0;

    // --- Physical attacks ---
    public static final int SWEEP = 1, SHEARS = 2, HOOKS = 3;
    private static final int[] ATTACK_LENGTH = {0, 18, 20, 19}, ATTACK_HIT = {0, 8, 9, 8};
    /** How far from the middle of his body the blades and the hooks reach. */
    public static final double BLADE_REACH = 4.4, HOOK_REACH = 3.7;
    /** The attack under way (0: none), negative when mirrored: the sweep with the right blade. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(ZasworderEntity.class, EntityDataSerializers.INT);
    private int attackTicks, attackCooldown;
    private boolean followUp;

    private static final DustParticleOptions RUST_DUST = new DustParticleOptions(new Vector3f(0.72F, 0.34F, 0.14F), 1.6F), AIM_DUST = new DustParticleOptions(new Vector3f(0.95F, 0.42F, 0.12F), 1.3F);
    private static ParticleOptions rustChips() { return new BlockParticleOption(ParticleTypes.BLOCK, UCDM.RUSTED_METAL.get().defaultBlockState()); }
    private static final ResourceLocation FURY_SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "rust_fury");
    /** Below this share of his life the second phase begins; it only ends if he heals well above it. */
    public static final float FURY_HEALTH = 0.4F;

    private final BodyPart head = new BodyPart(this, 1.5F, 1.3F), neck = new BodyPart(this, 1.4F, 1.6F), tail = new BodyPart(this, 1.2F, 1.1F), tailEnd = new BodyPart(this, 1F, 0.8F);
    private final BodyPart[] parts = {head, neck, tail, tailEnd};
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_20);
    private final int[] cooldowns = new int[ABILITIES];
    private final ArrayDeque<BlockPos> cutBlocks = new ArrayDeque<>(), rustDeposits = new ArrayDeque<>();
    /** The ground the portals of before 0.70.1 painted over: only from worlds saved in the middle of one, to put it back. */
    private final Map<BlockPos, BlockState> portalBlocks = new HashMap<>();
    /** The rusted metal his slashes left, oldest first: what the Rust Harvest makes burst. */
    private final LinkedHashSet<BlockPos> scars = new LinkedHashSet<>();
    private final List<Ring> rings = new ArrayList<>();
    /** Who the skill under way has already rusted or hurt: it corrodes one piece of each victim, however many cuts it lands. */
    private final Set<Entity> struck = new HashSet<>();
    private final List<Aim> aims = new ArrayList<>();
    private int castTicks, globalCooldown = 60, flightTicks, jumpImpact, meleeHurt;
    private Vec3 portalStart, portalDestination, jumpStart, jumpDestination, aim, dashStep = Vec3.ZERO;
    private boolean movementWasNoGravity, furious;
    private double jumpHeight;
    private LivingEntity counterTarget;
    private final BossPursuitActivity pursuitActivity = new BossPursuitActivity();

    private record Aim(LivingEntity target, Vec3 point) { }
    /** One Primordial Slash on its way out. */
    private static final class Ring {
        final Vec3 center; final Set<Entity> hit = new HashSet<>(); int age, column;
        Ring(Vec3 center) { this.center = center; }
    }

    public ZasworderEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 750;
        setPersistenceRequired();
        Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2000)
                .add(Attributes.ATTACK_DAMAGE, 180).add(Attributes.ARMOR, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }

    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0);
        builder.define(VARIANT, false);
        builder.define(ATTACK, 0);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0 && attack() == 0) {
            @Override protected void checkAndPerformAttack(LivingEntity target) {
                if (attack() != 0 || cast() != 0 || attackCooldown > 0 || !getSensing().hasLineOfSight(target) || flatDistance(target) > BLADE_REACH - 0.4 + target.getBbWidth() / 2 || !level(target)) return;
                if (ahead(target) < 0.6) turnTo(target, 12); else startAttack(chooseAttack(target), target);
            }
        });
    }

    // --- Where the model is ---
    /** The skill under way (0: none), and the physical attack. */
    public int cast() { return entityData.get(CAST); }
    public int attack() { return Math.abs(entityData.get(ATTACK)); }
    public boolean isEmerging() { return cast() == EMERGE; }
    /** The animation that moves the whole body, or null when none does: the name the renderer plays it by. */
    @Nullable public String acting() {
        switch (attack()) {
            case SWEEP: return entityData.get(ATTACK) > 0 ? "golpe" : "golpe_m"; case SHEARS: return "tesoura"; case HOOKS: return "rasga";
            default: break;
        }
        return switch (cast()) {
            case TELEPORT -> "portal"; case SLASH -> entityData.get(VARIANT) ? "corte_v" : "corte_h"; case DREAD -> "pavor"; case PRIMORDIAL -> entityData.get(VARIANT) ? "primordial_2" : "primordial";
            case EMERGE -> "emergir"; case HARVEST -> "colheita"; case COUNTER -> "guarda"; case MAGNET -> "magnetismo"; case RUSH -> "cleave_rush"; case PHASE -> "fase"; case RIPOSTE -> "contra_golpe"; case STUNNED -> "atordoado";
            case JUMP -> (level().isClientSide ? jumpLanded != 0 : jumpImpact > 0) ? "salto_pouso" : actingSince() < JUMP_LAUNCH + 2 ? "salto" : "salto_ar";
            default -> null;
        };
    }
    private int actingSince() { return level().isClientSide ? tickCount - (attack() != 0 ? attackStarted : castStarted) : attack() != 0 ? attackTicks : castTicks; }
    /** How far into {@code animation}, the one from {@link #acting()}, he is, in ticks. */
    public int actingTicks(String animation) {
        return switch (animation) {
            case "salto_pouso" -> level().isClientSide ? tickCount - jumpLanded : castTicks - jumpImpact + LAND_CONTACT;
            case "salto_ar" -> actingSince() - JUMP_LAUNCH - 2;
            default -> actingSince();
        };
    }
    /** How big he is drawn as he comes out of the golem: small enough to fit inside it, then unfolding to his size. */
    public float emerged(float partial) {
        if (!isEmerging()) return 1;
        float t = Mth.clamp((tickCount - castStarted + partial - 6) / 44F, 0, 1);
        return 0.34F + 0.66F * (1 - (1 - t) * (1 - t) * (1 - t));
    }
    /** 0 standing or walking, 1 running low: where his hitboxes are when nothing else moves him. */
    private float lowered;
    private Vec3 onModel(String point) {
        String animation = acting();
        if (animation != null) return PATHS.at(animation, point, actingTicks(animation));
        Vec3 calm = PATHS.at("idle", point, tickCount);
        return lowered <= 0 ? calm : calm.lerp(PATHS.at("run", point, tickCount), lowered);
    }
    /** That point of the model (a blade's tip or edge, a hook, the mouth) in the world. */
    private Vec3 at(String point) { Vec3 at = onModel(point); return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z)); }
    private void placeParts() {
        lowered = Mth.approach(lowered, Math.hypot(getX() - xo, getZ() - zo) > 0.19 && acting() == null ? 1 : 0, 0.2F);
        place(head, "cabeca"); place(neck, "pescoco"); place(tail, "cauda_1"); place(tailEnd, "cauda_2");
    }
    private void place(BodyPart part, String point) { Vec3 at = onModel(point); part.place(at.x, at.y, at.z); }
    @Override public void aiStep() { super.aiStep(); placeParts(); }

    // --- Every tick ---
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuitActivity.clear(); finishMovement(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName());
        bossBar.setProgress(getHealth() / getMaxHealth());
        BossTargeting.validateCurrent(this);
        if (tickCount % 20 == 0) { heal(Config.ZASWORDER.regeneration()); BossTargeting.acquire(this, server); }
        if (Config.ZASWORDER.passive("oxidation") && tickCount % 5 == 0) PrimordialOxidation.touchingItems(this);
        PrimordialEnergy.during(Release.METAL, () -> tickRings(server));
        processCuts(server);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i] = Math.max(0, cooldowns[i] - (furious && tickCount % 2 == 0 ? 2 : 1));
        if (globalCooldown > 0) globalCooldown--;
        if (attackCooldown > 0) attackCooldown--;
        if (meleeHurt > 0) meleeHurt--;
        if (furious && tickCount % 4 == 0) server.sendParticles(rustChips(), getX(), getY() + 3.2, getZ(), 2, 0.8, 1, 0.8, 0.02);
        LivingEntity target = getTarget();
        pursuitActivity.update(this, target);
        if (cast() == 0 && attack() == 0) updateFury();
        fall.lands(this, cast() != 0 || attack() != 0 || onGround() || isNoGravity() || isInWater() || isInLava());
        if (attack() != 0) { getNavigation().stop(); tickAttack(server); }
        else if (cast() != 0) { getNavigation().stop(); tickCast(server, target); }
        else if (!isNoAi() && target != null && BossTargeting.validVictim(this, target) && tickCount % 10 == 0 && globalCooldown == 0) chooseAbility(target);
    }
    /** The second phase: 40% of his life left. */
    public boolean isFurious() { return furious; }
    private void updateFury() {
        float health = getHealth() / getMaxHealth();
        if (!furious && health <= FURY_HEALTH) { setFurious(true); if (!isNoAi()) begin(PHASE, 0); }
        else if (furious && health > FURY_HEALTH + 0.15F) setFurious(false);
    }
    private void setFurious(boolean value) {
        furious = value;
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(FURY_SPEED);
        if (value) speed.addTransientModifier(new AttributeModifier(FURY_SPEED, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    // --- Aiming ---
    private double flatDistance(Entity entity) { return Math.hypot(entity.getX() - getX(), entity.getZ() - getZ()); }
    /** Neither over his head nor under his feet. */
    private boolean level(Entity entity) { return entity.getY() < getY() + 5 && entity.getY() + entity.getBbHeight() > getY() - 1.5; }
    /** 1 when it is straight ahead of the body, 0 at its side, -1 behind it. */
    private double ahead(Entity entity) {
        Vec3 to = entity.position().subtract(position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1e-4 ? 1 : BodyPart.offset(yBodyRot, 0, 0, 1).dot(to.normalize());
    }
    private void turnTo(Entity target, float most) { turnTo(target.position(), most); }
    private void turnTo(Vec3 point, float most) {
        double dx = point.x - getX(), dz = point.z - getZ();
        if (dx * dx + dz * dz < 0.01) return;
        float yaw = Mth.approachDegrees(yBodyRot, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, most);
        setYRot(yaw); yBodyRot = yaw; setYHeadRot(yaw);
    }
    private List<LivingEntity> victims(ServerLevel server, double radius) {
        return server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), e -> BossTargeting.validVictim(this, e) && distanceToSqr(e) <= radius * radius);
    }

    // --- Physical attacks ---
    private int chooseAttack(LivingEntity target) {
        if (flatDistance(target) <= HOOK_REACH - 0.6 + target.getBbWidth() / 2 && random.nextInt(3) == 0) return HOOKS;
        return random.nextInt(5) < 2 ? SHEARS : SWEEP;
    }
    void startAttack(int kind, @Nullable LivingEntity target) {
        attackTicks = 0; struck.clear();
        followUp = kind == SWEEP && furious;
        entityData.set(ATTACK, kind == SWEEP && random.nextBoolean() ? -kind : kind);
        getNavigation().stop();
        playSound(UCDM.ZASWORDER_BLADE_DRAW.get(), 1.4F, kind == HOOKS ? 0.7F : 1);
    }
    private void tickAttack(ServerLevel server) {
        int kind = attack(), hit = ATTACK_HIT[kind];
        attackTicks++;
        LivingEntity target = getTarget();
        if (target != null && attackTicks < hit - 1) turnTo(target, 12);
        if (attackTicks == hit - 1) playSound(UCDM.ZASWORDER_SLASH_WHOOSH.get(), 1.6F, kind == HOOKS ? 0.8F : 1.1F);
        if (attackTicks == hit) {
            double reach = kind == HOOKS ? HOOK_REACH : BLADE_REACH;
            for (LivingEntity victim : victims(server, reach + 4)) {
                if (flatDistance(victim) > reach + victim.getBbWidth() / 2 || ahead(victim) < (kind == SWEEP ? 0.1 : 0.45) || !level(victim)) continue;
                victim.invulnerableTime = 0;
                doHurtTarget(victim);
                if (kind == HOOKS && !victim.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) { victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.2, 0, 0.2).add(0, -0.4, 0)); victim.hurtMarked = true; }   // dragged down
            }
            for (String point : kind == HOOKS ? new String[]{"gancho_e", "gancho_d"} : kind == SHEARS ? new String[]{"ponta_e", "ponta_d"} : new String[]{entityData.get(ATTACK) > 0 ? "ponta_e" : "ponta_d"}) {
                Vec3 at = at(point);
                server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y + 0.4, at.z, 2, 0.4, 0.2, 0.4, 0);
                server.sendParticles(ParticleTypes.CRIT, at.x, at.y + 0.4, at.z, 10, 0.5, 0.3, 0.5, 0.2);
                server.sendParticles(rustChips(), at.x, at.y + 0.3, at.z, 6, 0.3, 0.2, 0.3, 0.05);
            }
            playSound(UCDM.ZASWORDER_BLADE_RING.get(), 1.2F, 1.1F);
        }
        if (followUp && attackTicks >= hit + 4) {   // the cuts come in pairs: the other blade follows
            followUp = false; attackTicks = 0; struck.clear(); entityData.set(ATTACK, -entityData.get(ATTACK)); return;
        }
        if (attackTicks < ATTACK_LENGTH[kind]) return;
        entityData.set(ATTACK, 0);
        attackTicks = 0; attackCooldown = furious ? 2 : 5;
    }
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) PrimordialOxidation.armor(victim);
        return hit;
    }

    // --- Skills ---
    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        boolean seen = hasLineOfSight(target);
        long near = scars.stream().filter(pos -> pos.distToCenterSqr(target.position()) < 10 * 10).count();
        if ((distance > 24 || !seen || Math.abs(target.getY() - getY()) > 5) && ready(TELEPORT) && random.nextFloat() < 0.65F) begin(TELEPORT, 160);
        else if (near >= 3 && ready(HARVEST) && random.nextFloat() < 0.6F) begin(HARVEST, 200);
        else if (meleeHurt > 0 && distance <= 9 && ready(COUNTER) && random.nextFloat() < 0.4F) begin(COUNTER, 240);
        else if (distance <= PRIMORDIAL_RADIUS && ready(PRIMORDIAL) && random.nextFloat() < 0.12F) begin(PRIMORDIAL, 600);
        else if (distance <= RUSH_REACH && ready(RUSH) && random.nextFloat() < 0.2F) begin(RUSH, 260);
        else if (distance > 6 && distance <= MAGNET_RANGE && PrimordialOxidation.pieces(target) > 0 && ready(MAGNET) && random.nextFloat() < 0.35F) begin(MAGNET, 280);
        else if (distance <= 60 && ready(DREAD) && random.nextFloat() < 0.2F) begin(DREAD, 300);
        else if (distance > 6 && distance <= 96 && ready(JUMP) && random.nextFloat() < 0.3F) begin(JUMP, 200);
        else if (distance <= 24 && ready(SLASH) && random.nextFloat() < 0.45F) begin(SLASH, 120);
    }

    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(ATTACK, 0); attackTicks = 0;
        entityData.set(VARIANT, ability == SLASH ? random.nextBoolean() : ability == PRIMORDIAL && furious);
        entityData.set(CAST, ability);
        castTicks = 0; jumpImpact = 0; aim = null; dashStep = Vec3.ZERO; aims.clear(); struck.clear();
        cooldowns[ability] = cooldown;
        getNavigation().stop();
        if (ability != RIPOSTE && ability != STUNNED) playSound(SoundEvents.WITHER_AMBIENT, 2, 0.65F);
        if (ability == SLASH || ability == JUMP || ability == PRIMORDIAL || ability == COUNTER || ability == RUSH || ability == HARVEST) playSound(UCDM.ZASWORDER_BLADE_DRAW.get(), 2, ability == PRIMORDIAL ? 0.6F : 0.8F);
    }
    private void endCast() {
        entityData.set(CAST, 0);
        globalCooldown = furious ? 18 : 30;
    }

    /** Layered release of a cut: sword sweep, air whoosh and a short metallic ring. Played once per release, not per slash. */
    private void bladeSound(float volume, float pitch) {
        playSound(UCDM.ZASWORDER_SLASH.get(), volume, pitch);
        playSound(UCDM.ZASWORDER_SLASH_WHOOSH.get(), volume, pitch);
        playSound(UCDM.ZASWORDER_BLADE_RING.get(), volume * 0.6F, pitch);
    }

    private void tickCast(ServerLevel server, @Nullable LivingEntity target) {
        castTicks++;
        int ability = cast();
        if (target != null && !target.isAlive()) target = null;
        switch (ability) {
            case TELEPORT -> tickPortal(server, target);
            case SLASH -> tickSlash(server, target);
            case DREAD -> tickDread(server, target);
            case JUMP -> tickJump(server, target);
            case PRIMORDIAL -> tickPrimordial(server);
            case EMERGE -> tickEmerge(server);
            case HARVEST -> tickHarvest(server, target);
            case COUNTER -> tickGuard(server, target);
            case MAGNET -> tickMagnet(server, target);
            case RUSH -> tickRush(server, target);
            case PHASE -> tickPhase(server);
            case RIPOSTE -> tickRiposte(server);
            case STUNNED -> { if (castTicks % 5 == 0) server.sendParticles(ParticleTypes.ENCHANTED_HIT, head.getX(), head.getY() + 1.4, head.getZ(), 6, 0.6, 0.2, 0.6, 0.05); }
            default -> endCast();
        }
        if (cast() == ability && castTicks >= (ability == PRIMORDIAL && entityData.get(VARIANT) ? 100 : CAST_LENGTH[ability])) endCast();
    }

    // --- Teleport: down through a portal, and up out of another already cutting ---
    private void startPortal(ServerLevel server, LivingEntity target) {
        Vec3 facing = target.getLookAngle().multiply(1, 0, 1).normalize();
        if (facing.lengthSqr() < 0.1) facing = new Vec3(0, 0, 1);
        int side = random.nextBoolean() ? 1 : -1;
        Vec3 destination = BossMovement.nearbyLanding(server, this, target.position().add(facing.scale(6 * side)));
        if (destination == null) destination = BossMovement.nearbyLanding(server, this, target.position().add(facing.scale(-6 * side)));
        if (destination == null) { endCast(); return; }
        portalStart = position();
        portalDestination = destination;
        movementWasNoGravity = isNoGravity();
        noPhysics = true;
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        openPortal(server, portalStart, PORTAL_SUNK + 10);
        openPortal(server, portalDestination, PORTAL_CUT + 10);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.55F);
    }
    /** One of the two pits, only drawn: the ground is never touched. It grinds open where he is and, for whoever listens, where he will come out. */
    private void openPortal(ServerLevel server, Vec3 at, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, at.x, at.y, at.z, 160, new RustPortalPayload(at, PORTAL_RADIUS, ticks));
        server.playSound(null, at.x, at.y, at.z, SoundEvents.GRINDSTONE_USE, getSoundSource(), 3, 0.5F);
        server.sendParticles(rustChips(), at.x, at.y + 0.2, at.z, 60, PORTAL_RADIUS * 0.5, 0.1, PORTAL_RADIUS * 0.5, 0.2);
    }
    private void tickPortal(ServerLevel server, @Nullable LivingEntity target) {
        if (castTicks == 1 && portalStart == null) {
            if (target == null) endCast(); else startPortal(server, target);
            return;
        }
        if (portalStart == null) return;   // out already: the animation finishes
        setDeltaMovement(Vec3.ZERO); fallDistance = 0; hurtMarked = true;
        double depth = getBbHeight() + 1;
        if (castTicks <= PORTAL_SUNK) { double t = Mth.clamp((castTicks - 3) / (PORTAL_SUNK - 3.0), 0, 1); setPos(portalStart.add(0, -depth * t * t, 0)); }
        else {
            double t = Mth.clamp((castTicks - PORTAL_RISE) / (double) (PORTAL_CUT - PORTAL_RISE), 0, 1);
            setPos(portalDestination.add(0, -depth * (1 - t) * (1 - t), 0));
            if (target != null) turnTo(target, castTicks < PORTAL_RISE ? 180 : 12);
            if (castTicks >= PORTAL_RISE) server.sendParticles(rustChips(), portalDestination.x, portalDestination.y + 0.2, portalDestination.z, 10, getBbWidth() / 2, 0.1, getBbWidth() / 2, 0.3);
        }
        if (castTicks < PORTAL_CUT) return;
        Vec3 out = portalDestination;
        setPos(out);
        finishMovement();
        playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.65F);
        // the blades tear the air upwards as he comes out: whoever they catch is thrown up with them
        Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1);
        double[] sides = furious ? new double[]{-1.6, 1.6} : new double[]{0};
        for (double side : sides) for (LivingEntity victim : cut(server, position().add(BodyPart.offset(yBodyRot, side, 3, 0.5)), ahead, RISING_REACH, BLADE_HALF_WIDTH, Config.ZASWORDER.skill("rising_cut"), Math.PI / 2, out.y)) {
            victim.setDeltaMovement(victim.getDeltaMovement().add(0, 0.8, 0)); victim.hurtMarked = true;
        }
        bladeSound(3, 1.1F);
    }

    // --- Summoning: out of the rusted golem ---
    /** Called when the ritual summons him: he unfolds out of the golem's body, tearing it from the inside. */
    public void beginEmergence() {
        if (!(level() instanceof ServerLevel)) return;
        entityData.set(CAST, EMERGE); castTicks = 0;
        setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.IRON_GOLEM_DAMAGE, 3, 0.4F); playSound(SoundEvents.WITHER_SPAWN, 1.2F, 0.6F);
    }
    private void tickEmerge(ServerLevel server) {
        setDeltaMovement(0, getDeltaMovement().y, 0); fallDistance = 0;
        if (castTicks % 3 == 0 && castTicks < 54) {
            server.sendParticles(rustChips(), getX(), getY() + 1.5, getZ(), 12, 0.7, 0.9, 0.7, 0.1);
            server.sendParticles(ParticleTypes.CRIT, getX(), getY() + 2, getZ(), 6, 0.8, 1, 0.8, 0.3);
        }
        if (castTicks == 2 || castTicks == 9 || castTicks == 19 || castTicks == 27) { playSound(SoundEvents.IRON_GOLEM_DAMAGE, 2.5F, 0.5F); playSound(UCDM.ZASWORDER_BLADE_RING.get(), 1.5F, 0.6F); }
        if (castTicks == 60) {
            playSound(UCDM.ZASWORDER_AMBIENT.get(), 3, 1); playSound(UCDM.ZASWORDER_BLADE_DRAW.get(), 2, 0.6F);
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 2, 1, 0.5, 1, 0);
        }
    }

    // --- Rust Slash: one blade, then the other ---
    private void tickSlash(ServerLevel server, @Nullable LivingEntity target) {
        for (int release : SLASHES) {
            if (castTicks == release - SLASH_LOCK || aim == null && castTicks < release) aim = target != null ? target.getEyePosition() : position().add(BodyPart.offset(yBodyRot, 0, 2, 12));
            if (castTicks > release || castTicks < release - SLASH_LOCK) continue;
            Vec3 origin = position().add(0, 2.4, 0), direction = aim.subtract(origin);
            direction = direction.lengthSqr() < 0.01 ? BodyPart.offset(yBodyRot, 0, 0, 1) : direction.normalize();
            turnTo(aim, 30);
            boolean upright = entityData.get(VARIANT);
            if (castTicks < release) { warnLine(server, origin, direction, upright && !furious ? 0 : 3); return; }   // locked: whoever leaves the line is safe
            float damage = Config.ZASWORDER.skill("rust_slash");
            if (furious) { slash(server, origin, direction, SLASH_REACH, damage, false, true); slash(server, origin, direction, SLASH_REACH, damage, true, false); }
            else slash(server, origin, direction, SLASH_REACH, damage, upright, true);
            bladeSound(3, upright ? 0.85F : 1);
            return;
        }
        if (target != null && castTicks < SLASHES[1]) turnTo(target, 15);
    }
    /** Where the locked cut will pass, drawn on the ground: a line, or its two edges for a cut that sweeps sideways. */
    private void warnLine(ServerLevel server, Vec3 origin, Vec3 direction, double halfWidth) {
        Vec3 flat = direction.multiply(1, 0, 1);
        if (flat.lengthSqr() < 0.01) return;
        flat = flat.normalize();
        for (double side : halfWidth == 0 ? new double[]{0} : new double[]{-halfWidth, halfWidth})
            for (double d = 2 + castTicks % 2 * 0.6; d <= SLASH_REACH; d += 1.2) {
                double x = origin.x + flat.x * d - flat.z * side, z = origin.z + flat.z * d + flat.x * side;
                server.sendParticles(AIM_DUST, x, groundAt(server, x, z) + 0.12, z, 1, 0, 0, 0, 0);
            }
    }
    private double groundAt(ServerLevel server, double x, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(getY()) + 3, Mth.floor(z));
        for (int i = 0; i < 8 && server.getBlockState(pos).getCollisionShape(server, pos).isEmpty(); i++) pos.move(0, -1, 0);
        return pos.getY() + 1;
    }

    // --- Dread Addiction: whoever is held staring at him gets the dash-cut, which a shield stops ---
    void dread(ServerLevel server) {
        for (LivingEntity victim : victims(server, 60)) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
            victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 80, 2));
            victim.getPersistentData().putUUID("UcdmDreadBoss", getUUID());
            victim.getPersistentData().putLong("UcdmDreadUntil", server.getGameTime() + 80);
            DreadController.lookAt(victim, this);
            if (victim instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, new DreadLookPayload(getId(), 80));
        }
        playSound(SoundEvents.WARDEN_ROAR, 3, 0.7F);
    }
    private void tickDread(ServerLevel server, @Nullable LivingEntity target) {
        if (castTicks == DREAD_ROAR) {
            dread(server);
            Vec3 mouth = at("boca");
            server.sendParticles(ParticleTypes.SONIC_BOOM, mouth.x, mouth.y, mouth.z, 1, 0, 0, 0, 0);
            // the one he will charge: his own target if the dread holds it, or the nearest one held
            counterTarget = target != null && held(target) ? target : victims(server, 40).stream().filter(this::held).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        }
        LivingEntity prey = counterTarget != null && counterTarget.isAlive() && distanceTo(counterTarget) <= 48 ? counterTarget : null;
        if (castTicks < DREAD_ROAR) { counterTarget = null; if (target != null) turnTo(target, 15); return; }
        if (castTicks < DREAD_DASH) { if (prey != null) turnTo(prey, 15); return; }
        if (castTicks == DREAD_DASH) {
            if (prey != null) {
                double distance = Math.max(0, flatDistance(prey) - prey.getBbWidth() / 2 - 2.6);
                turnTo(prey, 180);
                Vec3 to = prey.position().subtract(position());
                dashStep = BodyPart.offset(yBodyRot, 0, 0, distance / (DREAD_CUT - DREAD_DASH)).add(0, Mth.clamp(to.y, -8, 8) / (DREAD_CUT - DREAD_DASH), 0);
            }
            playSound(UCDM.ZASWORDER_SLASH_WHOOSH.get(), 3, 0.6F); playSound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2, 0.6F);
            return;
        }
        if (castTicks <= DREAD_CUT && dashStep != Vec3.ZERO) {
            move(MoverType.SELF, dashStep); setDeltaMovement(Vec3.ZERO); fallDistance = 0; hurtMarked = true;
            server.sendParticles(rustChips(), getX(), getY() + 0.3, getZ(), 14, 1, 0.2, 1, 0.1);
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.4, getZ(), 6, 0.8, 0.2, 0.8, 0.02);
        }
        if (castTicks != DREAD_CUT) return;
        for (LivingEntity victim : victims(server, BLADE_REACH + 5))
            if (flatDistance(victim) <= BLADE_REACH + 0.8 + victim.getBbWidth() / 2 && ahead(victim) > 0.3 && level(victim)) damageVictim(victim, Config.ZASWORDER.skill("dread_cut"));
        Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1), chest = position().add(0, 1.6, 0);
        for (double roll : new double[]{Math.PI / 4, -Math.PI / 4}) show(server, chest, ahead, 6, 3, roll);
        bladeSound(3, 0.95F);
    }
    private boolean held(LivingEntity victim) {
        var data = victim.getPersistentData();
        return data.hasUUID("UcdmDreadBoss") && data.getUUID("UcdmDreadBoss").equals(getUUID());
    }

    // --- Super Jump ---
    private void launchJump(@Nullable LivingEntity target) {
        if (target == null || distanceTo(target) > 96) { endCast(); return; }
        jumpStart = position(); jumpDestination = target.position(); flightTicks = 0;
        jumpHeight = Math.max(0, Math.min(24, level().getMaxBuildHeight() - getBbHeight() - 1 - Math.max(jumpStart.y, jumpDestination.y)));
        movementWasNoGravity = isNoGravity();
        setNoGravity(true); setDeltaMovement(Vec3.ZERO); setOnGround(false);
        playSound(SoundEvents.RAVAGER_ROAR, 2, 0.7F);
    }
    private void tickJump(ServerLevel server, @Nullable LivingEntity target) {
        if (jumpImpact > 0) { if (castTicks >= jumpImpact + JUMP_RECOVERY) endCast(); return; }
        if (jumpStart == null) {
            if (target != null) turnTo(target, 15);
            if (castTicks == JUMP_LAUNCH) launchJump(target);
            else if (castTicks > JUMP_LAUNCH) endCast();
            return;
        }
        flightTicks++;
        setDeltaMovement(Vec3.ZERO); fallDistance = 0; hurtMarked = true;
        if (flightTicks <= JUMP_FLIGHT) {   // a wall in the way only slows him down: he slides up it and goes on over the top
            double progress = flightTicks / (double) JUMP_FLIGHT;
            Vec3 desired = jumpStart.lerp(jumpDestination, progress).add(0, Math.sin(Math.PI * progress) * jumpHeight, 0);
            move(MoverType.SELF, desired.subtract(position()));
        } else move(MoverType.SELF, new Vec3(0, -1.6, 0));   // stopped short by something tall: straight down
        server.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 8, 1, 0.5, 1, 0.04);
        boolean landed = flightTicks > JUMP_FLIGHT / 2 && (onGround() || verticalCollisionBelow) || flightTicks == JUMP_FLIGHT && distanceToSqr(jumpDestination) < 4 || flightTicks > JUMP_FLIGHT + 60;
        if (flightTicks == JUMP_FLIGHT - LAND_CONTACT || landed) level().broadcastEntityEvent(this, (byte) 5);
        if (!landed) return;
        finishMovement();
        jumpImpact = castTicks;
        for (LivingEntity victim : victims(server, 6)) damageVictim(victim, Config.ZASWORDER.skill("jump_impact"));
        // five cuts fanned out around whoever he jumped at
        Vec3 to = target == null ? Vec3.ZERO : target.position().subtract(position()).multiply(1, 0, 1);
        double middle = to.lengthSqr() < 1 ? Math.toRadians(yBodyRot + 90) : Math.atan2(to.z, to.x);
        for (int i = -2; i <= 2; i++) {
            double angle = middle + i * Math.toRadians(to.lengthSqr() < 1 ? 72 : 24);
            Vec3 direction = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            cut(server, position().add(0, 2, 0), direction, JUMP_SLASH_REACH, BLADE_HALF_WIDTH, Config.ZASWORDER.skill("jump_slash"), i % 2 == 0 ? 0 : Math.PI / 2, Double.NEGATIVE_INFINITY);
            if (furious) cut(server, position().add(0, 2, 0), direction, JUMP_SLASH_REACH, BLADE_HALF_WIDTH, Config.ZASWORDER.skill("jump_slash"), i % 2 == 0 ? Math.PI / 2 : 0, Double.NEGATIVE_INFINITY);
        }
        bladeSound(3, 0.9F); playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.6F);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 3, 2, 1, 2, 0);
    }

    /** Ends a portal or a leap, putting back the ground and his weight. */
    private void finishMovement() {
        if (portalStart == null && jumpStart == null) return;
        if (portalStart != null) setPos(portalDestination != null && castTicks > PORTAL_SUNK ? portalDestination : portalStart);
        if (level() instanceof ServerLevel server) {
            portalBlocks.forEach((pos, original) -> {
                if (!server.hasChunkAt(pos)) return;
                BlockState current = server.getBlockState(pos);
                if (current.is(Blocks.BLACK_CONCRETE) || current.is(Blocks.BLACK_WOOL)) server.setBlockAndUpdate(pos, original);
            });
        }
        portalBlocks.clear();
        portalStart = null; portalDestination = null; jumpStart = null; jumpDestination = null;
        noPhysics = false; setNoGravity(movementWasNoGravity); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
    }

    // --- Primordial Slash: a ring that opens from him; it hurts, and opens the ground, only where it passes ---
    private static final int[][] COLUMNS = columns();
    private static int[][] columns() {
        List<int[]> out = new ArrayList<>();
        for (int x = -PRIMORDIAL_RADIUS; x <= PRIMORDIAL_RADIUS; x++) for (int z = -PRIMORDIAL_RADIUS; z <= PRIMORDIAL_RADIUS; z++)
            if (x * x + z * z <= PRIMORDIAL_RADIUS * PRIMORDIAL_RADIUS) out.add(new int[]{x, z});
        out.sort(Comparator.comparingInt(c -> c[0] * c[0] + c[1] * c[1]));
        return out.toArray(new int[0][]);
    }
    private void tickPrimordial(ServerLevel server) {
        if (castTicks < PRIMORDIAL_RELEASE && castTicks % 4 == 0) {   // the air is dragged into the wound-up blades
            double r = 6 * (1 - castTicks / (double) PRIMORDIAL_RELEASE) + 1.5;
            for (int i = 0; i < 10; i++) { double a = i * Math.PI / 5 + castTicks * 0.12; server.sendParticles(RUST_DUST, getX() + Math.cos(a) * r, getY() + 1 + (i % 3) * 0.7, getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0); }
            if (castTicks % 16 == 0) playSound(UCDM.ZASWORDER_BLADE_RING.get(), 2, 0.5F + castTicks * 0.008F);
        }
        if (castTicks == PRIMORDIAL_RELEASE || castTicks == PRIMORDIAL_SECOND && entityData.get(VARIANT)) primordial(server);
    }
    void primordial(ServerLevel server) {
        rings.add(new Ring(position()));
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160,
                new SlashVisualPayload(position().add(0, (RING_LOW + RING_HIGH) / 2, 0), new Vec3(1, 0, 0), PRIMORDIAL_RADIUS, 3, false, true, SlashVisualPayload.VOID));
        bladeSound(5, 0.6F);
    }
    void tickRings(ServerLevel server) {
        rings.removeIf(ring -> {
            double step = PRIMORDIAL_RADIUS / (double) SlashVisualPayload.WIDE_RING_TICKS, from = step * ring.age, to = step * ++ring.age;
            Vec3 c = ring.center;
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(to + 3, 0, to + 3).setMinY(c.y + RING_LOW).setMaxY(c.y + RING_HIGH), e -> BossTargeting.validVictim(this, e))) {
                double distance = Math.hypot(victim.getX() - c.x, victim.getZ() - c.z), half = victim.getBbWidth() / 2;
                if (distance + half < from || distance - half > to || distance > PRIMORDIAL_RADIUS || !ring.hit.add(victim)) continue;
                damageVictim(victim, Config.ZASWORDER.skill("primordial_slash"));
            }
            BlockPos center = BlockPos.containing(c);
            while (ring.column < COLUMNS.length) {
                int[] column = COLUMNS[ring.column];
                if (Math.hypot(column[0], column[1]) > to) break;
                for (int y = 0; y <= 4; y++) cutBlocks.add(center.offset(column[0], y, column[1]));
                ring.column++;
            }
            return to >= PRIMORDIAL_RADIUS;
        });
    }

    // --- Cleave Rush: six waves of cuts thrown at everyone at once ---
    private void tickRush(ServerLevel server, @Nullable LivingEntity target) {
        if (target != null) turnTo(target, 20);
        for (int i = 0; i < RUSH_CUTS.length; i++) {
            if (castTicks == RUSH_CUTS[i] - 3) {   // aimed three ticks ahead: never standing still is what dodges them
                aims.clear();
                List<LivingEntity> prey = victims(server, RUSH_REACH);
                LivingEntity first = target;
                prey.sort(Comparator.comparingDouble(e -> e == first ? -1 : distanceToSqr(e)));
                for (LivingEntity victim : prey.subList(0, Math.min(RUSH_TARGETS, prey.size()))) aims.add(new Aim(victim, victim.getBoundingBox().getCenter()));
            }
            if (castTicks != RUSH_CUTS[i]) continue;
            Vec3 origin = at(i % 2 == 0 ? "fio_e" : "fio_d");
            for (Aim shot : aims) {
                Vec3 direction = shot.point.subtract(origin);
                double distance = direction.length();
                if (distance < 0.5) continue;
                double roll = random.nextDouble() * Math.PI, floor = Math.min(getY(), shot.target.getY());
                int cuts = furious ? 3 : 2;
                for (int n = 0; n < cuts; n++)
                    cut(server, origin, direction, (int) Math.min(RUSH_REACH + 6, distance + 6), 2.2, Config.ZASWORDER.skill("cleave_rush"), roll + n * Math.PI / cuts, floor);
            }
            server.sendParticles(ParticleTypes.CRIT, origin.x, origin.y, origin.z, 14, 0.5, 0.5, 0.5, 0.4);
            playSound(UCDM.ZASWORDER_SLASH.get(), 2.6F, 0.95F + i * 0.07F); playSound(UCDM.ZASWORDER_SLASH_WHOOSH.get(), 2.2F, 1 + i * 0.05F);
        }
    }

    // --- Rust Harvest: the scars he left burst into blades ---
    private void tickHarvest(ServerLevel server, @Nullable LivingEntity target) {
        if (target != null && castTicks < HARVEST_STAB) turnTo(target, 15);
        if (castTicks == HARVEST_STAB) {
            for (String point : new String[]{"ponta_e", "ponta_d"}) { Vec3 at = at(point); server.sendParticles(rustChips(), at.x, getY() + 0.2, at.z, 25, 0.4, 0.2, 0.4, 0.2); }
            playSound(SoundEvents.ANVIL_LAND, 2, 0.5F); playSound(UCDM.ZASWORDER_BLADE_RING.get(), 2.5F, 0.6F);
        }
        if (castTicks >= HARVEST_STAB && castTicks < HARVEST_BURST && castTicks % 2 == 0)   // the warning: every scar about to burst glows
            for (BlockPos pos : liveScars(server)) server.sendParticles(AIM_DUST, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0);
        if (castTicks == HARVEST_BURST) { harvest(server); bladeSound(3, 0.75F); }
    }
    private List<BlockPos> liveScars(ServerLevel server) {
        scars.removeIf(pos -> server.hasChunkAt(pos) && !server.getBlockState(pos).is(UCDM.RUSTED_METAL.get()));
        return scars.stream().filter(pos -> server.hasChunkAt(pos) && pos.distToCenterSqr(position()) <= HARVEST_RANGE * HARVEST_RANGE).toList();
    }
    void harvest(ServerLevel server) {
        Set<Entity> hit = new HashSet<>();
        List<BlockPos> shown = new ArrayList<>();
        for (BlockPos pos : liveScars(server)) {
            Vec3 center = Vec3.atCenterOf(pos);
            server.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            scars.remove(pos);
            server.sendParticles(rustChips(), center.x, center.y, center.z, 12, 0.3, 0.3, 0.3, 0.25);
            if (shown.stream().allMatch(other -> other.distSqr(pos) > 4)) {
                shown.add(pos);
                for (int i = 0; i < 2; i++) show(server, center.subtract(0, 0.5, 0), new Vec3(random.nextDouble() - 0.5, 1.6, random.nextDouble() - 0.5), 4, 1.2, random.nextDouble() * Math.PI);
                server.playSound(null, pos, UCDM.ZASWORDER_SLASH.get(), SoundSource.HOSTILE, 1.4F, 1.2F);
            }
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(HARVEST_RADIUS), e -> BossTargeting.validVictim(this, e)))
                if (victim.getBoundingBox().distanceToSqr(center) <= HARVEST_RADIUS * HARVEST_RADIUS && hit.add(victim)) damageVictim(victim, Config.ZASWORDER.skill("rust_harvest"));
        }
    }

    // --- Counter-Slash: a blow on his guard is given back; a projectile breaks it ---
    private boolean guarding() { return cast() == COUNTER && castTicks >= GUARD_START; }
    private void tickGuard(ServerLevel server, @Nullable LivingEntity target) {
        if (target != null) turnTo(target, 20);
        if (castTicks % 6 == 0) { Vec3 at = at("fio_e").add(at("fio_d")).scale(0.5); server.sendParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, 4, 0.5, 0.6, 0.5, 0.02); }
    }
    private void tickRiposte(ServerLevel server) {
        if (counterTarget != null && castTicks < RIPOSTE_CUT) turnTo(counterTarget, 90);
        if (castTicks != RIPOSTE_CUT) return;
        struck.clear();
        if (counterTarget != null && counterTarget.isAlive() && distanceTo(counterTarget) <= 12) damageVictim(counterTarget, Config.ZASWORDER.skill("counter_slash"));
        Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1);
        for (double roll : new double[]{0.35, -0.35}) show(server, position().add(0, 1.8, 0), ahead, 7, 4, roll);
        bladeSound(3, 1.25F);
        counterTarget = null;
    }

    // --- Corrosive Magnetism: pulls whoever wears metal, harder with each piece ---
    private void tickMagnet(ServerLevel server, @Nullable LivingEntity target) {
        if (target != null) turnTo(target, 10);
        if (castTicks < MAGNET_START || castTicks > MAGNET_END) return;
        if (castTicks % 14 == 11) playSound(SoundEvents.BEACON_AMBIENT, 3, 1.6F);
        Vec3 core = position().add(0, 1.5, 0);
        for (LivingEntity victim : victims(server, MAGNET_RANGE)) {
            int pieces = PrimordialOxidation.pieces(victim);
            Vec3 to = core.subtract(victim.position());
            if (pieces == 0 || to.horizontalDistance() < 3) continue;
            double pull = 0.04 + 0.05 * pieces;
            Vec3 step = to.multiply(1, 0, 1).normalize().scale(pull);
            victim.setDeltaMovement(victim.getDeltaMovement().add(step.x, 0, step.z)); victim.hurtMarked = true;
            Vec3 chest = victim.getBoundingBox().getCenter();
            for (int i = 0; i < pieces; i++) { double u = random.nextDouble(); server.sendParticles(ParticleTypes.ELECTRIC_SPARK, Mth.lerp(u, chest.x, core.x), Mth.lerp(u, chest.y, core.y + 1), Mth.lerp(u, chest.z, core.z), 1, 0.1, 0.1, 0.1, 0); }
        }
        for (ItemEntity item : server.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(MAGNET_RANGE), e -> PrimordialOxidation.metallic(e.getItem()))) {
            item.setDeltaMovement(item.getDeltaMovement().add(core.subtract(item.position()).normalize().scale(0.12))); item.hurtMarked = true;
        }
    }

    // --- Second phase: the rust breaks through ---
    private void tickPhase(ServerLevel server) {
        if (castTicks < PHASE_ROAR && castTicks % 2 == 0) server.sendParticles(rustChips(), getX(), getY() + 2.6, getZ(), 10, 0.9, 1.3, 0.9, 0.05);
        if (castTicks != PHASE_ROAR) return;
        for (LivingEntity victim : victims(server, 10)) {
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
            victim.setDeltaMovement(away.x * 1.3, 0.5, away.z * 1.3); victim.hurtMarked = true;
        }
        playSound(UCDM.ZASWORDER_AMBIENT.get(), 4, 0.7F); playSound(SoundEvents.WARDEN_ROAR, 3, 0.55F); playSound(SoundEvents.IRON_GOLEM_DEATH, 2, 0.5F);
        for (int i = 0; i < 48; i++) { double a = i * Math.PI / 24; server.sendParticles(rustChips(), getX() + Math.cos(a) * 1.5, getY() + 1.5, getZ() + Math.sin(a) * 1.5, 0, Math.cos(a), 0.25, Math.sin(a), 0.9); }
        server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 2, getZ(), 4, 1.5, 1, 1.5, 0);
    }

    // --- Cuts ---
    private void show(ServerLevel server, Vec3 origin, Vec3 direction, double length, double halfWidth, double roll) {
        PacketDistributor.sendToPlayersNear(server, null, origin.x, origin.y, origin.z, 128,
                new SlashVisualPayload(origin, direction.normalize(), (float) length, (float) halfWidth, false, false, SlashVisualPayload.VOID, (float) roll));
    }
    void slash(ServerLevel server, Vec3 origin, Vec3 direction, int length, float damage, boolean vertical, boolean leaveRust) {
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        cut(server, origin, direction, length, BLADE_HALF_WIDTH, damage, vertical ? Math.PI / 2 : 0, Double.NEGATIVE_INFINITY);
        if (leaveRust) rustScar(origin.add(direction.scale(length)), direction, vertical);
    }
    /**
     * A flying cut: it is seen, it opens the terrain on its way (nothing below {@code floor}) and hurts whoever its blade crosses.
     * {@code roll} turns the blade round its path: 0 lying flat, a quarter turn standing. Returns whoever it hurt.
     */
    private List<LivingEntity> cut(ServerLevel server, Vec3 origin, Vec3 direction, int length, double halfWidth, float damage, double roll, double floor) {
        List<LivingEntity> hurt = new ArrayList<>();
        if (direction.lengthSqr() < 0.01) return hurt;
        direction = direction.normalize();
        show(server, origin, direction, length, halfWidth, roll);
        Vec3 sideways = new Vec3(-direction.z, 0, direction.x);
        sideways = sideways.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : sideways.normalize();
        Vec3 up = direction.cross(sideways).normalize();
        Vec3 blade = sideways.scale(Math.cos(roll)).add(up.scale(Math.sin(roll))), normal = direction.cross(blade).normalize();
        double half = halfWidth < BLADE_HALF_WIDTH ? 0.5 : CUT_HALF_THICKNESS;
        var blocks = new LinkedHashSet<BlockPos>();
        for (double distance = 0; distance <= length; distance += 0.5)
            for (double across = -halfWidth; across <= halfWidth + 1e-6; across += 0.5) {
                Vec3 point = origin.add(direction.scale(distance)).add(blade.scale(across));
                for (double thickness = -half; thickness <= half; thickness += 0.5) {
                    Vec3 at = point.add(normal.scale(thickness));
                    if (at.y >= floor) blocks.add(BlockPos.containing(at));
                }
            }
        cutBlocks.addAll(blocks);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin.add(direction.scale(length))).inflate(halfWidth + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(origin);
            double forward = offset.dot(direction);
            double size = Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2;
            if (forward >= -size && forward <= length + size && Math.abs(offset.dot(blade)) <= halfWidth + size && Math.abs(offset.dot(normal)) <= half + 0.25 + size) {
                damageVictim(victim, damage); hurt.add(victim);
            }
        }
        return hurt;
    }

    /**
     * Rust left where the blade stopped, shaped like the cut instead of scattered: a horizontal slash leaves a
     * crescent across its full width, curving forward like the visual blade; a vertical slash leaves a straight
     * gash along its path, where the edge bit into the ground. Each column gets one block on the surface.
     */
    private void rustScar(Vec3 end, Vec3 direction, boolean vertical) {
        Vec3 forward = new Vec3(direction.x, 0, direction.z);
        forward = forward.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : forward.normalize();
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        var columns = new LinkedHashSet<BlockPos>();
        if (vertical) {
            for (double along = -4; along <= 1; along += 0.5) columns.add(BlockPos.containing(end.add(forward.scale(along))));
        } else {
            for (double a = -1; a <= 1.0001; a += 0.5 / BLADE_HALF_WIDTH)
                columns.add(BlockPos.containing(end.add(side.scale(a * BLADE_HALF_WIDTH)).add(forward.scale((1 - a * a) * 1.5))));
        }
        rustDeposits.addAll(columns);
    }

    /** One hit of a skill; the first one each victim takes from it also rusts a piece of its armour. */
    private void damageVictim(LivingEntity victim, float damage) {
        victim.invulnerableTime = 0;
        if (victim.hurt(damageSources().mobAttack(this), damage) && struck.add(victim)) PrimordialOxidation.armor(victim);
    }

    private void processCuts(ServerLevel server) {
        for (int seen = 0, changed = 0; seen < 4096 && changed < 768 && !cutBlocks.isEmpty(); seen++) {
            BlockPos pos = cutBlocks.removeFirst();
            if (!server.hasChunkAt(pos) || portalBlocks.containsKey(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0) { server.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()); changed++; }
        }
        if (!cutBlocks.isEmpty()) return;
        while (!rustDeposits.isEmpty()) {
            BlockPos surface = rustDeposits.removeFirst();
            if (!server.hasChunkAt(surface)) continue;
            // From the scar point, climb out of solid terrain, then drop to the first solid block below.
            for (int i = 0; i < 8 && !server.getBlockState(surface).canBeReplaced(); i++) surface = surface.above();
            for (int i = 0; i < 16 && server.getBlockState(surface).canBeReplaced(); i++) surface = surface.below();
            BlockPos above = surface.above();
            if (!server.getBlockState(surface).canBeReplaced() && server.isEmptyBlock(above) && !server.getBlockState(surface).is(Blocks.BEDROCK)) {
                server.setBlockAndUpdate(above, UCDM.RUSTED_METAL.get().defaultBlockState());
                scars.add(above.immutable());
                if (scars.size() > MAX_SCARS) scars.remove(scars.iterator().next());
            }
        }
    }

    // --- Taking damage ---
    @Override public boolean hurt(DamageSource source, float amount) {
        if (isEmerging() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;   // untouchable while coming out
        if (Config.ZASWORDER.passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.getEntity() instanceof ZasworderEntity)) return false;
        LivingEntity attacker = !level().isClientSide && source.getEntity() instanceof LivingEntity living && BossTargeting.validVictim(this, living) ? living : null;
        boolean melee = attacker != null && source.getDirectEntity() == attacker;
        if (melee && guarding() && distanceTo(attacker) <= 12) {   // caught on the blades, and given back
            if (attacker instanceof ServerPlayer player && !BossProgression.mayFace(player, getType())) return false;
            begin(RIPOSTE, 0); counterTarget = attacker;
            playSound(SoundEvents.SHIELD_BLOCK, 2, 0.6F); playSound(UCDM.ZASWORDER_BLADE_RING.get(), 2.5F, 1.3F);
            return false;
        }
        boolean hit = super.hurt(source, amount);
        if (hit) {
            BossTargeting.revealAggressor(this, source);
            if (melee) { meleeHurt = 100; PrimordialOxidation.weapon(attacker); }
            if (guarding() && source.getDirectEntity() instanceof Projectile) {   // the shot goes through the guard
                begin(STUNNED, 0);
                playSound(SoundEvents.SHIELD_BREAK, 2, 0.6F); playSound(SoundEvents.RAVAGER_STUNNED, 2, 0.6F);
            }
        }
        return hit;
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override protected SoundEvent getAmbientSound() { return UCDM.ZASWORDER_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_HURT; }
    @Override protected void playHurtSound(DamageSource source) {
        playSound(getHurtSound(source), getSoundVolume(), 0.5F);
    }
    @Override public boolean fireImmune() { return Config.ZASWORDER.passive("immunities"); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.ZASWORDER.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.ZASWORDER.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "zasworder"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuitActivity.clear(); finishMovement(); bossBar.removeAllPlayers(); super.remove(reason); }

    // --- Client: what the renderer needs to keep the feet where the ground is ---
    /** When the skill, the attack, the hop or the landing under way began, in ticks of his own life; the leap's landing is 0 until he comes down. */
    public int castStarted = -100, attackStarted = -100, jumpStarted = -100, landStarted = -100, jumpLanded;
    /** Blocks one turn of each gait covers, so the feet on the ground do not slide. */
    private static final float WALK_STRIDE = PATHS.stride("walk"), RUN_STRIDE = PATHS.stride("run");
    private int airborne;
    /** Whether he left the ground with a jump, and not off a ledge. */
    private boolean hopping;
    final BossFall fall = new BossFall();
    private float stride, strideO, gait, gaitO, pace, paceO, acting, actingO, falling, fallingO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** 0 standing, 1 on the move. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** 1 while an attack or a skill moves the whole body. */
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    /** 1 off the ground (hopping or falling, not in a skill). */
    public float falling(float partial) { return Mth.lerp(partial, fallingO, falling); }
    private void clientTick() {
        strideO = stride; gaitO = gait; paceO = pace; actingO = acting; fallingO = falling;
        double dx = getX() - xo, dz = getZ() - zo;
        float moved = (float) Math.sqrt(dx * dx + dz * dz);
        boolean busy = acting() != null, grounded = onGround() || isNoAi() || isNoGravity() || isInWater() || isInLava();
        if (moved > 3 || cast() != 0) moved = 0;
        fall.track(getY(), busy || grounded);
        if (busy || grounded) {
            airborne = 0;
        } else if (airborne++ == 0) { hopping = getY() - yo > 0.15; jumpStarted = hopping ? tickCount : tickCount - 12; }   // coming off a ledge he is already stretched out
        if (fall.strikes(grounded && !busy)) landStarted = tickCount;
        acting = Mth.approach(acting, busy ? 1 : 0, busy ? 0.34F : 0.2F);
        falling = Mth.approach(falling, airborne > 2 && hopping || fall.seen() ? 1 : 0, 0.34F);
        pace = Mth.approach(pace, Math.min(1, moved / 0.05F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.13F : 0.17F) ? 1 : 0, 0.2F);
        float before = stride;
        stride += moved / Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        if (grounded && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) {   // a foot comes down
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.2F, 0.8F, false);
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.CHAIN_STEP, SoundSource.HOSTILE, 0.8F, 0.6F, false);
        }
    }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // his steps sound when the feet come down
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && cast() != 0) { castStarted = tickCount; jumpLanded = 0; }
        if (ATTACK.equals(key) && attack() != 0) attackStarted = tickCount;
    }
    @Override public void handleEntityEvent(byte id) {
        if (id == 5) { if (jumpLanded == 0) jumpLanded = tickCount; }   // about to touch the ground
        else if (id == BossFall.EVENT) fall.announce();
        else super.handleEntityEvent(id);
    }

    // --- Saving ---
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putBoolean("RustFury", furious);
        tag.putLongArray("RustScars", scars.stream().mapToLong(BlockPos::asLong).toArray());
        if (portalStart != null || jumpStart != null) {
            tag.putInt("MovementCast", cast()); tag.putInt("CastTicks", castTicks);
            tag.putBoolean("MovementWasNoGravity", movementWasNoGravity);
            Vec3 start = portalStart != null ? portalStart : jumpStart;
            Vec3 destination = portalStart != null ? portalDestination : jumpDestination;
            tag.putDouble("MoveStartX", start.x); tag.putDouble("MoveStartY", start.y); tag.putDouble("MoveStartZ", start.z);
            tag.putDouble("MoveEndX", destination.x); tag.putDouble("MoveEndY", destination.y); tag.putDouble("MoveEndZ", destination.z);
            tag.putInt("FlightTicks", flightTicks); tag.putDouble("JumpHeight", jumpHeight);
            ListTag portals = new ListTag();
            portalBlocks.forEach((pos, state) -> {
                CompoundTag value = new CompoundTag(); value.putLong("Pos", pos.asLong()); value.put("State", NbtUtils.writeBlockState(state)); portals.add(value);
            });
            tag.put("PortalBlocks", portals);
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns");
        System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        setFurious(tag.getBoolean("RustFury"));
        scars.clear();
        for (long pos : tag.getLongArray("RustScars")) scars.add(BlockPos.of(pos));
        int movement = tag.getInt("MovementCast");
        if (movement != TELEPORT && movement != JUMP) return;
        Vec3 start = new Vec3(tag.getDouble("MoveStartX"), tag.getDouble("MoveStartY"), tag.getDouble("MoveStartZ"));
        Vec3 destination = new Vec3(tag.getDouble("MoveEndX"), tag.getDouble("MoveEndY"), tag.getDouble("MoveEndZ"));
        movementWasNoGravity = tag.getBoolean("MovementWasNoGravity");
        castTicks = tag.getInt("CastTicks"); entityData.set(CAST, movement); setNoGravity(true);
        if (movement == TELEPORT) {
            portalStart = start; portalDestination = destination; noPhysics = true;
            ListTag portals = tag.getList("PortalBlocks", 10);
            for (int i = 0; i < portals.size(); i++) {
                CompoundTag value = portals.getCompound(i);
                portalBlocks.put(BlockPos.of(value.getLong("Pos")), NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), value.getCompound("State")));
            }
        } else {
            jumpStart = start; jumpDestination = destination;
            flightTicks = tag.getInt("FlightTicks"); jumpHeight = tag.getDouble("JumpHeight");
        }
    }
}
