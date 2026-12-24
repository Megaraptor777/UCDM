package net.megonha.ucdm.ritual;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * The Colorless Statue: Monochromatic carved in stone and californium nuggets, one block long. Each of the seven dyes paints
 * its crests of that colour, in any order; with the last one the stone cracks and he comes out ({@link ColorlessStatueBlockEntity}).
 */
public class ColorlessStatueBlock extends BaseEntityBlock {
    public static final MapCodec<ColorlessStatueBlock> CODEC = simpleCodec(ColorlessStatueBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Every colour is on it and the stone is breaking. */
    public static final BooleanProperty AWAKENING = BooleanProperty.create("awakening");
    /** The seven dyes, from the head to the tail, and the paint of each one on the stone. */
    public static final List<DyeColor> DYES = List.of(DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.GREEN, DyeColor.LIGHT_BLUE, DyeColor.BLUE, DyeColor.PURPLE);
    public static final int[] PAINT = {0xE8303C, 0xF47C1C, 0xF4C82C, 0x58D23A, 0x44DCF6, 0x2A6CE8, 0xAE3CFF};
    public static final int ALL = 127, BARE = 0x8E8E91;
    /** Inside the block he sits on its diagonal, so that he fits as large as possible: this many degrees past the block's facing. */
    private static final float DIAGONAL = 46;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 8, 16), Block.box(1, 8, 1, 15, 16, 15));

    public ColorlessStatueBlock(Properties properties) { super(properties); registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(AWAKENING, false)); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, AWAKENING); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ColorlessStatueBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return state.getValue(AWAKENING) ? createTickerHelper(type, Summons.COLORLESS_STATUE_ENTITY.get(), ColorlessStatueBlockEntity::tick) : null;
    }

    /** Which way he looks, in degrees, in a statue facing that way. */
    public static float gaze(Direction facing) { return facing.toYRot() + DIAGONAL; }
    /** He looks at whoever places it. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction best = Direction.NORTH;
        for (Direction side : Direction.Plane.HORIZONTAL)
            if (Math.abs(Mth.wrapDegrees(gaze(side) - context.getRotation() - 180)) < Math.abs(Mth.wrapDegrees(gaze(best) - context.getRotation() - 180))) best = side;
        return defaultBlockState().setValue(FACING, best);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int colour = stack.getItem() instanceof DyeItem dye ? DYES.indexOf(dye.getDyeColor()) : -1;
        if (colour < 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer painter && paint((ServerLevel) level, pos, painter, colour)) stack.consume(1, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    /** With an empty hand: which colours are still missing. */
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof ColorlessStatueBlockEntity statue && !statue.awakening()) {
            MutableComponent missing = Component.empty(); boolean first = true;
            for (int i = 0; i < DYES.size(); i++) if ((statue.painted() & 1 << i) == 0) {
                if (!first) missing.append(", ");
                missing.append(Component.translatable("color.minecraft." + DYES.get(i).getName()).withColor(PAINT[i])); first = false;
            }
            player.displayClientMessage(Component.translatable("message.ucdm.statue.missing", missing), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    /** Puts that colour on it; the last one is only taken if he may come. Returns whether the dye was used. */
    public static boolean paint(ServerLevel level, BlockPos pos, ServerPlayer painter, int colour) {
        if (!(level.getBlockEntity(pos) instanceof ColorlessStatueBlockEntity statue) || statue.awakening()) return false;
        if ((statue.painted() & 1 << colour) != 0) { tell(painter, "message.ucdm.statue.already_painted", ChatFormatting.GRAY); return false; }
        if ((statue.painted() | 1 << colour) == ALL && !statue.mayAwaken(level, painter)) return false;
        statue.paint(colour);
        level.sendParticles(dust(colour, 1), pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 24, 0.3, 0.2, 0.3, 0);
        level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, 1);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, (float) Math.pow(2, Integer.bitCount(statue.painted()) / 7.0) * 0.7F);
        if (statue.painted() == ALL) statue.awaken(level, painter);
        return true;
    }
    static void tell(ServerPlayer player, String message, ChatFormatting colour) { player.displayClientMessage(Component.translatable(message).withStyle(colour), true); }
    static DustParticleOptions dust(int colour, float size) {
        int rgb = PAINT[Math.floorMod(colour, PAINT.length)];
        return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F), size);
    }

    /** Once the stone is breaking nobody can stop it. */
    @Override protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) { return state.getValue(AWAKENING) ? 0 : super.getDestroyProgress(state, player, level, pos); }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && level instanceof ServerLevel server) server.destroyBlockProgress(ColorlessStatueBlockEntity.crackId(pos), pos, -1);
        super.onRemove(state, level, pos, next, moved);
    }
    /** Motes of the colours it already has. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof ColorlessStatueBlockEntity statue) || statue.painted() == 0) return;
        int colour = random.nextInt(DYES.size());
        if ((statue.painted() & 1 << colour) == 0) return;
        level.addParticle(dust(colour, 0.7F), pos.getX() + 0.15 + random.nextDouble() * 0.7, pos.getY() + 0.6 + random.nextDouble() * 0.4, pos.getZ() + 0.15 + random.nextDouble() * 0.7, 0, 0.03, 0);
        if (statue.awakening()) level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, random.nextGaussian() * 0.08, 0.08, random.nextGaussian() * 0.08);
    }
}
