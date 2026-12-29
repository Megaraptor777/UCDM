package net.megonha.ucdm.entity;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Primordial resistance. The game never lets armour take more than 80% off a blow, so that above some point every metal is the same: this
 * cuts what is left of a blow made of primordial energy, after armour, enchantments and potions. From titanium on, each metal guards a
 * little against every {@link Release} and more against some, and never loses what the one before it had.
 */
public final class PrimordialEnergy {
    private PrimordialEnergy() { }
    /** Nobody is ever immune. */
    public static final float MOST = 85;

    /** What a full set resists, in percent: against every release, and how much more against those. Each piece gives a quarter. */
    public record Guard(float every, float more, Set<Release> against) {
        static Guard of(float every, float more, Release... against) { return new Guard(every, more, EnumSet.copyOf(List.of(against))); }
        public float percent(Release release) { return every + (against.contains(release) ? more : 0); }
    }
    /** By the name of the armour's material. */
    private static final Map<String, Guard> GUARDS = Map.of(
            "titanium", Guard.of(10, 15, Release.WATER),
            "tungsten", Guard.of(20, 15, Release.WATER, Release.FIRE),
            "californium", Guard.of(30, 15, Release.WATER, Release.FIRE, Release.LIGHT),
            "ultracarbon", Guard.of(40, 15, Release.WATER, Release.FIRE, Release.LIGHT, Release.EARTH),
            "niobium", Guard.of(50, 15, Release.WATER, Release.FIRE, Release.LIGHT, Release.EARTH, Release.THUNDER));

    @Nullable public static Guard guard(ItemStack stack) {
        if (!(stack.getItem() instanceof ArmorItem armor)) return null;
        var key = armor.getMaterial().unwrapKey().orElse(null);
        return key == null || !UCDM.MODID.equals(key.location().getNamespace()) ? null : GUARDS.get(key.location().getPath());
    }
    /** How much of that release what it wears keeps off, in percent. */
    public static float resistance(LivingEntity wearer, Release release) {
        float percent = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            Guard guard = guard(wearer.getItemBySlot(slot)); if (guard != null) percent += guard.percent(release) / 4;
        }
        return Math.min(MOST, percent);
    }

    // --- What a blow is made of ---
    /** Said by who strikes, for the length of one blow; and the entity whose turn it is, for the spells that strike in their caster's name. Server only. */
    @Nullable private static Release said;
    @Nullable private static Entity turn;
    /** A blow of that release, whatever its source looks like. */
    public static boolean as(Release release, BooleanSupplier blow) {
        Release before = said; said = release;
        try { return blow.getAsBoolean(); } finally { said = before; }
    }
    /** Everything struck meanwhile is of that release: for skills that go on after their caster is done casting. */
    public static void during(Release release, Runnable blows) { as(release, () -> { blows.run(); return true; }); }
    public static boolean hurt(LivingEntity victim, DamageSource source, float amount, Release release) { return as(release, () -> victim.hurt(source, amount)); }
    /** The release that blow is made of, or null if it is only strength, teeth or steel. */
    @Nullable public static Release of(DamageSource source) { return said != null ? said : Releases.of(source, turn); }

    public static void begins(EntityTickEvent.Pre event) { if (!event.getEntity().level().isClientSide) turn = event.getEntity(); }
    public static void ends(EntityTickEvent.Post event) { if (!event.getEntity().level().isClientSide) turn = null; }

    // --- The guard ---
    private static final Map<LivingEntity, Integer> SHOWN = new WeakHashMap<>();
    /** On what armour, enchantments and potions left. */
    public static void resist(LivingDamageEvent.Pre event) {
        if (event.getNewDamage() <= 0) return;
        LivingEntity victim = event.getEntity(); Release release = of(event.getSource());
        if (release == null) return;
        float percent = resistance(victim, release); if (percent <= 0) return;
        event.setNewDamage(event.getNewDamage() * (1 - percent / 100));
        if (victim.level() instanceof ServerLevel server) show(server, victim, release, percent);
    }
    /** The energy breaks on the armour in sparks of its own colour: the more it keeps off, the more of them. */
    private static void show(ServerLevel server, LivingEntity victim, Release release, float percent) {
        Integer last = SHOWN.get(victim); if (last != null && victim.tickCount - last >= 0 && victim.tickCount - last < 8) return;
        SHOWN.put(victim, victim.tickCount);
        server.sendParticles(new DustParticleOptions(Vec3.fromRGB24(release.color).toVector3f(), 0.9F), victim.getX(), victim.getY(0.55), victim.getZ(), 4 + Math.round(percent / 5), victim.getBbWidth() * 0.45, victim.getBbHeight() * 0.28, victim.getBbWidth() * 0.45, 0);
        victim.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 0.7F, 0.8F + percent / 200);
    }

    // --- On the item ---
    private static String number(float percent) { return percent == Math.rint(percent) ? Integer.toString((int) percent) : java.math.BigDecimal.valueOf(percent).stripTrailingZeros().toPlainString(); }
    public static void tooltip(ItemTooltipEvent event) {
        Guard guard = guard(event.getItemStack()); if (guard == null) return;
        MutableComponent names = Component.empty(); boolean first = true;
        for (Release release : guard.against) { if (!first) names.append(Component.literal(", ").withStyle(ChatFormatting.GRAY)); names.append(release.title()); first = false; }
        List<Component> lines = event.getToolTip();
        lines.add(Component.translatable("tooltip.ucdm.primordial", number(guard.every / 4)).withStyle(ChatFormatting.BLUE));
        lines.add(Component.translatable("tooltip.ucdm.primordial.more", number(guard.more / 4), names).withStyle(ChatFormatting.BLUE));
        lines.add(Component.translatable("tooltip.ucdm.primordial.set", number(guard.every), number(guard.every + guard.more)).withStyle(ChatFormatting.GRAY));
    }
}
