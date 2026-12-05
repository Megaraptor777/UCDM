package net.megonha.ucdm.tech;

import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A print from the field camera. Its analysis lists every catalogued mob that was in the picture; a click opens it. */
public class PhotographItem extends Item {
    public PhotographItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Photo photo = stack.get(TechContent.PHOTO.get());
        if (photo == null) return InteractionResultHolder.pass(stack);
        if (level.isClientSide) net.megonha.ucdm.client.PhotoScreen.open(photo);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Photo photo = stack.get(TechContent.PHOTO.get());
        if (photo == null) return;
        tooltip.add(Component.translatable("tech.ucdm.photo.day", photo.day()).withStyle(ChatFormatting.GRAY));
        if (photo.subjects().isEmpty()) { tooltip.add(Component.translatable("tech.ucdm.photo.nothing").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)); return; }
        tooltip.add(Component.translatable("tech.ucdm.photo.analysis").withStyle(ChatFormatting.YELLOW));
        for (Map.Entry<String, Integer> entry : photo.counts().entrySet())
            tooltip.add(Component.literal(" " + entry.getValue() + "× ").append(Specimens.byId(entry.getKey())
                    .map(s -> s.entityType().getDescription()).orElse(Component.literal(entry.getKey()))).withStyle(ChatFormatting.WHITE));
    }
}
