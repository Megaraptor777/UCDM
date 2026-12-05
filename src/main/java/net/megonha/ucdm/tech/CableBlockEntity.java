package net.megonha.ucdm.tech;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The pulling faces of a cable (set with the wrench). An energy cable draws up to {@link CableNetwork#ENERGY_RATE} FE
 * every tick from each block it pulls from; an item cable takes up to {@value #BATCH} items of one kind every
 * {@value #INTERVAL} ticks. Both hand what they take to the blocks the network delivers to.
 */
public class CableBlockEntity extends BlockEntity {
    public static final int INTERVAL = 8, BATCH = 8;
    private int cooldown, turn;

    public CableBlockEntity(BlockPos pos, BlockState state) { super(TechContent.CABLE_ENTITY.get(), pos, state); }

    static void tick(Level level, BlockPos pos, BlockState state, CableBlockEntity cable) {
        boolean energy = state.getBlock() instanceof CableBlock block && block.kind() == CableBlock.Kind.ENERGY;
        if (!energy) {
            if (--cable.cooldown > 0) return;
            cable.cooldown = INTERVAL;
        }
        for (Direction side : Direction.values()) {
            if (state.getValue(CableBlock.SIDES.get(side)) != CableBlock.Side.EXTRACT) continue;
            BlockPos source = pos.relative(side);
            if (energy) {
                IEnergyStorage from = level.getCapability(Capabilities.EnergyStorage.BLOCK, source, side.getOpposite());
                if (from != null && from.canExtract()) pullEnergy(level, pos, source, from);
            } else {
                IItemHandler from = level.getCapability(Capabilities.ItemHandler.BLOCK, source, side.getOpposite());
                if (from == null) continue;
                List<IItemHandler> targets = CableNetwork.itemTargets(level, pos, source);
                if (!targets.isEmpty()) cable.pullItems(level, source, from, targets);
            }
        }
    }

    /** Takes only what the network has room for, so nothing is lost on the way. */
    private static void pullEnergy(Level level, BlockPos pos, BlockPos source, IEnergyStorage from) {
        int offered = from.extractEnergy(CableNetwork.ENERGY_RATE, true);
        if (offered <= 0) return;
        int room = CableNetwork.deliver(level, pos, source, offered, false, true);
        if (room <= 0) return;
        CableNetwork.deliver(level, pos, source, from.extractEnergy(room, false), false, false);
    }

    private void pullItems(Level level, BlockPos source, IItemHandler from, List<IItemHandler> targets) {
        for (int slot = 0; slot < from.getSlots(); slot++) {
            ItemStack offered = from.extractItem(slot, BATCH, true);
            if (offered.isEmpty()) continue;
            for (int i = 0; i < targets.size(); i++) {
                IItemHandler target = targets.get((turn + i) % targets.size());
                int fits = offered.getCount() - ItemHandlerHelper.insertItemStacked(target, offered.copy(), true).getCount();
                if (fits <= 0) continue;
                ItemStack rest = ItemHandlerHelper.insertItemStacked(target, from.extractItem(slot, fits, false), false);
                // Whatever did not fit after all goes back, or falls out if the container changed its mind.
                if (!rest.isEmpty()) rest = ItemHandlerHelper.insertItemStacked(from, rest, false);
                if (!rest.isEmpty()) Containers.dropItemStack(level, source.getX() + 0.5, source.getY() + 0.5, source.getZ() + 0.5, rest);
                turn = (turn + i + 1) % targets.size();
                return;
            }
        }
    }
}
