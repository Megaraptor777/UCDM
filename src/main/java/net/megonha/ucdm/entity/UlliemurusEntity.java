package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.PyrotitanShakePayload;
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
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Ulliemurus: a long-necked giant of the plains and savannas, out by day in herds with its young. It is neutral: it only
 * fights those who provoke it, and then the whole herd turns on them, but for the young, who run to the adults; it cannot be
 * tamed. It bends down or stretches up to browse on the leaves of trees (without stripping them), wades across rivers with its
 * feet on the bottom, and hay bales make two of them breed.
 * It draws its neck back and sweeps it across the ground ahead, which hurts whoever it passes through; or rears up on its hind
 * legs and brings its front feet crashing down: a wave runs along the ground, 9 blocks out, that a wall stops and a jump clears.
 * Both spare whoever has no part in the fight. Its neck, head and tail can be hit too.
 */
public class UlliemurusEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "ulliemurus_biomes"));
    public static final double GIVE_UP = 40, STOMP_RADIUS = 9, HERD = 24;
    public static final float STOMP_DAMAGE = 50;
    /** Ticks: how long the stomp lasts and when the feet land; how long the neck strike lasts and while it sweeps; and between one and the next. */
    public static final int STOMP_TICKS = 44, STOMP_HIT = 24, STOMP_COOLDOWN = 90, STRIKE_TICKS = 36, SWEEP_FROM = 14, SWEEP_TO = 22, STRIKE_COOLDOWN = 12, BROWSE_TICKS = 115;
    /** From its centre, the distances its head sweeps the ground at; nearer, the neck passes overhead. */
    static final double STRIKE_NEAR = 11, STRIKE_FAR = 14;
    /** How far the wave runs each tick, in blocks; and from its centre to its front feet. */
    static final double WAVE_SPEED = 1.1, FEET_AHEAD = 2.8;
    public static final int NONE = 0, STRIKE_R = 1, STRIKE_L = 2, STOMP = 3;
    private static final String[] CLIPS = {null, "strike_r", "strike_l", "stomp"}, NECK = {"boca", "cabeca", "pescoco4", "pescoco3"};
    /** Ticks after it starts browsing at which the first bite comes; one each second. */
    private static final int FIRST_BITE = 15, BITE = 3;
    private static final byte WAVE_EVENT = 73, CALL_EVENT = 74;
    private static final float NOT_BROWSING = 9;
    private static final ModelPaths ADULT = new ModelPaths("ulliemurus"), YOUNG = new ModelPaths("ulliemurus_baby");
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(UlliemurusEntity.class, EntityDataSerializers.INT);
    /** How it holds its neck browsing: -1 all the way down, 0 as usual, 1 all the way up; or NOT_BROWSING. */
    private static final EntityDataAccessor<Float> BROWSE = SynchedEntityData.defineId(UlliemurusEntity.class, EntityDataSerializers.FLOAT);

    private final BodyPart head = new BodyPart(this, 1.8F, 1.8F), neck4 = new BodyPart(this, 1.7F, 2.4F), neck3 = new BodyPart(this, 1.9F, 3), neck2 = new BodyPart(this, 2.1F, 2.9F), neck1 = new BodyPart(this, 2.5F, 3.4F),
            chest = new BodyPart(this, 4.2F, 4.4F), rump = new BodyPart(this, 4.2F, 4.4F), tail = new BodyPart(this, 2.4F, 2.4F), tailEnd = new BodyPart(this, 1.8F, 1.5F);
    private final BodyPart[] parts = {head, neck4, neck3, neck2, neck1, chest, rump, tail, tailEnd};
    private static final String[] PART_AT = {"cabeca", "pescoco4", "pescoco3", "pescoco2", "pescoco1", "torax", "barriga", "cauda2", "cauda4"};

    private int actionTicks, stompCooldown = 40, strikeCooldown, browseTicks;
    private boolean lastFromRight;
    private float lockedYaw;
    private BlockPos leaves;
    /** Looks for leaves right away, not when it feels like it. */
    boolean hungry;
    private final Set<LivingEntity> struck = new HashSet<>();
    private final List<Wave> waves = new ArrayList<>();

    public UlliemurusEntity(EntityType<? extends Animal> type, Level level) {
        super(type, level);
        xpReward = 30;
        setPathfindingMalus(PathType.WATER, 1); setPathfindingMalus(PathType.WATER_BORDER, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.ATTACK_DAMAGE, 40).add(Attributes.ARMOR, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE).define(BROWSE, NOT_BROWSING); }
    public int action() { return entityData.get(ACTION); }
    public boolean isBrowsing() { return entityData.get(BROWSE) != NOT_BROWSING; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new SurfaceGoal());
        goalSelector.addGoal(1, new RunToTheAdultsGoal());
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(3, new BigBreedGoal(this, 0.8));
        goalSelector.addGoal(4, new TemptGoal(this, 0.9, stack -> stack.is(Items.HAY_BLOCK), false));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(6, new BrowseGoal());
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendTheHerdGoal());
    }

    // --- the herd ---
    private List<UlliemurusEntity> herd() { return level().getEntitiesOfClass(UlliemurusEntity.class, getBoundingBox().inflate(HERD), LivingEntity::isAlive); }

    /** Hurt, it turns on the attacker, and so does the rest of the herd; the young leave it to the adults. */
    class DefendTheHerdGoal extends TargetGoal {
        private int lastHurt = -1;
        DefendTheHerdGoal() { super(UlliemurusEntity.this, true); setFlags(EnumSet.of(Flag.TARGET)); }
        @Override public boolean canUse() {
            LivingEntity attacker = getLastHurtByMob();
            return attacker != null && !(attacker instanceof UlliemurusEntity) && getLastHurtByMobTimestamp() != lastHurt && canAttack(attacker, TargetingConditions.DEFAULT.ignoreLineOfSight());
        }
        @Override public void start() {
            LivingEntity attacker = getLastHurtByMob();
            lastHurt = getLastHurtByMobTimestamp();
            for (UlliemurusEntity member : herd()) {
                if (member.isBaby() || member != UlliemurusEntity.this && member.getTarget() != null) continue;
                if (member.getTarget() == null) member.level().broadcastEntityEvent(member, CALL_EVENT);
                member.setTarget(attacker);
            }
            super.start();
        }
    }
    /** Hurt, a young one runs to put the nearest adult between itself and its attacker; with none around, it just runs. */
    class RunToTheAdultsGoal extends Goal {
        private int until;
        RunToTheAdultsGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return isBaby() && getLastHurtByMob() != null && tickCount - getLastHurtByMobTimestamp() < 100; }
        @Override public boolean canContinueToUse() { return isBaby() && tickCount < until; }
        @Override public void start() { until = tickCount + 140; stopBrowsing(); getNavigation().stop(); }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity attacker = getLastHurtByMob();
            if (attacker != null && tickCount - getLastHurtByMobTimestamp() < 40) until = tickCount + 140;
            if (!getNavigation().isDone() && tickCount % 10 != 0) return;
            UlliemurusEntity adult = null;
            for (UlliemurusEntity other : herd()) if (!other.isBaby() && (adult == null || distanceToSqr(other) < distanceToSqr(adult))) adult = other;
            if (adult != null) {
                Vec3 away = attacker == null ? position().subtract(adult.position()) : adult.position().subtract(attacker.position());
                Vec3 to = adult.position().add(away.multiply(1, 0, 1).normalize().scale(5));
                if (position().subtract(to).horizontalDistanceSqr() > 4) getNavigation().moveTo(to.x, to.y, to.z, 1.6); else getNavigation().stop();
            } else if (attacker != null && getNavigation().isDone()) {
                Vec3 to = DefaultRandomPos.getPosAway(UlliemurusEntity.this, 16, 7, attacker.position());
                if (to != null) getNavigation().moveTo(to.x, to.y, to.z, 1.6);
            }
        }
    }
    /** Whether they are in the fight: the herd is after them, or they are after the herd. Never another Ulliemurus. */
    public boolean foe(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof UlliemurusEntity || e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (e instanceof Mob mob && mob.getTarget() instanceof UlliemurusEntity) return true;
        for (UlliemurusEntity member : herd()) if (member.getTarget() == e || member.getLastHurtByMob() == e) return true;
        return false;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (stompCooldown > 0) stompCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        LivingEntity target = getTarget();
        if (target != null && (isBaby() || !target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
    }

    // --- its blows ---
    /** Walks up until its target is where its neck sweeps, faces it and strikes; too close for the neck, it stomps, or backs away. */
    class FightGoal extends Goal {
        FightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return !isBaby() && (action() != NONE || getTarget() != null && getTarget().isAlive()); }
        @Override public void start() { stopBrowsing(); }
        @Override public void stop() { getNavigation().stop(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (action() != NONE || target == null) { getNavigation().stop(); return; }
            getLookControl().setLookAt(target, 30, 30);
            Vec3 to = target.position().subtract(position());
            double far = to.horizontalDistance();
            if (stompCooldown == 0 && target.position().subtract(feet()).horizontalDistance() < STOMP_RADIUS - 1 && Math.abs(to.y) < 3 && (far < STRIKE_NEAR || random.nextInt(60) == 0)) { act(STOMP); return; }
            if (far > STRIKE_FAR - 1) { if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, 1.15); return; }
            getNavigation().stop();
            boolean faces = face(to, 5) < 25;
            if (far < STRIKE_NEAR) getMoveControl().strafe(-0.6F, 0);
            else if (faces && strikeCooldown == 0) act(lastFromRight ? STRIKE_L : STRIKE_R);
        }
    }
    /** Turns its whole body that way, at most so many degrees; and how many are left. */
    private float face(Vec3 to, float most) {
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
        yBodyRot = Mth.approachDegrees(yBodyRot, yaw, most); setYRot(yBodyRot); lockedYaw = yBodyRot;
        return Math.abs(Mth.degreesDifference(yBodyRot, yaw));
    }
    /** Starts one of its blows: from here on it does not turn any more. */
    public void act(int action) {
        stopBrowsing(); getNavigation().stop();
        lockedYaw = yBodyRot; actionTicks = 0; struck.clear();
        entityData.set(ACTION, action);
        if (action == STOMP) playSound(SoundEvents.RAVAGER_ROAR, 2.5F, 0.4F);
        else { lastFromRight = action == STRIKE_R; playSound(SoundEvents.SNIFFER_DIGGING_STOP, 2, 0.5F); }
    }
    private void actionTick(ServerLevel server) {
        int action = action();
        if (action == NONE) return;
        actionTicks++;
        if (action == STOMP) {
            if (actionTicks == STOMP_HIT) stomp(server);
        } else {
            if (actionTicks == SWEEP_FROM - 1) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.5F, 0.35F);
            if (actionTicks >= SWEEP_FROM && actionTicks <= SWEEP_TO) sweep(server);
        }
        if (actionTicks < (action == STOMP ? STOMP_TICKS : STRIKE_TICKS)) return;
        if (action == STOMP) stompCooldown = STOMP_COOLDOWN + random.nextInt(40);
        strikeCooldown = STRIKE_COOLDOWN;
        entityData.set(ACTION, NONE);
    }
    /** Where a point of its model is, as its body stands. */
    private Vec3 onWorld(Vec3 at) { return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z).scale(getAgeScale())); }
    /** What the head and the upper half of the neck pass through this tick: 40 damage, once each, and a hard shove the way the neck goes. */
    private void sweep(ServerLevel server) {
        String clip = CLIPS[action()];
        List<LivingEntity> near = server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(16), e -> !struck.contains(e) && foe(e));
        for (int step = 1; step <= 3 && !near.isEmpty(); step++) {
            Vec3[] at = new Vec3[NECK.length];
            for (int i = 0; i < at.length; i++) at[i] = onWorld(ADULT.at(clip, NECK[i], actionTicks - 1 + step / 3F));
            for (LivingEntity victim : near) {
                if (struck.contains(victim)) continue;
                AABB body = victim.getBoundingBox().inflate(1);   // as thick as its head
                for (int i = 0; i + 1 < at.length; i++) {
                    if (!body.contains(at[i]) && body.clip(at[i], at[i + 1]).isEmpty()) continue;
                    Vec3 middle = at[i].add(at[i + 1]).scale(0.5);
                    if (server.clip(new ClipContext(middle, victim.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) continue;
                    struck.add(victim);
                    if (victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE))) {
                        Vec3 way = BodyPart.offset(yBodyRot, action() == STRIKE_R ? -1 : 1, 0, 0.4);
                        victim.knockback(1.8, -way.x, -way.z); victim.hurtMarked = true;
                        playSound(SoundEvents.RAVAGER_ATTACK, 1.8F, 0.5F);
                    }
                    break;
                }
            }
        }
        // the head brushes the ground: dust where it goes
        Vec3 mouth = onWorld(ADULT.at(clip, "boca", actionTicks));
        BlockPos under = BlockPos.containing(mouth.x, mouth.y - 0.8, mouth.z);
        BlockState ground = server.getBlockState(under);
        if (ground.getRenderShape() != RenderShape.INVISIBLE) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), mouth.x, under.getY() + 1.1, mouth.z, 10, 0.5, 0.1, 0.5, 0.15);
    }

    /** Where the front feet come down. */
    public Vec3 feet() { return position().add(BodyPart.offset(yBodyRot, 0, 0, FEET_AHEAD * getAgeScale())); }
    /** The front feet crash down: the ground shakes, and the wave starts from there. */
    public void stomp(ServerLevel server) {
        Vec3 c = feet();
        waves.add(new Wave(c));
        server.broadcastEntityEvent(this, WAVE_EVENT);
        server.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 2.5F, 0.5F);
        server.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 1.5F, 0.4F);
        PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 48, new PyrotitanShakePayload(c, 28, 0.6F, 14));
    }
    /** The wave of a stomp: it runs along the ground, over steps of one block and drops of two; the server's hurts, the client's is seen. */
    private class Wave {
        private final Vec3 from;
        private final Set<LivingEntity> reached = new HashSet<>();
        private double radius;
        Wave(Vec3 from) { this.from = from; }
        /** Runs on; false once it has faded. */
        boolean run() {
            double before = radius;
            radius = Math.min(STOMP_RADIUS, radius + (radius == 0 ? 2.2 : WAVE_SPEED));
            if (level() instanceof ServerLevel server) hurt(server); else dust(before);
            return radius < STOMP_RADIUS;
        }
        /** The height of the ground it runs on, that far that way; NaN if a wall or a pit stops it on the way. */
        double ground(double x, double z, double far) {
            double y = from.y;
            for (double r = 0; ; r = Math.min(far, r + 0.5)) {
                y = floor(level(), from.x + x * r, y, from.z + z * r);
                if (Double.isNaN(y) || r >= far) return y;
            }
        }
        private void hurt(ServerLevel server) {
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(radius + 2, 6, radius + 2), e -> !reached.contains(e) && foe(e))) {
                Vec3 to = victim.position().subtract(from).multiply(1, 0, 1);
                double far = to.length();
                if (far - victim.getBbWidth() / 2 > radius) continue;
                reached.add(victim);   // it passes each only once: whoever is in the air as it does is safe
                Vec3 way = far < 1e-3 ? BodyPart.offset(yBodyRot, 0, 0, 1) : to.scale(1 / far);
                double ground = ground(way.x, way.z, far);
                if (Double.isNaN(ground) || victim.getY() - ground > 0.4 || victim.getY() - ground < -1.1) continue;
                victim.invulnerableTime = 0;
                if (!PrimordialEnergy.hurt(victim, damageSources().mobAttack(UlliemurusEntity.this), STOMP_DAMAGE, Release.EARTH)) continue;
                victim.push(way.x * 1.2, 0.8, way.z * 1.2); victim.hurtMarked = true;
                if (victim instanceof net.minecraft.server.level.ServerPlayer player) player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            }
        }
        private void dust(double before) {
            int around = 10 + (int) (radius * 5);
            for (int i = 0; i < around; i++) {
                double a = Mth.TWO_PI * (i + random.nextDouble()) / around, x = Math.cos(a), z = Math.sin(a), r = Mth.lerp(random.nextDouble(), before, radius), y = ground(x, z, r);
                if (Double.isNaN(y)) continue;
                double px = from.x + x * r, pz = from.z + z * r;
                BlockState state = level().getBlockState(BlockPos.containing(px, y - 0.1, pz));
                if (state.getRenderShape() == RenderShape.INVISIBLE) continue;
                if (state.is(BlockTags.DIRT)) state = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();   // the earth under the grass, not the grass
                for (int k = 0; k < 8; k++) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), px + random.nextDouble() - 0.5, y + 0.1 + random.nextDouble() * 0.5, pz + random.nextDouble() - 0.5, x * 0.2, 0.35 + random.nextDouble() * 0.3, z * 0.2);
                if (i % 2 == 0) level().addParticle(ParticleTypes.POOF, px, y + 0.2, pz, x * 0.12, 0.05 + random.nextDouble() * 0.06, z * 0.12);
            }
        }
    }
    /** The top of the ground at x, z, from a step up to two blocks down from y; NaN if there is a wall or nothing there. */
    static double floor(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int base = Mth.floor(y + 0.01);
        for (int by = base + 1; by >= base - 3; by--) {
            pos.set(Mth.floor(x), by, Mth.floor(z));
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double top = by + shape.max(net.minecraft.core.Direction.Axis.Y);
            return top - y > 1.05 || y - top > 2.05 ? Double.NaN : top;
        }
        return Double.NaN;
    }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    // --- browsing on leaves ---
    private ModelPaths paths() { return isBaby() ? YOUNG : ADULT; }
    /** Where its mouth is, holding its neck that way (see BROWSE). */
    private Vec3 mouth(float neck) { return paths().at("alcance", "boca", (neck + 1) * 10).scale(getAgeScale()); }
    /** How it has to hold its neck for its mouth to be that high above its feet; NaN if it cannot. */
    public float neckFor(double height) {
        if (height < Math.max(1.2, mouth(-1).y) || height > mouth(1).y + 0.4) return Float.NaN;
        float low = -1, high = 1;
        for (int i = 0; i < 12; i++) { float middle = (low + high) / 2; if (mouth(middle).y < height) low = middle; else high = middle; }
        return (low + high) / 2;
    }
    /** Now and then, out of a fight, it walks up to some leaves, puts its mouth to them and browses. */
    class BrowseGoal extends Goal {
        private int ticks;
        BrowseGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            if (getTarget() != null || !hungry && random.nextInt(isBaby() ? 300 : 160) != 0) return false;
            hungry = false;
            leaves = findLeaves();
            return leaves != null;
        }
        @Override public boolean canContinueToUse() { return getTarget() == null && leaves != null && (isBrowsing() || ticks < 300) && level().getBlockState(leaves).is(BlockTags.LEAVES); }
        @Override public void start() { ticks = 0; }
        @Override public void stop() { getNavigation().stop(); stopBrowsing(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            if (leaves == null || isBrowsing()) return;   // every other tick comes without asking whether it goes on: the meal may just have ended
            ticks++;
            Vec3 to = Vec3.atCenterOf(leaves).subtract(position());
            float neck = neckFor(to.y);
            if (Float.isNaN(neck)) { leaves = null; return; }
            double off = to.horizontalDistance() - mouth(neck).z;
            if (Math.abs(off) < 0.8) { getNavigation().stop(); if (face(to, 4) < 4) browse(leaves); }
            else if (off < 0) { getNavigation().stop(); face(to, 4); getMoveControl().strafe(-0.5F, 0); }
            else if (off < 5) { getNavigation().stop(); Vec3 step = position().add(to.multiply(1, 0, 1).normalize().scale(off)); getMoveControl().setWantedPosition(step.x, step.y, step.z, 0.6); }   // its navigation would call it close enough
            else if (getNavigation().isDone() || ticks % 20 == 0) {
                Vec3 stand = position().add(to.multiply(1, 0, 1).normalize().scale(off));
                if (!getNavigation().moveTo(stand.x, stand.y, stand.z, 0.7)) ticks += 20;
            }
        }
    }
    /** The nearest leaves within 16 blocks that its mouth can reach, up or down. */
    public BlockPos findLeaves() {
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-16, 1, -16), blockPosition().offset(16, Mth.floor(mouth(1).y), 16))) {
            if (!level().getBlockState(pos).is(BlockTags.LEAVES)) continue;
            float neck = neckFor(pos.getY() + 0.5 - getY());
            if (Float.isNaN(neck)) continue;
            // the fewer steps the better, and rather with its neck as it is
            double away = Vec3.atCenterOf(pos).subtract(position()).horizontalDistance() - mouth(neck).z, cost = Math.abs(away) * (away < 0 ? 2 : 1) + Math.abs(neck) * 3;
            if (cost < least) { least = cost; best = pos.immutable(); }
        }
        return best;
    }
    /** Puts its mouth to those leaves. */
    public void browse(BlockPos pos) {
        leaves = pos; browseTicks = 0; lockedYaw = yBodyRot;
        entityData.set(BROWSE, neckFor(pos.getY() + 0.5 - getY()));
    }
    private void stopBrowsing() { leaves = null; entityData.set(BROWSE, NOT_BROWSING); }
    /** A mouthful of leaves each second: their particles and rustle (the tree keeps them), and a little health. */
    private void browseTick(ServerLevel server) {
        if (!isBrowsing()) return;
        if (++browseTicks >= BROWSE_TICKS || leaves == null) { stopBrowsing(); return; }
        if (browseTicks < FIRST_BITE || (browseTicks - FIRST_BITE) % 20 != BITE) return;
        BlockState state = server.getBlockState(leaves);
        if (!state.is(BlockTags.LEAVES)) { stopBrowsing(); return; }
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), leaves.getX() + 0.5, leaves.getY() + 0.5, leaves.getZ() + 0.5, 14, 0.4, 0.4, 0.4, 0.05);
        server.playSound(null, leaves, SoundEvents.CAMEL_EAT, SoundSource.NEUTRAL, 1.2F, 0.6F);
        server.playSound(null, leaves, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.NEUTRAL, 1, 0.8F);
        heal(3);
        if (isBaby()) ageUp(60);
    }

    // --- in water: its feet stay on the bottom, unless it is deep enough to cover its head ---
    private boolean overItsHead() { return getFluidHeight(FluidTags.WATER) > getEyeHeight() - 1; }
    @Override protected boolean isAffectedByFluids() { return isInLava() || overItsHead(); }
    @Override public boolean isPushedByFluid() { return false; }
    class SurfaceGoal extends Goal {
        SurfaceGoal() { setFlags(EnumSet.of(Flag.JUMP)); }
        @Override public boolean canUse() { return isInLava() || overItsHead(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() { if (random.nextFloat() < 0.8F) getJumpControl().jump(); }
    }
    /** Its eyes are way above its body: only what its body is stuck in smothers it. */
    @Override public boolean isInWall() { return !noPhysics && level().collidesWithSuffocatingBlock(this, getBoundingBox().deflate(0.3)); }

    // --- every tick ---
    /** Striking or browsing, its body stays where it aimed. */
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (level().isClientSide || action() == NONE && !isBrowsing()) { super.clientTick(); return; }
                yBodyRot = lockedYaw; setYRot(lockedYaw); yHeadRot = Mth.rotateIfNecessary(yHeadRot, lockedYaw, 60);
            }
        };
    }
    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) { if (isAlive()) { actionTick(server); browseTick(server); } } else clientTick();
        waves.removeIf(wave -> !wave.run());
        for (int i = 0; i < parts.length; i++) {
            Vec3 at = point(PART_AT[i]);
            parts[i].place(at.x, at.y - parts[i].getBbHeight() / getAgeScale() / 2, at.z);
        }
    }
    /** Where that point of its model is now, as an adult's: right, up and ahead of its feet. */
    private Vec3 point(String name) {
        ModelPaths paths = paths();
        if (isDeadOrDying()) return paths.at("death", name, deathTime);
        String clip = CLIPS[action()];
        if (clip != null) return ADULT.at(clip, name, level().isClientSide ? tickCount - actionStarted : actionTicks);
        Vec3 still = paths.at("idle", name, tickCount);
        float neck = entityData.get(BROWSE);
        return neck == NOT_BROWSING ? still : still.lerp(paths.at(neck < 0 ? "low" : "high", name, tickCount), Math.abs(neck));
    }

    // --- client: what the renderer needs ---
    /** Called where a foot of an adult comes down, or all of it, and how hard, for the tremor (set by the renderer). */
    public static BiConsumer<Vec3, Float> tremor = (at, force) -> { };
    public int actionStarted = -100, callStarted = -100, browseStarted = -100;
    private int shown;
    private float stride, strideO, pace, paceO, gait, gaitO, browse, browseO, neck, neckO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** 0 walking, 1 trotting. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** How far it has got into browsing, 0 to 1; and how it holds its neck then (see BROWSE). */
    public float browsing(float partial) { return Mth.lerp(partial, browseO, browse); }
    public float neck(float partial) { return Mth.lerp(partial, neckO, neck); }
    public String shown() { return CLIPS[shown]; }
    /** Ticks since it started to chew, or less than 0. */
    public float chewing(float partial) { return tickCount + partial - browseStarted - FIRST_BITE; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide) return;
        if (ACTION.equals(key) && action() != NONE) { shown = action(); actionStarted = tickCount; }
        if (BROWSE.equals(key) && isBrowsing()) browseStarted = tickCount;
    }
    @Override public void handleEntityEvent(byte id) {
        if (id == WAVE_EVENT) waves.add(new Wave(feet())); else if (id == CALL_EVENT) callStarted = tickCount; else super.handleEntityEvent(id);
    }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; browseO = browse; neckO = neck;
        browse = Mth.approach(browse, isBrowsing() ? 1 : 0, 0.07F);
        if (isBrowsing()) neck = browseO == 0 ? entityData.get(BROWSE) : Mth.approach(neck, entityData.get(BROWSE), 0.05F);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / getAgeScale();
        if (moved > 3 || !onGround() && !isInWater()) moved = 0;
        pace = Mth.approach(pace, Math.min(1, moved / 0.05F), 0.1F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.13F : 0.16F) ? 1 : 0, 0.08F);
        float before = stride;
        stride += moved / Mth.lerp(gait, paths().stride("walk"), paths().stride("run"));
        if (pace < 0.4F || isDeadOrDying()) return;
        // the hind foot of one side, then the front one of the same side; then the other side
        float delay = Mth.lerp(gait, 0.25F, 0.38F);
        for (int i = 0; i < 4; i++) {
            float phase = i / 2 * 0.5F + (i % 2 == 0 ? 0 : delay);
            if (Mth.floor(before - phase) != Mth.floor(stride - phase)) footDown(i / 2 == 0 ? 1.9 : -1.9, i % 2 == 0 ? -1.2 : 4);
        }
    }
    /** A foot lands: its sound, and the dust it raises, or the splash; near an adult the ground trembles. */
    private void footDown(double side, double ahead) {
        Vec3 at = position().add(BodyPart.offset(yBodyRot, side, 0, ahead).scale(getAgeScale()));
        boolean wet = isInWater();
        level().playLocalSound(at.x, at.y, at.z, wet ? SoundEvents.GENERIC_SPLASH : SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, isBaby() ? 0.4F : wet ? 0.7F : 1.2F, isBaby() ? 0.8F : 0.4F, false);
        double y = wet ? getY() + getFluidHeight(FluidTags.WATER) : at.y + 0.1, wide = getAgeScale();
        BlockState ground = level().getBlockState(BlockPos.containing(at.x, getY() - 0.2, at.z));
        if (ground.is(BlockTags.DIRT)) ground = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        for (int i = 0; i < (isBaby() ? 5 : 16); i++) {
            double a = random.nextDouble() * Mth.TWO_PI, x = Math.cos(a) * wide, z = Math.sin(a) * wide;
            if (wet) level().addParticle(ParticleTypes.SPLASH, at.x + x, y, at.z + z, x * 0.1, 0.2, z * 0.1);
            else if (ground.getRenderShape() != RenderShape.INVISIBLE) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x + x, y, at.z + z, x * 0.15, 0.1, z * 0.15);
            if (!wet && !isBaby() && i % 4 == 0) level().addParticle(ParticleTypes.POOF, at.x + x, y, at.z + z, x * 0.04, 0.02, z * 0.04);
        }
        if (!isBaby()) tremor.accept(at, Mth.lerp(gait, 0.22F, 0.38F));
    }
    /** It takes its time to fall. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide && deathTime == 18 && !isBaby()) tremor.accept(position(), 0.8F);
        if (level().isClientSide && deathTime == 18) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.GENERIC_BIG_FALL, SoundSource.NEUTRAL, 2, 0.5F, false);
        if (deathTime < 36 || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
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
        if (MobSpawnType.isSpawner(reason)) return true;
        return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) && level.canSeeSky(pos) && level.getLevel().isDay();
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SNIFFER_IDLE; }
    @Override public void playAmbientSound() {
        super.playAmbientSound();
        if (!level().isClientSide && action() == NONE && !isBrowsing()) level().broadcastEntityEvent(this, CALL_EVENT);
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SNIFFER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SNIFFER_DEATH; }
    /** The steps are heard when its feet come down (see footDown). */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }
    @Override protected float getSoundVolume() { return 2; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 0.9F : 0.45F); }
    @Override public int getAmbientSoundInterval() { return 260; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    /** The neck and the tail reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(13 * getAgeScale(), 10 * getAgeScale(), 13 * getAgeScale()); }
}
