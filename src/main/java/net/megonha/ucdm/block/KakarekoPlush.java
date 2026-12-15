package net.megonha.ucdm.block;

import com.mojang.serialization.MapCodec;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Kakareko plush (0.33.0): a little stuffed Kakareko, sewn from black wool around an Eye of Ender (the model comes
 * from the author's Bad Dreamer II). It is a block: it sits facing whoever placed it, sounds like wool, and squeaks
 * and squashes flat when someone squeezes it (right click). Left near a bed, it calls Kakareko into the sleeper's
 * dream, but only when the sleeper carries a Nightmare Catcher (see NightmareRealm).
 */
public final class KakarekoPlush {
    private KakarekoPlush() { }

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, UCDM.MODID);

    /** Ticks the squeeze takes: squashed in the first third, then springing back with a small wobble. */
    public static final int SQUEEZE_TICKS = 8;
    static final int SQUEEZE_EVENT = 1;

    public static final DeferredBlock<PlushBlock> BLOCK = BLOCKS.register("kakareko_plush", () -> new PlushBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLACK).strength(0.8F).sound(SoundType.WOOL).noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.register("kakareko_plush", () -> new BlockItem(BLOCK.get(), new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlushBlockEntity>> BLOCK_ENTITY = BLOCK_ENTITIES.register("kakareko_plush",
            () -> BlockEntityType.Builder.of(PlushBlockEntity::new, BLOCK.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUEAK = SOUNDS.register("kakareko_plush_squeak",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "kakareko_plush_squeak")));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); BLOCK_ENTITIES.register(bus); SOUNDS.register(bus);
    }

    /** True if a Kakareko plush sits within 4 blocks sideways and 2 up or down of the given spot (a bed). */
    public static boolean near(Level level, BlockPos bed) {
        for (BlockPos pos : BlockPos.betweenClosed(bed.offset(-4, -2, -4), bed.offset(4, 2, 4)))
            if (level.getBlockState(pos).is(BLOCK.get())) return true;
        return false;
    }

    public static class PlushBlock extends HorizontalDirectionalBlock implements EntityBlock {
        public static final MapCodec<PlushBlock> CODEC = simpleCodec(PlushBlock::new);
        private static final VoxelShape SHAPE = Block.box(3.5, 0, 3.5, 12.5, 11, 12.5);

        public PlushBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
        }
        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
        /** It sits looking back at whoever put it down. */
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PlushBlockEntity(pos, state); }

        /** A squeeze: the squeak (pitch varies a little) and, on every client nearby, the squash. */
        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            level.playSound(null, pos, SQUEAK.get(), SoundSource.BLOCKS, 1, 0.9F + level.random.nextFloat() * 0.25F);
            level.blockEvent(pos, this, SQUEEZE_EVENT, 0);
            level.gameEvent(player, GameEvent.BLOCK_ACTIVATE, pos);
            return InteractionResult.CONSUME;
        }
        @Override protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
            BlockEntity entity = level.getBlockEntity(pos);
            return entity != null && entity.triggerEvent(id, param);
        }
    }

    public static class PlushBlockEntity extends BlockEntity {
        /** Game time of the last squeeze, client side only (the animation needs nothing saved). */
        public long squeezedAt = Long.MIN_VALUE / 2;

        public PlushBlockEntity(BlockPos pos, BlockState state) { super(BLOCK_ENTITY.get(), pos, state); }

        @Override public boolean triggerEvent(int id, int param) {
            if (id != SQUEEZE_EVENT) return super.triggerEvent(id, param);
            if (level != null) squeezedAt = level.getGameTime();
            return true;
        }

        /** How squashed the plush is (0 resting, 1 flattest) and its springy overshoot after, for a time in ticks. */
        public float squash(float partialTick) {
            if (level == null) return 0;
            float t = (level.getGameTime() - squeezedAt + partialTick) / SQUEEZE_TICKS;
            if (t < 0 || t >= 1) return 0;
            if (t < 0.3F) return t / 0.3F;                                                    // pressed flat
            float back = (t - 0.3F) / 0.7F;                                                   // springs back past rest, and settles
            return (float) (Math.cos(back * Math.PI * 1.5) * (1 - back));
        }
    }
}
