package net.megonha.ucdm.item;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.GigaLurkerEntity;
import net.megonha.ucdm.entity.Terror;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

/** The Giga Lurker's Trumpet, made of one of its horns: whoever fears a Giga Lurker runs from whoever plays it; and the Giga Lurkers around come to see who it is. */
public class GigaLurkerTrumpetItem extends Item {
    /** How far the small monsters hear it and how long they run, and how far the Giga Lurkers do; and how long until it can be played again. */
    public static final double RANGE = 32, CALLS = 96;
    public static final int FEAR = 200, COOLDOWN = 600, PLAYS = 60;
    public GigaLurkerTrumpetItem() { super(new Properties().stacksTo(1).rarity(Rarity.RARE)); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        player.getCooldowns().addCooldown(this, COOLDOWN);
        player.awardStat(Stats.ITEM_USED.get(this));
        if (level instanceof ServerLevel server) play(server, player);
        return InteractionResultHolder.consume(stack);
    }
    /** What happens as it is heard. */
    public static void play(ServerLevel level, Player player) {
        level.playSound(null, player, UCDM.GIGA_LURKER_TRUMPET.get(), SoundSource.RECORDS, 5, 1);
        level.gameEvent(GameEvent.INSTRUMENT_PLAY, player.position(), GameEvent.Context.of(player));
        Terror.spread(level, player, RANGE, FEAR, GigaLurkerEntity::feeble);
        if (player.isCreative() || player.isSpectator()) return;
        for (GigaLurkerEntity giga : level.getEntitiesOfClass(GigaLurkerEntity.class, player.getBoundingBox().inflate(CALLS), giga -> giga.isAlive() && giga.distanceToSqr(player) <= CALLS * CALLS)) giga.hear(player);
    }
    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return PLAYS; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.TOOT_HORN; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.ucdm.giga_lurker_trumpet.tooltip").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.ucdm.giga_lurker_trumpet.warning").withStyle(ChatFormatting.DARK_RED));
    }
}
