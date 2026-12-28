package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Light Fingers: what Penasyd takes out of a player's hand. The item itself never leaves its owner: it is kept in the player's own
 * data, saved together with the inventory it came from, and comes back when he is struck three times, when the time is up, when
 * the owner dies, or whenever he is no longer there to hold it. All he has is its image.
 */
public final class PenasydTheft {
    private static final String KEY = "UcdmStolenByPenasyd";
    static final int BLOWS = 3;
    private PenasydTheft() { }

    private static CompoundTag kept(Player player) { return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG); }
    /** Whether something of theirs is missing. */
    public static boolean robbed(Player player) { return player.getPersistentData().contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND) && kept(player).contains(KEY, Tag.TAG_COMPOUND); }
    /** Whether they have anything in their hands that he could take. */
    static boolean worthwhile(ServerPlayer player) { return !robbed(player) && player.isAlive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()); }

    /** Takes what is in their hand; answers its image, or nothing at all if it cannot be kept safe. */
    static ItemStack steal(PenasydEntity penasyd, ServerPlayer player, int ticks) {
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();   // it could be a bag, open in that very hand
        if (!worthwhile(player)) return ItemStack.EMPTY;
        Inventory inventory = player.getInventory(); int slot = player.getMainHandItem().isEmpty() ? Inventory.SLOT_OFFHAND : inventory.selected;
        ItemStack stack = inventory.getItem(slot); var registries = player.registryAccess();
        Tag saved = ItemStack.OPTIONAL_CODEC.encodeStart(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), stack).result().orElse(null);
        if (saved == null || !ItemStack.matches(stack, ItemStack.parse(registries, saved).orElse(ItemStack.EMPTY))) return ItemStack.EMPTY;
        CompoundTag stolen = new CompoundTag(); stolen.put("Item", saved); stolen.putInt("Slot", slot); stolen.putInt("Ticks", ticks); stolen.putUUID("Boss", penasyd.getUUID());
        CompoundTag kept = kept(player); kept.put(KEY, stolen); player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        player.stopUsingItem(); ItemStack image = stack.copy(); inventory.setItem(slot, ItemStack.EMPTY); player.containerMenu.broadcastChanges();
        player.displayClientMessage(Component.translatable("message.ucdm.penasyd_theft", image.getHoverName(), BLOWS), true);
        return image;
    }
    /** Puts it back where it was, or wherever there is room; at their feet if there is none. */
    static boolean giveBack(ServerPlayer player) {
        if (!robbed(player)) return false;
        CompoundTag kept = kept(player), stolen = kept.getCompound(KEY);
        ItemStack stack = ItemStack.parse(player.registryAccess(), stolen.get("Item")).orElse(ItemStack.EMPTY); if (stack.isEmpty()) return false;
        kept.remove(KEY); player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        Inventory inventory = player.getInventory(); int slot = stolen.getInt("Slot");
        if (slot >= 0 && slot < inventory.getContainerSize() && inventory.getItem(slot).isEmpty()) inventory.setItem(slot, stack);
        else if (!inventory.add(stack) || !stack.isEmpty()) { var drop = player.drop(stack, false, true); if (drop != null) { drop.setNoPickUpDelay(); drop.setUnlimitedLifetime(); } }
        player.containerMenu.broadcastChanges();
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, player.getSoundSource(), 1, 0.8F);
        if (player.level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.WAX_ON, player.getX(), player.getY() + 1, player.getZ(), 12, 0.4, 0.5, 0.4, 0);
        return true;
    }
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || !robbed(player)) return;
        CompoundTag stolen = kept(player).getCompound(KEY); int ticks = stolen.getInt("Ticks") - 1; stolen.putInt("Ticks", ticks);   // the very compound that is saved
        UUID boss = stolen.getUUID("Boss");
        boolean held = player.level() instanceof ServerLevel server && server.getEntity(boss) instanceof PenasydEntity penasyd && penasyd.isAlive() && penasyd.robs(player);
        if (ticks > 0 && held) return;
        if (giveBack(player) && player.level() instanceof ServerLevel server && server.getEntity(boss) instanceof PenasydEntity penasyd && penasyd.robs(player)) penasyd.letGoOfLoot();
    }
    /** Before anything of theirs falls to the ground. */
    public static void died(LivingDeathEvent event) { if (event.getEntity() instanceof ServerPlayer player) giveBack(player); }
}
