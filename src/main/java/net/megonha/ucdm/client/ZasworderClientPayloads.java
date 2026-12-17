package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.DreadController;
import net.megonha.ucdm.network.DreadLookPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class ZasworderClientPayloads {
    private static int dreadBossId, dreadTicks;
    private ZasworderClientPayloads() { }
    public static void openChallenge() { Minecraft.getInstance().setScreen(new RustChallengeScreen()); }
    public static void openGoldChallenge() { Minecraft.getInstance().setScreen(new RustChallengeScreen(true)); }
    public static void openGaiaChallenge() { Minecraft.getInstance().setScreen(new RustChallengeScreen(RustChallengeScreen.Kind.GAIA)); }
    public static void openDryoskelChallenge() { Minecraft.getInstance().setScreen(new RustChallengeScreen(RustChallengeScreen.Kind.DRYOSKEL)); }
    public static void openScathraxChallenge() { Minecraft.getInstance().setScreen(new RustChallengeScreen(RustChallengeScreen.Kind.SCATHRAX)); }
    public static void dread(DreadLookPayload payload) { dreadBossId = payload.bossId(); dreadTicks = payload.ticks(); }
    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (dreadTicks <= 0) return;
        if (minecraft.player == null || minecraft.level == null) { dreadTicks = 0; return; }
        var boss = minecraft.level.getEntity(dreadBossId);
        if (boss == null || !boss.isAlive()) { dreadTicks = 0; return; }
        DreadController.lookAt(minecraft.player, boss);
        dreadTicks--;
    }
}
