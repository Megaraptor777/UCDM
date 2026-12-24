package net.megonha.ucdm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Five blows and it breaks: just enough to rust an Iron Golem through in the rain ({@link net.megonha.ucdm.ritual.RustRitual}). */
public class RustedSwordItem extends Item {
    public RustedSwordItem(Properties properties) { super(properties); }

    @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) { return true; }
    @Override public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) { stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.ucdm.rusted_sword").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
