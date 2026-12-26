package net.megonha.ucdm.item;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

/** A storm in a bottle: uncorked under the sky of the Overworld, it brings a thunderstorm for five minutes. The bottle is given back. */
public class StormBottleItem extends Item {
    public static final int STORM_TICKS = 6000;
    public StormBottleItem(Properties properties) { super(properties); }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // where the weather never changes by itself, the storm would never end either
        if (level.dimension() != Level.OVERWORLD || level instanceof ServerLevel server && !server.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.ucdm.storm_bottle.nothing"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (level instanceof ServerLevel server) {
            server.setWeatherParameters(0, STORM_TICKS, true, true);
            server.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 2, 1);
            server.playSound(null, player.blockPosition(), UCDM.SPEEDON_VANISH.get(), SoundSource.PLAYERS, 1, 0.8F);
            for (int i = 0; i < 14; i++) server.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getEyeY() + i * 0.7, player.getZ(), 5, 0.12 + i * 0.03, 0.2, 0.12 + i * 0.03, 0.05);
            server.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getEyeY() + 0.6, player.getZ(), 20, 0.3, 0.2, 0.3, 0.05);
        }
        player.getCooldowns().addCooldown(this, 100);
        return InteractionResultHolder.sidedSuccess(ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)), level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) { tooltip.add(Component.translatable("item.ucdm.storm_bottle.desc").withStyle(ChatFormatting.BLUE)); }
}
