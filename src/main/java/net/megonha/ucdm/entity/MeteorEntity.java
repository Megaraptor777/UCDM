package net.megonha.ucdm.entity;

import java.util.UUID;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** One of Made In Sauron's meteors: it falls straight, wounds within 8 blocks whoever he would (never those he spares) and leaves magma. */
public class MeteorEntity extends Entity {
    static final double RADIUS = 8, START_SPEED = 0.6, PULL = 0.08;
    /** How many ticks it takes to fall that far. */
    static int fall(double height) {
        double speed = START_SPEED, fallen = 0;
        int ticks = 0;
        while (fallen < height && ticks < 200) { speed += PULL; fallen += speed; ticks++; }
        return ticks;
    }
    private UUID owner;
    public MeteorEntity(EntityType<? extends MeteorEntity> type, Level level) { super(type, level); }
    public void setOwner(MadeInSauronEntity boss) { owner = boss.getUUID(); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { if (owner != null) tag.putUUID("Owner", owner); }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(getDeltaMovement().add(0, -PULL, 0));
        move(MoverType.SELF, getDeltaMovement());
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 8, 1, 1, 1, 0.04);
        if (onGround() || verticalCollision || horizontalCollision) impact(server);
        else if (tickCount > 200 || getY() < server.getMinBuildHeight() - 10) discard();
    }

    private void impact(ServerLevel server) {
        Entity caster = owner == null ? null : server.getEntity(owner);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8))) {
            if (!victim.isAlive() || victim instanceof MadeInSauronEntity || distanceToSqr(victim) > 64
                    || victim instanceof Player p && (p.isCreative() || p.isSpectator())
                    || caster instanceof MadeInSauronEntity boss && !BossTargeting.validVictim(boss, victim)) continue;
            victim.invulnerableTime = 0;
            victim.hurt(damageSources().explosion(this, caster), net.megonha.ucdm.Config.SAURON.skill("meteor_impact"));
            victim.igniteForSeconds(10);
        }
        SauronBlast.explode(server, this, caster, position(), net.megonha.ucdm.Config.number(net.megonha.ucdm.Config.METEOR_POWER));
        scatterDebris(server);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 3, 1, 1, 1, 0);
        discard();
    }

    void scatterDebris(ServerLevel server) {
        var columns = new HashSet<BlockPos>();
        int deposits = 0;
        for (int attempt = 0; attempt < 100 && deposits < 25; attempt++) {
            BlockPos column = blockPosition().offset(random.nextInt(11) - 5, 0, random.nextInt(11) - 5);
            if (!server.hasChunkAt(column) || !columns.add(column)) continue;
            // Use the terrain around the impact rather than a distant roof in the heightmap.
            BlockPos surface = column.above(5);
            while (surface.getY() > server.getMinBuildHeight() && surface.getY() >= getY() - 10
                    && (server.getBlockState(surface).isAir() || server.getBlockState(surface).canBeReplaced()))
                surface = surface.below();
            if (Math.abs(surface.getY() - getY()) > 10 || !server.hasChunkAt(surface)) continue;
            var state = server.getBlockState(surface);
            if (state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, surface) < 0 || server.getBlockEntity(surface) != null) continue;
            server.setBlockAndUpdate(surface, Blocks.MAGMA_BLOCK.defaultBlockState());
            if (deposits % 6 == 0 && server.isEmptyBlock(surface.above())) {
                var rock = (deposits / 6) % 2 == 0 ? Blocks.BLACKSTONE : Blocks.BASALT;
                server.setBlockAndUpdate(surface.above(), rock.defaultBlockState());
            }
            deposits++;
        }
    }
}
