package net.megonha.ucdm.item;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MonsterUpdate3;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** Flighter Wings: a glider sewn from wing fragments, for before the End. They glide as elytra do, but rockets do not push them, and they last less than half as long. */
@EventBusSubscriber(modid = UCDM.MODID)
public class FlighterWingsItem extends Item implements Equipable {
    /** Seconds of flight they last; elytra last 432. */
    public static final int LASTS = 180;
    public static final DeferredItem<FlighterWingsItem> WINGS = UCDM.ITEMS.register("flighter_wings", FlighterWingsItem::new);
    /** Loads the class, so that its item is registered. */
    public static void init() { }

    private FlighterWingsItem() {
        super(new Properties().durability(LASTS));
        DispenserBlock.registerBehavior(this, ArmorItem.DISPENSE_ITEM_BEHAVIOR);
    }
    public static boolean worn(LivingEntity wearer) { return wearer.getItemBySlot(EquipmentSlot.CHEST).is(WINGS.get()); }

    @Override public boolean canElytraFly(ItemStack stack, LivingEntity wearer) { return stack.getDamageValue() < stack.getMaxDamage() - 1; }
    @Override public boolean elytraFlightTick(ItemStack stack, LivingEntity wearer, int ticks) {
        if (wearer.level().isClientSide) return true;
        if (ticks == 0) wearer.level().playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), UCDM.FLIGHTER_FLAP.get(), wearer.getSoundSource(), 1, 1.1F);   // they open
        int next = ticks + 1;
        if (next % 20 == 0) stack.hurtAndBreak(1, wearer, EquipmentSlot.CHEST);
        if (next % 10 == 0) wearer.gameEvent(GameEvent.ELYTRA_GLIDE);
        return true;
    }
    /** They only glide: a rocket in the hand stays there. */
    @SubscribeEvent
    public static void noRockets(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getItemStack().getItem() instanceof FireworkRocketItem) || !event.getEntity().isFallFlying() || !worn(event.getEntity())) return;
        event.setCancellationResult(InteractionResult.FAIL); event.setCanceled(true);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) { return swapWithEquipmentSlot(this, level, player, hand); }
    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.CHEST; }
    @Override public Holder<SoundEvent> getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
    @Override public boolean isValidRepairItem(ItemStack wings, ItemStack with) { return with.is(MonsterUpdate3.WING_FRAGMENT.get()); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".bonus").withStyle(ChatFormatting.GREEN));
    }
}
