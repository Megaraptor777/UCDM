package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

public class FloralBombEntity extends Entity {
    private UUID owner;
    private static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.15F, 1, 0.2F), 2);
    private static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(1F, 0.45F, 0.75F), 1.8F);
    public FloralBombEntity(EntityType<? extends FloralBombEntity> type, Level level) { super(type, level); setNoGravity(true); }
    public void setOwner(MaterNaturaGaiaEntity gaia) { owner = gaia.getUUID(); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { if (owner != null) tag.putUUID("Owner", owner); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); }
    @Override public void tick() {
        super.tick(); Vec3 start = position(), motion = getDeltaMovement();
        move(MoverType.SELF, motion);
        if (!(level() instanceof ServerLevel server)) return;
        // A trail of falling petals, pollen and a few glowing seeds.
        server.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 1.2, getZ(), 4, 0.8, 0.8, 0.8, 0);
        server.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY() + 1.2, getZ(), 3, 0.6, 0.6, 0.6, 0);
        server.sendParticles(PINK, getX(), getY() + 1.2, getZ(), 3, 0.7, 0.7, 0.7, 0);
        if (tickCount % 3 == 0) server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.2, getZ(), 1, 0.5, 0.5, 0.5, 0);
        boolean hit = horizontalCollision || verticalCollision;
        Vec3 end = position();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(2), entity -> canHit(server, entity))) {
            AABB body = victim.getBoundingBox().inflate(1.25);
            if (body.contains(start) || body.clip(start, end).isPresent()) { hit = true; break; }
        }
        if (hit) impact(server);
        else if (tickCount > 160) discard();
    }
    void impact(ServerLevel server) {
        Entity caster = owner == null ? null : server.getEntity(owner);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12),
                entity -> canHit(server, entity) && distanceToSqr(entity) <= 144)) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().explosion(this, caster), net.megonha.ucdm.Config.GAIA.skill("floral_bomb"))) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 240, 1));
        }
        BlockPos center = blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-5, -5, -5), center.offset(5, 5, 5))) {
            if (pos.distSqr(center) > 25 || !server.hasChunkAt(pos)) continue;
            var state = server.getBlockState(pos); float hardness = state.getDestroySpeed(server, pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && hardness >= 0 && hardness <= 3 && server.getBlockEntity(pos) == null)
                server.destroyBlock(pos, false, this);
        }
        NatureGrowth.grow(server, center, 8, 64, true);
        // The bud bursts into bloom: a pink shockwave, a storm of petals and pollen, and new growth everywhere.
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new EnergySpherePayload(position().add(0, 1.2, 0), 12, 0xFF7AC8, 16));
        server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 6, 2, 1.5, 2, 0);
        for (int i = 0; i < 60; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.5 + 0.3, random.nextGaussian()).normalize();
            server.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 1, getZ(), 0, dir.x, dir.y, dir.z, 0.9);
            server.sendParticles(PINK, getX(), getY() + 1, getZ(), 0, dir.x, dir.y, dir.z, 1.4);
        }
        server.sendParticles(GREEN, getX(), getY(), getZ(), 80, 6, 3, 6, 0.04);
        server.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY() + 1, getZ(), 80, 6, 3, 6, 0);
        server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1, getZ(), 50, 7, 2, 7, 0);
        server.playSound(null, center, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4, 0.9F);
        server.playSound(null, center, SoundEvents.CHERRY_LEAVES_BREAK, SoundSource.HOSTILE, 4, 0.6F);
        server.playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 4, 0.5F);
        discard();
    }

    private boolean canHit(ServerLevel server, LivingEntity victim) {
        Entity caster = owner == null ? null : server.getEntity(owner);
        if (caster instanceof MaterNaturaGaiaEntity gaia) return BossTargeting.validVictim(gaia, victim);
        return victim instanceof Player player && player.isAlive() && !player.isCreative() && !player.isSpectator();
    }
}
