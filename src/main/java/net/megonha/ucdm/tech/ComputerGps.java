package net.megonha.ucdm.tech;

import net.megonha.ucdm.network.GpsTargetPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The GPS target a player follows after clicking "Follow" on a UCDM computer: a named point, the map tracker it was
 * set from and the computer's reach around it. The client draws an arrow toward it at the top of the screen; on
 * arrival (within {@value #ARRIVED} blocks) the target is cleared. Kept in the player's persistent data.
 */
public final class ComputerGps {
    private ComputerGps() { }
    static final String KEY = "UcdmGpsTarget";
    public static final double ARRIVED = 5;

    public static CompoundTag target(ServerPlayer player) { return player.getPersistentData().contains(KEY) ? player.getPersistentData().getCompound(KEY) : null; }
    public static void set(ServerPlayer player, String name, int x, int y, int z, String dimension, BlockPos anchor, int range) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name); tag.putInt("X", x); tag.putInt("Y", y); tag.putInt("Z", z); tag.putString("Dimension", dimension);
        tag.putLong("Anchor", anchor.asLong()); tag.putInt("Range", range);
        player.getPersistentData().put(KEY, tag);
        sync(player);
    }
    public static void clear(ServerPlayer player) { player.getPersistentData().remove(KEY); sync(player); }
    static void sync(ServerPlayer player) { ComputerBlockEntity.send(player, new GpsTargetPayload(target(player) == null ? new CompoundTag() : target(player))); }

    /** Arrival: within a few blocks of the point, in its dimension. */
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        CompoundTag target = target(player);
        if (target == null || !target.getString("Dimension").equals(player.level().dimension().location().toString())) return;
        double dx = target.getInt("X") + 0.5 - player.getX(), dz = target.getInt("Z") + 0.5 - player.getZ();
        if (dx * dx + dz * dz <= ARRIVED * ARRIVED) {
            player.displayClientMessage(Component.translatable("computer.ucdm.gps.arrived", target.getString("Name")), true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
            clear(player);
        }
    }
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer player) sync(player); }
}
