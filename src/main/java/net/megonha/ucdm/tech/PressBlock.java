package net.megonha.ucdm.tech;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
 * A press ({@link PressBlockEntity}): the tungsten compressor, a heavy steel press whose front glows white-hot while it
 * works, or the nuclear combiner, a shielded chamber whose window glows a radioactive yellow.
 */
public class PressBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private final PressBlockEntity.Press press;
    private final MapCodec<PressBlock> codec;

    public PressBlock(PressBlockEntity.Press press, Properties properties) {
        super(properties);
        this.press = press;
        this.codec = simpleCodec(p -> new PressBlock(press, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }
    public PressBlockEntity.Press press() { return press; }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return codec; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PressBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != press.type() ? null : (l, pos, s, entity) -> PressBlockEntity.serverTick(l, pos, s, (PressBlockEntity) entity);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof PressBlockEntity machine) {
            server.openMenu(machine, buf -> { buf.writeBlockPos(pos); buf.writeEnum(press.kind); });
            MachineSounds.open(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof PressBlockEntity machine)
            for (int i = 0; i < machine.items().getSlots(); i++) Block.popResource(level, pos, machine.items().getStackInSlot(i).copy());
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Working: the compressor hisses steam and spits sparks; the combiner hums and sheds motes of yellow light. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        double x = pos.getX() + 0.3 + random.nextDouble() * 0.4, z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
        if (press == PressBlockEntity.Press.TUNGSTEN) {
            if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.WHITE_SMOKE, x, pos.getY() + 1.02, z, 0, 0.04, 0);
            if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5, pos.getY() + 1.02, pos.getZ() + 0.5, (random.nextDouble() - 0.5) * 0.1, 0.05, (random.nextDouble() - 0.5) * 0.1);
            if (random.nextInt(14) == 0)
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.4F, 0.6F, false);
        } else {
            if (random.nextInt(2) == 0) level.addParticle(ParticleTypes.GLOW, x, pos.getY() + 1.02, z, 0, 0.03, 0);
            if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, pos.getY() + 0.5, z, 0, 0.02, 0);
            if (random.nextInt(30) == 0)
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.35F, 1.7F, false);
        }
    }
}
