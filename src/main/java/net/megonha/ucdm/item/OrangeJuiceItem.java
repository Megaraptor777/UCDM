package net.megonha.ucdm.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;

/** A bottle of the Sukito's orange juice, or of the aged wine: drunk, not eaten, leaving the glass bottle behind. */
public class OrangeJuiceItem extends Item {
    public OrangeJuiceItem(Properties properties) { super(properties); }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) { return 32; }
}
