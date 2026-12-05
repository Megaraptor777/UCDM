package net.megonha.ucdm.item;

import net.megonha.ucdm.UCDM;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/** An axe made of pancakes: hits for 11 at 0.9 attacks per second, but only lasts 120 uses. Repaired with pancakes. */
public class PancakeAxeItem extends AxeItem {
    public static final Tier PANCAKE = new Tier() {
        @Override public int getUses() { return 120; }
        @Override public float getSpeed() { return 4; }
        @Override public float getAttackDamageBonus() { return 0; }
        @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_WOODEN_TOOL; }
        @Override public int getEnchantmentValue() { return 12; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(UCDM.PANCAKE.get()); }
    };
    /** 1 (hand) + 10 = 11 damage; 4 - 3.1 = 0.9 attacks per second. */
    public PancakeAxeItem(Properties properties) { super(PANCAKE, properties.attributes(AxeItem.createAttributes(PANCAKE, 10, -3.1F))); }
}
