package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Megaloraptor: a lean green raptor of the plains and meadows at night, alone or in pairs, hunting animals, villagers and players. It bites and
 * slashes as it runs. From the right distance it crouches, its quills on end and its stripes lighting up, and dashes: the energy bursts out of
 * its body on the first creature it hits, or on a wall, 25 damage to whoever has nothing solid in between, never to other raptors. If it hits
 * nothing it skids, its claws in the ground, and is open for a second. Of two, one keeps the prey busy while the other goes round it for the
 * dash. The energy in its stripes, quills and eyes fades with its health. The animations are its model's own (Recursos/megaloraptor), and
 * the {@link UltravenatorEntity} shares them.
 */
public class MegaloraptorEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "megaloraptor_biomes"));
    public static final float BURST_DAMAGE = 25;
    public static final double BURST_RADIUS = 3.5, DASH_MIN = 6, DASH_MAX = 14, DASH_SPEED = 1.5;
    public static final int DASH_COOLDOWN = 100;

    public static final int NONE = 0, BITE = 1, CLAW_RIGHT = 2, CLAW_LEFT = 3, CALL = 4, CROUCH = 5, TURN = 6, DASH = 7, BURST = 8, SKID = 9, PANT = 10, ROAR = 11;
    static final String[] CLIPS = {null, "bite", "claw_r", "claw_l", "call", "crouch", "turn", "dash", "burst", "skid", "pant", "roar"};
    /** How long each lasts, in ticks; 0: until told otherwise. */
    static final int[] LASTS = {0, 15, 15, 15, 26, 0, 0, 0, 14, 20, 40, 40};
    /** The jaws close, and the claws rake, on this tick of a blow; the dash starts on these of the crouch and of the turn between two; the roar comes out on that one. */
    static final int HIT = 7, CROUCHED = 12, TURNED = 8, ROARED = 12, DEATH = 40;
    /** How far past its prey a dash goes on before it gives up. */
    static final double PAST = 4;
    private static final int REST = 5, CALL_COOLDOWN = 200, LED = 600;
    static final double MATES = 24, HEARD = 32;
    static final ModelPaths PATHS = new ModelPaths("megaloraptor");
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(MegaloraptorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OVERLOADED = SynchedEntityData.defineId(MegaloraptorEntity.class, EntityDataSerializers.BOOLEAN);
    static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.35F, 1F, 0.25F), 1.6F);

    private static final String[] PART_AT = {"cabeca", "pescoco", "peito", "rabo1", "rabo2", "rabo3"};
    private final BodyPart[] parts = {part(0.7F, 0.7F), part(0.7F, 0.8F), part(0.9F, 0.9F), part(0.75F, 0.7F), part(0.6F, 0.55F), part(0.5F, 0.45F)};
    private BodyPart part(float width, float height) { return new BodyPart(this, width * size(), height * size()); }

    int dashCooldown = 40, callCooldown, led;
    private int rest, blows, answer;
    private float clock;
    private boolean known;
    private Vec3 dashDirection = Vec3.ZERO;
    private double dashLeft;
    /** What this dash is meant for, and whom it has gone for since the first of the chain. */
    private LivingEntity quarry;
    private final Set<LivingEntity> gone = new HashSet<>();

    public MegaloraptorEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 12;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.MOVEMENT_SPEED, 0.47)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE).define(OVERLOADED, false); }
    public int action() { return entityData.get(ACTION); }
    void act(int action) { entityData.set(ACTION, action); clock = 0; }
    /** What takes its whole body: it does nothing else meanwhile. The blows and the call go on top of its run. */
    public static boolean whole(int action) { return action >= CROUCH; }
    /** With the claws in the ground, or out of breath. */
    public boolean open() { return action() == SKID || action() == PANT; }

    // --- What the Ultravenator does better ---
    /** Of the Megaloraptor's own size. */
    public float size() { return 1; }
    float burstDamage() { return BURST_DAMAGE; }
    double burstRadius() { return BURST_RADIUS; }
    /** How many dashes it can make one after another, each at someone else. */
    int chain() { return 1; }
    /** Whether, badly hurt, its stripes turn gold and it attacks faster. */
    boolean overloads() { return false; }
    public boolean overloaded() { return entityData.get(OVERLOADED); }
    float haste() { return overloaded() ? 1.4F : 1; }
    DustParticleOptions energy() { return GREEN; }

    // --- Its body: where its points are, for the parts, the jaws and the claws ---
    static double reach() { return PATHS.at("bite", "boca", HIT).z; }
    private static double clawReach() { return PATHS.at("claw_r", "garra_d", HIT).z; }
    /** Right, up and ahead of its feet, in the Megaloraptor's own size. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at(overloaded() ? "overload" : "death", name, deathTime);
        if (whole(shown)) return PATHS.at(CLIPS[shown], name, shownClock);
        Vec3 at = pace < 0.5F ? PATHS.at("idle", name, tickCount) : PATHS.at(gait > 0.5F ? "run" : "walk", name, stride * (gait > 0.5F ? 14 : 20));
        return shown == NONE ? at : at.add(PATHS.at(CLIPS[shown], name, shownClock));
    }
    Vec3 onWorld(String name) { Vec3 at = point(name).scale(size() * getScale()); return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z)); }
    private double gap(net.minecraft.world.entity.Entity other) { return Math.hypot(other.getX() - getX(), other.getZ() - getZ()) - other.getBbWidth() / 2; }
    private float yawTo(Vec3 at) { return (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90; }
    private boolean face(Vec3 at, float most) {
        float yaw = yawTo(at); setYRot(Mth.approachDegrees(getYRot(), yaw, most)); yBodyRot = getYRot(); yHeadRot = getYRot();
        return Mth.degreesDifferenceAbs(getYRot(), yaw) < 6;
    }
    /** Nothing solid between that point and some of them. */
    private boolean clear(Vec3 from, LivingEntity victim) {
        for (double up : new double[]{0.5, 0.9, 0.1})
            if (level().clip(new ClipContext(from, victim.position().add(0, victim.getBbHeight() * up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        return false;
    }
    private Vec3 chest() { return position().add(0, getBbHeight() * 0.65, 0); }
    /** Whoever its blows and its energy may hurt: not its own kind. */
    private boolean victim(LivingEntity e) {
        return e != this && e.isAlive() && !(e instanceof MegaloraptorEntity) && !(e instanceof Player player && (player.isCreative() || player.isSpectator()));
    }
    /** Whom it goes for: its prey, and whoever is after it. */
    private boolean enemy(LivingEntity e) {
        return victim(e) && !(e instanceof ArmorStand) && canAttack(e) && (e == getTarget() || e instanceof Player || e instanceof AbstractVillager || MonsterUpdate.isPrey(e) || e instanceof Mob mob && mob.getTarget() instanceof MegaloraptorEntity);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.45));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, MegaloraptorEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** The others of its kind that near, green or red. */
    List<MegaloraptorEntity> mates(double range) { return level().getEntitiesOfClass(MegaloraptorEntity.class, getBoundingBox().inflate(range, 12, range), other -> other != this && other.isAlive() && !other.isNoAi()); }

    /** It bites and slashes on the run; and with a mate, one keeps the prey busy while the other goes round it, and dashes from the far side. */
    class HuntGoal extends Goal {
        private int repath, think, round, spread;
        private MegaloraptorEntity front;
        private boolean covered;
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { LivingEntity target = getTarget(); return target != null && target.isAlive() || whole(action()); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { repath = think = round = 0; front = null; }
        @Override public void stop() { setAggressive(false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) { setAggressive(false); return; }
            if (!canAttack(target) || distanceTo(target) > getAttributeValue(Attributes.FOLLOW_RANGE) * 1.5) { setTarget(null); return; }
            setAggressive(true); getLookControl().setLookAt(target, 40, 40);
            if (whole(action())) return;
            if (--think <= 0) { think = 10; roles(target); }
            boolean goingRound = front != null && front.isAlive() && dashCooldown < 40 && round < 120 && action() == NONE;
            if (dashCooldown == 0 && action() == NONE && (!goingRound || behind(target)) && !covered && canDash(target)) { round = 0; dashAt(target, CROUCH); return; }
            if (goingRound) { round++; goRound(target); return; }
            melee(target);
        }
        /** The one that will be ready to dash the last keeps the prey busy; under an Ultravenator, that is the one. */
        private void roles(LivingEntity target) {
            front = null; covered = false; spread = 0;
            if (chain() > 1) return;   // it leads: it does as it likes
            MegaloraptorEntity first = MegaloraptorEntity.this;
            for (MegaloraptorEntity mate : mates(MATES)) {
                if (mate.getTarget() != target || mate.open()) continue;
                if (mate.chain() > 1) { first = mate; break; }
                if (mate.dashCooldown > first.dashCooldown || mate.dashCooldown == first.dashCooldown && mate.getId() < first.getId()) first = mate;
            }
            if (first != MegaloraptorEntity.this) {
                front = first;
                for (MegaloraptorEntity mate : mates(MATES)) if (mate != first && mate.getTarget() == target && mate.getId() < getId()) spread++;
            } else covered = mates(MATES).stream().anyMatch(mate -> mate.getTarget() == target && mate.dashCooldown < 40 && !mate.open());
            if (dashCooldown >= 40) round = 0;
        }
        /** Where it should be: on the other side of the prey from its mate; a third one, off to a side. */
        private Vec3 spot(LivingEntity target) {
            Vec3 away = target.position().subtract(front.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = target.position().subtract(position()).multiply(-1, 0, -1);
            return away.normalize().yRot(((spread + 1) / 2 * (spread % 2 == 0 ? 1 : -1)) * 50 * Mth.DEG_TO_RAD);
        }
        private boolean behind(LivingEntity target) { return position().subtract(target.position()).multiply(1, 0, 1).normalize().dot(spot(target)) > 0.4; }
        private void goRound(LivingEntity target) {
            if (--repath > 0 && !getNavigation().isDone()) return;
            repath = 6;
            Vec3 way = spot(target), here = position().subtract(target.position()).multiply(1, 0, 1); double radius = 8.5 * Math.max(1, size());
            if (here.lengthSqr() < 0.01) here = way;
            // a step of the circle at a time, and never through the prey
            double now = Mth.atan2(here.z, here.x), turn = Mth.wrapDegrees((Mth.atan2(way.z, way.x) - now) * Mth.RAD_TO_DEG), at = now + Mth.clamp(turn, -55, 55) * Mth.DEG_TO_RAD;
            if (!getNavigation().moveTo(target.getX() + Math.cos(at) * radius, target.getY(), target.getZ() + Math.sin(at) * radius, 1.25)) round += 30;
        }
        private void melee(LivingEntity target) {
            double gap = gap(target), up = target.getY() - getY(), stay = clawReach() * size() * getScale() * 0.75;
            if (action() == NONE && rest == 0 && gap <= reach() * size() * getScale() && up < 2.2 * size() && up + target.getBbHeight() > -0.6 && clear(chest(), target)) {
                boolean claws = blows % 3 != 0 && gap <= (clawReach() + 0.4) * size() * getScale();
                act(claws ? blows % 3 == 1 ? CLAW_RIGHT : CLAW_LEFT : BITE); blows++;
            }
            if (gap <= stay) { getNavigation().stop(); setSpeed(0); face(target.position(), 25); repath = 0; return; }
            if (CloseIn.straight(MegaloraptorEntity.this, target)) { getNavigation().stop(); repath = 0; getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), gap < stay + 1.5 ? 0.7 : 1.2); return; }
            if (--repath > 0) return;
            repath = 4 + random.nextInt(4); getNavigation().moveTo(target, 1.2);
        }
    }

    // --- The dash ---
    private boolean canDash(LivingEntity target) {
        double d = distanceTo(target);
        return onGround() && d >= DASH_MIN && d <= DASH_MAX && hasLineOfSight(target) && JumpArc.safeAt(this, target.position(), 6);
    }
    /** Crouching (or turning on the spot, between two), and off at them. */
    void dashAt(LivingEntity target, int how) {
        if (how == CROUCH) { gone.clear(); playSound(UCDM.MEGALORAPTOR_CHARGE.get(), 1.4F, pitch()); } else playSound(UCDM.MEGALORAPTOR_CHARGE.get(), 1.4F, pitch() * 1.3F);
        quarry = target; gone.add(target); getNavigation().stop(); act(how);
    }
    private void launch() {
        Vec3 to = quarry != null && quarry.isAlive() ? quarry.position().add(0, quarry.getBbHeight() * 0.3, 0).subtract(position()) : Vec3.directionFromRotation(0, getYRot()).scale(8);
        if (to.lengthSqr() < 0.01) to = Vec3.directionFromRotation(0, getYRot());
        dashDirection = to.normalize(); dashLeft = Math.min(DASH_MAX + PAST, to.length() + PAST);
        act(DASH); playSound(UCDM.MEGALORAPTOR_DASH.get(), 1.6F, pitch());
    }
    /** One tick of the dash, before it moves: whoever its next step would run into sets it off. */
    private void fly(ServerLevel server) {
        Vec3 step = dashDirection.scale(DASH_SPEED);
        setYRot(yawTo(position().add(dashDirection))); yBodyRot = yHeadRot = getYRot(); fallDistance = 0;
        Vec3 body = chest(); server.sendParticles(energy(), body.x, body.y, body.z, 8, 0.35 * size(), 0.3 * size(), 0.35 * size(), 0);
        flown(server);
        AABB path = getBoundingBox().expandTowards(step.add(dashDirection.scale(0.8 * size()))).inflate(0.25, 0, 0.25);
        LivingEntity hit = server.getEntitiesOfClass(LivingEntity.class, path, e -> victim(e) && (e == quarry || !gone.contains(e)) && clear(chest(), e)).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (hit != null && hit != quarry) { gone.remove(quarry); gone.add(hit); }   // someone in the way took it: the one it was meant for may still have its own
        if (hit != null || horizontalCollision && clock > 1) { burst(); return; }   // the first it runs into, or a wall; in a chain, it goes past those that have had theirs
        if (dashLeft <= 0 || clock > 1 && verticalCollision && onGround() && dashDirection.y < -0.12) { miss(server); return; }
        dashLeft -= DASH_SPEED; setDeltaMovement(step);
    }
    /** The Ultravenator leaves a trail. */
    void flown(ServerLevel server) { }
    /** Its energy bursts out of it: everyone near with nothing solid in between is hurt and thrown away. Not the other raptors, nor itself. */
    public void burst() {
        setDeltaMovement(dashDirection.multiply(-0.3, 0, -0.3).add(0, 0.25, 0));
        if (level() instanceof ServerLevel server) blast(server);
        if (!next()) finish(gone.size() > 1 ? PANT : BURST);
    }
    void blast(ServerLevel server) {
        Vec3 center = isDeadOrDying() ? onWorld("peito") : chest(); double radius = burstRadius();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius + 1), e -> victim(e) && gapFrom(center, e) < radius && clear(center, e))) {
            victim.invulnerableTime = 0;
            if (!PrimordialEnergy.hurt(victim, damageSources().mobAttack(this), burstDamage(), Release.MEGALO)) continue;
            Vec3 away = victim.position().subtract(center).multiply(1, 0, 1); away = away.lengthSqr() < 1e-4 ? dashDirection : away.normalize();
            victim.push(away.x * 0.9, 0.45, away.z * 0.9); victim.hurtMarked = true;
        }
        server.sendParticles(energy(), center.x, center.y, center.z, 90, radius * 0.4, 0.8, radius * 0.4, 0);
        for (int i = 0; i < 40; i++) {   // a ring that opens
            double a = i * Mth.TWO_PI / 40; server.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x + Math.cos(a) * 0.6, center.y, center.z + Math.sin(a) * 0.6, 0, Math.cos(a), 0.05, Math.sin(a), radius * 0.45);
        }
        server.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        server.playSound(null, center.x, center.y, center.z, UCDM.MEGALORAPTOR_BURST.get(), SoundSource.HOSTILE, 1.8F, pitch());
    }
    private static double gapFrom(Vec3 at, LivingEntity e) {
        AABB box = e.getBoundingBox(); return at.distanceTo(new Vec3(Mth.clamp(at.x, box.minX, box.maxX), Mth.clamp(at.y, box.minY, box.maxY), Mth.clamp(at.z, box.minZ, box.maxZ)));
    }
    /** It has hit nothing: its claws go into the ground, and it skids, open for a second. */
    private void miss(ServerLevel server) {
        setDeltaMovement(dashDirection.multiply(0.75, 0, 0.75)); playSound(UCDM.MEGALORAPTOR_SKID.get(), 1.4F, pitch());
        if (!next()) finish(gone.size() > 1 ? PANT : SKID);
    }
    private void finish(int how) { act(how); gone.clear(); quarry = null; dashCooldown = DASH_COOLDOWN + random.nextInt(40); }
    /** Straight on to someone else, if there is one it has not gone for in this chain. */
    private boolean next() {
        if (gone.size() >= chain() || !isAlive() || gone.isEmpty()) return false;
        LivingEntity other = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(DASH_MAX, 5, DASH_MAX), e -> enemy(e) && !gone.contains(e) && distanceTo(e) <= DASH_MAX && distanceTo(e) > 1.5 && clear(chest(), e) && JumpArc.safeAt(this, e.position(), 6))
                .stream().min(Comparator.comparingDouble((LivingEntity e) -> e == getTarget() ? 0 : distanceTo(e))).orElse(null);
        if (other == null) return false;
        dashAt(other, TURN); return true;
    }

    // --- What it does ---
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (dashCooldown > 0) dashCooldown = Math.max(0, dashCooldown - (led > 0 ? 2 : 1));
        if (led > 0) led--;
        if (callCooldown > 0) callCooldown--;
        if (rest > 0) rest--;
        if (entityData.get(OVERLOADED) != (overloads() && getHealth() < getMaxHealth() * UltravenatorEntity.OVERLOAD)) overload();
        if (action() != NONE) act((ServerLevel) level());
        else voices();
    }
    void overload() { entityData.set(OVERLOADED, !overloaded()); }
    private void act(ServerLevel server) {
        int a = action(); float last = clock; clock += haste(); LivingEntity target = getTarget();
        if (whole(a) && a != DASH) {
            getNavigation().stop(); setSpeed(0); setXxa(0); setZza(0);
            double slide = a == SKID || a == PANT ? 0.8 : a == BURST ? 0.9 : 0.4; setDeltaMovement(getDeltaMovement().multiply(slide, 1, slide));
        }
        switch (a) {
            case BITE, CLAW_RIGHT, CLAW_LEFT -> {
                if (last == 0) playSound(a == BITE ? UCDM.MEGALORAPTOR_GROWL.get() : SoundEvents.PLAYER_ATTACK_WEAK, a == BITE ? 0.9F : 0.6F, pitch() * 1.1F);
                if (target != null && clock < HIT + 1 && gap(target) < 4) face(target.position(), 30);
                if (last < HIT && clock >= HIT) strike(server, a);
            }
            case CROUCH, TURN -> {
                if (quarry != null && quarry.isAlive()) face(quarry.position(), a == TURN ? 60 : 25);
                Vec3 body = onWorld("garupa"); server.sendParticles(energy(), body.x, body.y, body.z, 2, 0.5 * size(), 0.3 * size(), 0.5 * size(), 0);
                if (clock >= (a == TURN ? TURNED : CROUCHED)) launch();
                return;
            }
            case DASH -> { fly(server); return; }
            case SKID -> {
                if (clock < 11) for (String hand : new String[]{"garra_d", "garra_e", "pe_d", "pe_e"}) {
                    Vec3 at = onWorld(hand); BlockState ground = server.getBlockState(BlockPos.containing(at.x, getY() - 0.3, at.z));
                    if (!ground.isAir() && getDeltaMovement().horizontalDistanceSqr() > 0.004) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, getY() + 0.1, at.z, 5, 0.1, 0.05, 0.1, 0.12);
                }
            }
            case PANT -> { if ((int) last % 10 == 4 && (int) last != (int) clock) playSound(SoundEvents.FOX_SNIFF, 0.9F, 0.6F); }
            case ROAR -> { if (last < ROARED && clock >= ROARED) roared(server); if (target != null && clock < ROARED) face(target.position(), 12); }
            case CALL -> { if (last == 0) { playSound(UCDM.MEGALORAPTOR_CALL.get(), 1.8F, pitch()); } }
            default -> { }
        }
        if (action() != a || LASTS[a] == 0 || clock < LASTS[a]) return;
        if (a <= CLAW_LEFT) rest = Math.round(REST / haste());
        act(NONE);
    }
    void roared(ServerLevel server) { }
    /** The jaws close, or the claws pass: its prey, or else whoever is nearest in front of them, is hurt. */
    private void strike(ServerLevel server, int blow) {
        double scale = size() * getScale(), reach = (blow == BITE ? reach() + 0.35 : clawReach() + 0.8) * scale; Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), right = Vec3.directionFromRotation(0, yBodyRot + 90);
        playSound(blow == BITE ? UCDM.MEGALORAPTOR_BITE.get() : UCDM.MEGALORAPTOR_CLAW.get(), 1, pitch());
        server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1.5, reach), victim -> {
            Vec3 to = victim.position().subtract(position()); double half = victim.getBbWidth() / 2, along = to.dot(ahead), side = Math.abs(to.dot(right));
            return enemy(victim) && along + half > 0 && along - half < reach && side - half < 0.7 * scale && to.y < 2.6 * scale && to.y + victim.getBbHeight() > -0.8 && clear(chest(), victim);
        }).stream().min(Comparator.comparingDouble(victim -> victim == getTarget() ? -1 : gap(victim))).ifPresent(victim -> {
            doHurtTarget(victim);
            if (blow != BITE) { Vec3 at = victim.position().add(0, victim.getBbHeight() * 0.6, 0); server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x - ahead.x * 0.4, at.y, at.z - ahead.z * 0.4, 1, 0, 0, 0, 0); }
        });
    }
    /** It tells its mates of the prey it has found; and at rest, now and then, one calls and another answers. */
    private void voices() {
        LivingEntity target = getTarget(); boolean had = known; known = target != null;
        if (target != null) {
            answer = 0; if (had) return;
            if (found(target)) return;
            List<MegaloraptorEntity> mates = mates(MATES);
            if (mates.isEmpty() || callCooldown > 0) return;
            callCooldown = CALL_COOLDOWN; act(CALL);
            for (MegaloraptorEntity mate : mates) if (mate.getTarget() == null) { mate.setTarget(target); mate.callCooldown = CALL_COOLDOWN; }
            return;
        }
        if (answer > 0 && --answer == 0) { callCooldown = CALL_COOLDOWN; act(CALL); return; }
        if (callCooldown > 0 || answer > 0 || random.nextInt(500) != 0) return;
        mates(HEARD).stream().filter(mate -> mate.getTarget() == null).findAny().ifPresent(mate -> { callCooldown = CALL_COOLDOWN; act(CALL); mate.answer = 32 + random.nextInt(12); mate.callCooldown = CALL_COOLDOWN; });
    }
    /** What else it does on finding its prey; true if that is all it does. */
    boolean found(LivingEntity target) { return false; }
    /** An Ultravenator calls it: it hunts the same prey, and is ready to dash again in half the time, for half a minute. */
    void follow(LivingEntity target) { led = LED; dashCooldown /= 2; if (target != null && target != getTarget() && canAttack(target)) setTarget(target); }
    public boolean led() { return led > 0; }

    // --- Every tick, on both sides ---
    private int shown, before;
    private float shownClock, shownClockO, beforeClock, beforeClockO, mix = 1, mixO = 1, stride, strideO, pace, paceO, gait, gaitO, slope, slopeO, air, airO, power = 1, powerO = 1, gold, goldO, charge, chargeO, bristle, bristleO, landed = 99, fell;
    /** What it is doing and what it was doing, how far into each, and how much of the first shows already. */
    public int shown() { return shown; }
    public int before() { return before; }
    public float shownFor(float partial) { return Mth.lerp(partial, shownClockO, shownClock); }
    public float beforeFor(float partial) { return Mth.lerp(partial, beforeClockO, beforeClock); }
    public float mix(float partial) { return Mth.lerp(partial, mixO, mix); }
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving; and 0 walking, 1 running. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** How steeply it flies, in degrees, up. */
    public float slope(float partial) { return Mth.lerp(partial, slopeO, slope); }
    /** 1: falling. */
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    /** Ticks since it landed from a fall. */
    public float landed(float partial) { return landed + partial; }
    /** How bright its energy is, from its health; how golden; how charged for the dash; and how much its quills stand on end. */
    public float power(float partial) { return Mth.lerp(partial, powerO, power); }
    public float gold(float partial) { return Mth.lerp(partial, goldO, gold); }
    public float charge(float partial) { return Mth.lerp(partial, chargeO, charge); }
    public float bristle(float partial) { return Mth.lerp(partial, bristleO, bristle); }
    public static String clip(int action) { return CLIPS[action]; }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key)) return;
        before = shown; beforeClock = shownClock; beforeClockO = shownClockO; shown = action(); shownClock = shownClockO = 0; mix = mixO = 0;
    }
    @Override public void tick() {
        super.tick();
        motion();
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]).scale(size()); parts[i].place(at.x, at.y - parts[i].getBbHeight() / getScale() / 2, at.z); }
    }
    private void motion() {
        shownClockO = shownClock; beforeClockO = beforeClock; mixO = mix; strideO = stride; paceO = pace; gaitO = gait; slopeO = slope; airO = air; powerO = power; goldO = gold; chargeO = charge; bristleO = bristle;
        shownClock += haste(); beforeClock += haste(); mix = Math.min(1, mix + (shown == DASH || shown == BURST || shown == TURN ? 0.5F : 0.25F));
        double flat = Math.hypot(getX() - xo, getZ() - zo), rise = getY() - yo, scale = size() * getScale(); float moved = (float) ((flat + Mth.degreesDifferenceAbs(yBodyRot, yBodyRotO) * 0.008F) / scale);
        if (moved > 3 || !onGround() && !isInWater() || whole(shown)) moved = 0;
        pace = Mth.approach(pace, Math.min(1, moved / 0.04F), 0.2F); gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.14F : 0.18F) ? 1 : 0, 0.2F);
        float last = stride; stride += moved / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        slope = Mth.lerp(0.5F, slope, shown == DASH && flat > 0.1 ? Mth.clamp((float) (Mth.atan2(rise, flat) * Mth.RAD_TO_DEG), -60, 60) : 0);
        boolean falling = !onGround() && !isInWater() && !whole(shown) && rise < 0.1; fell = falling && rise < 0 ? fell - (float) rise : onGround() ? 0 : fell;
        float drop = fell; if (onGround() && air > 0.5F && landed > 5) landed = 0; else landed++;
        air = Mth.approach(air, falling && drop > 1 ? 1 : 0, onGround() ? 0.5F : 0.2F);
        float health = getHealth() / getMaxHealth(); boolean out = isDeadOrDying() && !overloaded(); power = Mth.approach(power, out ? 0 : isDeadOrDying() ? 1 : overloaded() ? 0.9F : 0.22F + 0.78F * health, out ? 0.05F : 0.08F);
        gold = Mth.approach(gold, overloaded() ? 1 : 0, 0.05F); charge = shown == CROUCH ? Math.min(1, shownClock / CROUCHED) : Mth.approach(charge, shown == DASH || shown == TURN || overloaded() && isDeadOrDying() ? 1 : 0, 0.2F);
        bristle = Mth.approach(bristle, isAggressive() ? 1 : 0, 0.08F);
        if (!level().isClientSide || isDeadOrDying()) return;
        if (onGround() && pace > 0.5F && (int) (last * 2) != (int) (stride * 2)) level().playLocalSound(getX(), getY(), getZ(), UCDM.MEGALORAPTOR_STEP.get(), SoundSource.HOSTILE, 0.35F + 0.35F * gait, pitch() * (0.95F + random.nextFloat() * 0.1F), false);
        if (landed == 0) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.PLAYER_BIG_FALL, SoundSource.HOSTILE, 0.8F, 0.8F, false);
        if (overloaded() && random.nextInt(3) == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.9), getRandomY(), getRandomZ(0.9), random.nextGaussian() * 0.1, 0.1, random.nextGaussian() * 0.1);
    }

    // --- Its death ---
    @Override protected void tickDeath() {
        deathTime++;
        if (overloaded()) { overloadDeath(); return; }
        if (level().isClientSide) { if (deathTime == 11 || deathTime == 21) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.PLAYER_BIG_FALL, SoundSource.HOSTILE, 0.9F, 0.7F, false); return; }
        if (deathTime >= DEATH && !isRemoved()) { level().broadcastEntityEvent(this, (byte) 60); remove(RemovalReason.KILLED); }
    }
    void overloadDeath() { }

    /** Never hurt by a fall. */
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return !source.is(DamageTypes.FALL) && super.hurt(source, amount); }
    /** A dash is not put off its course, and its own burst does not count against it. */
    @Override public boolean isPushable() { return action() != DASH && super.isPushable(); }

    /** Plains and meadows, at night, on the surface. */
    public static boolean canSpawn(EntityType<? extends MegaloraptorEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.isSpawner(reason) || level.canSeeSky(pos));
    }
    float pitch() { return isBabyish() ? 1.4F : 1; }
    /** Just out of the egg: see {@link Hatchling}. */
    boolean isBabyish() { return getScale() < 0.6F; }
    @Nullable @Override protected SoundEvent getAmbientSound() { return action() == NONE ? UCDM.MEGALORAPTOR_GROWL.get() : null; }
    @Override public int getAmbientSoundInterval() { return 160; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.MEGALORAPTOR_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.MEGALORAPTOR_DEATH.get(); }
    @Override public float getVoicePitch() { return pitch() * (0.95F + random.nextFloat() * 0.1F); }
    /** Heard when its feet come down: see motion. */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }
}
