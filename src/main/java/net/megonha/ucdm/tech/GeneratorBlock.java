package net.megonha.ucdm.tech;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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

/** The four UCDM generators: a steel machine whose front lights up while it makes energy. A click opens its panel. */
public class GeneratorBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private final GeneratorBlockEntity.Tier tier;
    private final MapCodec<GeneratorBlock> codec;

    public GeneratorBlock(GeneratorBlockEntity.Tier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.codec = simpleCodec(p -> new GeneratorBlock(tier, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }
    public GeneratorBlockEntity.Tier tier() { return tier; }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return codec; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new GeneratorBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != TechContent.GENERATOR_ENTITY.get() ? null
                : (l, pos, s, entity) -> GeneratorBlockEntity.serverTick(l, pos, s, (GeneratorBlockEntity) entity);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof GeneratorBlockEntity generator) {
            server.openMenu(generator, buf -> { buf.writeBlockPos(pos); buf.writeEnum(MachineMenu.Kind.of(tier)); });
            MachineSounds.open(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof GeneratorBlockEntity generator && generator.items() != null)
            Block.popResource(level, pos, generator.items().getStackInSlot(0).copy());
        super.onRemove(state, level, pos, newState, moved);
    }

    private static void sound(Level level, BlockPos pos, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, net.minecraft.sounds.SoundSource.BLOCKS, volume, pitch, false);
    }

    /** Running: fire and smoke (combustion), lava bubbling (geothermal), sparks and a hum (fusion), each with its sound. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        Direction front = state.getValue(FACING);
        double x = pos.getX() + 0.5 + front.getStepX() * 0.52, y = pos.getY() + 0.3 + random.nextDouble() * 0.4, z = pos.getZ() + 0.5 + front.getStepZ() * 0.52;
        switch (tier) {
            case COMBUSTION -> { if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 0, 0.03, 0);
                if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
                if (random.nextInt(10) == 0) sound(level, pos, SoundEvents.FURNACE_FIRE_CRACKLE, 0.8F, 0.9F + random.nextFloat() * 0.2F); }
            case GEOTHERMAL -> { if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 0, 0, 0);
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.01, 0);
                if (random.nextInt(12) == 0) sound(level, pos, SoundEvents.LAVA_POP, 0.4F, 0.8F + random.nextFloat() * 0.3F);
                if (random.nextInt(60) == 0) sound(level, pos, SoundEvents.LAVA_AMBIENT, 0.3F, 0.8F); }
            case FUSION -> { if (random.nextInt(2) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, front.getStepX() * 0.05, 0.02, front.getStepZ() * 0.05);
                if (random.nextInt(5) == 0) level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 0, 0.02, 0);
                if (random.nextInt(40) == 0) sound(level, pos, SoundEvents.BEACON_AMBIENT, 0.35F, 1.4F); }
            case NUCLEAR -> { if (random.nextInt(2) == 0) level.addParticle(ParticleTypes.GLOW, x, y, z, front.getStepX() * 0.03, 0.02, front.getStepZ() * 0.03);
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 0, 0.05, 0);
                if (random.nextInt(30) == 0) sound(level, pos, SoundEvents.CONDUIT_AMBIENT, 0.4F, 1.6F); }
        }
    }
}
