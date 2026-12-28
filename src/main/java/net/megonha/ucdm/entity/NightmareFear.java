package net.megonha.ucdm.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.network.FearPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Madness: how afraid of Kakareko each player is, from 0 to 100. Every wound he deals them frightens them, every blow they land on
 * him calms them, and it wears off by itself. The rest is in their head (client/NightmareVision): past {@link #MAD} they hear
 * hooves and see Kakarekos that are not there.
 */
public final class NightmareFear {
    public static final int MAD = 60;
    static final float FRIGHT = 15, CALM = 8, WEARS_OFF = 1;
    private static final Map<UUID, Float> FEAR = new HashMap<>();
    private NightmareFear() { }

    static float of(Player player) { return FEAR.getOrDefault(player.getUUID(), 0F); }
    static void add(ServerPlayer player, float amount) {
        float before = of(player), after = Mth.clamp(before + amount, 0, 100);
        if (after == before) return;
        if (after == 0) FEAR.remove(player.getUUID()); else FEAR.put(player.getUUID(), after);
        if (player.connection != null && Math.round(after) != Math.round(before)) PacketDistributor.sendToPlayer(player, new FearPayload(Math.round(after)));
    }
    public static void wounded(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;
        if (event.getEntity() instanceof ServerPlayer victim && event.getSource().getEntity() instanceof KakarekoEntity) add(victim, FRIGHT);
        if (event.getEntity() instanceof KakarekoEntity && event.getSource().getEntity() instanceof ServerPlayer brave) add(brave, -CALM);
    }
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0 && !FEAR.isEmpty()) add(player, player.isAlive() ? -WEARS_OFF : -100);
    }
    public static void left(PlayerEvent.PlayerLoggedOutEvent event) { FEAR.remove(event.getEntity().getUUID()); }
}
