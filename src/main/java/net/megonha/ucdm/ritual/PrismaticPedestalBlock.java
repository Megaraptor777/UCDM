package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BossMovement;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * The Prismatic Pedestal, found where a rainbow touches the ground ({@link RainbowCall}): a white pedestal ringed with
 * the colours of the rainbow, shedding light. It cannot be broken; touching it calls Monochromatic down in a burst of
 * light, and the pedestal is spent.
 */
public class PrismaticPedestalBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 3, 14), Block.box(4, 3, 4, 12, 12, 12), Block.box(2, 12, 2, 14, 15, 14));
    private static final float[][] COLOURS = {{1, 0.2F, 0.2F}, {1, 0.6F, 0.1F}, {1, 0.95F, 0.2F}, {0.3F, 0.9F, 0.3F}, {0.3F, 0.6F, 1}, {0.4F, 0.3F, 0.9F}, {0.75F, 0.35F, 1}};

    public PrismaticPedestalBlock(Properties properties) { super(properties); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer reader) awaken(server, pos, reader);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Calls Monochromatic (unless one already shines nearby). Returns whether it came. */
    public static boolean awaken(ServerLevel level, BlockPos pos, ServerPlayer player) {
        if (!level.getEntitiesOfClass(MonochromaticEntity.class, player.getBoundingBox().inflate(160)).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.ucdm.monochromatic.already").withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.MONOCHROMATIC.get())) return false;   // the pedestal stays for later
        MonochromaticEntity boss = UCDM.MONOCHROMATIC.get().create(level);
        if (boss == null) return false;
        Vec3 spot = null;
        for (int attempt = 0; attempt < 12 && spot == null; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2, distance = 8 + level.random.nextDouble() * 6;
            spot = BossMovement.nearbyLanding(level, boss, Vec3.atCenterOf(pos).add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
        }
        if (spot == null) {
            player.displayClientMessage(Component.translatable("message.ucdm.monochromatic.no_room").withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        level.removeBlock(pos, false);
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - spot.z, player.getX() - spot.x)) - 90;
        boss.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        level.addFreshEntity(boss);
        boss.setTarget(player);
        // The pedestal bursts into the seven colours, and the light gathers where the guardian stands.
        Vec3 centre = Vec3.atCenterOf(pos);
        for (int i = 0; i < COLOURS.length; i++)
            level.sendParticles(new DustParticleOptions(new Vector3f(COLOURS[i][0], COLOURS[i][1], COLOURS[i][2]), 2), centre.x, centre.y + 0.5, centre.z, 20, 0.6, 1.2, 0.6, 0.05);
        level.sendParticles(ParticleTypes.FLASH, spot.x, spot.y + 2, spot.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 2, spot.z, 80, 1.5, 2.5, 1.5, 0.1);
        for (ServerPlayer near : level.players())
            if (near.distanceToSqr(spot) < 160 * 160 && near.connection.hasChannel(EnergySpherePayload.TYPE))
                PacketDistributor.sendToPlayer(near, new EnergySpherePayload(spot.add(0, 2, 0), 12, 0xFFF6D8, 30));
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 4, 0.6F);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 4, 0.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5F, 1.2F);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.monochromatic.subtitle").withStyle(ChatFormatting.YELLOW)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.monochromatic.title").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.monochromatic.chat").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        return true;
    }

    /** Motes of every colour drifting up from it. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        float[] c = COLOURS[random.nextInt(COLOURS.length)];
        level.addParticle(new DustParticleOptions(new Vector3f(c[0], c[1], c[2]), 1), pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.05, 0);
        if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.03, 0);
    }
}
