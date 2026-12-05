package net.megonha.ucdm.tech;

import java.util.List;
import java.util.function.Supplier;
import net.megonha.ucdm.material.Materials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A press: a machine that takes one of each of four ingredients and, with forge energy, makes one ingot of a material
 * nothing else makes. Each input slot takes only its own ingredient; hoppers and pipes put them in (each into its slot)
 * and take the ingot out. There are two:
 * <ul>
 * <li>the {@link Press#TUNGSTEN tungsten compressor}: titanium, platinum, cobalt and adamantite into tungsten;</li>
 * <li>the {@link Press#CALIFORNIUM nuclear combiner}: tungsten, a lightning ingot, glowstone dust and uranium into
 * californium;</li>
 * <li>the {@link Press#ULTRACARBON carbon transformer} (Boss Update, built from a blueprint found in the Black Fire
 * Rock Cave): californium, a carbon ingot, netherite scrap and a diamond into ultracarbon.</li>
 * </ul>
 */
public class PressBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUTS = 4, OUTPUT = 4, SLOTS = 5;

    public enum Press {
        TUNGSTEN(MachineMenu.Kind.COMPRESSOR, List.of(Materials.TITANIUM_INGOT, Materials.PLATINUM_INGOT, Materials.COBALT_INGOT, Materials.ADAMANTITE_INGOT),
                Materials.TUNGSTEN_INGOT, 200_000, 2_000, 100, 200),
        CALIFORNIUM(MachineMenu.Kind.COMBINER, List.of(Materials.TUNGSTEN_INGOT, Materials.LIGHTNING_INGOT, () -> Items.GLOWSTONE_DUST, Materials.URANIUM_INGOT),
                Materials.CALIFORNIUM_INGOT, 1_000_000, 8_000, 400, 300),
        ULTRACARBON(MachineMenu.Kind.TRANSFORMER, List.of(Materials.CALIFORNIUM_INGOT, Materials.CARBON_INGOT, () -> Items.NETHERITE_SCRAP, () -> Items.DIAMOND),
                Materials.ULTRACARBON_INGOT, 4_000_000, 25_000, 1_200, 400);
        public final MachineMenu.Kind kind;
        /** What each input slot takes, in slot order. */
        public final List<Supplier<? extends Item>> inputs;
        public final Supplier<? extends Item> output;
        public final int capacity, receive, usage, ticks;
        Press(MachineMenu.Kind kind, List<Supplier<? extends Item>> inputs, Supplier<? extends Item> output, int capacity, int receive, int usage, int ticks) {
            this.kind = kind; this.inputs = inputs; this.output = output; this.capacity = capacity; this.receive = receive; this.usage = usage; this.ticks = ticks;
        }
        public BlockEntityType<PressBlockEntity> type() {
            return switch (this) { case TUNGSTEN -> TechContent.TUNGSTEN_COMPRESSOR_ENTITY.get(); case CALIFORNIUM -> TechContent.NUCLEAR_COMBINER_ENTITY.get();
                case ULTRACARBON -> TechContent.CARBON_TRANSFORMER_ENTITY.get(); };
        }
        public static @Nullable Press of(MachineMenu.Kind kind) {
            for (Press press : values()) if (press.kind == kind) return press;
            return null;
        }
    }

    private final Press press;
    private final EnergyBuffer energy;
    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot < OUTPUT && stack.is(press.inputs.get(slot).get()); }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    /** What pipes and hoppers see: each ingredient goes into its own slot, the ingot comes out. */
    private final IItemHandler automation = new IItemHandler() {
        @Override public int getSlots() { return SLOTS; }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return slot < OUTPUT ? items.insertItem(slot, stack, simulate) : stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return slot == OUTPUT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return items.isItemValid(slot, stack); }
    };
    private int progress, usage;

    public PressBlockEntity(BlockPos pos, BlockState state) {
        this(state.getBlock() instanceof PressBlock block ? block.press() : Press.TUNGSTEN, pos, state);
    }
    private PressBlockEntity(Press press, BlockPos pos, BlockState state) {
        super(press.type(), pos, state);
        this.press = press;
        this.energy = new EnergyBuffer(press.capacity, press.receive, 0, this::setChanged);
    }

    public Press press() { return press; }
    public EnergyBuffer energy() { return energy; }
    public ItemStackHandler items() { return items; }
    public IItemHandler automation() { return automation; }
    public int progress() { return progress; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PressBlockEntity press) { press.tick(level, pos, state); }

    private boolean loaded() {
        for (int slot = 0; slot < OUTPUT; slot++) if (items.getStackInSlot(slot).isEmpty()) return false;
        return true;
    }
    private boolean fits() {
        ItemStack out = items.getStackInSlot(OUTPUT);
        return out.isEmpty() || out.is(press.output.get()) && out.getCount() < out.getMaxStackSize();
    }
    private void tick(Level level, BlockPos pos, BlockState state) {
        boolean ready = loaded() && fits();
        boolean working = ready && energy.getEnergyStored() >= press.usage;
        usage = 0;
        if (working) {
            energy.take(press.usage);
            usage = press.usage;
            progress++;
            if (level instanceof ServerLevel server && progress % 20 == 1) {   // the machine labouring under the load
                server.playSound(null, pos, press == Press.TUNGSTEN ? SoundEvents.PISTON_EXTEND : SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.3F, 0.5F);
                server.sendParticles(press == Press.TUNGSTEN ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 4, 0.25, 0.05, 0.25, 0.05);
            }
            if (progress >= press.ticks) {
                progress = 0;
                for (int slot = 0; slot < OUTPUT; slot++) items.extractItem(slot, 1, false);
                ItemStack out = items.getStackInSlot(OUTPUT);
                if (out.isEmpty()) items.setStackInSlot(OUTPUT, new ItemStack(press.output.get()));
                else { out.grow(1); items.setStackInSlot(OUTPUT, out); }
                if (level instanceof ServerLevel server) {   // done: a clang (or a resonant chime) and a flash
                    SoundEvent done = press == Press.TUNGSTEN ? SoundEvents.ANVIL_LAND : SoundEvents.BEACON_POWER_SELECT;
                    server.playSound(null, pos, done, SoundSource.BLOCKS, 0.6F, press == Press.TUNGSTEN ? 0.6F : 1.4F);
                    server.sendParticles(ParticleTypes.FLASH, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
                    server.sendParticles(press == Press.TUNGSTEN ? ParticleTypes.LAVA : ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 6, 0.2, 0.05, 0.2, 0.02);
                }
            }
            setChanged();
        } else if (!ready && progress > 0) { progress = 0; setChanged(); }
        if (state.getValue(PressBlock.LIT) != working) level.setBlock(pos, state.setValue(PressBlock.LIT, working), 3);
    }

    // --- menu ---
    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() & 0xFFFF; case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> press.capacity & 0xFFFF; case 3 -> press.capacity >>> 16;
                case 4 -> progress; case 5 -> press.ticks; case 6 -> usage;
                default -> 0;
            };
        }
        @Override public void set(int index, int value) { }
        @Override public int getCount() { return MachineMenu.DATA_SLOTS; }
    };
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachineMenu(id, inventory, worldPosition, press.kind, items, data);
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
