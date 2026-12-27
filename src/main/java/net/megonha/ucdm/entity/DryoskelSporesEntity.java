package net.megonha.ucdm.entity;

import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The toxic breath out of Dryoskel's hood, hanging in the air. Any flame that touches it (or anyone burning inside) sets it off, and the blast hurts him as much as anyone. */
public class DryoskelSporesEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    static final int LIFE = 240, DRIFT = 26;
    static final float RADIUS = 2.7F;
    private static final DustParticleOptions MIST = new DustParticleOptions(new Vector3f(0.44F, 0.6F, 0.16F), 3.2F), THICK = new DustParticleOptions(new Vector3f(0.25F, 0.4F, 0.1F), 3.6F);
    private UUID owner;
    private Vec3 drift = Vec3.ZERO;
    private int fuse = -1;
    public DryoskelSporesEntity(EntityType<? extends DryoskelSporesEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    static DryoskelSporesEntity breathe(ServerLevel server, DryoskelEntity caster, Vec3 at, Vec3 to) {
        var spores = UCDM.DRYOSKEL_SPORES.get().create(server); if (spores == null) return null;
        spores.owner = caster.getUUID(); spores.drift = to.subtract(at).scale(1.0 / DRIFT); spores.moveTo(at.x, at.y, at.z); server.addFreshEntity(spores); return spores;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    public float radius() { return RADIUS * Mth.clamp((tickCount + 4F) / DRIFT, 0.15F, 1) * Mth.clamp((LIFE - tickCount) / 20F, 0, 1); }

    @Override public void tick() {
        super.tick();
        float radius = radius();
        if (level().isClientSide) {
            for (int i = 0; i < 7; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * radius, y = (random.nextDouble() - 0.45) * radius * 0.8;
                level().addParticle(i == 0 ? ParticleTypes.SPORE_BLOSSOM_AIR : i < 4 ? MIST : THICK, getX() + Math.cos(a) * r, getY() + y, getZ() + Math.sin(a) * r, 0, 0.005, 0);
            }
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (tickCount >= LIFE || owner == null || !(server.getEntity(owner) instanceof DryoskelEntity caster)) { discard(); return; }
        if (tickCount <= DRIFT) setPos(position().add(drift));
        if (fuse >= 0 && --fuse <= 0) { burst(server, caster); return; }
        if (tickCount % 5 != 0 || fuse >= 0) return;
        if (lit(server, radius)) { fuse = 1; return; }
        if (tickCount % 10 == 0) for (LivingEntity victim : around(server, radius)) if (BossTargeting.validVictim(caster, victim)) { victim.invulnerableTime = 0; caster.harm(victim, caster.skill("spores")); }
    }
    private List<LivingEntity> around(ServerLevel server, float radius) {
        return server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(radius), e -> e.isAlive() && e.getBoundingBox().distanceToSqr(position()) <= radius * radius);
    }
    private boolean lit(ServerLevel server, float radius) {
        if (!server.getEntitiesOfClass(Entity.class, new AABB(position(), position()).inflate(radius), e -> e != this && (e.isOnFire() || e.getType().is(net.minecraft.tags.EntityTypeTags.IMPACT_PROJECTILES) && e instanceof net.minecraft.world.entity.projectile.AbstractHurtingProjectile)
                && e.getBoundingBox().distanceToSqr(position()) <= radius * radius).isEmpty()) return true;
        int r = Mth.ceil(radius); BlockPos middle = blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) if (pos.distSqr(middle) <= radius * radius && server.isLoaded(pos) && DryoskelSwarmEntity.burns(server.getBlockState(pos))) return true;
        return false;
    }
    @Override public boolean hurt(DamageSource source, float amount) { if (!level().isClientSide && fuse < 0 && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) fuse = 1; return false; }
    private void burst(ServerLevel server, DryoskelEntity caster) {
        float reach = RADIUS + 1.2F, blast = caster.skill("spore_blast");
        discard();
        server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 8, 1.2, 0.9, 1.2, 0); server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 70, 1.5, 1.1, 1.5, 0.12); server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 30, 1.4, 1, 1.4, 0.05);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.9F); playSound(SoundEvents.FIRECHARGE_USE, 2, 0.6F);
        for (LivingEntity victim : around(server, reach)) {
            if (victim == caster) { caster.scorch(DryoskelEntity.raw("spore_blast")); continue; }
            if (!BossTargeting.validVictim(caster, victim)) continue;
            victim.invulnerableTime = 0;
            if (caster.harm(victim, blast)) { victim.igniteForSeconds(4); Vec3 out = victim.position().subtract(position()).multiply(1, 0, 1); if (out.lengthSqr() > 1e-3) { out = out.normalize().scale(0.7); victim.push(out.x, 0.35, out.z); victim.hurtMarked = true; } }
        }
        for (DryoskelSporesEntity other : server.getEntitiesOfClass(DryoskelSporesEntity.class, new AABB(position(), position()).inflate(reach + RADIUS), s -> s != this && s.fuse < 0 && s.distanceTo(this) < reach + RADIUS)) other.fuse = 5;   // one after another
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
