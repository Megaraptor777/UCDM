package net.megonha.ucdm.trap;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A cage on the ground: set and waiting, shut (with a creature inside or not), or bent by one too big for it until somebody straightens it. */
public class CageTrapBlock extends HorizontalDirectionalBlock implements EntityBlock, SimpleWaterloggedBlock {
    public enum Stage implements StringRepresentable {
        OPEN, SHUT, BENT;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED, WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape FLOOR = Block.box(0, 0, 0, 16, 2, 16), BENT = Block.box(0, 0, 0, 16, 9, 16);
    public final CageTraps.Tier tier;

    public CageTrapBlock(CageTraps.Tier tier, Properties properties) {
        super(properties); this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(STAGE, Stage.OPEN).setValue(POWERED, false).setValue(WATERLOGGED, false));
    }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return simpleCodec(properties -> new CageTrapBlock(tier, properties)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, STAGE, POWERED, WATERLOGGED); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CageTrapBlockEntity(pos, state); }
    @SuppressWarnings("unchecked")
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        BlockEntityTicker<CageTrapBlockEntity> ticker = level.isClientSide ? CageTrapBlockEntity::clientTick : CageTrapBlockEntity::serverTick;
        return type == CageTraps.BLOCK_ENTITY.get() ? (BlockEntityTicker<T>) ticker : null;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(STAGE, CageTrapItem.occupied(context.getItemInHand()) ? Stage.SHUT : Stage.OPEN)
                .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos())).setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (placer != null && level.getBlockEntity(pos) instanceof CageTrapBlockEntity cage) cage.setBy(placer);
    }
    @Override protected FluidState getFluidState(BlockState state) { return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state); }
    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos from) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level)); return super.updateShape(state, side, other, level, pos, from);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return state.getValue(STAGE) == Stage.BENT ? BENT : Shapes.block(); }
    /** Set, only its floor is in the way: anything walks in, or over it. */
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(STAGE)) { case OPEN -> FLOOR; case SHUT -> Shapes.block(); case BENT -> BENT; };
    }
    @Override protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.empty(); }
    @Override protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.empty(); }
    @Override protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1; }
    @Override protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return !state.getValue(WATERLOGGED); }

    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level instanceof ServerLevel server && state.getValue(STAGE) == Stage.OPEN && entity instanceof Mob mob && mob.isAlive() && level.getBlockEntity(pos) instanceof CageTrapBlockEntity cage) cage.stepped(server, mob);
    }
    /** Something to eat goes into a cage that is set; with anything else in the hand it is as with an empty one. */
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(STAGE) != Stage.OPEN || !CageTraps.bait(stack) || !(level.getBlockEntity(pos) instanceof CageTrapBlockEntity cage) || !cage.bait().isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) { cage.setBait(stack.copyWithCount(1)); stack.consume(1, player); level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1, 0.8F); }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    /** Takes the bait out of a set one, straightens a bent one, sets an empty one and opens one with a creature inside. */
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CageTrapBlockEntity cage) || state.getValue(STAGE) == Stage.OPEN && cage.bait().isEmpty()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        switch (state.getValue(STAGE)) {
            case OPEN -> { ItemStack bait = cage.bait(); cage.setBait(ItemStack.EMPTY); if (!player.addItem(bait)) player.drop(bait, false); level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1, 0.8F); }
            case BENT -> { level.setBlockAndUpdate(pos, state.setValue(STAGE, Stage.OPEN)); cage.setBy(player); level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6F, 1.3F); }
            case SHUT -> {
                if (!cage.occupied()) { level.setBlockAndUpdate(pos, state.setValue(STAGE, Stage.OPEN)); cage.setBy(player); level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1, 0.8F); }
                else if (!cage.release(server)) { player.displayClientMessage(net.minecraft.network.chat.Component.translatable("block.ucdm.cage_trap.no_room"), true); level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1, 0.7F); }
            }
        }
        return InteractionResult.CONSUME;
    }
    /** A redstone signal lets the creature out. */
    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!(level instanceof ServerLevel server)) return;
        boolean power = level.hasNeighborSignal(pos); if (power == state.getValue(POWERED)) return;
        level.setBlock(pos, state.setValue(POWERED, power), 2);
        if (power && level.getBlockEntity(pos) instanceof CageTrapBlockEntity cage && cage.occupied()) cage.release(server);
    }
    /** Not even in creative is a creature lost with its cage. */
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof CageTrapBlockEntity cage && cage.occupied()) {
            ItemStack stack = new ItemStack(this); stack.applyComponents(cage.collectComponents());
            ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack); item.setDefaultPickUpDelay(); level.addFreshEntity(item);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!now.is(this) && level.getBlockEntity(pos) instanceof CageTrapBlockEntity cage && !cage.bait().isEmpty()) popResource(level, pos, cage.bait());
        super.onRemove(state, level, pos, now, moving);
    }
    @Override protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        BlockEntity entity = level.getBlockEntity(pos); return entity != null && entity.triggerEvent(id, param);
    }
}
