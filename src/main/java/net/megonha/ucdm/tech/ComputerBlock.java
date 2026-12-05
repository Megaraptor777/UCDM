package net.megonha.ucdm.tech;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The UCDM Foundation computer: a white workstation whose monitor lights up while it is on (energy and a processor).
 * Clicking it with a processor installs it (swapping out the old one); sneaking with an empty hand takes it out; a
 * plain click opens the desktop. Sneaking and clicking it with a terminal links the two (see {@link TerminalItem}).
 */
public class ComputerBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<ComputerBlock> CODEC = simpleCodec(ComputerBlock::new);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public ComputerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, POWERED); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ComputerBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != TechContent.COMPUTER_ENTITY.get() ? null
                : (l, pos, s, entity) -> ComputerBlockEntity.serverTick(l, pos, s, (ComputerBlockEntity) entity);
    }

    /** On: the screen glimmers now and then. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!state.getValue(POWERED) || random.nextInt(8) != 0) return;
        Direction front = state.getValue(FACING);
        double across = (random.nextDouble() - 0.5) * 0.5;
        level.addParticle(net.minecraft.core.particles.ParticleTypes.GLOW, pos.getX() + 0.5 + front.getStepX() * 0.55 + across * Math.abs(front.getStepZ()),
                pos.getY() + 0.5 + random.nextDouble() * 0.4, pos.getZ() + 0.5 + front.getStepZ() * 0.55 + across * Math.abs(front.getStepX()), 0, 0, 0);
    }

    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                                          net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof ProcessorItem)) return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ComputerBlockEntity computer) {
            net.minecraft.world.item.ItemStack old = computer.install(stack);
            stack.consume(1, player);
            if (!old.isEmpty() && !player.addItem(old)) player.drop(old, false);
            player.displayClientMessage(Component.translatable("computer.ucdm.processor.installed", computer.processor().getHoverName()), true);
        }
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof ComputerBlockEntity computer) || !(player instanceof net.minecraft.server.level.ServerPlayer server))
            return InteractionResult.sidedSuccess(level.isClientSide);
        if (player.isShiftKeyDown() && !computer.processor().isEmpty()) {   // take the processor out
            net.minecraft.world.item.ItemStack old = computer.eject();
            if (!player.addItem(old)) player.drop(old, false);
            player.displayClientMessage(Component.translatable("computer.ucdm.processor.removed"), true);
            return InteractionResult.SUCCESS;
        }
        if (computer.tier() == null) { player.displayClientMessage(Component.translatable("computer.ucdm.no_processor"), true); return InteractionResult.SUCCESS; }
        if (!computer.online()) { player.displayClientMessage(Component.translatable("computer.ucdm.no_energy"), true); return InteractionResult.SUCCESS; }
        MachineSounds.open(level, pos);
        computer.findDevices();
        computer.sendState(server, "open");
        return InteractionResult.SUCCESS;
    }
    /** The processor stays in the computer's block entity: it drops when the computer is broken. */
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ComputerBlockEntity computer && !computer.processor().isEmpty())
            net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, computer.processor().copy());
        super.onRemove(state, level, pos, newState, moved);
    }
}
