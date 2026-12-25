package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Aerocolossus's tornadoes. A <b>cyclone</b> (the Cyclone Dance) races along the ground after one prey for 7 seconds:
 * it tears up the blocks it passes, sweeps up creatures and every other entity and throws them into the air, 200
 * damage to each creature it catches. Two that touch become one, bigger and stronger; and one that passes over lava or fire
 * takes it up and burns. The <b>hurricane</b> (the Eye of the Hurricane) is a wall of wind 18 blocks deep round a small calm
 * eye that wanders: whoever the eye leaves behind is dragged round and torn. The <b>Soul Tornado</b> is a colossal blue-green funnel that creeps after its
 * caster's prey for up to 2 minutes, widening as it lives and with every creature it kills: everything inside takes 500
 * damage a second, 40% of it healing Aerocolossus, and is whirled up and flung out like by any tornado. The souls of those
 * it killed go round in it; and every 5% of its health its caster loses weakens it.
 */
public class AerocolossusTornadoEntity extends Entity {
    public static final int CYCLONE = 0, SOUL = 1, HURRICANE = 2;
    public static final int CYCLONE_LIFE = 140, SOUL_LIFE = 2400, HURRICANE_LIFE = 240, HURRICANE_RISE = 24, FADE = 60;
    static final double CYCLONE_SPEED = 0.55, SOUL_SPEED = 0.12, CYCLONE_RADIUS = 2.6, CYCLONE_HEIGHT = 16;
    static final double SOUL_RADIUS = 7, SOUL_GROWTH = 18, SOUL_PER_KILL = 2, SOUL_MAX_RADIUS = 42, SOUL_LOSS = 7, SOUL_MIN_RADIUS = 4;
    /** The hurricane: how far its winds reach, how wide its calm eye is, and how fast that wanders (slower than one walks). */
    public static final double HURRICANE_RADIUS = 18, HURRICANE_EYE = 5; static final double HURRICANE_SPEED = 0.13, HURRICANE_HEIGHT = 26, MERGE = 1.35, CYCLONE_MAX = 6.5;
    /** The share of its caster's health that has to be taken from it to weaken the Soul Tornado once. */
    static final float SOUL_WOUND = 0.05F;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(AerocolossusTornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(AerocolossusTornadoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SOULS = SynchedEntityData.defineId(AerocolossusTornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BURNING = SynchedEntityData.defineId(AerocolossusTornadoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> FADING = SynchedEntityData.defineId(AerocolossusTornadoEntity.class, EntityDataSerializers.INT);
    private UUID ownerId, preyId;
    private float damage = 200, healShare = 0.4F;
    private int losses, born;
    private float wounds;
    private Vec3 heading = new Vec3(1, 0, 0);
    private final HashSet<UUID> struck = new HashSet<>();

    public AerocolossusTornadoEntity(EntityType<? extends AerocolossusTornadoEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, CYCLONE); builder.define(RADIUS, (float) CYCLONE_RADIUS); builder.define(FADING, 0); builder.define(SOULS, 0); builder.define(BURNING, false);
    }
    void setupCyclone(AerocolossusEntity caster, LivingEntity prey, Vec3 direction, float damage) {
        ownerId = caster.getUUID(); preyId = prey == null ? null : prey.getUUID(); heading = direction.normalize(); this.damage = damage;
        entityData.set(KIND, CYCLONE); entityData.set(RADIUS, (float) CYCLONE_RADIUS);
    }
    void setupSoul(AerocolossusEntity caster, LivingEntity prey, float damage, float healShare) {
        ownerId = caster.getUUID(); preyId = prey == null ? null : prey.getUUID(); this.damage = damage; this.healShare = healShare;
        entityData.set(KIND, SOUL); entityData.set(RADIUS, (float) SOUL_RADIUS);
    }
    void setupHurricane(AerocolossusEntity caster, float damage) {
        ownerId = caster.getUUID(); this.damage = damage; heading = new Vec3(1, 0, 0).yRot(random.nextFloat() * Mth.TWO_PI);
        entityData.set(KIND, HURRICANE); entityData.set(RADIUS, (float) HURRICANE_RADIUS);
    }
    public int kind() { return entityData.get(KIND); }
    public float radius() { return entityData.get(RADIUS); }
    /** How tall it stands: four times its radius for the Soul Tornado. */
    public float height() { return kind() == SOUL ? radius() * 4 : (float) (kind() == HURRICANE ? HURRICANE_HEIGHT : CYCLONE_HEIGHT * radius() / CYCLONE_RADIUS); }
    /** 1 while it stands, falling to 0 as it dies away. */
    public float strength(float partial) { int f = entityData.get(FADING); return f == 0 ? 1 : Mth.clamp((FADE - f - partial) / FADE, 0, 1); }
    /** How many it has killed: their souls go round in it. */
    public int kills() { return entityData.get(SOULS); }
    /** A cyclone that went over lava or fire. */
    public boolean burning() { return entityData.get(BURNING); }
    /** The guardian that called it lost that much health: every {@link #SOUL_WOUND} of it the funnel shrinks, until it goes out. */
    void wounded(float damage) {
        AerocolossusEntity owner = owner(); if (owner == null || kind() != SOUL || entityData.get(FADING) > 0) return;
        for (wounds += damage; wounds >= owner.getMaxHealth() * SOUL_WOUND; wounds -= owner.getMaxHealth() * SOUL_WOUND) {
            losses++;
            if (level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY() + height() * 0.3, getZ(), 60, radius() * 0.5, height() * 0.2, radius() * 0.5, 0.15);
                playSound(net.minecraft.sounds.SoundEvents.SOUL_ESCAPE.value(), 10, 0.6F);
            }
        }
        if (soulRadius() < SOUL_MIN_RADIUS) entityData.set(FADING, 1);
    }
    private double soulRadius() { return Math.min(SOUL_MAX_RADIUS, SOUL_RADIUS + SOUL_GROWTH * Math.min(1, tickCount / (double) SOUL_LIFE) + kills() * SOUL_PER_KILL) - losses * SOUL_LOSS; }
    AerocolossusEntity owner() {
        return ownerId != null && level() instanceof ServerLevel server && server.getEntity(ownerId) instanceof AerocolossusEntity boss ? boss : null;
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(radius() * 1.6, height(), radius() * 1.6); }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 512 * 512; }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        boolean soul = kind() == SOUL;
        AerocolossusEntity owner = owner();
        int life = soul ? SOUL_LIFE : kind() == HURRICANE ? HURRICANE_LIFE : CYCLONE_LIFE;
        if (entityData.get(FADING) > 0 || tickCount - born >= life || soul && (owner == null || !owner.isAlive())) {
            int f = entityData.get(FADING) + 1; entityData.set(FADING, f);
            if (f >= (soul ? FADE : kind() == HURRICANE ? 30 : 10)) { discard(); return; }
        }
        float strength = strength(0);
        if (kind() == HURRICANE) { tickHurricane(server, owner, strength); return; }
        if (soul) entityData.set(RADIUS, (float) Mth.lerp(0.2, radius(), Math.max(SOUL_MIN_RADIUS, soulRadius())));
        move(server, soul);
        double radius = radius(), height = height();
        // Particles: the funnel (its drawn rings come from the renderer), the debris at its foot.
        for (int i = 0; i < (soul ? 10 : 4); i++) {
            double h = random.nextDouble() * height, r = funnel(radius, h, height), a = tickCount * (soul ? 0.25 : 0.6) + random.nextDouble() * Math.PI * 2;
            server.sendParticles(soul ? (i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL) : burning() ? (i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.LARGE_SMOKE) : ParticleTypes.CLOUD,
                    getX() + Math.cos(a) * r, getY() + h, getZ() + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0.02);
        }
        if (strength < 1) return;
        if (!soul) { kindle(server); if (merge(server)) return; }
        lift(server, owner, soul, radius, height);
        if (tickCount % 2 == 0) uproot(server, radius, soul ? 5 : 1);   // a steady stream of debris, not an avalanche of entities
    }
    /** The funnel's radius at a height: narrow at its foot, widest at its top. */
    static double funnel(double radius, double h, double height) { return radius * (0.35 + 0.65 * Mth.clamp(h / height, 0, 1)); }

