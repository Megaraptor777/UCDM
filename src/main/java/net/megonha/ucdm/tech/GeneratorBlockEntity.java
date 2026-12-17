package net.megonha.ucdm.tech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A UCDM generator. Each tier makes forge energy its own way and pushes it into every neighbour that takes energy
 * (batteries, the UCDM computer, the Vortex supercomputer, other mods' machines):
 * <ul>
 * <li>{@link Tier#COMBUSTION Combustion}: burns anything a furnace burns, {@value #COMBUSTION_RATE} FE/t while lit;</li>
 * <li>{@link Tier#GEOTHERMAL Geothermal}: {@value #LAVA_RATE} FE/t for each touching lava block and
 * {@value #HEAT_RATE} for each magma block, fire or campfire, no fuel needed;</li>
 * <li>{@link Tier#FUSION Fusion}: a contained Electronite core, {@value #FUSION_RATE} FE/t forever (since 0.37.0;
 * it made 400 before), enough to run the tungsten compressor, the nuclear combiner, the carbon transformer and the
 * Megalomania Reactor together.</li>
 * <li>{@link Tier#NUCLEAR Nuclear}: {@value #NUCLEAR_RATE} FE/t while it burns atomic
 * fuel: uranium, lightning or californium ingots, or any mod's plutonium, polonium or thorium ingots (see
 * {@link #nuclearFuel}).</li>
 * </ul>
 */
public class GeneratorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int COMBUSTION_RATE = 40, LAVA_RATE = 30, HEAT_RATE = 8, FUSION_RATE = 6_000, NUCLEAR_RATE = 400;
    public enum Tier {
        COMBUSTION(100_000, 200), GEOTHERMAL(400_000, 800), FUSION(20_000_000, 16_000), NUCLEAR(2_000_000, 4_000);
        /** The two generators that burn fuel from a slot. */
        public boolean burns() { return this == COMBUSTION || this == NUCLEAR; }
        public final int capacity, output;
        Tier(int capacity, int output) { this.capacity = capacity; this.output = output; }
    }

    private final Tier tier;
    private final EnergyBuffer energy;
    private final ItemStackHandler items = new ItemStackHandler(1) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return tier == Tier.NUCLEAR ? nuclearFuel(stack) > 0 : stack.getBurnTime(RecipeType.SMELTING) > 0; }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private int burn, burnTotal, rate, heatScan = -1;

    public GeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(TechContent.GENERATOR_ENTITY.get(), pos, state);
        tier = state.getBlock() instanceof GeneratorBlock generator ? generator.tier() : Tier.COMBUSTION;
        energy = new EnergyBuffer(tier.capacity, 0, tier.output, this::setChanged);
    }

    public Tier tier() { return tier; }
    public EnergyBuffer energy() { return energy; }
    /** The fuel slot; only the combustion and nuclear generators have one. */
    public @Nullable ItemStackHandler items() { return tier.burns() ? items : null; }

    /**
     * Ticks of fission in one ingot of atomic fuel (0 if it is not one), from the common {@code c:ingots/X} tags so that
     * other mods' metals work too: californium the longest, then plutonium, polonium, uranium and thorium, then the
     * lightning ingot.
     */
    public static int nuclearFuel(ItemStack stack) {
        for (var fuel : NUCLEAR_FUELS) if (stack.is(fuel.getKey())) return fuel.getValue();
        return 0;
    }
    public static final java.util.List<java.util.Map.Entry<net.minecraft.tags.TagKey<net.minecraft.world.item.Item>, Integer>> NUCLEAR_FUELS = java.util.List.of(
            fuel("californium", 48_000), fuel("plutonium", 24_000), fuel("polonium", 18_000), fuel("uranium", 12_000), fuel("thorium", 12_000), fuel("lightning", 6_000));
    private static java.util.Map.Entry<net.minecraft.tags.TagKey<net.minecraft.world.item.Item>, Integer> fuel(String metal, int ticks) {
        return java.util.Map.entry(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ingots/" + metal)), ticks);
    }
    /** FE made in the last tick. */
    public int rate() { return rate; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GeneratorBlockEntity generator) { generator.tick(level, pos, state); }

    private void tick(Level level, BlockPos pos, BlockState state) {
        rate = switch (tier) {
            case COMBUSTION -> burn();
            case GEOTHERMAL -> heat(level, pos);
            case FUSION -> FUSION_RATE;
            case NUCLEAR -> fission();
        };
        if (rate > 0) energy.add(rate);
        energy.push(level, pos, tier.output, other -> false);
        boolean lit = rate > 0;
        if (state.getValue(GeneratorBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(GeneratorBlock.LIT, lit), 3);
            switch (tier) {   // starting up and shutting down
                case COMBUSTION -> level.playSound(null, pos, lit ? net.minecraft.sounds.SoundEvents.FIRECHARGE_USE : net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.4F, lit ? 1.2F : 1.6F);
                case GEOTHERMAL -> level.playSound(null, pos, lit ? net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_LAVA : net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.4F, 0.9F);
                case FUSION, NUCLEAR -> MachineSounds.power(level, pos, lit);
            }
        }
    }

    /** Keeps burning the current fuel; lights the next one only when there is room for what it makes. */
    private int burn() {
        if (burn <= 0) {
            ItemStack fuel = items.getStackInSlot(0);
            int time = fuel.getBurnTime(RecipeType.SMELTING);
            if (time <= 0 || energy.room() < COMBUSTION_RATE) { burnTotal = 0; return 0; }
            burn = burnTotal = time;
            ItemStack remainder = fuel.getCraftingRemainingItem();   // a lava bucket leaves its bucket behind
            fuel.shrink(1);
            if (fuel.isEmpty() && !remainder.isEmpty()) items.setStackInSlot(0, remainder); else items.setStackInSlot(0, fuel);
        }
        burn--;
        setChanged();
        return COMBUSTION_RATE;
    }

    /** Like burning, with atomic fuel. */
    private int fission() {
        if (burn <= 0) {
            ItemStack fuel = items.getStackInSlot(0);
            int time = nuclearFuel(fuel);
            if (time <= 0 || energy.room() < NUCLEAR_RATE) { burnTotal = 0; return 0; }
            burn = burnTotal = time;
            fuel.shrink(1);
            items.setStackInSlot(0, fuel);
        }
        burn--;
        setChanged();
        return NUCLEAR_RATE;
    }

    /** Counted again once a second, since the neighbours rarely change. */
    private int heat(Level level, BlockPos pos) {
        if (heatScan >= 0 && level.getGameTime() % 20 != 0) return heatScan;
        int heat = 0;
        for (Direction side : Direction.values()) {
            BlockPos other = pos.relative(side);
            BlockState neighbour = level.getBlockState(other);
            if (level.getFluidState(other).is(FluidTags.LAVA)) heat += LAVA_RATE;
            else if (neighbour.is(Blocks.MAGMA_BLOCK) || neighbour.is(net.minecraft.tags.BlockTags.FIRE)
                    || neighbour.is(net.minecraft.tags.BlockTags.CAMPFIRES) && neighbour.getValue(net.minecraft.world.level.block.CampfireBlock.LIT)) heat += HEAT_RATE;
        }
        return heatScan = heat;
    }

    // --- menu ---
    /** Energy is split into 16-bit halves: container data travels as shorts. */
    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() & 0xFFFF; case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> tier.capacity & 0xFFFF; case 3 -> tier.capacity >>> 16;
                case 4 -> Math.min(burn, Short.MAX_VALUE); case 5 -> Math.min(burnTotal, Short.MAX_VALUE); case 6 -> rate;
                default -> 0;
            };
        }
        @Override public void set(int index, int value) { }
        @Override public int getCount() { return MachineMenu.DATA_SLOTS; }
    };
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachineMenu(id, inventory, worldPosition, MachineMenu.Kind.of(tier), tier.burns() ? items : null, data);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("Burn", burn); tag.putInt("BurnTotal", burnTotal);
        if (tier.burns()) tag.put("Items", items.serializeNBT(registries));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("Energy"));
        burn = tag.getInt("Burn"); burnTotal = tag.getInt("BurnTotal");
        if (tag.contains("Items")) items.deserializeNBT(registries, tag.getCompound("Items"));
    }
}
