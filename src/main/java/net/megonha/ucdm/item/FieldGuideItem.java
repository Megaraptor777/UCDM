package net.megonha.ucdm.item;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The UCDM Field Guide: a naturalist's notebook every player gets the first time they join a world. It lists the
 * creatures of the world with their numbers, habits, diet, habitat and abilities next to a drawing of each one
 * (FieldGuideScreen). The Crooked Bestiary is no longer handed out; it has a recipe instead.
 */
public class FieldGuideItem extends Item {
    private static final String GIVEN = "UcdmFieldGuideGiven";
    public FieldGuideItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) net.megonha.ucdm.client.FieldGuideScreen.open();
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.field_guide.tooltip").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** First join only: the flag lives in the persisted player data, so it survives deaths and is never given twice. */
    public static void playerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(GIVEN)) return;
        persisted.putBoolean(GIVEN, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        ItemStack book = new ItemStack(UCDM.FIELD_GUIDE.get());
        if (!player.getInventory().add(book)) player.drop(book, false);
    }
}
