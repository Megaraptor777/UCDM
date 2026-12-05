package net.megonha.ucdm.entity;

import java.util.UUID;
import java.util.HashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class SandWaveEntity extends Entity {
    private UUID owner;
    private float damage = 50;
    private final HashSet<UUID> struck = new HashSet<>();
    public SandWaveEntity(EntityType<? extends SandWaveEntity> type, Level level) { super(type, level); setNoGravity(true); noPhysics = true; }
    public void setOwner(PenasydEntity penasyd) { owner = penasyd.getUUID(); damage = penasyd.scaledDamage(net.megonha.ucdm.Config.PENASYD.skill("sandstorm")); }
    public boolean hasPenasydOwner() { return owner != null; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override public void tick() {
        super.tick(); Vec3 motion = getDeltaMovement(), previous = position();
        if (!(level() instanceof ServerLevel server)) { setPos(position().add(motion)); return; }
        var hit = server.clip(new ClipContext(previous.add(0, 4.5, 0), previous.add(motion).add(0, 4.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        setPos(position().add(motion));
        Entity caster = owner == null ? null : server.getEntity(owner);
        Vec3 forward = motion.multiply(1, 0, 1).normalize(), side = new Vec3(-forward.z, 0, forward.x);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(2), entity -> entity.isAlive()
                && !(entity instanceof PenasydEntity) && (!(entity instanceof Player p) || !p.isCreative() && !p.isSpectator()))) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(position());
            if (Math.abs(offset.dot(forward)) > 1.5 + victim.getBbWidth() / 2 || Math.abs(offset.dot(side)) > 6.5 + victim.getBbWidth() / 2
                    || offset.y < -victim.getBbHeight() / 2 || offset.y > 9 + victim.getBbHeight() / 2 || !struck.add(victim.getUUID())) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().thrown(this, caster), damage)) victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100));
        }
        server.sendParticles(LightAreaEffects.GOLD, getX(), getY() + 4.5, getZ(), 35, 6.5, 4.5, 0.6, 0.04);
        server.sendParticles(ParticleTypes.POOF, getX(), getY() + 4, getZ(), 12, 6, 4, 0.5, 0.03);
        if (tickCount > 32 || hit.getType() != HitResult.Type.MISS) discard();
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { if (owner != null) tag.putUUID("Owner", owner); tag.putFloat("Damage", damage); tag.putInt("Age", tickCount); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); damage = tag.getFloat("Damage"); tickCount = tag.getInt("Age"); }
}
