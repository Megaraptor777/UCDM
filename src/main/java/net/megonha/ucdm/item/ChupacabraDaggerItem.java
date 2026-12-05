package net.megonha.ucdm.item;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import org.joml.Vector3f;

/** A dagger carved from a Chupacabra fang: 5 attack damage, attack speed 2, 100 uses, and it drinks half of every hit. */
public class ChupacabraDaggerItem extends SwordItem {
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6F, 0.02F, 0.04F), 0.9F);
    public static final Tier FANG = new Tier() {
        @Override public int getUses() { return 100; }
        @Override public float getSpeed() { return 4; }
        @Override public float getAttackDamageBonus() { return 0; }
        @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_STONE_TOOL; }
        @Override public int getEnchantmentValue() { return 15; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(UCDM.CHUPACABRA_FANG.get()); }
    };

    /** 1 (hand) + 4 = 5 damage; 4 - 2 = 2 attacks per second. */
    public ChupacabraDaggerItem() { super(FANG, new Item.Properties().attributes(SwordItem.createAttributes(FANG, 4, -2.0F))); }

    public static void drink(LivingEntity attacker, LivingEntity victim, float damage) {
        attacker.heal(damage * 0.5F);
        if (attacker.level() instanceof ServerLevel server)
            server.sendParticles(BLOOD, victim.getX(), victim.getY(0.6), victim.getZ(), 6, 0.2, 0.2, 0.2, 0);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.chupacabra_dagger.tooltip").withStyle(ChatFormatting.DARK_RED));
    }
}
