package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Pyrotitan's projectiles, in the colour of the fire he threw them with (which also multiplies their damage):
 * <ul>
 *   <li>a fireball (Bolas de Fogo): held in the ring behind his head until thrown, then straight and fast: 75 to what
 *   it hits, and it explodes;</li>
 *   <li>the boulder (Arremesso de Montanha): the hill he tore out of the ground, 10 blocks across, burning, thrown in an arc: 700 to
 *   everything where it lands, an explosion, and it bursts into 6 to 10 fragments;</li>
 *   <li>a fragment: a burning rock that bounces twice, setting fires where it lands: 150 to whatever it hits.</li>
 * </ul>
 */
public class PyrotitanProjectileEntity extends Projectile {
    public static final int FIREBALL = 0, BOULDER = 1, FRAGMENT = 2;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(PyrotitanProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLAME = SynchedEntityData.defineId(PyrotitanProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(PyrotitanProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    static final double GRAVITY = 0.06;
    static final float FIREBALL_POWER = 2.5F, BOULDER_POWER = 7F;
    private int life, bounces = 2;

    public PyrotitanProjectileEntity(EntityType<? extends PyrotitanProjectileEntity> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(KIND, FIREBALL); builder.define(FLAME, 0); builder.define(HELD, false); }
    void setup(Entity owner, int kind, int flame, Vec3 velocity, boolean held) {
        setOwner(owner); entityData.set(KIND, kind); entityData.set(FLAME, flame); entityData.set(HELD, held); setDeltaMovement(velocity); refreshDimensions();
    }
    public int kind() { return entityData.get(KIND); }
    public int flame() { return entityData.get(FLAME); }
    public boolean isHeld() { return entityData.get(HELD); }
    void holdAt(Vec3 point) { setPos(point.x, point.y - getBbHeight() / 2, point.z); setDeltaMovement(Vec3.ZERO); }
    void launch(Vec3 velocity) { entityData.set(HELD, false); setDeltaMovement(velocity); life = 0; }
    /** A throw from {@code from} that lands on {@code to}, at {@code speed} blocks a tick across the ground. */
    static Vec3 ballistic(Vec3 from, Vec3 to, double speed) {
        Vec3 flat = to.subtract(from).multiply(1, 0, 1);
        double distance = Math.max(1, flat.length()), ticks = distance / speed;
        double vy = (to.y - from.y) / ticks + 0.5 * GRAVITY * ticks;
        return flat.normalize().scale(speed).add(0, vy, 0);
    }
    @Override public EntityDimensions getDimensions(Pose pose) {
        return switch (kind()) { case BOULDER -> EntityDimensions.fixed(8F, 8F); case FRAGMENT -> EntityDimensions.fixed(0.8F, 0.8F); default -> EntityDimensions.fixed(1.2F, 1.2F); };
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (KIND.equals(key)) refreshDimensions(); }

    @Override public void tick() {
        super.tick();
        Vec3 velocity = getDeltaMovement();
        if (level().isClientSide) {   // a trail of fire and smoke
            level().addParticle(flame() == 0 ? ParticleTypes.FLAME : PyrotitanEntity.DUST[flame()], getRandomX(0.6), getRandomY(), getRandomZ(0.6), -velocity.x * 0.1, -velocity.y * 0.1, -velocity.z * 0.1);
            if (kind() == BOULDER) for (int i = 0; i < 4; i++) { level().addParticle(ParticleTypes.LARGE_SMOKE, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.05, 0); if (i < 2) level().addParticle(ParticleTypes.LAVA, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0, 0); }
            else if (random.nextInt(2) == 0) level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.4, getZ(), 0, 0.02, 0);
            if (!isHeld()) setPos(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z);
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (isHeld()) {   // in his hands (or his ring): if he is gone, or stopped, it goes out
            int wanted = kind() == BOULDER ? PyrotitanEntity.MOUNTAIN : PyrotitanEntity.FIREBALLS;
            if (!(getOwner() instanceof PyrotitanEntity boss) || !boss.isAlive() || boss.cast() != wanted || ++life > 200) discard();
            return;
        }
        if (++life > (kind() == FRAGMENT ? 120 : 240)) { if (kind() == FRAGMENT) discard(); else impact(server, null); return; }
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            if (kind() == FRAGMENT && hit instanceof BlockHitResult block) { bounce(server, block); return; }
            impact(server, hit instanceof EntityHitResult entity ? whole(entity.getEntity()) : null); return;
        }
        setPos(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z);
        setDeltaMovement(kind() == FIREBALL ? velocity : velocity.add(0, -GRAVITY, 0));
    }
    @Override protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity) || entity instanceof PyrotitanProjectileEntity || entity instanceof ScorchingSunEntity) return false;
        Entity whole = whole(entity);   // his head and his chest are boxes of their own, and his ring turns right behind them
        return !(getOwner() instanceof LivingEntity owner && whole instanceof LivingEntity living && (living == owner || DryoskelRules.allied(owner, living)));
    }
    private static Entity whole(Entity entity) { return entity instanceof net.neoforged.neoforge.entity.PartEntity<?> part ? part.getParent() : entity; }
    private boolean validVictim(LivingEntity victim) {
        Entity owner = getOwner();
        return victim != owner && victim.isAlive() && (!(owner instanceof Mob mob) || BossTargeting.validVictim(mob, victim));
    }
    private LivingEntity attacker() { return getOwner() instanceof LivingEntity living ? living : null; }
    /** A fragment hitting a block bounces off it (twice), leaving fire where it lands; then it breaks apart. */
    void bounce(ServerLevel server, BlockHitResult block) {
        Vec3 velocity = getDeltaMovement();
        Direction face = block.getDirection();
        Vec3 bounced = switch (face.getAxis()) {
            case X -> new Vec3(-velocity.x * 0.5, velocity.y * 0.6, velocity.z * 0.6);
            case Y -> new Vec3(velocity.x * 0.6, -velocity.y * 0.5, velocity.z * 0.6);
            case Z -> new Vec3(velocity.x * 0.6, velocity.y * 0.6, -velocity.z * 0.5);
        };
        Vec3 at = block.getLocation().add(face.getStepX() * 0.45, face.getStepY() * 0.45, face.getStepZ() * 0.45);
        setPos(at.x, at.y - getBbHeight() / 2, at.z);
        BlockPos above = block.getBlockPos().relative(face);
        if (face == Direction.UP && server.getBlockState(above).isAir() && BaseFireBlock.canBePlacedAt(server, above, Direction.UP)) server.setBlockAndUpdate(above, BaseFireBlock.getState(server, above));
        server.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.1);
        playSound(SoundEvents.BASALT_BREAK, 1.5F, 0.7F);
        if (--bounces < 0 || bounced.lengthSqr() < 0.02) { discard(); return; }
        setDeltaMovement(bounced);
    }
    void impact(ServerLevel server, Entity struck) {
        if (isRemoved()) return;
        Entity owner = getOwner();
        switch (kind()) {
            case BOULDER -> {
                for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(PyrotitanEntity.BOULDER_RADIUS),
                        e -> validVictim(e) && e.getBoundingBox().getCenter().distanceTo(getBoundingBox().getCenter()) <= PyrotitanEntity.BOULDER_RADIUS + 2 + e.getBbWidth())) {
                    victim.invulnerableTime = 0;
                    if (victim.hurt(damageSources().mobProjectile(this, attacker()), PyrotitanEntity.projectileDamage("mountain", flame()))) victim.igniteForSeconds(8);
                }
                Vec3 c = getBoundingBox().getCenter();
                server.explode(owner, c.x, c.y, c.z, BOULDER_POWER, true, Level.ExplosionInteraction.MOB);
                int pieces = 6 + random.nextInt(5);
                for (int i = 0; i < pieces; i++) {
                    var fragment = UCDM.PYROTITAN_PROJECTILE.get().create(server);
                    if (fragment == null) continue;
                    double angle = i * Math.PI * 2 / pieces + random.nextDouble() * 0.4, speed = 0.5 + random.nextDouble() * 0.4;
                    fragment.setup(owner, FRAGMENT, flame(), new Vec3(Math.cos(angle) * speed, 0.6 + random.nextDouble() * 0.4, Math.sin(angle) * speed), false);
                    fragment.moveTo(c.x, c.y + 1, c.z); server.addFreshEntity(fragment);
                }
                server.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 30, 2, 1, 2, 0.5);
                playSound(UCDM.SAUROPHAGANAX_MAGMA_IMPACT.get(), 6, 0.6F);
                if (getOwner() instanceof PyrotitanEntity boss)
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 64, new net.megonha.ucdm.network.PyrotitanShakePayload(c, 32, 0.7F, 15));
            }
            case FRAGMENT -> {
                if (struck instanceof LivingEntity victim && validVictim(victim)) {
                    victim.invulnerableTime = 0;
                    if (victim.hurt(damageSources().mobProjectile(this, attacker()), PyrotitanEntity.projectileDamage("mountain_fragment", flame()))) victim.igniteForSeconds(5);
                }
                server.sendParticles(ParticleTypes.LAVA, getX(), getY(), getZ(), 6, 0.3, 0.3, 0.3, 0.1);
            }
            default -> {
                if (struck instanceof LivingEntity victim && validVictim(victim)) {
                    victim.invulnerableTime = 0;
                    if (victim.hurt(damageSources().mobProjectile(this, attacker()), PyrotitanEntity.projectileDamage("fireballs", flame()))) victim.igniteForSeconds(5);
                }
                server.explode(owner, getX(), getY(), getZ(), FIREBALL_POWER, true, Level.ExplosionInteraction.MOB);
            }
        }
        discard();
    }
    @Override public boolean isOnFire() { return false; }
    @Override public boolean isNoGravity() { return true; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 192 * 192; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(2); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putInt("Life", life); tag.putInt("Kind", kind()); tag.putInt("Flame", flame()); tag.putInt("Bounces", bounces);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); life = tag.getInt("Life"); entityData.set(KIND, tag.getInt("Kind")); entityData.set(FLAME, tag.getInt("Flame")); bounces = tag.getInt("Bounces");
        entityData.set(HELD, false);   // a held ball saved mid-cast is simply let go
    }
}