    /** Over lava or fire it takes it up: from then on it burns, and burns those it catches. */
    private void kindle(ServerLevel server) {
        if (burning() || tickCount % 2 != 0) return;
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-2, -2, -2), blockPosition().offset(2, 1, 2))) {
            BlockState state = server.getBlockState(pos);
            if (!state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) && !state.is(net.minecraft.tags.BlockTags.FIRE)) continue;
            entityData.set(BURNING, true); damage *= 1.25F;
            playSound(net.minecraft.sounds.SoundEvents.FIRECHARGE_USE, 5, 0.6F); server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1, getZ(), 40, 1.5, 1, 1.5, 0.2);
            return;
        }
    }
    /** Two cyclones that touch become one: the older takes the other in, with its strength and its fire; true if this one is no more. */
    private boolean merge(ServerLevel server) {
        for (AerocolossusTornadoEntity other : server.getEntitiesOfClass(AerocolossusTornadoEntity.class, getBoundingBox().inflate(8), e -> e != this && e.kind() == CYCLONE && !e.isRemoved() && e.entityData.get(FADING) == 0)) {
            if (tickCount < 16 || other.tickCount < 16 || other.position().subtract(position()).horizontalDistance() > (radius() + other.radius()) * 0.75) continue;   // not on their way out of its wings
            AerocolossusTornadoEntity one = other.tickCount > tickCount || other.tickCount == tickCount && other.getId() < getId() ? other : this, gone = one == this ? other : this;
            one.entityData.set(RADIUS, (float) Math.min(CYCLONE_MAX, Math.max(one.radius(), gone.radius()) * MERGE)); one.damage = Math.max(one.damage, gone.damage) * 1.3F;
            one.born = one.tickCount - CYCLONE_LIFE / 3; one.struck.clear(); if (gone.burning()) one.entityData.set(BURNING, true);
            server.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, one.getX(), one.getY() + 2, one.getZ(), 1, 0, 0, 0, 0);
            one.playSound(net.minecraft.sounds.SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 6, 0.5F);
            gone.discard();
            return gone == this;
        }
        return false;
    }
    /** The eye wanders and turns; the winds round it drag everyone they hold about it, and wound them twice a second. */
    private void tickHurricane(ServerLevel server, AerocolossusEntity owner, float strength) {
        if (tickCount > HURRICANE_RISE) {
            heading = heading.yRot((Mth.sin(tickCount * 0.04F + getId()) * 2.2F) * Mth.DEG_TO_RAD);
            Vec3 next = position().add(heading.scale(HURRICANE_SPEED)); setPos(next.x, Mth.lerp(0.2, getY(), groundUnder(server, next)), next.z);
        }
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = HURRICANE_EYE + 1 + random.nextDouble() * (HURRICANE_RADIUS - HURRICANE_EYE), h = random.nextDouble() * 10;
            server.sendParticles(ParticleTypes.CLOUD, getX() + Math.cos(a) * r, getY() + h, getZ() + Math.sin(a) * r, 0, -Math.sin(a), 0.05, Math.cos(a), 0.9);
        }
        if (tickCount % 40 == 1) playSound(net.megonha.ucdm.UCDM.AEROCOLOSSUS_TORNADO_SOUND.get(), 8, 0.6F);
        if (tickCount <= HURRICANE_RISE || strength < 0.5F || owner == null) return;   // time to get to the middle
        if (tickCount % 5 == 0) uprootRim(server);
        for (Entity entity : server.getEntities(this, new AABB(position(), position()).inflate(HURRICANE_RADIUS, 0, HURRICANE_RADIUS).expandTowards(0, HURRICANE_HEIGHT, 0).expandTowards(0, -4, 0), e -> !spared(e, owner) && !(e instanceof GoldenFeatherEntity) && !(e instanceof BodyPart))) {
            Vec3 offset = entity.position().subtract(position()).multiply(1, 0, 1); double far = offset.length();
            if (far <= HURRICANE_EYE || far > HURRICANE_RADIUS) continue;
            Vec3 out = offset.scale(1 / far), round = new Vec3(-out.z, 0, out.x);
            if (entity instanceof LivingEntity living) {
                if (!BossTargeting.validVictim(owner, living)) continue;
                if (tickCount % 10 == 0) { living.invulnerableTime = 0; living.hurt(damageSources().thrown(this, owner), damage); }
                if (tickCount % 4 == 0 && BossCategory.of(living) == null) PyrotitanEntity.launch(living, round.scale(0.42).add(out.scale(far > HURRICANE_RADIUS - 3 ? -0.25 : 0)).add(0, living.onGround() ? 0.16 : Math.min(0.02, living.getDeltaMovement().y), 0));
            } else if (tickCount % 4 == 0) { entity.setDeltaMovement(round.scale(0.8).add(0, 0.15, 0)); entity.hurtMarked = true; }
        }
    }
    /** Its rim picks a few loose blocks off the ground. */
    private void uprootRim(ServerLevel server) {
        double a = random.nextDouble() * Math.PI * 2, r = HURRICANE_EYE + 3 + random.nextDouble() * (HURRICANE_RADIUS - HURRICANE_EYE - 3); tear(server, a, r);
    }

    private void move(ServerLevel server, boolean soul) {
        Entity prey = preyId == null ? null : server.getEntity(preyId);
        if (soul && owner() != null && owner().getTarget() != null) prey = owner().getTarget();
        if (prey != null && prey.isAlive()) {
            Vec3 to = prey.position().subtract(position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 1) heading = heading.lerp(to.normalize(), soul ? 0.05 : 0.08).normalize();
        }
        Vec3 next = position().add(heading.scale(soul ? SOUL_SPEED : CYCLONE_SPEED));
        setPos(next.x, groundUnder(server, next), next.z);
    }
    /** Follows the terrain: rises over walls up to 8 blocks, drops into dips up to 10. */
    private double groundUnder(ServerLevel server, Vec3 point) {
        BlockPos pos = BlockPos.containing(point.x, point.y + 0.5, point.z);
        for (int i = 0; i < 8 && !server.getBlockState(pos).getCollisionShape(server, pos).isEmpty(); i++) pos = pos.above();
        for (int i = 0; i < 10 && server.getBlockState(pos.below()).getCollisionShape(server, pos.below()).isEmpty(); i++) pos = pos.below();
        return pos.getY();
    }
    private boolean spared(Entity entity, AerocolossusEntity owner) {
        if (entity == owner || entity instanceof AerocolossusTornadoEntity || entity instanceof GoldenFeatherEntity || entity instanceof KiteEntity || entity instanceof BodyPart || !entity.isAlive()) return true;
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) return true;
        return entity instanceof LivingEntity living && owner != null && living.getType() == owner.getType();
    }
    /** Everything inside is whirled round and up; creatures take the blow (cyclone: once; soul: every second). */
    void lift(ServerLevel server, AerocolossusEntity owner, boolean soul, double radius, double height) {
        AABB box = new AABB(getX() - radius, getY() - 1, getZ() - radius, getX() + radius, getY() + height, getZ() + radius);
        Entity source = owner;
        for (Entity entity : server.getEntities(this, box, e -> !spared(e, owner))) {
            Vec3 offset = entity.position().subtract(position());
            double h = offset.y, flat = Math.sqrt(offset.x * offset.x + offset.z * offset.z), r = funnel(radius, h, height);
            if (flat > r + entity.getBbWidth() / 2) continue;
            Vec3 tangent = flat < 1.0E-3 ? new Vec3(1, 0, 0) : new Vec3(-offset.z / flat, 0, offset.x / flat);
            Vec3 inward = flat < 1.0E-3 ? Vec3.ZERO : new Vec3(-offset.x / flat, 0, -offset.z / flat);
            if (soul) {
                boolean top = h > height * 0.85;
                Vec3 v = top ? tangent.scale(1.4).add(inward.scale(-1.2)).add(0, 0.6, 0) : tangent.scale(0.7).add(inward.scale(0.25)).add(0, 0.45, 0);
                entity.setDeltaMovement(v); entity.hurtMarked = true; entity.fallDistance = 0;
                if (entity instanceof LivingEntity living && tickCount % 20 == 0) soulStrike(owner, living, source);
            } else {
                boolean first = entity instanceof LivingEntity ? struck.add(entity.getUUID()) : true;
                double angle = random.nextDouble() * Math.PI * 2, sideways = 0.6 + random.nextDouble() * 0.8;
                entity.setDeltaMovement(tangent.scale(0.6).add(Math.cos(angle) * sideways, 1.5 + random.nextDouble() * 0.6, Math.sin(angle) * sideways));
                entity.hurtMarked = true;
                if (first && entity instanceof LivingEntity living) {
                    living.invulnerableTime = 0;
                    living.hurt(damageSources().thrown(this, source), damage);
                    if (burning()) living.igniteForSeconds(8);
                }
            }
        }
    }
    /** 500 to a creature inside the Soul Tornado; 40% of what it takes heals Aerocolossus, and a kill feeds the funnel. */
    float soulStrike(AerocolossusEntity owner, LivingEntity victim, Entity source) {
        float before = victim.getHealth();
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().thrown(this, source), damage);
        float dealt = Math.max(0, before - victim.getHealth());
        if (owner != null && dealt > 0) owner.heal(dealt * healShare);
        if (!victim.isAlive() || victim.isDeadOrDying()) {
            entityData.set(SOULS, kills() + 1);
            if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.SCULK_SOUL, victim.getX(), victim.getY(0.5), victim.getZ(), 6, 0.4, 0.4, 0.4, 0.05);
        }
        return dealt;
    }
    /** It tears blocks out of the ground at its foot and hurls them up (never bedrock, never anything with contents). */
    int uproot(ServerLevel server, double radius, int tries) {
        int torn = 0;
        for (int i = 0; i < tries; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * radius * 0.6;
            if (tear(server, a, r)) torn++;
        }
        return torn;
    }
    private boolean tear(ServerLevel server, double a, double r) {
        int x = Mth.floor(getX() + Math.cos(a) * r), z = Mth.floor(getZ() + Math.sin(a) * r);
        BlockPos pos = new BlockPos(x, server.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        if (Math.abs(pos.getY() - getY()) > 4 || !server.hasChunkAt(pos)) return false;
        BlockState state = server.getBlockState(pos);
        if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) return false;
        FallingBlockEntity block = FallingBlockEntity.fall(server, pos, state);
        double out = 0.3 + random.nextDouble() * 0.5;
        block.setDeltaMovement(-Math.sin(a) * out, 1.0 + random.nextDouble() * 0.8, Math.cos(a) * out);
        block.hurtMarked = true;
        return true;
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (ownerId != null) tag.putUUID("Owner", ownerId);
        if (preyId != null) tag.putUUID("Prey", preyId);
        tag.putInt("Kind", kind()); tag.putFloat("Damage", damage); tag.putFloat("Heal", healShare); tag.putInt("Kills", kills()); tag.putInt("Age", tickCount);
        tag.putInt("Losses", losses); tag.putInt("Born", born); tag.putFloat("Wounds", wounds); tag.putFloat("Radius", radius()); tag.putBoolean("Burning", burning());
        tag.putDouble("HeadingX", heading.x); tag.putDouble("HeadingZ", heading.z);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) ownerId = tag.getUUID("Owner");
        if (tag.hasUUID("Prey")) preyId = tag.getUUID("Prey");
        entityData.set(KIND, tag.getInt("Kind")); damage = tag.getFloat("Damage"); healShare = tag.getFloat("Heal"); entityData.set(SOULS, tag.getInt("Kills")); tickCount = tag.getInt("Age");
        losses = tag.getInt("Losses"); born = tag.getInt("Born"); wounds = tag.getFloat("Wounds"); entityData.set(BURNING, tag.getBoolean("Burning"));
        if (tag.contains("Radius")) entityData.set(RADIUS, tag.getFloat("Radius"));
        Vec3 saved = new Vec3(tag.getDouble("HeadingX"), 0, tag.getDouble("HeadingZ")); if (saved.lengthSqr() > 0.01) heading = saved.normalize();
    }
}
