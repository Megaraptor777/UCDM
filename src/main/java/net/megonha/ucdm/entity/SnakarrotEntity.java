package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
 * Snakarrot: a carrot grown into a serpent, reared up like a cobra, that comes out at night on the plains, savannas and meadows. It hunts
 * animals, villagers and players. Its frill of leaves hangs wilted until it sees prey, then opens with a hiss. It strikes after half a
 * second of warning, drawn back with its mouth open: its mouth goes to where its prey was as it lunged, and whoever is there is bitten as
 * it closes. Half the strikes poison (Poison II for 7 s), and those drip from its fangs beforehand. No poison harms it. The part of its
 * body on the ground slithers along its own trail (see SerpentBody). The animations are its model's own (Recursos/snakarrot).
 */
public class SnakarrotEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "snakarrot_biomes"));
    public static final float POISON_CHANCE = 0.5F;
    public static final int POISON_TICKS = 140;
    private static final DustParticleOptions VENOM = new DustParticleOptions(new Vector3f(0.45F, 0.85F, 0.1F), 1.2F), DROP = new DustParticleOptions(new Vector3f(0.52F, 0.9F, 0.2F), 0.7F);
    /** Never 21, 35 or 63: the client handles those before the entity does. */
    private static final byte HISS_EVENT = 79;

    public static final int NONE = 0, STRIKE = 1, VENOM_STRIKE = 2;
    /** From {@link #COMMIT} on it no longer turns nor aims; the mouth closes on {@link #SNAP}; how long the whole strike and its rest take. */
    static final int COMMIT = 10, SNAP = 13, STRIKE_TICKS = 26, REST_TICKS = 4;
    /** How near and how far from its middle its mouth can go, and how low and how high from its feet: where the six strikes of its model end. */
    static final double NEAR = 1.45, MIDDLE = 2.75, FAR = 4, LOW = 0.75, HIGH = 3.1;
    /** It strikes at what is within this of its middle; and comes this near. */
    static final double REACH = 3.7, CLOSE = 2.9;
    private static final String[] STRIKES = {"strike_perto_baixo", "strike_meio_baixo", "strike_longe_baixo", "strike_perto_alto", "strike_meio_alto", "strike_longe_alto"};
    static final int DEATH_TICKS = 44;
    private static final ModelPaths PATHS = new ModelPaths("snakarrot");
    /** The segments on the ground, in blocks (GOMOS in modelo.py), and how far behind its middle they begin. */
    public static final double FRONT = 0.673;
    public static final double[] SEGMENTS = {0.75, 0.76, 0.78, 0.76, 0.72, 0.7, 0.7, 0.7, 0.68, 0.66, 0.76};
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(SnakarrotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> AIM_FAR = SynchedEntityData.defineId(SnakarrotEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> AIM_UP = SynchedEntityData.defineId(SnakarrotEntity.class, EntityDataSerializers.FLOAT);

    private final BodyPart head = new BodyPart(this, 1.3F, 1.1F), neck = new BodyPart(this, 1.1F, 1.2F);
    /** On the ground: from where it rises to the tip of its tail, and at which joint each is. */
    private final BodyPart[] coils = {new BodyPart(this, 1, 0.85F), new BodyPart(this, 1, 0.8F), new BodyPart(this, 0.9F, 0.7F), new BodyPart(this, 0.8F, 0.6F), new BodyPart(this, 0.7F, 0.5F), new BodyPart(this, 0.6F, 0.4F)};
    private static final double[] COIL_AT = {1, 2.6, 4.2, 5.8, 7.5, 9.4};
    private final BodyPart[] parts = {head, neck, coils[0], coils[1], coils[2], coils[3], coils[4], coils[5]};
    public final SerpentBody body = new SerpentBody(FRONT, SEGMENTS);
    /** Whom the strike under way is for: it keeps to them even if its pack goes after another. */
    private LivingEntity prey;
    private int actionTicks, rest, lastHiss = -1000;

    public SnakarrotEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 12;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.ATTACK_DAMAGE, 11)
                .add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE).define(AIM_FAR, (float) MIDDLE).define(AIM_UP, 1F); }
    public int action() { return entityData.get(ACTION); }
    private void act(int action) { entityData.set(ACTION, action); actionTicks = 0; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- The strike ---
    double gap(Entity other) { return Math.hypot(other.getX() - getX(), other.getZ() - getZ()) - other.getBbWidth() / 2; }
    private boolean withinReach(LivingEntity target) { double up = target.getY() - getY(); return gap(target) <= REACH && up < HIGH + 0.4 && up + target.getBbHeight() > 0.1; }
    /** Nothing solid between its neck and them. */
    private boolean clear(LivingEntity victim) {
        Vec3 from = position().add(0, 2, 0);
        for (double up : new double[]{0.5, 0.9, 0.1})
            if (level().clip(new ClipContext(from, victim.position().add(0, victim.getBbHeight() * up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        return false;
    }
    private boolean attackable(LivingEntity victim) {
        return victim != this && victim.isAlive() && (victim == prey || !(victim instanceof SnakarrotEntity)) && !SagekiRules.allied(this, victim)
                && !(victim instanceof Player player && (player.isCreative() || player.isSpectator()));
    }
    private void aim(LivingEntity target, float most) {
        setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90, most)); yBodyRot = getYRot(); yHeadRot = getYRot();
        entityData.set(AIM_FAR, (float) Mth.clamp(Math.hypot(target.getX() - getX(), target.getZ() - getZ()) - target.getBbWidth() * 0.25, NEAR, FAR));
        entityData.set(AIM_UP, (float) Mth.clamp(target.getY() - getY() + target.getBbHeight() * 0.6, LOW, HIGH));
    }
    void startStrike(LivingEntity target, boolean venomous) {
        prey = target; aim(target, 60); act(venomous ? VENOM_STRIKE : STRIKE); getNavigation().stop();
        playSound(UCDM.SNAKARROT_HISS.get(), 0.9F, 1.2F + random.nextFloat() * 0.1F);
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (rest > 0) rest--;
        if (action() == NONE) return;
        int t = ++actionTicks;
        getNavigation().stop(); setSpeed(0); setZza(0); setXxa(0); if (onGround()) setDeltaMovement(0, getDeltaMovement().y, 0);
        if (t < COMMIT && prey != null && prey.isAlive()) aim(prey, 18);
        if (t == COMMIT) playSound(UCDM.SNAKARROT_STRIKE.get(), 1, 0.95F + random.nextFloat() * 0.1F);
        if (t == SNAP) snap((ServerLevel) level());
        if (t >= STRIKE_TICKS) { prey = null; act(NONE); rest = REST_TICKS; }
    }
    /** Where its mouth is as it closes. */
    Vec3 mouth() { return position().add(BodyPart.offset(yBodyRot, 0, entityData.get(AIM_UP), entityData.get(AIM_FAR))); }
    /** The mouth closes: its prey, or else the nearest one there, is bitten. */
    private void snap(ServerLevel server) {
        playSound(UCDM.SNAKARROT_BITE.get(), 1.1F, 0.95F + random.nextFloat() * 0.1F);
        Vec3 mouth = mouth();
        server.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(mouth, 1.3, 1.5, 1.3), victim -> attackable(victim) && clear(victim))
                .stream().min(Comparator.comparingDouble(victim -> victim == prey ? -1 : victim.getBoundingBox().getCenter().distanceToSqr(mouth))).ifPresent(this::doHurtTarget);
    }
    /** The bite of a venomous strike poisons: Poison II for 7 s. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && action() == VENOM_STRIKE && target instanceof LivingEntity victim && level() instanceof ServerLevel server) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 1), this);
            server.sendParticles(VENOM, victim.getX(), victim.getY(0.6), victim.getZ(), 16, 0.3, 0.4, 0.3, 0.05);
            server.sendParticles(ParticleTypes.ITEM_SLIME, victim.getX(), victim.getY(0.6), victim.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
        }
        return hit;
    }
    /** No poison harms it. */
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && super.canBeAffected(effect); }

    /** It goes after its prey and strikes at whatever is within reach. */
    class HuntGoal extends Goal {
        private int repath;
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { LivingEntity target = getTarget(); return target != null && target.isAlive() || action() != NONE; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            repath = 0; setAggressive(true);
            if (tickCount - lastHiss < 160) return;
            lastHiss = tickCount; level().broadcastEntityEvent(SnakarrotEntity.this, HISS_EVENT);
            playSound(UCDM.SNAKARROT_HISS.get(), 1.4F, 0.9F + random.nextFloat() * 0.1F); playSound(UCDM.SNAKARROT_FRILL.get(), 1.2F, 0.9F + random.nextFloat() * 0.1F);
        }
        @Override public void stop() { setAggressive(false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            getLookControl().setLookAt(target, 30, 30);
            if (action() != NONE) return;
            boolean reaches = withinReach(target) && clear(target);
            if (rest == 0 && reaches) { startStrike(target, random.nextFloat() < POISON_CHANCE); return; }
            if (--repath > 0) return;
            repath = 4 + random.nextInt(4);
            if (gap(target) > CLOSE || !reaches) getNavigation().moveTo(target, 1.1); else getNavigation().stop();
        }
    }

    // --- Its body: what the renderer needs, and where its head and coils are ---
    public int hissStarted = -100;
    private int actionStarted = -100;
    private boolean venomous;
    private float pace, paceO, hunt, huntO, acts, actsO, frill, frillO, spring, sinceStep;
    /** 0 still, 1 moving. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** 0 calm, 1 after its prey. */
    public float hunt(float partial) { return Mth.lerp(partial, huntO, hunt); }
    /** How much of the strike shows. */
    public float acts(float partial) { return Mth.lerp(partial, actsO, acts); }
    /** 0 wilted, 1 open, a little more as it springs open. */
    public float frill(float partial) { return Mth.lerp(partial, frillO, frill); }
    public float actsFor(float partial) { return tickCount + partial - actionStarted; }
    /** Whether venom drips from its fangs: until the mouth closes. */
    public boolean drips() { return venomous && tickCount - actionStarted <= SNAP && action() != NONE; }

    /** The strikes to mix so that its mouth ends where it aims, and how much of each. */
    public interface Mix { void add(String strike, float weight); }
    public void strikes(Mix mix) {
        double far = entityData.get(AIM_FAR); float up = (float) ((entityData.get(AIM_UP) - LOW) / (HIGH - LOW));
        int from = far < MIDDLE ? 0 : 1; float u = (float) (from == 0 ? (far - NEAR) / (MIDDLE - NEAR) : (far - MIDDLE) / (FAR - MIDDLE));
        for (int high = 0; high < 2; high++) for (int k = 0; k < 2; k++) mix.add(STRIKES[high * 3 + from + k], (high == 0 ? 1 - up : up) * (k == 0 ? 1 - u : u));
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || action() == NONE) return;
        actionStarted = tickCount; venomous = action() == VENOM_STRIKE;
    }
    @Override public void handleEntityEvent(byte id) { if (id == HISS_EVENT) hissStarted = tickCount; else super.handleEntityEvent(id); }

    @Override public void tick() {
        super.tick();
        if (!isDeadOrDying()) body.tick(this);
        motion();
        place(head, "cabeca"); place(neck, "pescoco");
        if (body.ready()) for (int i = 0; i < coils.length; i++) coils[i].put(body.joint(COIL_AT[i]));
    }
    private void place(BodyPart part, String name) {
        Vec3 at;
        if (isDeadOrDying()) at = PATHS.at("death", name, deathTime);
        else if (action() == NONE) at = PATHS.at(hunt > 0.5F && pace > 0.5F ? "chase" : "idle", name, hunt > 0.5F && pace > 0.5F ? body.waves() * 20 : tickCount);
        else {
            double[] sum = new double[3]; float t = actsFor(0);
            strikes((strike, weight) -> { Vec3 p = PATHS.at(strike, name, t); sum[0] += p.x * weight; sum[1] += p.y * weight; sum[2] += p.z * weight; });
            at = new Vec3(sum[0], sum[1], sum[2]);
        }
        part.place(at.x, at.y - part.getBbHeight() / 2, at.z);
    }
    private void motion() {
        paceO = pace; huntO = hunt; actsO = acts; frillO = frill;
        double flat = Math.hypot(getX() - xo, getZ() - zo); if (flat > 3) flat = 0;
        boolean open = isAggressive() || hurtTime > 0 || action() != NONE;
        pace = Mth.approach(pace, Math.min(1, (float) flat / 0.06F), 0.12F); hunt = Mth.approach(hunt, open ? 1 : 0, 0.1F); acts = Mth.approach(acts, action() == NONE ? 0 : 1, 0.25F);
        spring = (spring + ((open ? 1 : 0) - frill) * 0.3F) * 0.62F; frill = Mth.clamp(frill + spring, 0, 1.2F);
        if (!level().isClientSide || isDeadOrDying()) return;
        if (onGround() && (sinceStep += (float) flat) > 1.6F) {
            sinceStep = 0; level().playLocalSound(getX(), getY(), getZ(), UCDM.SNAKARROT_SLITHER.get(), SoundSource.HOSTILE, 0.45F + 0.3F * hunt, 0.9F + random.nextFloat() * 0.2F, false);
            BlockState ground = getBlockStateOn();
            if (hunt > 0.5F && !ground.isAir() && body.ready()) for (int i = 0; i < 5; i++) {
                Vec3 at = body.joint(1 + random.nextInt(7)); level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, 0, 0.1, 0);
            }
        }
        if (drips() && actsFor(0) >= 3) {
            double[] sum = new double[3]; strikes((strike, weight) -> { Vec3 p = PATHS.at(strike, "boca", actsFor(0)); sum[0] += p.x * weight; sum[1] += p.y * weight; sum[2] += p.z * weight; });
            for (int side = -1; side <= 1; side += 2) { Vec3 at = position().add(BodyPart.offset(yBodyRot, sum[0] + side * 0.26, sum[1] - 0.25, sum[2] + 0.1)); level().addParticle(DROP, at.x, at.y - random.nextFloat() * 0.5, at.z, 0, -0.1, 0); }
        }
    }

    // --- Its death: it falls and coils up around itself ---
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide) { if (deathTime == 15) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.GENERIC_BIG_FALL, SoundSource.HOSTILE, 1, 0.8F, false); return; }
        if (deathTime < DEATH_TICKS || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60); remove(RemovalReason.KILLED);
    }

    /** Plains, savannas and meadows, at night, on the surface. */
    public static boolean canSpawn(EntityType<SnakarrotEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) return false;
        return MobSpawnType.isSpawner(reason) || level.canSeeSky(pos);
    }

    @Override protected SoundEvent getAmbientSound() { return UCDM.SNAKARROT_HISS.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.SNAKARROT_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.SNAKARROT_DEATH.get(); }
    /** It has no feet: its body is heard as it drags along (see motion). */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }
    @Override public int getAmbientSoundInterval() { return 200; }
}
