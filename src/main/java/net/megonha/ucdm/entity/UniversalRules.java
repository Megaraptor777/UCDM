package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Rules shared by every boss, ranked in a hierarchy (weakest to strongest): Common Bosses, Pentagon Demons, Primordial
 * Demons, Elders, Anomalies, Elemental Guardians and Sentinel Defenders.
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

    /** 0 for the Common Bosses up to 6 for the Sentinel Defenders; -1 for anything that is not a boss. */
    public static int tier(Entity entity) {
        BossCategory category = BossCategory.of(entity);
        return category == null ? -1 : switch (category) {
            case COMMON_BOSSES -> 0; case PENTAGON_DEMONS -> 1; case PRIMORDIAL_DEMONS -> 2; case ELDERS -> 3;
            case ANOMALIES -> 4; case ELEMENTAL_GUARDIANS -> 5; case SENTINEL_DEFENDERS -> 6;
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
    /**
     * Whether the cap protects this boss from this source: not against kill commands, nor against a boss of a higher
     * tier, nor against a player striking with a UCDM weapon or tool (or anything else under Cosmic Transcendence).
     */
    public static boolean capped(LivingEntity victim, DamageSource source) {
        int victimTier = tier(victim);
        if (victimTier < 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(MonochromaticEntity.RICOCHET)) return false;
        if (source.getEntity() instanceof Player player && (player.hasEffect(net.megonha.ucdm.UCDM.COSMIC_TRANSCENDENCE) || modWeapon(player, source))) return false;
        return tier(source.getEntity()) <= victimTier;
    }

    /** The hit came from this mod: a UCDM weapon or tool in hand, or a projectile the mod made. */
    public static boolean modWeapon(Player player, DamageSource source) {
        ItemStack weapon = source.getWeaponItem();
        if ((weapon == null || weapon.isEmpty()) && source.getDirectEntity() == player) weapon = player.getMainHandItem();
        if (weapon != null && !weapon.isEmpty() && weaponOrTool(weapon)
                && BuiltInRegistries.ITEM.getKey(weapon.getItem()).getNamespace().equals(net.megonha.ucdm.UCDM.MODID)) return true;
        Entity direct = source.getDirectEntity();
        return direct != null && direct != player && BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()).getNamespace().equals(net.megonha.ucdm.UCDM.MODID);
    }
    /** Swords, axes, pickaxes, bows, tridents and anything else that adds attack damage; not books, scales or blocks. */
    public static boolean weaponOrTool(ItemStack stack) {
        var item = stack.getItem();
        if (item instanceof net.minecraft.world.item.TieredItem || item instanceof net.minecraft.world.item.ProjectileWeaponItem
                || item instanceof net.minecraft.world.item.TridentItem || item instanceof net.minecraft.world.item.MaceItem
                || item instanceof net.minecraft.world.item.ShearsItem) return true;
        for (var entry : stack.getAttributeModifiers().modifiers())
            if (entry.attribute().value() == net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE.value()) return true;
        return false;
    }

    /** Runs late (LOW) so bosses that set their skill damage on this event are already accounted for. */
    public static void percentDamage(LivingIncomingDamageEvent event) {
        if (!enabled(event.getEntity()) || event.getAmount() <= 0 || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Entity attacker = event.getSource().getEntity();
        if (attacker == null) return;
        float bonus = bonus(attacker, event.getEntity());
        if (bonus > 0) event.setAmount(event.getAmount() + bonus);
    }

    /** More than any health there is, and far from where the sums of armour overflow. */
    private static final float GREATEST = 1e30F;
    private static boolean ours(LivingEntity entity) { return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals(net.megonha.ucdm.UCDM.MODID); }
    /**
     * Runs last (LOWEST): no creature of the mod takes an infinite blow. Armour takes infinity from infinity, which is not a number, and
     * leaves its health so: neither alive nor dying, it would stand there for ever and not even /kill could end it.
     */
    public static void finiteDamage(LivingIncomingDamageEvent event) {
        if (!ours(event.getEntity())) return;
        if (Float.isNaN(event.getAmount())) event.setAmount(0); else if (event.getAmount() > GREATEST) event.setAmount(GREATEST);
    }
    /** Those already left so, in worlds from before that, die as they should have. */
    public static void endTheBroken(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || entity.level().isClientSide || !Float.isNaN(entity.getHealth()) || !ours(entity)) return;
        entity.setHealth(0); entity.die(entity.damageSources().genericKill());
    }

    /** Runs last (LOWEST), on the damage left after armour and every other reduction. */
    public static void damageCap(LivingDamageEvent.Pre event) {
        if (!enabled(event.getEntity()) || !capped(event.getEntity(), event.getSource())) return;
        float cap = cap(event.getEntity());
        if (event.getNewDamage() > cap) event.setNewDamage(cap);
    }
}
