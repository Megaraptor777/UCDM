package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Aerocolossus's summoning: a player who glides on elytra above height 200 of the Overworld during a thunderstorm (30
 * seconds in all, by default) is trespassing in the sky it guards. Then it bursts out of the storm clouds ahead of them,
 * with a thunderclap, and turns on them. Time out of the storm's sky slowly wears the count down again.
 */
public final class AerocolossusCall {
    static final String FLIGHT = "UcdmStormFlightTicks";
    public static final int HEIGHT = 200;
    private AerocolossusCall() { }

    /** Whether this player is where Aerocolossus does not suffer intruders: on elytra, high up, in a thunderstorm. */
    public static boolean trespassing(ServerPlayer player) {
        return player.level().dimension() == Level.OVERWORLD && player.isFallFlying() && player.getY() >= HEIGHT && player.level().isThundering();
    }
    public static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) return;
        var data = player.getPersistentData();
        if (trespassing(player)) {
            data.putInt(FLIGHT, data.getInt(FLIGHT) + 1);
            if (data.getInt(FLIGHT) >= Config.number(Config.AEROCOLOSSUS_FLIGHT_SECONDS) * 20 && summon(player)) data.putInt(FLIGHT, 0);
        } else if (player.tickCount % 5 == 0 && data.getInt(FLIGHT) > 0) data.putInt(FLIGHT, data.getInt(FLIGHT) - 1);
    }
    /** It appears 48 blocks ahead of the player (out of the clouds) and comes for them. */
    static boolean summon(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(AerocolossusEntity.class, player.getBoundingBox().inflate(256)).isEmpty()) return false;
        if (!BossProgression.mayCall(player, UCDM.AEROCOLOSSUS.get())) return false;   // the storm waits until the player climbs the ladder
        var boss = UCDM.AEROCOLOSSUS.get().create(level); if (boss == null) return false;
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 spot = player.position().add(look.scale(48)).add(0, 12, 0);
        if (!level.hasChunkAt(BlockPos.containing(spot))) spot = player.position().add(look.scale(16)).add(0, 12, 0);
        spot = new Vec3(spot.x, Math.min(spot.y, level.getMaxBuildHeight() - boss.getBbHeight() - 2), spot.z);
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - spot.z, player.getX() - spot.x)) - 90;
        boss.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID());
        level.addFreshEntity(boss); boss.setTarget(player);
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) { bolt.moveTo(spot.x, spot.y + 4, spot.z); bolt.setVisualOnly(true); level.addFreshEntity(bolt); }
        level.sendParticles(ParticleTypes.CLOUD, spot.x, spot.y + 3, spot.z, 200, 10, 3, 10, 0.3);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, spot.x, spot.y + 3, spot.z, 2, 2, 2, 2, 0);
        announce(player, level, spot);
        return true;
    }
    private static void announce(ServerPlayer player, ServerLevel level, Vec3 spot) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 90, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.aerocolossus.subtitle").withStyle(ChatFormatting.LIGHT_PURPLE)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.aerocolossus.title").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.aerocolossus.chat").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), UCDM.AEROCOLOSSUS_SUMMON.get(), SoundSource.HOSTILE, 4, 1);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 10, 0.7F);
    }
}
