package net.megonha.ucdm.item;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Chemical U: brewed from a Potion of Strength II and an Upscale. It can only be drunk (it is not a potion, so no
 * gunpowder, dragon's breath or arrow takes it) and grants Cosmic Transcendence for three minutes.
 */
public class ChemicalUItem extends Item {
    public static final int DURATION = 3 * 60 * 20;
    public ChemicalUItem(Properties properties) { super(properties); }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        if (drinker instanceof ServerPlayer player) { CriteriaTriggers.CONSUME_ITEM.trigger(player, stack); player.awardStat(Stats.ITEM_USED.get(this)); }
        if (!level.isClientSide) {
            drinker.addEffect(new MobEffectInstance(UCDM.COSMIC_TRANSCENDENCE, DURATION, 0));
            level.playSound(null, drinker.getX(), drinker.getY(), drinker.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.6F);
            level.playSound(null, drinker.getX(), drinker.getY(), drinker.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.6F);
        }
        if (drinker instanceof Player player && player.getAbilities().instabuild) return stack;
        stack.shrink(1);
        if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
        if (drinker instanceof Player player && !player.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) player.drop(new ItemStack(Items.GLASS_BOTTLE), false);
        return stack;
    }
    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 32; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) { return ItemUtils.startUsingInstantly(level, player, hand); }
    @Override public boolean isFoil(ItemStack stack) { return true; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("effect.ucdm.cosmic_transcendence").append(" (3:00)").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("item.ucdm.chemical_u.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
