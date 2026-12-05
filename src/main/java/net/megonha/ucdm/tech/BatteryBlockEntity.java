package net.megonha.ucdm.tech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The UCDM battery: stores {@value #CAPACITY} FE, takes energy from any side and hands it to every neighbour that is
 * not a battery or a generator (the computer, the supercomputer, other mods' machines). Its slot charges anything that
 * holds forge energy, such as the UCDM terminal. The charge is kept in the item when the battery is broken.
 */
public class BatteryBlockEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 1_000_000, TRANSFER = 4_000;
    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, TRANSFER, TRANSFER, this::changed);
    private final ItemStackHandler items = new ItemStackHandler(1) {
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            IEnergyStorage storage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            return storage != null && storage.canReceive();
        }
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private int in, out, stored;

    public BatteryBlockEntity(BlockPos pos, BlockState state) { super(TechContent.BATTERY_ENTITY.get(), pos, state); }

    public EnergyBuffer energy() { return energy; }
    public ItemStackHandler items() { return items; }
    /** Fill level shown on the block, 0 (empty) to 4 (full). */
    public static int level(int energy) { return energy <= 0 ? 0 : Math.min(4, 1 + energy * 4 / (CAPACITY + 1)); }

    private void changed() { setChanged(); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BatteryBlockEntity battery) { battery.tick(level, pos, state); }

    private void tick(Level level, BlockPos pos, BlockState state) {
        int before = energy.getEnergyStored();
        in = Math.max(0, before - stored);   // what arrived since the last tick
        ItemStack stack = items.getStackInSlot(0);
        IEnergyStorage item = stack.isEmpty() ? null : stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (item != null && item.canReceive()) energy.take(item.receiveEnergy(Math.min(TRANSFER, energy.getEnergyStored()), false));
        energy.push(level, pos, TRANSFER, other -> level.getBlockEntity(other) instanceof BatteryBlockEntity || level.getBlockEntity(other) instanceof GeneratorBlockEntity);
        stored = energy.getEnergyStored();
        out = Math.max(0, before - stored);
        int fill = level(stored);
        int was = state.getValue(BatteryBlock.CHARGE);
        if (was != fill) {
            level.setBlock(pos, state.setValue(BatteryBlock.CHARGE, fill), 3);
            // Each mark of the gauge chimes, higher as it fills; empty, it powers down.
            if (fill == 0) MachineSounds.power(level, pos, false);
            else level.playSound(null, pos, fill > was ? net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME : net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_HIT,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.7F + fill * 0.2F);
        }
    }

    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() & 0xFFFF; case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> CAPACITY & 0xFFFF; case 3 -> CAPACITY >>> 16;
                case 4 -> Math.min(in, Short.MAX_VALUE); case 5 -> Math.min(out, Short.MAX_VALUE);
                default -> 0;
            };
        }
        @Override public void set(int index, int value) { }
        @Override public int getCount() { return MachineMenu.DATA_SLOTS; }
    };
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachineMenu(id, inventory, worldPosition, MachineMenu.Kind.BATTERY, items, data);
    }

    // The charge travels with the item: the loot table copies ucdm:energy, and placing the item restores it.
    @Override protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(TechContent.ENERGY.get(), energy.getEnergyStored());
    }
    @Override protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        energy.set(input.getOrDefault(TechContent.ENERGY.get(), 0));
        stored = energy.getEnergyStored();
    }
    @Override public void removeComponentsFromTag(CompoundTag tag) { tag.remove("Energy"); }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.put("Items", items.serializeNBT(registries));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("Energy"));
        stored = energy.getEnergyStored();
        if (tag.contains("Items")) items.deserializeNBT(registries, tag.getCompound("Items"));
    }
}
