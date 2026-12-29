package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Rocket Tyrant's necromancy: what he raises from the dead and the dark doppelgangers of those he killed.
 * <ul>
 *   <li>The world remembers, for three minutes, every vanilla monster or animal that dies (bosses aside). When he casts
 *   Necromancy he first raises those that died within 32 blocks of him, then completes the 4 to 8 with random kinds.</li>
 *   <li>Raised, they have half their health, deal 50% more damage and are 20% slower; they climb out of the ground for a second and a half
 *   before they can do anything, carry the mark of his necromancy (the client draws them translucent, in black and
 *   white), fight his prey (the bond of Dryoskel's minions: shared prey, no friendly fire, withering away once he is
 *   gone), vanish after 10 s without prey and leave neither items nor experience.</li>
 *   <li>A player he kills is remembered with the armour and the items in hand they died with; see {@link DoppelgangerEntity}.</li>
 * </ul>
 */
public final class RocketNecromancy {
    private RocketNecromancy() { }
    static final String IDLE = "UcdmNecroIdle", RISING = "UcdmNecroRising";
    public static final int MEMORY = 3600, RANGE = 32, IDLE_LIMIT = 200, RISE = 30;
    private static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "necromancy_health"),
            DAMAGE = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "necromancy_damage"),
            SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "necromancy_speed");
    record Corpse(EntityType<?> type, Vec3 pos, long time) { }
    private static final Map<ServerLevel, Deque<Corpse>> CORPSES = new WeakHashMap<>();
    /** What he raises when there are not enough of the dead around: vanilla monsters and animals that can fight. */
    static final List<EntityType<?>> POOL = List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.SKELETON, EntityType.STRAY, EntityType.SPIDER,
            EntityType.CAVE_SPIDER, EntityType.ZOMBIE_VILLAGER, EntityType.CREEPER, EntityType.BOGGED, EntityType.WITHER_SKELETON,
            EntityType.WOLF, EntityType.POLAR_BEAR, EntityType.FOX, EntityType.PANDA, EntityType.COW, EntityType.PIG, EntityType.SHEEP);

    /** Whether a creature of this kind can be raised: a vanilla monster or animal, not a boss nor one driven by a "brain". */
    static boolean raisable(Entity entity) {
        if (!(entity instanceof Mob mob) || entity instanceof RocketTyrantEntity || entity instanceof DoppelgangerEntity) return false;
        EntityType<?> type = entity.getType();
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (!"minecraft".equals(id.getNamespace()) || type.is(Tags.EntityTypes.BOSSES) || BossCategory.of(entity) != null) return false;
        if (type == EntityType.WARDEN || type == EntityType.WITHER || type == EntityType.ENDER_DRAGON || type == EntityType.ELDER_GUARDIAN || type == EntityType.GIANT) return false;
        if (type.getCategory() != MobCategory.MONSTER && type.getCategory() != MobCategory.CREATURE) return false;
        return !mob.getBrain().checkMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET, net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED);
    }

    // --- Events ---
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel server)) return;
        if (dead instanceof ServerPlayer player && killer(event.getSource().getEntity()) instanceof RocketTyrantEntity rocket) { rocket.remember(player); return; }
        if (DryoskelRules.isMinion(dead) || !raisable(dead)) return;
        Deque<Corpse> corpses = CORPSES.computeIfAbsent(server, level -> new ArrayDeque<>());
        corpses.addLast(new Corpse(dead.getType(), dead.position(), server.getGameTime()));
        while (corpses.size() > 64) corpses.removeFirst();
    }
    /** Rocket Tyrant himself, or the one whose minion struck the blow. */
    private static Entity killer(Entity attacker) {
        if (attacker instanceof LivingEntity living && DryoskelRules.isMinion(living) && attacker.level() instanceof ServerLevel server)
            return server.getEntity(DryoskelRules.master(living));
        return attacker;
    }
    /** The risen fade away after 10 s without prey (their master's prey is given to them by Dryoskel's rules). */
    public static void minionTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel server) || !mob.hasEffect(BossUpdate.NECROMANCY)) return;
        var data = mob.getPersistentData();
        if (data.contains(RISING)) {
            if (server.getGameTime() < data.getLong(RISING)) {
                if (mob.tickCount % 3 == 0) server.sendParticles(ParticleTypes.SQUID_INK, mob.getX(), mob.getY() + 0.1, mob.getZ(), 5, mob.getBbWidth() * 0.4, 0.05, mob.getBbWidth() * 0.4, 0.02);
                return;
            }
            data.remove(RISING); mob.setNoAi(false);
        }
        if (mob.tickCount % 10 != 0) return;
        LivingEntity prey = mob.getTarget();
        int idle = prey != null && prey.isAlive() ? 0 : data.getInt(IDLE) + 10;
        data.putInt(IDLE, idle);
        if (idle >= IDLE_LIMIT) vanish(mob, server);
    }
    /** Whoever starts seeing one of the risen learns it is one (effects are not sent to other players). */
    public static void startTracking(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity living && living.hasEffect(BossUpdate.NECROMANCY) && event.getEntity() instanceof ServerPlayer player)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new net.megonha.ucdm.network.NecromancyMarkPayload(living.getId(), rising(living)));
    }
    /** The ticks it still needs to be out of the ground, 0 once it stands. */
    static int rising(LivingEntity mob) {
        var data = mob.getPersistentData();
        return data.contains(RISING) ? (int) net.minecraft.util.Mth.clamp(data.getLong(RISING) - mob.level().getGameTime(), 0, RISE) : 0;
    }
    /** It climbs out of the ground, unable to do anything until it is out. */
    static void rise(Mob mob, ServerLevel server) {
        mob.setNoAi(true); mob.getPersistentData().putLong(RISING, server.getGameTime() + RISE);
        server.sendParticles(ParticleTypes.SQUID_INK, mob.getX(), mob.getY() + 0.2, mob.getZ(), 16, 0.4, 0.1, 0.4, 0.04);
        server.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + 0.6, mob.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
        server.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ROOTED_DIRT_BREAK, mob.getSoundSource(), 1.5F, 0.6F);
    }
    /** The dead have nothing left to give: no items, no experience. */
    public static void drops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) { if (event.getEntity().hasEffect(BossUpdate.NECROMANCY)) event.setCanceled(true); }
    public static void experience(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) { if (event.getEntity().hasEffect(BossUpdate.NECROMANCY)) event.setCanceled(true); }
    static void vanish(Mob mob, ServerLevel server) {
        server.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 20, mob.getBbWidth() * 0.4, mob.getBbHeight() * 0.3, mob.getBbWidth() * 0.4, 0.02);
        server.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 8, 0.3, 0.4, 0.3, 0.03);
        mob.playSound(SoundEvents.SOUL_ESCAPE.value(), 1.5F, 0.7F);
        mob.discard();
    }

    // --- Necromancy ---
    /** Raises 4 to 8 around the necromancer: first the recent dead nearby, then random kinds; returns how many rose. */
    static int raise(RocketTyrantEntity rocket, ServerLevel server, LivingEntity target) {
        int count = Math.round(rocket.skill("raised_count")) + rocket.getRandom().nextInt(5), raised = 0;
        long now = server.getGameTime();
        List<EntityType<?>> kinds = new ArrayList<>();
        Deque<Corpse> corpses = CORPSES.getOrDefault(server, new ArrayDeque<>());
        corpses.removeIf(corpse -> now - corpse.time() > MEMORY);
        Set<EntityType<?>> seen = new HashSet<>();
        for (var it = corpses.descendingIterator(); it.hasNext() && kinds.size() < count; ) {   // the most recent first, one of each kind
            Corpse corpse = it.next();
            if (corpse.pos().distanceTo(rocket.position()) > RANGE || !seen.add(corpse.type())) continue;
            kinds.add(corpse.type()); it.remove();
        }
        List<EntityType<?>> pool = new ArrayList<>(POOL);
        Collections.shuffle(pool, new java.util.Random(rocket.getRandom().nextLong()));
        for (EntityType<?> type : pool) { if (kinds.size() >= count) break; if (seen.add(type)) kinds.add(type); }
        for (int i = 0; i < kinds.size(); i++) {
            if (!(kinds.get(i).create(server) instanceof Mob mob) || !raisable(mob)) continue;
            double angle = i * Math.PI * 2 / kinds.size() + rocket.getRandom().nextDouble() * 0.4, radius = 2.5 + rocket.getRandom().nextDouble() * 2.5;
            Vec3 around = rocket.position().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            Vec3 spot = BossMovement.beside(server, mob, around);
            mob.moveTo(spot.x, spot.y, spot.z, rocket.getRandom().nextFloat() * 360, 0);
            mob.finalizeSpawn(server, server.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED,
                    mob instanceof net.minecraft.world.entity.monster.Zombie ? new net.minecraft.world.entity.monster.Zombie.ZombieGroupData(false, false) : null);
            List.copyOf(mob.getPassengers()).forEach(Entity::discard);   // no riders: only what he called
            bind(mob, rocket, target); rise(mob, server);
            server.addFreshEntity(mob);
            raised++;
        }
        rocket.playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 3, 0.6F);
        rocket.playSound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.5F);
        return raised;
    }
    /** Half their health, 50% more damage, 20% slower, his mark, his prey, and a way to fight even for those born grazing. */
    static void bind(Mob mob, RocketTyrantEntity rocket, LivingEntity target) {
        mob.getPersistentData().putUUID(DryoskelRules.MASTER, rocket.getUUID());
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.addPermanentModifier(new AttributeModifier(HEALTH, rocket.skill("raised_health_percent") / 100 - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        var damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.addPermanentModifier(new AttributeModifier(DAMAGE, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addPermanentModifier(new AttributeModifier(SPEED, -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setHealth(mob.getMaxHealth());
        mob.setPersistenceRequired();
        mob.forceAddEffect(new MobEffectInstance(BossUpdate.NECROMANCY, MobEffectInstance.INFINITE_DURATION, 0, false, false), rocket);
        if (mob instanceof PathfinderMob walker && !(mob instanceof Enemy)) walker.goalSelector.addGoal(0, new StrikeGoal(walker));
        if (target != null) mob.setTarget(target);
    }

    /**
     * A risen animal's attack: it walks at its prey and strikes it (with its own attack if it has one, else a blow
     * as strong as its size), 50% harder, like everything he raises.
     */
    static class StrikeGoal extends Goal {
        private final PathfinderMob mob;
        private int cooldown, repath;
        StrikeGoal(PathfinderMob mob) { this.mob = mob; setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { LivingEntity prey = mob.getTarget(); return prey != null && prey.isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { mob.getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity prey = mob.getTarget();
            if (prey == null) return;
            mob.getLookControl().setLookAt(prey, 30, 30);
            if (--repath <= 0) { repath = 10; mob.getNavigation().moveTo(prey, 1.2); }
            if (cooldown > 0) cooldown--;
            double reach = mob.getBbWidth() / 2 + prey.getBbWidth() / 2 + 1.2;
            if (cooldown == 0 && mob.distanceToSqr(prey) <= reach * reach && mob.hasLineOfSight(prey)) {
                cooldown = 20;
                mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                var attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
                float damage = attack != null ? (float) attack.getValue() : (2 + mob.getBbWidth() * 2) * 1.5F;
                prey.hurt(mob.damageSources().mobAttack(mob), damage);
            }
        }
    }
}
