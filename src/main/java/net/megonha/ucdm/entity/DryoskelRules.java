package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Dryoskel's rules that reach other creatures: Monstrous Supremacy (weak monsters flee and never target it), the
 * monsters it calls with "Fight For Me" (stronger, loyal, unable to hurt each other, fading away once it dies) and the
 * Supernatural Sense refusing every projectile that would hit it. The bond between a master and its minions (shared
 * prey, no friendly fire, fading away after the master dies) also serves King Lurker's children and soldiers.
 */
public final class DryoskelRules {
    private DryoskelRules() { }
    public static final String MASTER = "UcdmDryoskelMaster", DOOM = "UcdmDryoskelDoom";
    static final double SUPREMACY_HEALTH = 100, FEAR_RANGE = 32;
    private static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "dryoskel_minion_health"),
            DAMAGE = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "dryoskel_minion_damage"),
            SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "dryoskel_minion_speed");
    private static List<EntityType<?>> candidates;

    /** Whether this creature is one of the monsters fighting for this Dryoskel. */
    public static boolean serves(LivingEntity entity, Entity master) {
        var data = entity.getPersistentData();
        return master != null && data.hasUUID(MASTER) && data.getUUID(MASTER).equals(master.getUUID());
    }
    public static boolean isMinion(LivingEntity entity) { return entity.getPersistentData().hasUUID(MASTER); }
    /** Bosses that command minions: Dryoskel, King Lurker, Xal'thurion and Rocket Tyrant (the dead he raises). */
    public static boolean isMaster(Entity entity) { return entity instanceof DryoskelEntity || entity instanceof KingLurkerEntity || entity instanceof XalthurionEntity
            || entity instanceof RocketTyrantEntity; }
    /** The master whose side this creature fights on (itself, for a master), or null. */
    static UUID side(LivingEntity entity) { return isMaster(entity) ? entity.getUUID() : isMinion(entity) ? master(entity) : null; }
    /** Whether both fight on the same master's side: a master and its minions, or two minions of one master. */
    public static boolean allied(LivingEntity first, LivingEntity second) {
        UUID a = side(first); return a != null && a.equals(side(second));
    }
    static UUID master(LivingEntity entity) { return entity.getPersistentData().getUUID(MASTER); }
    static int minionCount(DryoskelEntity owner, ServerLevel server) {
        return server.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(64), mob -> mob.isAlive() && serves(mob, owner)).size();
    }
    /** Subject to Monstrous Supremacy: any monster below 100 health that is not a boss nor one of Dryoskel's own. */
    static boolean weakling(LivingEntity entity) {
        return entity instanceof Monster && entity.getMaxHealth() < SUPREMACY_HEALTH && BossCategory.of(entity) == null && !isMinion(entity);
    }

    // --- Monstrous Supremacy ---
    static void terrify(DryoskelEntity owner, ServerLevel server) {
        for (Mob mob : server.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(FEAR_RANGE), DryoskelRules::weakling)) {
            if (mob.getTarget() == owner) mob.setTarget(null);
            if (mob.getLastHurtByMob() == owner) mob.setLastHurtByMob(null);
            if (mob.distanceToSqr(owner) > 16 * 16) continue;
            Vec3 away = mob.position().subtract(owner.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
            Vec3 destination = mob.position().add(away.scale(16));
            mob.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.7);
        }
    }

    // --- Fight For Me ---
    /**
     * Every registered monster (any mod) that may answer the call: a summonable MONSTER-category mob of at most 100 base
     * health that is not a boss, a Warden, a Wither, an Ender Dragon, an Elder Guardian, a Giant or a water-bound Guardian.
     */
    static List<EntityType<?>> candidates() {
        if (candidates != null) return candidates;
        List<EntityType<?>> list = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (type.getCategory() != MobCategory.MONSTER || !type.canSummon()) continue;
            if (type == EntityType.WARDEN || type == EntityType.WITHER || type == EntityType.ENDER_DRAGON || type == EntityType.ELDER_GUARDIAN
                    || type == EntityType.GIANT || type == EntityType.GUARDIAN || type == UCDM.DRYOSKEL.get()) continue;
            @SuppressWarnings("unchecked") var living = (EntityType<? extends LivingEntity>) type;
            if (!DefaultAttributes.hasSupplier(living)) continue;
            var supplier = DefaultAttributes.getSupplier(living);
            if (!supplier.hasAttribute(Attributes.MAX_HEALTH) || supplier.getBaseValue(Attributes.MAX_HEALTH) > SUPREMACY_HEALTH) continue;
            list.add(type);
        }
        candidates = list;
        return list;
    }
    /** Five to eight root pods around Dryoskel, each with a monster of a different kind inside, opening one after another: break them first. */
    static int pods(DryoskelEntity owner, ServerLevel server) {
        List<EntityType<?>> pool = new ArrayList<>(candidates()); var random = owner.getRandom();
        Collections.shuffle(pool, new java.util.Random(random.nextLong()));
        int count = 5 + random.nextInt(4), planted = 0;
        for (EntityType<?> type : pool) {
            if (planted == count) break;
            if (!(type.create(server) instanceof Mob mob)) continue;
            boolean fit = BossCategory.of(mob) == null && controllable(mob); mob.discard();
            if (!fit) continue;
            double angle = planted * Math.PI * 2 / count + random.nextDouble() * 0.4, radius = 4.5 + random.nextDouble() * 3;
            Vec3 at = DryoskelGrowthEntity.ground(server, owner.position().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
            if (Math.abs(at.y - owner.getY()) > 5) at = owner.position();
            var pod = DryoskelGrowthEntity.plant(server, owner, DryoskelGrowthEntity.POD, at); if (pod == null) continue;
            pod.carry(type, DryoskelGrowthEntity.HATCH + planted * 5); pod.dirt(server, 30); planted++;
        }
        owner.playSound(net.minecraft.sounds.SoundEvents.ROOTED_DIRT_BREAK, 4, 0.4F);
        return planted;
    }
    /** One monster answers the call out of its pod, twice as tough and strong and 40% faster. */
    @javax.annotation.Nullable static Mob answer(DryoskelEntity owner, ServerLevel server, LivingEntity target, EntityType<?> type, Vec3 at) {
        if (!(type.create(server) instanceof Mob mob)) return null;
        Vec3 spot = BossMovement.beside(server, mob, at);
        mob.moveTo(spot.x, spot.y, spot.z, owner.getRandom().nextFloat() * 360, 0);
        mob.finalizeSpawn(server, server.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        enslave(mob, owner, target); server.addFreshEntity(mob);
        return mob;
    }
    /**
     * Monsters Dryoskel can really command. Left out: those driven by a "brain" (piglins, piglin brutes, hoglins,
     * zoglins, breezes...), which keep their prey in their own memory and ignore the one they are given, and those that
     * take no effects at all (Nexus Drake's drones), which could never carry the mark of its control.
     */
    static boolean controllable(Mob mob) {
        return !mob.getBrain().checkMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET, net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED)
                && mob.canBeAffected(new MobEffectInstance(UCDM.DRYOSKEL_CONTROL, MobEffectInstance.INFINITE_DURATION));
    }
    static void enslave(Mob mob, DryoskelEntity owner, LivingEntity target) {
        mob.getPersistentData().putUUID(MASTER, owner.getUUID());
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.addPermanentModifier(new AttributeModifier(HEALTH, 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        var damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.addPermanentModifier(new AttributeModifier(DAMAGE, 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addPermanentModifier(new AttributeModifier(SPEED, 0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        var flying = mob.getAttribute(Attributes.FLYING_SPEED);
        if (flying != null) flying.addPermanentModifier(new AttributeModifier(SPEED, 0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setHealth(mob.getMaxHealth());
        mob.setPersistenceRequired();
        // The green sheen on its skin (drawn by the client) and the sap swirling around it come from this effect.
        mob.forceAddEffect(new MobEffectInstance(UCDM.DRYOSKEL_CONTROL, MobEffectInstance.INFINITE_DURATION, 0, false, true), owner);
        if (target != null) mob.setTarget(target);
    }

    // --- Events ---
    /** Minions keep to their master's prey; once the master is gone they wither away, one after another. */
    public static void minionTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel server) || mob.tickCount % 10 != 0 || !isMinion(mob)) return;
        Entity master = server.getEntity(master(mob));
        if (isMaster(master) && master instanceof Mob boss && boss.isAlive()) {
            LivingEntity prey = boss.getTarget();
            if (prey != null && prey.isAlive() && mob.getTarget() != prey && !serves(prey, boss)) mob.setTarget(prey);
            return;
        }
        var data = mob.getPersistentData();
        if (!data.contains(DOOM)) data.putLong(DOOM, server.getGameTime() + mob.getRandom().nextInt(200));   // staggered
        if (server.getGameTime() < data.getLong(DOOM) || mob.tickCount % 20 != 0) return;
        mob.invulnerableTime = 0;
        mob.hurt(mob.damageSources().magic(), Math.max(1, mob.getMaxHealth() * 0.12F));
        server.sendParticles(mob.hasEffect(UCDM.KING_LURKER_CONTROL) ? ParticleTypes.WAX_OFF : ParticleTypes.COMPOSTER,
                mob.getX(), mob.getY() + mob.getBbHeight() * 0.6, mob.getZ(), 6, 0.3, 0.4, 0.3, 0);
    }
    /** Minions never change prey on their own; weak monsters never turn on Dryoskel. */
    public static void targetChange(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel server)) return;
        LivingEntity next = event.getNewAboutToBeSetTarget();
        if (isMinion(mob)) {
            Entity master = server.getEntity(master(mob));
            if (next == null) {   // out of its own sight, but its master still hunts it: it does not forget it
                LivingEntity prey = mob.getTarget();
                if (prey != null && prey.isAlive() && isMaster(master) && master instanceof Mob boss && boss.isAlive() && boss.getTarget() == prey) event.setCanceled(true);
                return;
            }
            if (!isMaster(master) || !(master instanceof Mob boss) || !boss.isAlive() || next != boss.getTarget() || serves(next, boss)) event.setCanceled(true);
            return;
        }
        if (next instanceof DryoskelEntity && weakling(mob) && Config.DRYOSKEL.passive("monstrous_supremacy")) event.setCanceled(true);
    }
    /** A master (Dryoskel or King Lurker), its skills and its minions never hurt one another. */
    public static void friendlyFire(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if (!isMinion(victim) && !isMinion(attacker)) return;
        if (allied(victim, attacker)) event.setCanceled(true);
    }
    /** Supernatural Sense: while one of his knots can see, no projectile lands on Dryoskel; he is already stepping aside. */
    public static void projectileImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && (hit.getEntity() instanceof BodyPart part ? part.getParent() : hit.getEntity()) instanceof DryoskelEntity dryoskel
                && event.getProjectile().getOwner() != dryoskel && !dryoskel.level().isClientSide && dryoskel.sidesteps()) {
            event.setCanceled(true);
            dryoskel.dodgeFrom(event.getProjectile().getDeltaMovement());
        }
    }
}
