package net.megonha.ucdm;

import net.minecraft.gametest.framework.GameTestServer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Only for the GameTest server: it keeps every mock player in its list even once the test discards it, still standing where
 * the test was. A boss of a later test sends its effects to the players nearby, and the server stops, because a mock player
 * has no client to receive them. So the discarded ones are taken far away.
 */
final class GameTestPlayers {
    private GameTestPlayers() { }
    private static final double AWAY = 20_000_000;

    static void tick(ServerTickEvent.Post event) {
        if (!(event.getServer() instanceof GameTestServer server)) return;
        for (var player : server.getPlayerList().getPlayers()) if (player.isRemoved() && player.getX() != AWAY) player.setPos(AWAY, 0, AWAY);
    }
}
