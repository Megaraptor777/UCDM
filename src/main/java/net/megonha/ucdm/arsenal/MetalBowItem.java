package net.megonha.ucdm.arsenal;

import java.util.List;
import java.util.function.Supplier;
import net.megonha.ucdm.material.Materials;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Arsenal Update: a bow made of one of the mod's metals. A fully drawn shot hits for about 70% of the sword of the same
 * metal (titanium 21, tungsten 28, californium 35, ultracarbon 42, niobium 56), scaled the vanilla way for weaker draws
 * and other arrows, and each metal adds one effect: titanium shoots faster and straighter, tungsten throws its target
 * back and stuns it, californium leaves a radioactive cloud, ultracarbon pierces three creatures and niobium, held
 * drawn for one more second, overcharges the arrow into an electric discharge.
 */
public class MetalBowItem extends BowItem {
    public enum Kind {
        TITANIUM(21, 1.15F, 1.35F, 1500, 22, Rarity.UNCOMMON, () -> Materials.TITANIUM_INGOT.get()),
        TUNGSTEN(28, 1.0F, 1.0F, 2000, 25, Rarity.UNCOMMON, () -> Materials.TUNGSTEN_INGOT.get()),
        CALIFORNIUM(35, 1.0F, 1.0F, 2600, 28, Rarity.RARE, () -> Materials.CALIFORNIUM_INGOT.get()),
        ULTRACARBON(42, 1.25F, 1.0F, 3200, 30, Rarity.EPIC, () -> Materials.ULTRACARBON_INGOT.get()),
        NIOBIUM(56, 1.0F, 1.0F, 4000, 32, Rarity.EPIC, () -> Materials.NIOBIUM_INGOT.get());

        /** Damage of a fully drawn arrow; how much faster than a vanilla bow it draws; how much faster its arrows fly. */
        public final float damage, drawSpeed, velocity;
        public final int uses, enchantment;
        public final Rarity rarity;
        final Supplier<Item> repair;
        Kind(float damage, float drawSpeed, float velocity, int uses, int enchantment, Rarity rarity, Supplier<Item> repair) {
            this.damage = damage; this.drawSpeed = drawSpeed; this.velocity = velocity; this.uses = uses;
            this.enchantment = enchantment; this.rarity = rarity; this.repair = repair;
        }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Persistent tags on the arrows it shoots, read by {@link Arsenal}'s events. */
    public static final String BOW = "UcdmBow", OVERCHARGED = "UcdmOvercharged";
    /** Ticks a niobium bow must be held drawn (20 to draw it, 20 more) before it overcharges; its cooldown afterwards. */
    public static final int OVERCHARGE_TICKS = 40, OVERCHARGE_COOLDOWN = 40, OVERCHARGE_DURABILITY = 5;
    /** Set while the bow being released shoots an overcharged arrow (server thread only). */
    private static boolean overchargeNext;

    public final Kind kind;
    public MetalBowItem(Kind kind) {
        super(new Item.Properties().durability(kind.uses).rarity(kind.rarity));
        this.kind = kind;
    }

    /** How far the bow has been drawn, in vanilla ticks (a vanilla bow is fully drawn at 20). */
    public float drawn(ItemStack stack, LivingEntity entity, int timeLeft) { return (getUseDuration(stack, entity) - timeLeft) * kind.drawSpeed; }
    public boolean overcharged(ItemStack stack, LivingEntity entity, int timeLeft) { return kind == Kind.NIOBIUM && drawn(stack, entity, timeLeft) >= OVERCHARGE_TICKS; }

    @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        int drawn = Math.round(drawn(stack, entity, timeLeft));
        boolean overcharge = overcharged(stack, entity, timeLeft) && !level.isClientSide
                && entity instanceof Player shooter && !shooter.getProjectile(stack).isEmpty();
        overchargeNext = overcharge;
        try {
            super.releaseUsing(stack, level, entity, getUseDuration(stack, entity) - drawn);
        } finally {
            overchargeNext = false;
        }
        if (overcharge && entity instanceof Player player) {
            player.getCooldowns().addCooldown(this, OVERCHARGE_COOLDOWN);
            if (!player.hasInfiniteMaterials()) stack.hurtAndBreak(OVERCHARGE_DURABILITY - 1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.5F, 1.8F);
        }
    }

    @Override public AbstractArrow customArrow(AbstractArrow arrow, ItemStack projectileStack, ItemStack weaponStack) {
        arrow = super.customArrow(arrow, projectileStack, weaponStack);
        // A fully drawn vanilla shot flies at 3 blocks per tick and hits for speed x base damage.
        arrow.setBaseDamage(arrow.getBaseDamage() * kind.damage / (2.0 * 3.0 * kind.velocity));
        arrow.getPersistentData().putString(BOW, kind.id());
        if (kind == Kind.ULTRACARBON) arrow.setPierceLevel((byte) Math.max(arrow.getPierceLevel(), 3));
        if (overchargeNext) arrow.getPersistentData().putBoolean(OVERCHARGED, true);
        return arrow;
    }

    @Override protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float velocity, float inaccuracy, float angle, @Nullable LivingEntity target) {
        super.shootProjectile(shooter, projectile, index, velocity * kind.velocity, kind == Kind.TITANIUM ? 0 : inaccuracy, angle, target);
    }

    @Override public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (kind != Kind.NIOBIUM) return;
        float drawn = drawn(stack, entity, remaining);
        if (drawn >= OVERCHARGE_TICKS && drawn - kind.drawSpeed < OVERCHARGE_TICKS && !level.isClientSide)
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 2.0F);
        if (drawn >= OVERCHARGE_TICKS && level.isClientSide && entity.getRandom().nextInt(2) == 0) {
            var look = entity.getLookAngle();
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, entity.getX() + look.x * 0.8 + (entity.getRandom().nextDouble() - 0.5) * 0.6,
                    entity.getEyeY() - 0.2 + look.y * 0.8 + (entity.getRandom().nextDouble() - 0.5) * 0.6,
                    entity.getZ() + look.z * 0.8 + (entity.getRandom().nextDouble() - 0.5) * 0.6, 0, 0.02, 0);
        }
    }

    @Override public boolean isValidRepairItem(ItemStack stack, ItemStack repair) { return repair.is(kind.repair.get()); }
    @Override public int getEnchantmentValue() { return kind.enchantment; }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.metal_bow.damage", (int) kind.damage).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.ucdm." + kind.id() + "_bow.tooltip").withStyle(ChatFormatting.DARK_AQUA));
    }
}
