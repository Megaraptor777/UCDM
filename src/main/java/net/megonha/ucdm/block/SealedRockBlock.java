package net.megonha.ucdm.block;

import net.megonha.ucdm.entity.BossUpdate;
import net.megonha.ucdm.entity.RocketTyrantEntity;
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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The sealed rock at the heart of the Black Fire Rock Cave's totem: Rocket Tyrant is bound inside it. Touch it (use it
 * or strike it) and the seal breaks: the runes around it go dark, the rock cracks open (SEALED=false) and he is free,
 * standing in front of whoever freed him. A broken seal never closes again.
 */
public class SealedRockBlock extends Block {
    public static final BooleanProperty SEALED = BooleanProperty.create("sealed");
    public static final int RUNE_REACH = 10;
    public SealedRockBlock(Properties properties) { super(properties); registerDefaultState(stateDefinition.any().setValue(SEALED, true)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(SEALED); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(SEALED)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) unseal(server, pos, serverPlayer);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (state.getValue(SEALED) && level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) unseal(server, pos, serverPlayer);
    }
    /** Breaks the seal: the runes go dark, the rock cracks and Rocket Tyrant pushes his way out to face the one who touched it. */
    public static RocketTyrantEntity unseal(ServerLevel server, BlockPos pos, ServerPlayer player) {
        BlockState state = server.getBlockState(pos);
        if (!(state.getBlock() instanceof SealedRockBlock) || !state.getValue(SEALED) || player.isSpectator()) return null;
        server.setBlockAndUpdate(pos, state.setValue(SEALED, false));
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-RUNE_REACH, -4, -RUNE_REACH), pos.offset(RUNE_REACH, 4, RUNE_REACH))) {
            BlockState rune = server.getBlockState(near);
            if (rune.getBlock() instanceof BlackFireRuneBlock && rune.getValue(BlackFireRuneBlock.LIT)) server.setBlockAndUpdate(near, rune.setValue(BlackFireRuneBlock.LIT, false));
        }
        RocketTyrantEntity rocket = BossUpdate.ROCKET_TYRANT.get().create(server);
        if (rocket == null) return null;
        Vec3 toward = player.position().subtract(Vec3.atCenterOf(pos)).multiply(1, 0, 1);
        toward = toward.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : toward.normalize();
        Vec3 spot = Vec3.atBottomCenterOf(pos).add(toward.scale(2.5));
        Vec3 landing = net.megonha.ucdm.entity.BossMovement.nearbyLanding(server, rocket, spot);
        if (landing == null) landing = spot;
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - landing.z, player.getX() - landing.x)) - 90;
        rocket.moveTo(landing.x, landing.y, landing.z, Mth.wrapDegrees(yaw), 0);
        rocket.setYHeadRot(rocket.getYRot()); rocket.setYBodyRot(rocket.getYRot());
        rocket.getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID());
        rocket.emerge(Vec3.atBottomCenterOf(pos));
        server.addFreshEntity(rocket); rocket.setTarget(player);
        Vec3 c = Vec3.atCenterOf(pos);
        server.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.SOUL, c.x, c.y, c.z, 60, 1.2, 1.2, 1.2, 0.08);
        server.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, 40, 1, 1, 1, 0.1);
        server.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5F, 0.6F);
        server.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 2, 0.5F);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 90, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.rocket_tyrant.subtitle").withStyle(ChatFormatting.GRAY)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.rocket_tyrant.title").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.rocket_tyrant.chat").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        return rocket;
    }
}
