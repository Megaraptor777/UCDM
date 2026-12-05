package net.megonha.ucdm.tech;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * A cable: a thin core that reaches out to every neighbouring cable of its kind and to every block that takes what it
 * carries (energy, or items). Each arm that touches such a block delivers into it, or pulls out of it once set so with
 * the {@link WrenchItem wrench} (shown by a wide flange). How the cables move things is in {@link CableNetwork}.
 */
public class CableBlock extends Block implements EntityBlock {
    /** What a cable does on one face: nothing, joined (to a cable, or a machine it feeds), or pulling items out of it. */
    public enum Side implements StringRepresentable {
        NONE, CONNECTED, EXTRACT;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public enum Kind { ENERGY, ITEM }

    public static final Map<Direction, EnumProperty<Side>> SIDES = Util.make(new EnumMap<>(Direction.class), map -> {
        for (Direction side : Direction.values()) map.put(side, EnumProperty.create(side.getName(), Side.class));
    });
    private static final VoxelShape CORE = box(5, 5, 5, 11, 11, 11);

    private final Kind kind;
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public CableBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        BlockState state = stateDefinition.any();
        for (Direction side : Direction.values()) state = state.setValue(SIDES.get(side), Side.NONE);
        registerDefaultState(state);
        for (BlockState each : stateDefinition.getPossibleStates()) shapes.put(each, shape(each));
    }

    public Kind kind() { return kind; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CableBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != TechContent.CABLE_ENTITY.get() ? null
                : (tickLevel, pos, tickState, cable) -> CableBlockEntity.tick(tickLevel, pos, tickState, (CableBlockEntity) cable);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.values().forEach(builder::add);
    }

    private static VoxelShape shape(BlockState state) {
        VoxelShape shape = CORE;
        for (Direction side : Direction.values()) {
            Side value = state.getValue(SIDES.get(side));
            if (value != Side.NONE) shape = Shapes.or(shape, arm(side, 5, 11, 5));
            if (value == Side.EXTRACT) shape = Shapes.or(shape, arm(side, 4, 12, 2));
        }
        return shape.optimize();
    }
    /** A box {@code depth} pixels deep against the {@code side} face, spanning {@code lo..hi} across it. */
    static VoxelShape arm(Direction side, double lo, double hi, double depth) {
        double[] min = {lo, lo, lo}, max = {hi, hi, hi};
        int axis = side.getAxis().ordinal();
        if (side.getAxisDirection() == Direction.AxisDirection.POSITIVE) { min[axis] = 16 - depth; max[axis] = 16; }
        else { min[axis] = 0; max[axis] = depth; }
        return box(min[0], min[1], min[2], max[0], max[1], max[2]);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shapes.get(state); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }
    /** {@code state} with every face worked out from what is around {@code pos}, keeping the faces that pull. */
    public BlockState connect(BlockState state, Level level, BlockPos pos) {
        for (Direction side : Direction.values()) state = state.setValue(SIDES.get(side), side(level, pos, side, state.getValue(SIDES.get(side))));
        return state;
    }
    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (!(level instanceof Level real)) return state;
        EnumProperty<Side> property = SIDES.get(side);
        return state.setValue(property, side(real, pos, side, state.getValue(property)));
    }

    /** Joined to cables of the same kind and to whatever takes what it carries; a pulling face stays pulling. */
    Side side(Level level, BlockPos pos, Direction side, Side current) {
        BlockPos other = pos.relative(side);
        if (level.getBlockState(other).is(this)) return Side.CONNECTED;
        if (!reaches(level, other, side.getOpposite())) return Side.NONE;
        return current == Side.EXTRACT ? Side.EXTRACT : Side.CONNECTED;
    }
    /** The arm under {@code hit}; on the core, the face that was clicked. */
    public static Direction aimed(BlockPos pos, Vec3 hit, Direction face) {
        Vec3 local = hit.subtract(Vec3.atCenterOf(pos));
        Direction side = Direction.getNearest(local.x, local.y, local.z);
        return Math.abs(local.get(side.getAxis())) < 0.2 ? face : side;
    }
    /**
     * Switches the arm on {@code side} between delivering and pulling and returns its new value, or null when that arm
     * touches nothing it could deliver to or pull from (no block, or another cable).
     */
    @Nullable public Side toggle(Level level, BlockPos pos, BlockState state, Direction side) {
        Side current = state.getValue(SIDES.get(side));
        if (current == Side.NONE || level.getBlockState(pos.relative(side)).is(this)) return null;
        Side next = current == Side.EXTRACT ? Side.CONNECTED : Side.EXTRACT;
        level.setBlock(pos, state.setValue(SIDES.get(side), next), UPDATE_ALL);
        return next;
    }

    private boolean reaches(Level level, BlockPos other, Direction face) {
        return kind == Kind.ENERGY ? level.getCapability(Capabilities.EnergyStorage.BLOCK, other, face) != null
                : level.getCapability(Capabilities.ItemHandler.BLOCK, other, face) != null;
    }
}
