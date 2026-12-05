package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Rules shared by every boss, ranked in a hierarchy (weakest to strongest): Pentagon Demons, Primordial Demons,
 * Elders, Anomalies, Elemental Guardians and Sentinel Defenders.
 * <ul>
 *   <li><b>Percentage damage:</b> every hit a boss lands (melee, skills and their projectiles) also deals a share of
 *   the victim's maximum health, added before armour so armour, enchantments and resistance still reduce it.</li>
 *   <li><b>Damage cap (anti one-shot):</b> a boss never takes more than a share of its own maximum health from a
 *   single hit after armour, whatever weapon or attacker. Kill commands still work.</li>
 *   <li><b>Hierarchy:</b> a boss gets no percentage bonus against a boss above its tier, and the cap does not shield a
 *   boss from a boss above its own tier. So demons cannot shred Elders and up, while Elders and up can one-shot demons.</li>
 * </ul>
 */
public final class UniversalRules {
    private UniversalRules() { }

    /** 0 for the Pentagon Demons up to 5 for the Sentinel Defenders; -1 for anything that is not a boss. */
    public static int tier(Entity entity) {
        BossCategory category = BossCategory.of(entity);
        return category == null ? -1 : switch (category) {
            case PENTAGON_DEMONS -> 0; case PRIMORDIAL_DEMONS -> 1; case ELDERS -> 2;
            case ANOMALIES -> 3; case ELEMENTAL_GUARDIANS -> 4; case SENTINEL_DEFENDERS -> 5;
        };
    }
    /**
     * On the GameTest server the rules stay off unless a test turns them on, so the older tests keep measuring each
     * skill's own base damage; UniversalRulesGameTests switch them on for their own batches.
     */
    public static boolean inTests;
    static boolean enabled(LivingEntity victim) {
        if (!(Config.SPEC.isLoaded() ? Config.UNIVERSAL_RULES.get() : Config.UNIVERSAL_RULES.getDefault())) return false;
        return inTests || !(victim.level().getServer() instanceof net.minecraft.gametest.framework.GameTestServer);
    }
    /** Percentage of the victim's maximum health a boss of this tier adds to each hit. */
    public static float percent(int tier) { return tier < 0 ? 0 : Config.number(Config.PERCENT_DAMAGE[tier]); }
    /** Most a boss can lose to one hit (after armour). */
    public static float cap(LivingEntity boss) { return boss.getMaxHealth() * Config.number(Config.DAMAGE_CAP) / 100F; }

    /** The extra damage a hit from this attacker gets against this victim: none against a boss above the attacker's tier. */
    public static float bonus(Entity attacker, LivingEntity victim) {
        int attackerTier = tier(attacker), victimTier = tier(victim);
        if (attackerTier < 0 || attacker == victim || victimTier > attackerTier) return 0;
        return victim.getMaxHealth() * percent(attackerTier) / 100F;
    }
    /** Whether the cap protects this boss from this source: not against kill commands, nor against a boss of a higher tier. */
    public static boolean capped(LivingEntity victim, DamageSource source) {
        int victimTier = tier(victim);
        if (victimTier < 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return tier(source.getEntity()) <= victimTier;
    }

    /** Runs late (LOW) so bosses that set their skill damage on this event are already accounted for. */
    public static void percentDamage(LivingIncomingDamageEvent event) {
        if (!enabled(event.getEntity()) || event.getAmount() <= 0 || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Entity attacker = event.getSource().getEntity();
        if (attacker == null) return;
        float bonus = bonus(attacker, event.getEntity());
        if (bonus > 0) event.setAmount(event.getAmount() + bonus);
    }

    /** Runs last (LOWEST), on the damage left after armour and every other reduction. */
    public static void damageCap(LivingDamageEvent.Pre event) {
        if (!enabled(event.getEntity()) || !capped(event.getEntity(), event.getSource())) return;
        float cap = cap(event.getEntity());
        if (event.getNewDamage() > cap) event.setNewDamage(cap);
    }
}
