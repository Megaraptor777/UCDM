package net.megonha.ucdm.entity;

import java.util.Optional;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** The tree Dryoskel tore out of the ground, flying like a spear until it shatters on something. */
public class DryoskelTrunkEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private static final EntityDataAccessor<Optional<BlockState>> LOG = SynchedEntityData.defineId(DryoskelTrunkEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_STATE), LEAF = SynchedEntityData.defineId(DryoskelTrunkEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_STATE);
    static final double WEIGHT = 0.045, BLAST = 3.2;
    private UUID owner;
    public DryoskelTrunkEntity(EntityType<? extends DryoskelTrunkEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    static void hurl(ServerLevel server, DryoskelEntity thrower, BlockState log, BlockState leaf, Vec3 from, Vec3 aim) {
        var trunk = UCDM.DRYOSKEL_TRUNK.get().create(server); if (trunk == null) return;
        Vec3 to = aim.subtract(from); double flat = to.horizontalDistance(), time = Math.max(6, flat / 1.35);
        trunk.owner = thrower.getUUID(); trunk.entityData.set(LOG, Optional.of(log)); trunk.entityData.set(LEAF, Optional.of(leaf));
        trunk.moveTo(from.x, from.y, from.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 0); trunk.setDeltaMovement(to.x / time, to.y / time + WEIGHT * time / 2, to.z / time); server.addFreshEntity(trunk);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(LOG, Optional.empty()); builder.define(LEAF, Optional.empty()); }
    public BlockState log() { return entityData.get(LOG).orElse(Blocks.JUNGLE_LOG.defaultBlockState()); }
    public BlockState leaf() { return entityData.get(LEAF).orElse(Blocks.JUNGLE_LEAVES.defaultBlockState()); }
    @Override public void tick() {
        super.tick();
        Vec3 velocity = getDeltaMovement(), from = position(), to = from.add(velocity);
        if (level() instanceof ServerLevel server) {
            if (tickCount > 100 || owner == null || !(server.getEntity(owner) instanceof DryoskelEntity thrower)) { discard(); return; }
            var wall = server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            boolean hit = wall.getType() != HitResult.Type.MISS && !DryoskelEntity.isPlant(server.getBlockState(wall.getBlockPos())) || wall.getType() != HitResult.Type.MISS && server.getBlockState(wall.getBlockPos()).is(Blocks.GRASS_BLOCK);
            Vec3 end = hit ? wall.getLocation() : to;
            if (hit || !server.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.3), e -> BossTargeting.validVictim(thrower, e)).isEmpty()) { setPos(end); shatter(server, thrower); return; }
            if (tickCount % 6 == 0) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.4F);
        }
        setPos(to); setDeltaMovement(velocity.add(0, -WEIGHT, 0));
    }
    private void shatter(ServerLevel server, DryoskelEntity thrower) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(BLAST), e -> BossTargeting.validVictim(thrower, e) && e.getBoundingBox().distanceToSqr(position()) <= BLAST * BLAST)) {
            victim.invulnerableTime = 0;
            if (thrower.harm(victim, thrower.skill("tree_throw"))) { Vec3 out = victim.position().subtract(position()).multiply(1, 0, 1); out = out.lengthSqr() < 1e-3 ? getDeltaMovement().normalize() : out.normalize(); victim.push(out.x * 1.1, 0.5, out.z * 1.1); victim.hurtMarked = true; }
        }
        splinters(server, position(), log(), leaf());
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 48, new PyrotitanShakePayload(position(), 24, 0.8F, 10));
        discard();
    }
    static void splinters(ServerLevel server, Vec3 at, BlockState log, BlockState leaf) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, log), at.x, at.y + 0.6, at.z, 110, 1.6, 0.8, 1.6, 0.25); server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, leaf), at.x, at.y + 0.9, at.z, 80, 1.9, 1, 1.9, 0.2);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, net.minecraft.sounds.SoundSource.HOSTILE, 3, 0.5F); server.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, net.minecraft.sounds.SoundSource.HOSTILE, 2.5F, 0.7F);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
