package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Electronite's summoning: a player who keeps throwing a Channeling trident during rain or a thunderstorm is stealing
 * from the sky. After too many throws, Electronite appears on the horizon to eliminate them.
 */
public final class ElectroniteCall {
    static final String THROWS = "UcdmChannelingThrows";
    private ElectroniteCall() { }

    public static void tridentThrown(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof ThrownTrident trident) || !(trident.getOwner() instanceof ServerPlayer player)) return;
        if (!(event.getLevel() instanceof ServerLevel level) || !level.isRaining()) return;
        var channeling = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.CHANNELING);
        if (trident.getWeaponItem().getEnchantmentLevel(channeling) <= 0) return;
        recordThrow(player);
    }
    static void recordThrow(ServerPlayer player) {
        var data = player.getPersistentData(); data.putInt(THROWS, data.getInt(THROWS) + 1);
        if (data.getInt(THROWS) >= (int) Config.number(Config.ELECTRONITE_CHANNELING_THROWS) && summon(player)) data.putInt(THROWS, 0);
    }
    /** The count fades once the weather clears: only persistent abuse of the storm calls it. */
    public static void playerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 100 == 0 && !player.serverLevel().isRaining()
                && player.getPersistentData().getInt(THROWS) > 0) player.getPersistentData().putInt(THROWS, player.getPersistentData().getInt(THROWS) - 1);
    }
    /** Spawns Electronite on the horizon in front of the player (closer if those chunks are not loaded). */
    static boolean summon(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return false;
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(ElectroniteEntity.class, player.getBoundingBox().inflate(256)).isEmpty()) return false;
        if (!BossProgression.mayCall(player, UCDM.ELECTRONITE.get())) return false;
        var boss = UCDM.ELECTRONITE.get().create(level); if (boss == null) return false;
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 spot = null;
        for (double distance : new double[]{72, 56, 40, 28, 18}) {
            Vec3 point = player.position().add(look.scale(distance));
            int x = Mth.floor(point.x), z = Mth.floor(point.z);
            if (!level.hasChunkAt(new net.minecraft.core.BlockPos(x, player.getBlockY(), z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y <= level.getMinBuildHeight()) continue;
            spot = new Vec3(x + 0.5, y, z + 0.5); break;
        }
        if (spot == null) return false;
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - spot.z, player.getX() - spot.x)) - 90;
        boss.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID());
        level.addFreshEntity(boss); boss.setTarget(player);
        for (int i = 0; i < 4; i++) {   // it arrives inside a storm of its own
            var bolt = EntityType.LIGHTNING_BOLT.create(level); if (bolt == null) continue;
            double angle = i * Math.PI / 2; bolt.setVisualOnly(true);
            bolt.moveTo(spot.x + Math.cos(angle) * 3, spot.y, spot.z + Math.sin(angle) * 3); level.addFreshEntity(bolt);
        }
        announce(player, level, spot);
        return true;
    }
    private static void announce(ServerPlayer player, ServerLevel level, Vec3 spot) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 90, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.electronite.subtitle").withStyle(ChatFormatting.LIGHT_PURPLE)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.electronite.title").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.electronite.chat").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), UCDM.ELECTRONITE_SUMMON.get(), SoundSource.HOSTILE, 3, 1);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 10000, 0.5F);
        level.playSound(null, spot.x, spot.y, spot.z, UCDM.ELECTRONITE_AMBIENT.get(), SoundSource.HOSTILE, 10, 0.7F);
    }
}
