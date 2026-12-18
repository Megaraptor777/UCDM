package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Sageki Kyiozaki's court: the chupacabras that serve him (summoned, transfigured, fused into Amalgams, or natural ones
 * that joined him) and the blood that every death around him leaves. A servant carries its master's UUID; it never
 * takes damage from him, from his Amalgams or from its fellow servants, and his skills never pick it as a victim.
 */
public final class SagekiRules {
    public static final String SERVANT = "UcdmSagekiServant", CONTAMINATED = "UcdmChupaContaminatedUntil", CONTAMINATOR = "UcdmChupaContaminator",
            MORTAR = "UcdmAmalgamMortar";
    private SagekiRules() { }

    /** The UUID of the Sageki this entity serves (chupacabra or Amalgam), or null. */
    public static UUID master(Entity entity) {
        if (entity instanceof AmalgamEntity amalgam) return amalgam.master();
        var data = entity.getPersistentData();
        return data.hasUUID(SERVANT) ? data.getUUID(SERVANT) : null;
    }
    public static boolean serves(Entity entity, Entity sageki) {
        UUID master = master(entity); return master != null && master.equals(sageki.getUUID());
    }
    public static void enlist(Entity servant, SagekiEntity sageki) { servant.getPersistentData().putUUID(SERVANT, sageki.getUUID()); }
    /** The master's UUID behind any member of a Sageki's court (himself, a servant or an Amalgam). */
    static UUID court(Entity entity) {
        if (entity instanceof SagekiEntity) return entity.getUUID();
        return master(entity);
    }
    /** Two members of the same court: they never hurt or target each other. */
    public static boolean allied(Entity first, Entity second) {
        UUID a = court(first), b = court(second);
        return a != null && a.equals(b);
    }

    /** Makes a fresh chupacabra of {@code sageki}'s court at {@code at}. */
    public static ChupacabraEntity spawnServant(ServerLevel server, SagekiEntity sageki, Vec3 at) {
        var chupacabra = UCDM.CHUPACABRA.get().create(server);
        if (chupacabra == null) return null;
        chupacabra.moveTo(at.x, at.y, at.z, server.random.nextFloat() * 360, 0);
        chupacabra.finalizeSpawn(server, server.getCurrentDifficultyAt(chupacabra.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        if (sageki != null) { enlist(chupacabra, sageki); if (sageki.getTarget() != null) chupacabra.setTarget(sageki.getTarget()); }
        server.addFreshEntity(chupacabra);
        return chupacabra;
    }

    /** No member of a court is hurt by another (the Amalgam's mortar blasts and Sageki's cuts included). */
    public static void protectCourt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity(), direct = event.getSource().getDirectEntity();
        if (attacker != null && attacker != victim && allied(victim, attacker) || direct != null && direct != victim && allied(victim, direct)) { event.setCanceled(true); return; }
        // A chupacabra fired by an Amalgam lands unhurt.
        if (victim.getPersistentData().getBoolean(MORTAR) && (event.getSource().is(DamageTypes.FALL) || event.getSource().is(DamageTypeTags.IS_EXPLOSION))) event.setCanceled(true);
    }

    /**
     * Every victim of a court becomes a pool of blood Sageki can absorb; a contaminated creature that dies rises again
     * as a chupacabra of the court that contaminated it.
     */
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel server) || victim instanceof SagekiEntity) return;
        Entity killer = event.getSource().getEntity();
        UUID court = killer == null ? null : court(killer);
        var data = victim.getPersistentData();
        if (data.getLong(CONTAMINATED) > server.getGameTime() && data.hasUUID(CONTAMINATOR) && !(victim instanceof Player) && !(victim instanceof ChupacabraEntity)) {
            SagekiEntity sageki = server.getEntity(data.getUUID(CONTAMINATOR)) instanceof SagekiEntity master && master.isAlive() ? master : null;
            ChupacabraEntity risen = spawnServant(server, sageki, victim.position());
            if (risen != null && sageki == null) risen.getPersistentData().putUUID(SERVANT, data.getUUID(CONTAMINATOR));
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY(0.5), victim.getZ(), 30, 0.4, 0.4, 0.4, 0.1);
        }
        if (court == null || !(server.getEntity(court) instanceof SagekiEntity sageki) || !sageki.isAlive()) return;
        var pool = UCDM.BLOOD_POOL.get().create(server);
        if (pool == null) return;
        Vec3 at = BossMovement.nearbyLanding(server, victim, victim.position());
        at = at == null ? victim.position() : at;
        pool.setup(Direction.UP, Math.max(1F, victim.getBbWidth() * 0.9F + 0.6F), 1200, true, sageki);
        pool.moveTo(at.x, at.y + 0.05, at.z); server.addFreshEntity(pool);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY(0.5), victim.getZ(), 40, victim.getBbWidth() * 0.5, victim.getBbHeight() * 0.4, victim.getBbWidth() * 0.5, 0.1);
        server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, victim.getX(), victim.getY(0.6), victim.getZ(), 6, 0.3, 0.3, 0.3, 0.1);
    }

    /** Mobs (never players, never bosses, never the court) that Sageki's telekinesis and touch can work on. */
    public static boolean plainMob(SagekiEntity sageki, LivingEntity entity) {
        return entity instanceof Mob && !(entity instanceof Player) && entity.isAlive() && BossCategory.of(entity) == null && !(entity instanceof RocketTyrantEntity)
                && !allied(sageki, entity) && !(entity instanceof AmalgamEntity);
    }
}
