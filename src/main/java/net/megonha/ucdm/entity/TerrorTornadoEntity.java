package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A large black tornado that hugs the ground, hits each victim once and flings it upward in a random direction. */
public class TerrorTornadoEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    static final int LIFETIME = 90;
    static final double SPEED = 0.55;
    private UUID owner;
    private float damage = 100;
    private Vec3 heading = new Vec3(1, 0, 0);
    private final HashSet<UUID> struck = new HashSet<>();

    public TerrorTornadoEntity(EntityType<? extends TerrorTornadoEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    void setup(Mob caster, Vec3 direction, float damage) { owner = caster.getUUID(); heading = direction.normalize(); this.damage = damage; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount > LIFETIME) { discard(); return; }
        Vec3 next = position().add(heading.scale(SPEED));
        setPos(next.x, groundUnder(server, next), next.z);
        for (int ring = 0; ring < 4; ring++) {
            double height = ring * 2.5 + random.nextDouble() * 2, radius = 0.8 + height * 0.25, angle = tickCount * 0.6 + ring * 1.7;
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX() + Math.cos(angle) * radius, getY() + height, getZ() + Math.sin(angle) * radius, 2, 0.2, 0.2, 0.2, 0.01);
        }
        if (tickCount % 3 == 0) server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1, getZ(), 6, 1.5, 0.5, 1.5, 0.05);
        Entity caster = owner == null ? null : server.getEntity(owner);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox(), entity -> canStrike(caster, entity))) {
            if (!struck.add(victim.getUUID())) continue;
            victim.invulnerableTime = 0;
            victim.hurt(damageSources().thrown(this, caster), damage);
            double angle = random.nextDouble() * Math.PI * 2, sideways = 0.6 + random.nextDouble() * 0.8;
            victim.setDeltaMovement(Math.cos(angle) * sideways, 1.4 + random.nextDouble() * 0.6, Math.sin(angle) * sideways);
            victim.hurtMarked = true;
        }
    }
    private boolean canStrike(Entity caster, LivingEntity entity) {
        if (!entity.isAlive() || entity instanceof KakarekoEntity) return false;
        if (caster instanceof Mob boss) return BossTargeting.validVictim(boss, entity);
        return !(entity instanceof Player player) || !player.isCreative() && !player.isSpectator();
    }
    /** Follows the terrain: rises over steps and walls up to 6 blocks, drops into dips up to 8. */
    private double groundUnder(ServerLevel server, Vec3 point) {
        BlockPos pos = BlockPos.containing(point.x, point.y + 0.5, point.z);
        for (int i = 0; i < 6 && !server.getBlockState(pos).getCollisionShape(server, pos).isEmpty(); i++) pos = pos.above();
        for (int i = 0; i < 8 && server.getBlockState(pos.below()).getCollisionShape(server, pos.below()).isEmpty(); i++) pos = pos.below();
        return pos.getY();
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner); tag.putFloat("Damage", damage);
        tag.putDouble("HeadingX", heading.x); tag.putDouble("HeadingZ", heading.z);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); damage = tag.getFloat("Damage");
        Vec3 saved = new Vec3(tag.getDouble("HeadingX"), 0, tag.getDouble("HeadingZ")); if (saved.lengthSqr() > 0.01) heading = saved.normalize();
    }
}
