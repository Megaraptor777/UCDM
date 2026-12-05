package net.megonha.ucdm.entity;

import java.util.UUID;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public class StellarMeteorEntity extends Entity {
    private UUID owner;
    private boolean impacted;
    private BlockPos impactCenter;
    private final ArrayDeque<BlockPos> destruction = new ArrayDeque<>();
    public StellarMeteorEntity(EntityType<? extends StellarMeteorEntity> type, Level level) { super(type, level); }
    public void setOwner(MonochromaticEntity entity) { owner = entity.getUUID(); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override public void tick() {
        super.tick();
        if (impacted) {
            if (level() instanceof ServerLevel server) {
                LightAreaEffects.breakBatch(server, this, destruction, 1024);
                if (destruction.isEmpty()) { LightAreaEffects.scatterLights(server, impactCenter, 24, 160); discard(); }
            }
            return;
        }
        setDeltaMovement(0, Math.max(-4, getDeltaMovement().y - 0.12), 0); move(MoverType.SELF, getDeltaMovement());
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 6, getZ(), 30, 6, 6, 6, 0.08);
        server.sendParticles(LightAreaEffects.GOLD, getX(), getY() + 6, getZ(), 15, 5, 5, 5, 0.02);
        if (onGround() || horizontalCollision || verticalCollision) impact(server);
        else if (tickCount > 240 || getY() < server.getMinBuildHeight() - 16) discard();
    }
    void impact(ServerLevel server) {
        if (impacted) return;
        impacted = true; impactCenter = blockPosition(); setDeltaMovement(0, 0, 0); setInvisible(true);
        Entity caster = owner == null ? null : server.getEntity(owner);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(32))) {
            if (!victim.isAlive() || victim instanceof MonochromaticEntity || distanceToSqr(victim) > 1024
                    || !(victim instanceof Mob || victim instanceof Player) || victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().explosion(this, caster), net.megonha.ucdm.Config.MONOCHROMATIC.skill("stellar_meteor"))) {
                victim.igniteForSeconds(12);
                if (caster instanceof MonochromaticEntity mono) MonochromaticSupremacy.flee(victim, mono);
            }
        }
        LightAreaEffects.queueSphere(impactCenter, 32, destruction);
        LightAreaEffects.goldenSphere(server, position(), 32);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 24, 12, 6, 12, 0);
        server.playSound(null, impactCenter, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8, 0.4F);
    }
    public boolean hasImpacted() { return impacted; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner); tag.putBoolean("Impacted", impacted);
        if (impactCenter != null) tag.putLong("ImpactCenter", impactCenter.asLong());
        tag.putLongArray("Destruction", destruction.stream().mapToLong(BlockPos::asLong).toArray());
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); impacted = tag.getBoolean("Impacted");
        if (tag.contains("ImpactCenter")) impactCenter = BlockPos.of(tag.getLong("ImpactCenter"));
        destruction.clear(); for (long position : tag.getLongArray("Destruction")) destruction.add(BlockPos.of(position));
        setInvisible(impacted);
    }
}
