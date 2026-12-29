package net.megonha.ucdm.arsenal;

import java.util.List;
import java.util.function.Supplier;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.joml.Vector3f;

/**
 * Arsenal Update: the weapons made from the drops of the common monsters. Each one is a sword in its handling (and
 * in its enchantments), with its own damage and speed and one ability tied to the creature it came from.
 */
public final class DropWeapons {
    private DropWeapons() { }

    /** A tier with no mining bonus and no attack bonus: the damage of each weapon is set on the weapon itself. */
    static Tier tier(int uses, int enchantment, Supplier<Item> repair) {
        return new Tier() {
            @Override public int getUses() { return uses; }
            @Override public float getSpeed() { return 8; }
            @Override public float getAttackDamageBonus() { return 0; }
            @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_IRON_TOOL; }
            @Override public int getEnchantmentValue() { return enchantment; }
            @Override public Ingredient getRepairIngredient() { return Ingredient.of(repair.get()); }
        };
    }
    /** {@code damage} in total (hand included) and {@code perSecond} attacks per second. */
    static Item.Properties properties(Tier tier, float damage, float perSecond, Rarity rarity) {
        return new Item.Properties().rarity(rarity).attributes(SwordItem.createAttributes(tier, damage - 1, perSecond - 4));
    }

    /** A drop weapon: a sword with a tooltip describing its ability. */
    public static class DropWeapon extends SwordItem {
        public final float damage, perSecond;
        public DropWeapon(Tier tier, float damage, float perSecond, Rarity rarity) { this(tier, damage, perSecond, properties(tier, damage, perSecond, rarity)); }
        protected DropWeapon(Tier tier, float damage, float perSecond, Item.Properties properties) {
            super(tier, properties);
            this.damage = damage; this.perSecond = perSecond;
        }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    /** Sabre do Sauronyx: every hit poisons with thermojurassic venom (5 seconds, refreshed). */
    public static class SauronyxSaber extends DropWeapon {
        public static final int VENOM_TICKS = 100;
        private static final DustParticleOptions VENOM = new DustParticleOptions(new Vector3f(0.88F, 0.39F, 0.12F), 1.0F);
        public SauronyxSaber(Tier tier) { super(tier, 26, 1.6F, Rarity.RARE); }
        @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            target.addEffect(new MobEffectInstance(MonsterUpdate8.THERMOJURASSIC_VENOM, VENOM_TICKS, 0), attacker);
            if (target.level() instanceof ServerLevel server) {
                server.sendParticles(VENOM, target.getX(), target.getY(0.6), target.getZ(), 8, 0.25, 0.3, 0.25, 0);
                server.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BEE_STING, SoundSource.PLAYERS, 0.7F, 0.7F);
            }
            return super.hurtEnemy(stack, target, attacker);
        }
    }

    /**
     * Sabre do Arkarnis: 30% more damage at night or in the dark ({@link Arsenal#arkarnisInTheDark}) and its critical
     * hits blind for an instant ({@link Arsenal#arkarnisCritical}).
     */
    public static class ArkarnisSaber extends DropWeapon {
        public static final float DARK_BONUS = 1.3F;
        public static final int BLIND_TICKS = 30;
        public ArkarnisSaber(Tier tier) { super(tier, 20, 1.6F, Rarity.RARE); }
        /** Night (where the world has a day) or a dark spot: block and sky light of 7 or less where the target stands. */
        public static boolean dark(LivingEntity target) {
            Level level = target.level();
            return !level.dimensionType().hasFixedTime() && level.isNight() || level.getMaxLocalRawBrightness(target.blockPosition()) <= 7;
        }
        @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            if (dark(target) && target.level() instanceof ServerLevel server)
                server.sendParticles(ParticleTypes.SQUID_INK, target.getX(), target.getY(0.5), target.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
            return super.hurtEnemy(stack, target, attacker);
        }
    }
}
