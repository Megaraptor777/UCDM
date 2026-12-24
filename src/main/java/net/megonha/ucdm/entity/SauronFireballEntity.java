package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Made In Sauron's fireball: a lump of molten rock with a comet's tail, that flies straight and fast like Royal
 * Saurophaganax's, burns what it hits and explodes. A blow sends it back where the striker looks, and if it reaches him it
 * wounds him: the only fire that does.
 */
public class SauronFireballEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> RETURNED = SynchedEntityData.defineId(SauronFireballEntity.class, EntityDataSerializers.BOOLEAN);
    static final ResourceKey<DamageType> RETURNED_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "returned_fireball"));
    static final double SPEED = 1.5, RETURN_SPEED = 2.2;
    private int life;

    public SauronFireballEntity(EntityType<? extends SauronFireballEntity> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(RETURNED, false); }
    void setup(Entity owner, Vec3 direction) { setOwner(owner); setDeltaMovement(direction.normalize().scale(SPEED)); }
    /** Struck back: it now belongs to whoever struck it. */
    public boolean isReturned() { return entityData.get(RETURNED); }

    /** The tag minecraft:redirectable_projectile lets a player's blow come here. */
    @Override protected void onDeflection(Entity by, boolean byPlayer) {
        entityData.set(RETURNED, true);
        life = 0;
        setDeltaMovement(getDeltaMovement().normalize().scale(RETURN_SPEED));
        hurtMarked = true;
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.FLASH, getX(), getY() + 0.6, getZ(), 1, 0, 0, 0, 0);
        playSound(SoundEvents.SHIELD_BLOCK, 2, 0.6F);
        playSound(SoundEvents.BLAZE_SHOOT, 2, 0.6F);
    }

    @Override public void tick() {
        super.tick();
        Vec3 velocity = getDeltaMovement();
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.FLAME, getRandomX(0.5), getRandomY(), getRandomZ(0.5), -velocity.x * 0.1, -velocity.y * 0.1, -velocity.z * 0.1);
            if (random.nextInt(2) == 0) level().addParticle(ParticleTypes.LAVA, getX(), getY() + 0.5, getZ(), 0, 0, 0);
            level().addParticle(ParticleTypes.LARGE_SMOKE, getX() - velocity.x, getY() + 0.6 - velocity.y, getZ() - velocity.z, 0, 0.03, 0);
        } else if (++life > 160) { impact((ServerLevel) level(), null); return; }
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !level().isClientSide) {
            setPos(hit.getLocation().subtract(velocity.normalize().scale(0.3)));
            impact((ServerLevel) level(), hit instanceof EntityHitResult entity ? entity.getEntity() : null);
            return;
        }
        setPos(position().add(velocity));
    }
    /** Not each other, nor whoever sent it (or a part of its body), nor whom he would spare. */
    @Override protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity) || entity instanceof SauronFireballEntity) return false;
        Entity whole = entity instanceof BodyPart part ? part.getParent() : entity, owner = getOwner();
        return whole != owner && !(whole instanceof LivingEntity living && !wounds(living));
    }
    private boolean wounds(LivingEntity victim) { return victim.isAlive() && (!(getOwner() instanceof MadeInSauronEntity boss) || BossTargeting.validVictim(boss, victim)); }

    void impact(ServerLevel server, Entity struck) {
        if (isRemoved()) return;
        LivingEntity owner = getOwner() instanceof LivingEntity living ? living : null;
        if (struck instanceof BodyPart part) struck = part.getParent();
        if (struck instanceof LivingEntity victim && wounds(victim)) {
            victim.invulnerableTime = 0;
            DamageSource source = isReturned() && victim instanceof MadeInSauronEntity
                    ? new DamageSource(server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(RETURNED_DAMAGE), this, owner)
                    : damageSources().mobProjectile(this, owner);
            if (victim.hurt(source, Config.SAURON.skill("fireball_hit"))) victim.igniteForSeconds(6);
        }
        SauronBlast.explode(server, this, owner, position().add(0, 0.3, 0), Config.number(Config.FIREBALL_POWER));
        server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.5, getZ(), 20, 0.8, 0.5, 0.8, 0.3);
        discard();
    }
    @Override public boolean isOnFire() { return false; }
    @Override public boolean isNoGravity() { return true; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("Life", life); tag.putBoolean("Returned", isReturned()); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); life = tag.getInt("Life"); entityData.set(RETURNED, tag.getBoolean("Returned")); }
}
