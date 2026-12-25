package net.megonha.ucdm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Usurper's Crown, a copper copy of King Lurker's. Worn at night, monsters take its wearer for their king and bow, until the
 * real one hears of it ({@link net.megonha.ucdm.entity.KingLurkerRules#usurperTick}).
 */
public class UsurperCrownItem extends Item implements Equipable {
    public UsurperCrownItem(Properties properties) { super(properties); }
    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }
    @Override public Holder<SoundEvent> getEquipSound() { return SoundEvents.ARMOR_EQUIP_GOLD; }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) { return swapWithEquipmentSlot(this, level, player, hand); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= 2; i++) lines.add(Component.translatable("item.ucdm.usurper_crown.tip" + i).withStyle(i == 1 ? ChatFormatting.GRAY : ChatFormatting.DARK_RED));
    }
}
