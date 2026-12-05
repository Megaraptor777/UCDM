package net.megonha.ucdm.tech;

import net.megonha.ucdm.material.Crushing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The crusher: grinds ores into dust with forge energy ({@value #USAGE} FE/t, {@value #TICKS} ticks per item). A raw
 * ore gives two dusts, an ore block one (see {@link Crushing}). Hoppers and pipes put ores in from any side and take
 * the dust out.
 */
public class CrusherBlockEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 50_000, RECEIVE = 1_000, USAGE = 20, TICKS = 100;
    public static final int INPUT = 0, OUTPUT = 1;
    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, RECEIVE, 0, this::setChanged);
    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == INPUT && Crushing.crushable(stack); }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    /** What pipes and hoppers see: ores go in, dust comes out. */
    private final IItemHandler automation = new IItemHandler() {
        @Override public int getSlots() { return 2; }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return slot == INPUT ? items.insertItem(slot, stack, simulate) : stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return slot == OUTPUT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == INPUT && items.isItemValid(slot, stack); }
    };
    private int progress, usage;

    public CrusherBlockEntity(BlockPos pos, BlockState state) { super(TechContent.CRUSHER_ENTITY.get(), pos, state); }

    public EnergyBuffer energy() { return energy; }
    public ItemStackHandler items() { return items; }
    public IItemHandler automation() { return automation; }
    public int progress() { return progress; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CrusherBlockEntity crusher) { crusher.tick(level, pos, state); }

    private void tick(Level level, BlockPos pos, BlockState state) {
        ItemStack input = items.getStackInSlot(INPUT);
        ItemStack result = Crushing.result(input);
        boolean working = !result.isEmpty() && fits(result) && energy.getEnergyStored() >= USAGE;
        usage = 0;
        if (working) {
            energy.take(USAGE);
            usage = USAGE;
            progress++;
            if (level instanceof ServerLevel server && progress % 10 == 1) {   // grinding: rock grit spraying out of the top
                server.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.35F, 0.6F + level.random.nextFloat() * 0.2F);
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, input), pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 4, 0.2, 0.05, 0.2, 0.06);
            }
            if (progress >= TICKS) {
                progress = 0;
                input.shrink(1);
                items.setStackInSlot(INPUT, input.isEmpty() ? ItemStack.EMPTY : input);
                ItemStack out = items.getStackInSlot(OUTPUT);
                if (out.isEmpty()) items.setStackInSlot(OUTPUT, result.copy()); else { out.grow(result.getCount()); items.setStackInSlot(OUTPUT, out); }
                if (level instanceof ServerLevel server) {   // the last crunch, and a puff of dust
                    server.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 0.7F, 0.7F);
                    server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, result), pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 10, 0.25, 0.05, 0.25, 0.1);
                    server.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 3, 0.2, 0.02, 0.2, 0.01);
                }
            }
            setChanged();
        } else if (result.isEmpty() && progress > 0) { progress = 0; setChanged(); }
        if (state.getValue(CrusherBlock.LIT) != working) level.setBlock(pos, state.setValue(CrusherBlock.LIT, working), 3);
    }
    private boolean fits(ItemStack result) {
        ItemStack out = items.getStackInSlot(OUTPUT);
        return out.isEmpty() || ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize();
    }

    // --- menu ---
    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() & 0xFFFF; case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> CAPACITY & 0xFFFF; case 3 -> CAPACITY >>> 16;
                case 4 -> progress; case 5 -> TICKS; case 6 -> usage;
                default -> 0;
            };
        }
        @Override public void set(int index, int value) { }
        @Override public int getCount() { return MachineMenu.DATA_SLOTS; }
    };
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachineMenu(id, inventory, worldPosition, MachineMenu.Kind.CRUSHER, items, data);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("Progress", progress);
        tag.put("Items", items.serializeNBT(registries));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("Energy"));
        progress = tag.getInt("Progress");
        if (tag.contains("Items")) items.deserializeNBT(registries, tag.getCompound("Items"));
    }
}
