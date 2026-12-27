package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Vector3f;

/**
 * Xal'thurion's rules that reach other creatures: Demonic Supremacy (no Pentagon or Primordial Demon ever targets,
 * provokes or hurts him) and the demon he calls with "Pentagon" — one of the five Pentagon Demons, fighting at his
 * side for 45 s and then dissolving in black and yellow smoke, never leaving loot, experience or an advancement
 * behind. The bond itself (shared prey, no friendly fire) is the one {@link DryoskelRules} keeps for every master.
 */
public final class XalthurionRules {
    private XalthurionRules() { }
    public static final String SERVANT_UNTIL = "UcdmXalServantUntil";
    public static final int SERVANT_TICKS = 900;
    static final DustParticleOptions YELLOW = new DustParticleOptions(new Vector3f(1F, 0.82F, 0.12F), 1.8F),
            BLACK = new DustParticleOptions(new Vector3f(0.05F, 0.04F, 0.03F), 2.2F);
    /** The five Pentagon Demons. */
    static final List<Supplier<? extends EntityType<? extends Mob>>> PENTAGON = List.of(UCDM.KAKAREKO, UCDM.PENASYD, UCDM.SCATHRAX, UCDM.DRYOSKEL, UCDM.VANKYU);

    // --- Demonic Supremacy ---
    /** Pentagon and Primordial Demons (and anything they shoot or summon in their own name). */
    public static boolean demon(Entity entity) {
        BossCategory category = BossCategory.of(entity);
        return category == BossCategory.PENTAGON_DEMONS || category == BossCategory.PRIMORDIAL_DEMONS;
    }
    private static boolean supremacy() { return Config.XALTHURION.passive("demonic_supremacy"); }
    /** Whether this boss may never pick Xal'thurion as a target. */
    public static boolean bowsTo(Mob boss, LivingEntity victim) { return victim instanceof XalthurionEntity && demon(boss) && supremacy(); }
    public static void targetChange(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof XalthurionEntity && demon(event.getEntity()) && supremacy()) event.setCanceled(true);
    }
    /** Not even by remembering a blow: every trace of him as a foe is wiped from a demon each tick. */
    public static void afterMobTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide || !demon(mob) || !supremacy()) return;
        if (mob.getTarget() instanceof XalthurionEntity) { mob.setTarget(null); mob.getNavigation().stop(); }
        if (mob.getLastHurtByMob() instanceof XalthurionEntity) mob.setLastHurtByMob(null);
        if (mob.getPersistentData().hasUUID("UcdmRevealedAggressor") && mob.level() instanceof ServerLevel server && server.getEntity(mob.getPersistentData().getUUID("UcdmRevealedAggressor")) instanceof XalthurionEntity)
            mob.getPersistentData().remove("UcdmRevealedAggressor");
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, net.minecraft.world.entity.ai.memory.MemoryStatus.VALUE_PRESENT))
            mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).filter(target -> target instanceof XalthurionEntity)
                .ifPresent(target -> mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET));
    }

    // --- Laugh of Terror ---
    /** With terror in the heart, blows land a third weaker. */
    static final float FEARFUL = 0.65F;
    public static void fearfulBlow(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity striker && striker.hasEffect(UCDM.TERROR)) event.setAmount(event.getAmount() * FEARFUL);
    }
    /** Someone has landed a blow on him: whoever heard him laugh gets their courage back. */
    static void takeHeart(XalthurionEntity xal) {
        if (!(xal.level() instanceof ServerLevel server)) return;
        for (LivingEntity heard : server.getEntitiesOfClass(LivingEntity.class, xal.getBoundingBox().inflate(80), e -> e.hasEffect(UCDM.TERROR))) heard.removeEffect(UCDM.TERROR);
    }

    // --- Pentagon ---
    public static boolean isServant(Entity entity) { return entity.getPersistentData().contains(SERVANT_UNTIL); }
    static LivingEntity servant(XalthurionEntity master, ServerLevel server) {
        for (Mob mob : server.getEntitiesOfClass(Mob.class, master.getBoundingBox().inflate(128), m -> m.isAlive() && isServant(m) && DryoskelRules.serves(m, master))) return mob;
        return null;
    }
    /** One of the five demons, at random, rises from a pentagram beside him and takes his prey as its own. */
    static Mob summon(XalthurionEntity master, ServerLevel server, LivingEntity target, Vec3 spot) {
        List<Supplier<? extends EntityType<? extends Mob>>> choices = new ArrayList<>(PENTAGON);
        Mob demon = choices.get(master.getRandom().nextInt(choices.size())).get().create(server);
        if (demon == null) return null;
        Vec3 landing = BossMovement.beside(server, demon, spot);
        demon.moveTo(landing.x, landing.y, landing.z, master.getYRot(), 0);
        demon.finalizeSpawn(server, server.getCurrentDifficultyAt(demon.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        demon.getPersistentData().putUUID(DryoskelRules.MASTER, master.getUUID());
        demon.getPersistentData().putLong(SERVANT_UNTIL, server.getGameTime() + SERVANT_TICKS);
        if (target != null) demon.setTarget(target);
        server.addFreshEntity(demon);
        server.sendParticles(BLACK, landing.x, landing.y + 1, landing.z, 60, 1.2, 1.5, 1.2, 0.02);
        server.sendParticles(YELLOW, landing.x, landing.y + 0.3, landing.z, 40, 1.5, 0.2, 1.5, 0.1);
        server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, landing.x, landing.y + 0.3, landing.z, 20, 1.2, 0.2, 1.2, 0.05);
        demon.playSound(SoundEvents.WITHER_SPAWN, 3, 1.4F);
        return demon;
    }
    /** After 45 s, or as soon as Xal'thurion is gone, the demon dissolves. */
    public static void servantTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel server) || !isServant(mob) || !mob.isAlive()) return;
        Entity master = DryoskelRules.isMinion(mob) ? server.getEntity(DryoskelRules.master(mob)) : null;
        if (server.getGameTime() >= mob.getPersistentData().getLong(SERVANT_UNTIL) || !(master instanceof XalthurionEntity xal) || !xal.isAlive()) dissolve(mob, server);
    }
    /** A summoned demon that falls does not die: it dissolves, with no loot, experience nor advancement. */
    public static void servantDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Mob mob && isServant(mob) && mob.level() instanceof ServerLevel server) { event.setCanceled(true); dissolve(mob, server); }
    }
    /** The demon goes, and with it whatever it had left on the ground or in the air. */
    static void dissolve(Mob mob, ServerLevel server) {
        double h = mob.getBbHeight();
        for (Entity left : server.getEntitiesOfClass(Entity.class, mob.getBoundingBox().inflate(128), e -> e instanceof Owned thing && mob.getUUID().equals(thing.bossId()) || e instanceof BloodHuskEntity husk && husk.serves(mob))) left.discard();
        server.sendParticles(BLACK, mob.getX(), mob.getY() + h / 2, mob.getZ(), 80, mob.getBbWidth() * 0.5, h * 0.4, mob.getBbWidth() * 0.5, 0.03);
        server.sendParticles(YELLOW, mob.getX(), mob.getY() + h / 2, mob.getZ(), 40, mob.getBbWidth() * 0.5, h * 0.4, mob.getBbWidth() * 0.5, 0.05);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + h / 2, mob.getZ(), 30, mob.getBbWidth() * 0.4, h * 0.3, mob.getBbWidth() * 0.4, 0.02);
        mob.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 2, 0.5F);
        mob.discard();
    }
}
