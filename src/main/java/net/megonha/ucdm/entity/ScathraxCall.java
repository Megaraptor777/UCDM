package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Scathrax's summoning: the smell of blood. A player who kills villagers one after another (each within three minutes
 * of the last) draws it in; on the seventh kill in a row a huge pool of black blood spreads from the ground nearby
 * and Scathrax rises out of it.
 */
public final class ScathraxCall {
    static final String KILLS = "UcdmVillagerKills", LAST = "UcdmVillagerKillTick";
    private ScathraxCall() { }

    public static void villagerKilled(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Villager) || !(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        var data = player.getPersistentData(); long now = player.serverLevel().getGameTime();
        int window = (int) Config.number(Config.SCATHRAX_KILL_WINDOW) * 20;
        int kills = data.contains(LAST) && now - data.getLong(LAST) <= window ? data.getInt(KILLS) + 1 : 1;   // the streak breaks if too long passes
        data.putInt(KILLS, kills); data.putLong(LAST, now);
        if (kills >= (int) Config.number(Config.SCATHRAX_VILLAGER_KILLS) && summon(player)) data.putInt(KILLS, 0);
    }

    static boolean summon(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(ScathraxEntity.class, player.getBoundingBox().inflate(128)).isEmpty()) return false;
        var boss = UCDM.SCATHRAX.get().create(level); if (boss == null) return false;
        Vec3 spot = null;
        for (int attempt = 0; attempt < 16 && spot == null; attempt++) {
            double angle = player.getRandom().nextDouble() * Math.PI * 2, distance = 6 + player.getRandom().nextDouble() * 5;
            spot = BossMovement.nearbyLanding(level, boss, player.position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
        }
        if (spot == null) return false;
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - spot.z, player.getX() - spot.x)) - 90;
        boss.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        level.addFreshEntity(boss);
        // A huge pool of black blood spreads over the ground first; Scathrax climbs out of it.
        var pool = UCDM.BLOOD_POOL.get().create(level);
        if (pool != null) { pool.setup(Direction.UP, 5.5F, ScathraxEntity.EMERGE_TICKS + 80, false, boss); pool.moveTo(spot.x, spot.y + 0.05, spot.z); level.addFreshEntity(pool); }
        boss.beginEmergence(player);
        announce(player, level, spot);
        return true;
    }
    private static void announce(ServerPlayer player, ServerLevel level, Vec3 spot) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.scathrax.subtitle").withStyle(ChatFormatting.RED)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.scathrax.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.scathrax.chat").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), UCDM.SCATHRAX_SUMMON.get(), SoundSource.HOSTILE, 3, 1);
        level.playSound(null, spot.x, spot.y, spot.z, UCDM.SCATHRAX_PORTAL.get(), SoundSource.HOSTILE, 5, 0.6F);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4, 0.6F);
    }
}
