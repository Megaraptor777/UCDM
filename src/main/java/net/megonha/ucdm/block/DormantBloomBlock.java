package net.megonha.ucdm.block;

import net.megonha.ucdm.entity.LushfiendCall;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Dormant Bloom: a rare, giant pink flower on the floor of the lush caves. Nothing tears it out but a pair of shears,
 * and it is no flower: it is the mane of Lushfiend, asleep underneath.
 */
public class DormantBloomBlock extends Block {
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 8, 16);
    public DormantBloomBlock(Properties properties) { super(properties); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.SHEARS)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer cutter && level instanceof ServerLevel server) cut(stack, cutter, server, pos, hand);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(player instanceof ServerPlayer cutter) || !(level instanceof ServerLevel server)) return;
        if (player.getMainHandItem().is(Items.SHEARS)) cut(player.getMainHandItem(), cutter, server, pos, InteractionHand.MAIN_HAND);
        else {
            level.playSound(null, pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 2, 0.6F);
            player.displayClientMessage(Component.translatable("message.ucdm.dormant_bloom.tough").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
    }
    private static void cut(ItemStack shears, ServerPlayer player, ServerLevel level, BlockPos pos, InteractionHand hand) {
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.5F, 0.6F);
        if (LushfiendCall.awaken(player, level, pos)) shears.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
    }
    /** It breathes: spores, a petal now and then and, close by, a heartbeat. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 3; i++) level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, pos.getX() + 0.5 + random.nextGaussian() * 1.6, pos.getY() + 0.4 + random.nextDouble() * 1.6, pos.getZ() + 0.5 + random.nextGaussian() * 1.6, 0, 0, 0);
        if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.CHERRY_LEAVES, pos.getX() + 0.5 + random.nextGaussian(), pos.getY() + 1.6, pos.getZ() + 0.5 + random.nextGaussian(), 0, 0, 0);
        if (random.nextInt(8) == 0) level.playLocalSound(pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 0.7F, 0.5F, false);
    }
}
