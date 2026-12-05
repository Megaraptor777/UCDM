package net.megonha.ucdm.tech;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The UCDM battery block. Its glass gauge shows how full it is ({@link #CHARGE} 0–4). A click with a terminal (or
 * anything else that holds energy) puts it on the charger; an empty-handed click opens the panel.
 */
public class BatteryBlock extends Block implements EntityBlock {
    public static final MapCodec<BatteryBlock> CODEC = simpleCodec(BatteryBlock::new);
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 4);

    public BatteryBlock(Properties properties) { super(properties); registerDefaultState(stateDefinition.any().setValue(CHARGE, 0)); }
    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(CHARGE); }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BatteryBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != TechContent.BATTERY_ENTITY.get() ? null
                : (l, pos, s, entity) -> BatteryBlockEntity.serverTick(l, pos, s, (BatteryBlockEntity) entity);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BatteryBlockEntity battery) || !battery.items().getStackInSlot(0).isEmpty()
                || !battery.items().isItemValid(0, stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            battery.items().setStackInSlot(0, stack.split(1));
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1, 1.3F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof BatteryBlockEntity battery) {
            server.openMenu(battery, buf -> { buf.writeBlockPos(pos); buf.writeEnum(MachineMenu.Kind.BATTERY); });
            MachineSounds.open(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BatteryBlockEntity battery)
            Block.popResource(level, pos, battery.items().getStackInSlot(0).copy());
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Charged: now and then a spark jumps off the terminals on top; full, the gauge glimmers. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        int charge = state.getValue(CHARGE);
        if (charge > 0 && random.nextInt(12 - charge * 2) == 0)
            level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 1.02,
                    pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, 0.03, 0);
        if (charge == 4 && random.nextInt(6) == 0)
            level.addParticle(net.minecraft.core.particles.ParticleTypes.WAX_OFF, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0, 0);
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BatteryBlockEntity battery
                ? (int) Math.ceil(15.0 * battery.energy().getEnergyStored() / BatteryBlockEntity.CAPACITY) : 0;
    }
}
