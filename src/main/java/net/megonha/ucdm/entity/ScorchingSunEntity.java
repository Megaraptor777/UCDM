package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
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
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Fogo Escaldante: the colossal fireball Royal Saurophaganax swells in its jaws, like a little sun bigger than itself,
 * and then hurls. It never explodes: every block it touches is erased (bedrock and other unbreakable blocks aside),
 * every creature in it is burnt away (scorching_fire damage every tick) and every loose thing (items, orbs, arrows, TNT,
 * falling blocks) is gone. Once thrown it slowly loses its strength, shrinking over 15 s until nothing is left.
 * Pyrotitan's Pyrodama is the same fire, bigger, longer-lived and in the colour of the fire he burns (see configure).
 */
public class ScorchingSunEntity extends Projectile {
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(ScorchingSunEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(ScorchingSunEntity.class, EntityDataSerializers.BOOLEAN);
    /** The colour of the fire (0xRRGGBB), or -1 for Royal Saurophaganax's own white-gold sun. */
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(ScorchingSunEntity.class, EntityDataSerializers.INT);
    public static final int LIFE = 300;
    static final double SPEED = 1.1;
    /** The most blocks erased in one tick, so a sun can never stall the server. */
    static final int ERASE_BUDGET = 9000;
    private float startRadius, damage = Float.NaN;
    private int life, lifetime = LIFE;

    public ScorchingSunEntity(EntityType<? extends ScorchingSunEntity> type, Level level) { super(type, level); noPhysics = true; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(RADIUS, 0.4F); builder.define(HELD, true); builder.define(COLOR, -1); }
    void setup(Entity owner, float radius) { setOwner(owner); entityData.set(RADIUS, radius); }
    /** Another caster's sun: its damage per tick, how long it burns once thrown and the colour of its fire. */
    void configure(float damage, int lifetime, int color) { this.damage = damage; this.lifetime = lifetime; entityData.set(COLOR, color); }
    public int color() { return entityData.get(COLOR); }
    float damage() { return Float.isNaN(damage) ? SaurophaganaxEntity.sunDamage() : damage; }
    public float radius() { return entityData.get(RADIUS); }
    public boolean isHeld() { return entityData.get(HELD); }
    /** How far it is into its flight, from 0 (just thrown, or still held) to 1 (burnt out). */
    public float spent() { return isHeld() ? 0 : Mth.clamp(life / (float) lifetime, 0, 1); }
    void holdAt(Vec3 point, float radius) { setPos(point.x, point.y, point.z); setDeltaMovement(Vec3.ZERO); entityData.set(RADIUS, radius); }
    void launch(Vec3 velocity, float radius) {
        entityData.set(HELD, false); setDeltaMovement(velocity); startRadius = radius; entityData.set(RADIUS, radius); life = 0;
    }
    @Override public void refreshDimensions() { }

    @Override public void tick() {
        super.tick();
        float radius = radius();
        if (level().isClientSide) {   // flares licking off its surface
            for (int i = 0; i < Math.max(2, (int) radius); i++) {
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), p = position().add(dir.scale(radius * 1.02));
                level().addParticle(i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, p.x, p.y, p.z, dir.x * 0.15, dir.y * 0.15, dir.z * 0.15);
            }
            if (!isHeld()) level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY() + radius, getZ(), 0, 0.1, 0);
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (isHeld()) {   // swelling in the jaws: if the caster is gone (or stopped), it fizzles out
            boolean casting = getOwner() instanceof SaurophaganaxEntity boss ? boss.isAlive() && boss.cast() == SaurophaganaxEntity.SCORCHING
                    : getOwner() instanceof PyrotitanEntity titan && titan.isAlive() && titan.cast() == PyrotitanEntity.PYRODAMA;
            if (!casting) { fizzle(server); return; }
        } else {
            if (++life >= lifetime) { fizzle(server); return; }
            radius = startRadius * (1 - life / (float) lifetime);   // its strength fades as it flies
            entityData.set(RADIUS, radius);
            if (radius < 0.35F) { fizzle(server); return; }
            moveBy(getDeltaMovement());
            if (life % 30 == 1) playSound(UCDM.SAUROPHAGANAX_SUN.get(), 5, 0.9F);
        }
        erase(server, position(), radius);
        burn(server, radius);
    }
    private void moveBy(Vec3 velocity) { setPos(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z); }
    /** Every block within the sphere is gone, bedrock (and every other unbreakable block) aside. Returns how many. */
    static int erase(ServerLevel server, Vec3 center, double radius) {
        BlockPos middle = BlockPos.containing(center);
        int r = Mth.ceil(radius), gone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (gone >= ERASE_BUDGET) break;
            if (pos.distToCenterSqr(center) > radius * radius || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0) continue;
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            gone++;
        }
        return gone;
    }
    /** Creatures in it are burnt (every tick, ignoring invulnerability); loose things are simply gone. */
    private void burn(ServerLevel server, float radius) {
        Entity owner = getOwner();
        for (Entity entity : server.getEntities(this, new AABB(position(), position()).inflate(radius + 1), e -> e != owner && e.isAlive())) {
            if (entity.getBoundingBox().getCenter().distanceToSqr(position()) > Math.pow(radius + entity.getBbWidth() / 2, 2)) continue;
            if (entity instanceof LivingEntity victim) {
                if (owner instanceof Mob mob && !BossTargeting.validVictim(mob, victim)) continue;
                victim.invulnerableTime = 0;
                victim.hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity living ? living : null), damage());
                victim.igniteForSeconds(10);
            } else if (entity instanceof ItemEntity || entity instanceof ExperienceOrb || entity instanceof FallingBlockEntity || entity instanceof PrimedTnt
                    || entity instanceof Projectile && !(entity instanceof ScorchingSunEntity)) entity.discard();
        }
    }
    private void fizzle(ServerLevel server) {
        server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 30, radius() * 0.5, radius() * 0.5, radius() * 0.5, 0.05);
        server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 30, radius() * 0.5, radius() * 0.5, radius() * 0.5, 0.1);
        discard();
    }
    @Override public boolean isOnFire() { return false; }
    @Override public boolean isNoGravity() { return true; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 256 * 256; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putInt("Life", life); tag.putFloat("StartRadius", startRadius); tag.putBoolean("Held", isHeld()); tag.putFloat("Radius", radius());
        tag.putInt("Lifetime", lifetime); tag.putInt("Color", color()); if (!Float.isNaN(damage)) tag.putFloat("Damage", damage);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); life = tag.getInt("Life"); startRadius = tag.getFloat("StartRadius");
        entityData.set(HELD, tag.getBoolean("Held")); entityData.set(RADIUS, tag.getFloat("Radius"));
        if (tag.contains("Lifetime")) lifetime = tag.getInt("Lifetime");
        if (tag.contains("Color")) entityData.set(COLOR, tag.getInt("Color"));
        if (tag.contains("Damage")) damage = tag.getFloat("Damage");
    }
}
