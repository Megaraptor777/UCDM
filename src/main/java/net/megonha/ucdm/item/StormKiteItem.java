package net.megonha.ucdm.item;

import java.util.List;
import net.megonha.ucdm.entity.KiteEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** The Storm Kite: use it to let the kite up, and again to reel it in. High up in a thunderstorm, something in the clouds wants it ({@link KiteEntity}). */
public class StormKiteItem extends Item {
    public StormKiteItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        KiteEntity flying = KiteEntity.of(player);
        if (flying != null) {
            if (flying.struck()) return InteractionResultHolder.fail(stack);   // the string will not come down any more
            flying.discard(); level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1, 0.8F);
        } else {
            KiteEntity.launch(player); level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1, 1.4F);
            String missing = KiteEntity.missing(player);
            if (missing != null) player.displayClientMessage(Component.translatable("message.ucdm.storm_kite." + missing).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        player.getCooldowns().addCooldown(this, 10);
        return InteractionResultHolder.consume(stack);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.ucdm.storm_kite.tooltip").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.ucdm.storm_kite.hint").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
    }
}
