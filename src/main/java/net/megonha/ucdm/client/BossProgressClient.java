package net.megonha.ucdm.client;

import java.util.Set;
import java.util.TreeSet;
import net.megonha.ucdm.entity.BossLadder;
import net.megonha.ucdm.network.BossProgressPayload;
import net.minecraft.client.Minecraft;

/** What the server told this client about its defeated bosses (the Crooked Bestiary reads it). */
public final class BossProgressClient {
    private static final Set<String> DEFEATED = new TreeSet<>();
    private static boolean free;
    private BossProgressClient() { }
    public static void receive(BossProgressPayload payload) { DEFEATED.clear(); DEFEATED.addAll(payload.defeated()); free = payload.free(); }
    public static boolean defeated(String id) { return DEFEATED.contains(id); }
    /** Creative players read every page, as they can face every boss. */
    public static boolean unlocked(BossLadder.Step step) {
        var player = Minecraft.getInstance().player;
        return free || player != null && player.isCreative() || BossLadder.unlocked(DEFEATED, step);
    }
}
