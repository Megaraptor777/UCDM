package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.joml.Vector3f;

/**
 * What the bosses with a planned fight (Rocket Tyrant, Kakareko, Penasyd and Scathrax) share to be a match for a well armoured player:
 * they walk into their blows and commit to them only at the last moment, warn for less time, hurry when they are about to fall, strike
 * whoever stops to eat in front of them, and part of what they do goes through any armour.
 */
public final class Onslaught {
    private Onslaught() { }
    /** What took a second of warning takes 0.7; and how much faster the blows of one about to fall are (a fifth less time). */
    static final float QUICK = 1 / 0.7F, HURRY = 1.25F;
    /** Below this much of its health a boss is about to fall. */
    private static final float LAST_STAND = 0.3F;
    /** Ticks between two moves; the last ones of a blow, when it no longer turns; between two punishments for eating, and of warning before one. */
    static final int BREATH = 5, COMMITTED = 3, SNATCH_EVERY = 100, ALARM_TICKS = 10;
    /** Blocks per tick while it strikes (its own eight a second), and while it leaps at whoever eats. */
    static final double STRIDE = 0.4, SNATCH = 0.62;
    private static final DustParticleOptions ALARM = new DustParticleOptions(new Vector3f(1, 0.12F, 0.06F), 1.6F);

    static boolean pressed(LivingEntity boss) { return boss.getHealth() <= boss.getMaxHealth() * LAST_STAND; }
    /** How long it rests. */
    static int rest(float seconds, boolean pressed) { return Math.max(1, Math.round(seconds * 20 * (pressed ? 2 / 3F : 1))); }

    // --- Blows on the move ---
    /** How far it still turns after its prey with that many ticks to go: freely, then hardly at all, and at the end not one degree. */
    static float turn(int left, boolean heavy) { return left >= (heavy ? 10 : 6) ? 18 : left > COMMITTED ? 3 : 0; }
    /** One step straight ahead, up to arm's length of its prey and never off a ledge. */
    static Vec3 advance(Mob boss, LivingEntity target, double arms, double speed) {
        Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot); double gap = target.position().subtract(boss.position()).dot(ahead) - arms;
        if (gap <= 0 || !boss.onGround()) return Vec3.ZERO;
        BlockPos under = BlockPos.containing(boss.position().add(ahead.scale(boss.getBbWidth() / 2 + speed)));
        for (int down = -2; down <= 4; down++) if (!boss.level().getBlockState(under.below(down)).getCollisionShape(boss.level(), under.below(down)).isEmpty()) return ahead.scale(Math.min(speed, gap));
        return Vec3.ZERO;
    }
    /** Whether they stand before it, no further than that and no further aside than {@code half}: who steps aside or slips behind it is safe. */
    static boolean before(LivingEntity boss, LivingEntity victim, double reach, double half) {
        Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot), to = victim.position().subtract(boss.position()); double w = victim.getBbWidth() / 2, along = to.dot(ahead);
        return along >= -0.4 && along <= reach + w && Math.abs(to.x * ahead.z - to.z * ahead.x) <= half + w;
    }

    // --- Eating has its time ---
    /** Whether its prey is eating or drinking within its reach, in plain sight. */
    static boolean feeds(Mob boss, LivingEntity target, float range) {
        if (!(target instanceof Player player) || !player.isUsingItem() || !BossTargeting.validVictim(boss, player)) return false;
        UseAnim use = player.getUseItem().getUseAnimation();
        if (use != UseAnim.EAT && use != UseAnim.DRINK || boss.distanceTo(player) > range || Math.abs(player.getY() - boss.getY()) > 4) return false;
        return boss.level().clip(new ClipContext(boss.position().add(0, 1.4, 0), player.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getType() == HitResult.Type.MISS;
    }
    /** A red spark over its head: half a second later it is upon them. */
    static void alarm(ServerLevel server, Mob boss) {
        server.sendParticles(ALARM, boss.getX(), boss.getY() + boss.getBbHeight() + 0.5, boss.getZ(), 14, 0.35, 0.3, 0.35, 0);
    }

    // --- Through any armour ---
    /** Part of the damage of these bosses, their copies and their spells takes no notice of armour nor of enchantments. Shields, potions and golden hearts work as ever. */
    public static void pierce(LivingDamageEvent.Pre event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity boss)) return;
        var settings = Config.settings(boss); if (settings == null || !settings.skills.containsKey("armor_pierce")) return;
        float share = Mth.clamp(settings.skill("armor_pierce") / 100, 0, 1);
        var hurt = event.getContainer(); LivingEntity victim = event.getEntity();
        float armour = hurt.getReduction(DamageContainer.Reduction.ARMOR), spells = hurt.getReduction(DamageContainer.Reduction.ENCHANTMENTS), potions = hurt.getReduction(DamageContainer.Reduction.MOB_EFFECTS), left = event.getNewDamage();
        float past = left + spells + potions, whole = past + armour;   // what got past the armour, and what came
        if (share <= 0 || armour + spells <= 0 || past <= 0 || !Float.isFinite(whole)) return;
        float rest = whole * (1 - share); if (armour > 0) rest = CombatRules.getDamageAfterAbsorb(victim, rest, event.getSource(), victim.getArmorValue(), (float) victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        event.setNewDamage(whole * share * (1 - potions / past) + rest * left / past);
    }
    /** The tick at which a skill gets so far, when it goes QUICK until one point of it. */
    static int soon(int tick, int quick) { return Math.round(tick - Math.min(tick, quick) * (1 - 1 / QUICK)); }
}
