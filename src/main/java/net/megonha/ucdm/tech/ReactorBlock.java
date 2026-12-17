package net.megonha.ucdm.tech;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * One block of the Megalomania Reactor. Eight of them placed as a 2x2x2 cube join into a single machine: each takes
 * its {@link #PART} (bit 0 east, bit 1 up, bit 2 south) and the eight draw one big reactor between them. The block at
 * the lowest north-west corner is the master that keeps the items, the energy and the waste
 * ({@link ReactorBlockEntity}); the others hand pipes, cables and players over to it. Breaking any block splits the
 * cube back into loose blocks.
 */
public class ReactorBlock extends Block implements EntityBlock {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 7);
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final DustParticleOptions GLOW = new DustParticleOptions(new Vector3f(0.45F, 1.0F, 0.35F), 1.2F);

    public ReactorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(FORMED, false).setValue(LIT, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(PART, FORMED, LIT); }

    /** The master's position for a block of a formed reactor. */
    public static BlockPos origin(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        return pos.offset(-(part & 1), -(part >> 1 & 1), -(part >> 2 & 1));
    }
    private boolean loose(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(this) && !state.getValue(FORMED);
    }
    /** Looks for a whole 2x2x2 cube of loose reactor blocks around pos and joins it. */
    public boolean tryForm(Level level, BlockPos pos) {
        for (int ox = 0; ox <= 1; ox++) for (int oy = 0; oy <= 1; oy++) for (int oz = 0; oz <= 1; oz++) {
            BlockPos origin = pos.offset(-ox, -oy, -oz);
            boolean whole = true;
            for (int part = 0; part < 8 && whole; part++) whole = loose(level, origin.offset(part & 1, part >> 1 & 1, part >> 2 & 1));
            if (!whole) continue;
            for (int part = 0; part < 8; part++)
                level.setBlock(origin.offset(part & 1, part >> 1 & 1, part >> 2 & 1), defaultBlockState().setValue(PART, part).setValue(FORMED, true), 3);
            double cx = origin.getX() + 1, cy = origin.getY() + 1, cz = origin.getZ() + 1;
            level.playSound(null, cx, cy, cz, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 0.6F);
            level.playSound(null, cx, cy, cz, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1, 0.5F);
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                server.sendParticles(GLOW, cx, cy, cz, 60, 1.1, 1.1, 1.1, 0);
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 30, 1.1, 1.1, 1.1, 0.1);
            }
            return true;
        }
        return false;
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!level.isClientSide && !old.is(this) && !state.getValue(FORMED)) tryForm(level, pos);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof ReactorBlockEntity reactor)   // only the master holds anything
                for (int i = 0; i < reactor.items().getSlots(); i++) Block.popResource(level, pos, reactor.items().getStackInSlot(i).copy());
            if (state.getValue(FORMED)) {
                BlockPos origin = origin(pos, state);
                for (int part = 0; part < 8; part++) {
                    BlockPos other = origin.offset(part & 1, part >> 1 & 1, part >> 2 & 1);
                    if (other.equals(pos)) continue;
                    if (part == 0 && level.getBlockEntity(other) instanceof ReactorBlockEntity core)   // the core spills what it held
                        for (int i = 0; i < core.items().getSlots(); i++) {
                            Block.popResource(level, other, core.items().getStackInSlot(i).copy());
                            core.items().setStackInSlot(i, net.minecraft.world.item.ItemStack.EMPTY);
                        }
                    BlockState rest = level.getBlockState(other);
                    if (rest.is(this) && rest.getValue(FORMED)) level.setBlock(other, defaultBlockState(), 3);
                }
                level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1, 0.6F);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ReactorBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != TechContent.REACTOR_ENTITY.get() ? null : (l, pos, s, entity) -> ReactorBlockEntity.serverTick(l, pos, s, (ReactorBlockEntity) entity);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        if (!state.getValue(FORMED)) {
            server.displayClientMessage(Component.translatable("tech.ucdm.reactor.incomplete").withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.CONSUME;
        }
        BlockPos origin = origin(pos, state);
        if (level.getBlockEntity(origin) instanceof ReactorBlockEntity reactor) {
            server.openMenu(reactor, buf -> { buf.writeBlockPos(origin); buf.writeEnum(MachineMenu.Kind.REACTOR); });
            MachineSounds.open(level, pos);
        }
        return InteractionResult.CONSUME;
    }

    /** Working: green motes and steam rise from the top; in a meltdown it smokes and sparks everywhere. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(FORMED) || !state.getValue(LIT) || (state.getValue(PART) >> 1 & 1) == 0) return;
        double x = pos.getX() + random.nextDouble(), z = pos.getZ() + random.nextDouble();
        if (random.nextInt(3) == 0) level.addParticle(GLOW, x, pos.getY() + 1.05, z, 0, 0.03, 0);
        if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.WHITE_SMOKE, x, pos.getY() + 1.05, z, 0, 0.05, 0);
        if (state.getValue(PART) == 2 && random.nextInt(25) == 0)
            level.playLocalSound(pos.getX() + 1, pos.getY(), pos.getZ() + 1, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5F, 0.6F, false);
    }
}
