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
 * damage to each creature it catches. The <b>Soul Tornado</b> is a colossal blue-green funnel that creeps after its
 * caster's prey for up to 2 minutes, widening as it lives and with every creature it kills: everything inside takes 500
 * damage a second, 40% of it healing Aerocolossus, and is whirled up and flung out like by any tornado.
 */
public class AerocolossusTornadoEntity extends Entity {
    public static final int CYCLONE = 0, SOUL = 1;
    public static final int CYCLONE_LIFE = 140, SOUL_LIFE = 2400, FADE = 60;
    static final double CYCLONE_SPEED = 0.55, SOUL_SPEED = 0.12, CYCLONE_RADIUS = 2.6, CYCLONE_HEIGHT = 16;
    static final double SOUL_RADIUS = 7, SOUL_GROWTH = 18, SOUL_PER_KILL = 2, SOUL_MAX_RADIUS = 42;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(AerocolossusTornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(AerocolossusTornadoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> FADING = SynchedEntityData.defineId(AerocolossusTornadoEntity.class, EntityDataSerializers.INT);
    private UUID ownerId, preyId;
    private float damage = 200, healShare = 0.4F;
    private int kills;
    private Vec3 heading = new Vec3(1, 0, 0);
    private final HashSet<UUID> struck = new HashSet<>();

    public AerocolossusTornadoEntity(EntityType<? extends AerocolossusTornadoEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, CYCLONE); builder.define(RADIUS, (float) CYCLONE_RADIUS); builder.define(FADING, 0);
    }
    void setupCyclone(AerocolossusEntity caster, LivingEntity prey, Vec3 direction, float damage) {
        ownerId = caster.getUUID(); preyId = prey == null ? null : prey.getUUID(); heading = direction.normalize(); this.damage = damage;
        entityData.set(KIND, CYCLONE); entityData.set(RADIUS, (float) CYCLONE_RADIUS);
    }
    void setupSoul(AerocolossusEntity caster, LivingEntity prey, float damage, float healShare) {
        ownerId = caster.getUUID(); preyId = prey == null ? null : prey.getUUID(); this.damage = damage; this.healShare = healShare;
        entityData.set(KIND, SOUL); entityData.set(RADIUS, (float) SOUL_RADIUS);
    }
    public int kind() { return entityData.get(KIND); }
    public float radius() { return entityData.get(RADIUS); }
    /** How tall the funnel stands: four times its radius for the Soul Tornado. */
    public float height() { return kind() == SOUL ? radius() * 4 : (float) CYCLONE_HEIGHT; }
    /** 1 while it stands, falling to 0 as it dies away. */
    public float strength(float partial) { int f = entityData.get(FADING); return f == 0 ? 1 : Mth.clamp((FADE - f - partial) / FADE, 0, 1); }
    public int kills() { return kills; }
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
        int life = soul ? SOUL_LIFE : CYCLONE_LIFE;
        if (entityData.get(FADING) > 0 || tickCount >= life || soul && (owner == null || !owner.isAlive())) {
            int f = entityData.get(FADING) + 1; entityData.set(FADING, f);
            if (f >= (soul ? FADE : 10)) { discard(); return; }
        }
        float strength = strength(0);
        if (soul) entityData.set(RADIUS, (float) Math.min(SOUL_MAX_RADIUS, SOUL_RADIUS + SOUL_GROWTH * Math.min(1, tickCount / (double) SOUL_LIFE) + kills * SOUL_PER_KILL));
        move(server, soul);
        double radius = radius(), height = height();
        // Particles: the funnel (its drawn rings come from the renderer), the debris at its foot.
        for (int i = 0; i < (soul ? 10 : 4); i++) {
            double h = random.nextDouble() * height, r = funnel(radius, h, height), a = tickCount * (soul ? 0.25 : 0.6) + random.nextDouble() * Math.PI * 2;
            server.sendParticles(soul ? (i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL) : ParticleTypes.CLOUD,
                    getX() + Math.cos(a) * r, getY() + h, getZ() + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0.02);
        }
        if (strength < 1) return;
        lift(server, owner, soul, radius, height);
        if (tickCount % 2 == 0) uproot(server, radius, soul ? 5 : 1);   // a steady stream of debris, not an avalanche of entities
    }
    /** The funnel's radius at a height: narrow at its foot, widest at its top. */
    static double funnel(double radius, double h, double height) { return radius * (0.35 + 0.65 * Mth.clamp(h / height, 0, 1)); }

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
        if (entity == owner || entity instanceof AerocolossusTornadoEntity || !entity.isAlive()) return true;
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
            kills++;
            if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.SCULK_SOUL, victim.getX(), victim.getY(0.5), victim.getZ(), 6, 0.4, 0.4, 0.4, 0.05);
        }
        return dealt;
    }
    /** It tears blocks out of the ground at its foot and hurls them up (never bedrock, never anything with contents). */
    int uproot(ServerLevel server, double radius, int tries) {
        int torn = 0;
        for (int i = 0; i < tries; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * radius * 0.6;
            int x = Mth.floor(getX() + Math.cos(a) * r), z = Mth.floor(getZ() + Math.sin(a) * r);
            BlockPos pos = new BlockPos(x, server.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
            if (Math.abs(pos.getY() - getY()) > 4 || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            FallingBlockEntity block = FallingBlockEntity.fall(server, pos, state);
            double out = 0.3 + random.nextDouble() * 0.5;
            block.setDeltaMovement(-Math.sin(a) * out, 1.0 + random.nextDouble() * 0.8, Math.cos(a) * out);
            block.hurtMarked = true;
            torn++;
        }
        return torn;
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (ownerId != null) tag.putUUID("Owner", ownerId);
        if (preyId != null) tag.putUUID("Prey", preyId);
        tag.putInt("Kind", kind()); tag.putFloat("Damage", damage); tag.putFloat("Heal", healShare); tag.putInt("Kills", kills); tag.putInt("Age", tickCount);
        tag.putDouble("HeadingX", heading.x); tag.putDouble("HeadingZ", heading.z);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) ownerId = tag.getUUID("Owner");
        if (tag.hasUUID("Prey")) preyId = tag.getUUID("Prey");
        entityData.set(KIND, tag.getInt("Kind")); damage = tag.getFloat("Damage"); healShare = tag.getFloat("Heal"); kills = tag.getInt("Kills"); tickCount = tag.getInt("Age");
        Vec3 saved = new Vec3(tag.getDouble("HeadingX"), 0, tag.getDouble("HeadingZ")); if (saved.lengthSqr() > 0.01) heading = saved.normalize();
    }
}
