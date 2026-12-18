package net.megonha.ucdm.item;

import net.megonha.ucdm.ritual.RustRitual;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class RustedSwordItem extends Item {
    public RustedSwordItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer serverPlayer) selfCut(serverPlayer, hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public static boolean selfCut(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof RustedSwordItem) || !player.isAlive()) return false;
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, net.megonha.ucdm.UCDM.ZASWORDER.get())) return false;   // no cut, no wear: Zasworder is above this player's step
        Item sword = stack.getItem();
        player.invulnerableTime = 0;
        if (!player.hurt(player.damageSources().magic(), 2)) return false;
        // Ritual cuts always consume exactly one point, including on enchanted stacks.
        int damage = stack.getDamageValue() + 1;
        if (damage >= stack.getMaxDamage()) {
            stack.shrink(1);
            player.playSound(SoundEvents.ITEM_BREAK, 1, 1);
            if (player.isAlive()) RustRitual.openChallenge(player);
        } else stack.setDamageValue(damage);
        player.getCooldowns().addCooldown(sword, 10);
        return true;
    }

    @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) { return true; }
    @Override public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }
}
