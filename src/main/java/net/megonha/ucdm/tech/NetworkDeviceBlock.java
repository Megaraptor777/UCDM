package net.megonha.ucdm.tech;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * A device the UCDM computer finds nearby (up to {@value ComputerBlockEntity#DEVICE_REACH} blocks away): the Wi-Fi
 * Router, which puts it on the messages network, or the Map Tracker, which gives it the GPS and the map within
 * 10,000 blocks of the tracker. Other Side's router and tracker work the same way when that mod is installed.
 */
public class NetworkDeviceBlock extends HorizontalDirectionalBlock {
    public enum Kind { ROUTER, TRACKER }
    private static final VoxelShape ROUTER_SHAPE = box(3, 0, 4, 13, 9, 12), TRACKER_SHAPE = box(3, 0, 3, 13, 13, 13);
    private static final DustParticleOptions SIGNAL = new DustParticleOptions(new Vector3f(0.3F, 0.85F, 1F), 0.6F),
            BEACON = new DustParticleOptions(new Vector3f(1F, 0.3F, 0.25F), 0.6F);
    private final Kind kind;
    public final MapCodec<NetworkDeviceBlock> codec;

    public NetworkDeviceBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        this.codec = simpleCodec(p -> new NetworkDeviceBlock(kind, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }
    public Kind kind() { return kind; }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return codec; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return kind == Kind.ROUTER ? ROUTER_SHAPE : TRACKER_SHAPE; }
    /** The router's antennas give off a faint signal; the tracker's dish blinks red now and then. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (kind == Kind.ROUTER && random.nextInt(3) == 0)
            level.addParticle(SIGNAL, pos.getX() + 0.25 + random.nextInt(2) * 0.5, pos.getY() + 0.6 + random.nextDouble() * 0.2, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.3, 0, 0.02, 0);
        else if (kind == Kind.TRACKER && random.nextInt(6) == 0) level.addParticle(BEACON, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 0, 0, 0);
    }
}
