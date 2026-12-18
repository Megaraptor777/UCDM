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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Pyrotitan's summoning: a player who bathes in the Nether's lava (30 seconds in all, by default) is stealing the heat
 * he guards. Then he rises out of the rock in front of them, tearing it open, to take it back. Time out of the lava
 * slowly wears the count down again.
 */
public final class PyrotitanCall {
    static final String LAVA = "UcdmLavaTicks";
    private PyrotitanCall() { }

    public static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) return;
        var data = player.getPersistentData();
        if (player.level().dimension() == Level.NETHER && player.isInLava()) {
            data.putInt(LAVA, data.getInt(LAVA) + 1);
            if (data.getInt(LAVA) >= Config.number(Config.PYROTITAN_LAVA_SECONDS) * 20 && summon(player)) data.putInt(LAVA, 0);
        } else if (player.tickCount % 5 == 0 && data.getInt(LAVA) > 0) data.putInt(LAVA, data.getInt(LAVA) - 1);
    }
    /** Pyrotitan rises 20 blocks in front of the player, clearing a space for himself out of the rock (never bedrock). */
    static boolean summon(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(PyrotitanEntity.class, player.getBoundingBox().inflate(256)).isEmpty()) return false;
        if (!BossProgression.mayCall(player, UCDM.PYROTITAN.get())) return false;
        var boss = UCDM.PYROTITAN.get().create(level); if (boss == null) return false;
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 spot = player.position().add(look.scale(20));
        if (!level.hasChunkAt(BlockPos.containing(spot))) spot = player.position().add(look.scale(8));
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - spot.z, player.getX() - spot.x)) - 90;
        boss.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        AABB room = boss.getBoundingBox().inflate(1, 0, 1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(room.minX, room.minY, room.minZ), BlockPos.containing(room.maxX, room.maxY, room.maxZ))) {
            var state = level.getBlockState(pos);
            if (!state.isAir() && ElectroniteEntity.breakable(level, pos, state) && level.getBlockEntity(pos) == null) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID());
        level.addFreshEntity(boss); boss.setTarget(player);
        level.sendParticles(ParticleTypes.LAVA, spot.x, spot.y + 2, spot.z, 120, 3, 4, 3, 0.4);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, spot.x, spot.y + 4, spot.z, 2, 2, 2, 2, 0);
        announce(player, level, spot);
        return true;
    }
    private static void announce(ServerPlayer player, ServerLevel level, Vec3 spot) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 90, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.pyrotitan.subtitle").withStyle(ChatFormatting.GOLD)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.pyrotitan.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.pyrotitan.chat").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), UCDM.PYROTITAN_SUMMON.get(), SoundSource.HOSTILE, 4, 1);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8, 0.4F);
    }
}
