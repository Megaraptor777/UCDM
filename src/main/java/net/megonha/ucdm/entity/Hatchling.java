package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.structure.MonsterEgg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * A monster just out of its {@link MonsterEgg}: the very same monster, only small and weak, so that it is still a monster
 * to every other mob (those that hunt animals leave it alone) and cannot be bred. It grows little by little, and in fifteen
 * minutes it is an adult like any other. Its age is kept with it; the time it spends unloaded does not count.
 */
public final class Hatchling {
    private Hatchling() { }
    /** How long it takes to grow up, and how often it grows a little, in ticks. */
    public static final int GROWTH = 15 * 60 * 20, STEP = 100;
    /** Of an adult's size, and of its health and of the damage of everything it does, when it hatches. */
    public static final double SIZE = 0.28, STRENGTH = 0.2;
    static final String AGE = "UcdmHatchlingAge";
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "hatchling");

    public static Mob hatch(ServerLevel level, EntityType<? extends Mob> type, BlockPos pos) {
        Mob mob = type.create(level);
        if (mob == null) return null;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.BREEDING, null);
        mob.setPersistenceRequired();
        if (mob instanceof ArvorisEntity arvoris) arvoris.setAge(-GROWTH); else setAge(mob, 0);   // that one has young of its own, and they can be tamed
        mob.setHealth(mob.getMaxHealth());
        level.addFreshEntity(mob);
        return mob;
    }
    public static boolean is(Entity entity) { return entity instanceof Mob mob && hatches(mob) && mob.getPersistentData().contains(AGE); }
    /** Only the few kinds that come out of eggs are looked at, tick after tick. */
    private static boolean hatches(Mob mob) { return MonsterEgg.EGGS.containsKey(EntityType.getKey(mob.getType()).getPath()) && EntityType.getKey(mob.getType()).getNamespace().equals(UCDM.MODID); }
    /** From 0 (just hatched) to 1 (adult). */
    public static double grown(Entity entity) { return is(entity) ? Mth.clamp(entity.getPersistentData().getInt(AGE) / (double) GROWTH, 0, 1) : 1; }

    /** Sets how many ticks old it is, and its size and health with it; from {@link #GROWTH} on it is an adult. */
    public static void setAge(Mob mob, int age) {
        double fraction = mob.getHealth() / mob.getMaxHealth();
        if (age >= GROWTH) mob.getPersistentData().remove(AGE); else mob.getPersistentData().putInt(AGE, age);
        double grown = Math.min(1, age / (double) GROWTH);
        modify(mob, Attributes.SCALE, Mth.lerp(grown, SIZE, 1));
        modify(mob, Attributes.MAX_HEALTH, Mth.lerp(grown, STRENGTH, 1));
        mob.setHealth((float) (fraction * mob.getMaxHealth()));
        mob.refreshDimensions();
    }
    private static void modify(Mob mob, Holder<Attribute> attribute, double factor) {
        var instance = mob.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(MODIFIER);
        if (factor < 1) instance.addPermanentModifier(new AttributeModifier(MODIFIER, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide || !mob.isAlive() || !is(mob)) return;
        int age = mob.getPersistentData().getInt(AGE) + 1;
        if (age % STEP == 0 || age >= GROWTH) setAge(mob, age); else mob.getPersistentData().putInt(AGE, age);
    }
    /** Its bite, its breath and whatever it throws are all as weak as it is small. */
    public static void damage(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker != null && is(attacker)) event.setAmount((float) (event.getAmount() * Mth.lerp(grown(attacker), STRENGTH, 1)));
    }
    /** A hatchling has nothing to drop yet. */
    public static void drops(LivingDropsEvent event) { if (is(event.getEntity())) event.setCanceled(true); }
    public static void experience(LivingExperienceDropEvent event) { if (is(event.getEntity())) event.setCanceled(true); }
}
