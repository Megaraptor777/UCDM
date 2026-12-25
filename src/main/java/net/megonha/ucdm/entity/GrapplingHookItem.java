package net.megonha.ucdm.entity;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The grappling hook, made from Stonestake horn shards: right-click throws it (it bites into the first block within
 * about 40 blocks) and you hang from the rope and swing; hold jump to climb the rope, sneak (or right-click again) to
 * let go. No fall damage while hanging. Each throw wears it a little. The reinforced one reaches further and harpoons
 * creatures (see {@link GrappleHookEntity}).
 */
public class GrapplingHookItem extends Item {
    private final boolean reinforced;
    public GrapplingHookItem(Properties properties) { this(properties, false); }
    public GrapplingHookItem(Properties properties, boolean reinforced) { super(properties); this.reinforced = reinforced; }

    /** The hook this player has out, if any. */
    public static GrappleHookEntity hookOf(Player player) {
        return player.level().getEntitiesOfClass(GrappleHookEntity.class, player.getBoundingBox().inflate(GrappleHookEntity.REINFORCED_ROPE + 8), h -> h.getOwner() == player)
                .stream().findFirst().orElse(null);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            GrappleHookEntity out = hookOf(player);
            if (out != null) out.release();
            else {
                level.addFreshEntity(new GrappleHookEntity(level, player, reinforced));
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1, reinforced ? 0.45F : 0.6F);
                if (reinforced) level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.8F, 0.7F);
                stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
        }
        player.getCooldowns().addCooldown(this, 6);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.grappling_hook.hint").withStyle(ChatFormatting.GRAY));
        if (reinforced) tooltip.add(Component.translatable("item.ucdm.reinforced_grappling_hook.hint").withStyle(ChatFormatting.GRAY));
    }
}
