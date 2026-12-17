package net.megonha.ucdm.tech;

import java.util.List;
import java.util.function.Supplier;
import net.megonha.ucdm.material.Materials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Megalomania Reactor's core, kept by the master block of the formed 2x2x2 cube ({@link ReactorBlock}). With forge
 * energy it fuses one ingot each of titanium, tungsten, californium and ultracarbon and a block of meganium into one
 * niobium ingot, leaving one {@link TechContent#NUCLEAR_WASTE nuclear waste} in its waste container. Pipes and hoppers
 * can take the niobium and the waste out from any face. If the waste container fills up ({@value #WASTE_LIMIT}) the
 * reactor stops and starts a meltdown: an alarm for {@value #MELTDOWN_TICKS} ticks, cancelled if the waste is taken
 * out in time; otherwise it blows up and leaves a radioactive cloud.
 */
public class ReactorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUTS = 5, OUTPUT = 5, WASTE = 6, SLOTS = 7;
    public static final int CAPACITY = 20_000_000, RECEIVE = 60_000, USAGE = 3_000, TICKS = 500, WASTE_LIMIT = 16, MELTDOWN_TICKS = 200;
    public static final float BLAST = 10;
    /** What each input slot takes, in slot order. */
    public static final List<Supplier<? extends Item>> INGREDIENTS = List.of(Materials.TITANIUM_INGOT, Materials.TUNGSTEN_INGOT, Materials.CALIFORNIUM_INGOT,
            Materials.ULTRACARBON_INGOT, Materials.MEGANIUM_BLOCK_ITEM);
    private static final DustParticleOptions GLOW = new DustParticleOptions(new Vector3f(0.45F, 1.0F, 0.35F), 1.4F),
            ALARM = new DustParticleOptions(new Vector3f(1.0F, 0.15F, 0.1F), 1.6F);

    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, RECEIVE, 0, this::setChanged);
    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot < INPUTS ? stack.is(INGREDIENTS.get(slot).get()) : slot == OUTPUT ? stack.is(Materials.NIOBIUM_INGOT.get()) : stack.is(TechContent.NUCLEAR_WASTE.get());
        }
        @Override public int getSlotLimit(int slot) { return slot == WASTE ? WASTE_LIMIT : 64; }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    /** What pipes and hoppers see: each ingredient goes into its own slot; the niobium and the waste come out. */
    private final IItemHandler automation = new IItemHandler() {
        @Override public int getSlots() { return SLOTS; }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return slot < INPUTS ? items.insertItem(slot, stack, simulate) : stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return slot >= OUTPUT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot < INPUTS && items.isItemValid(slot, stack); }
    };
    private int progress, usage, meltdown;

    public ReactorBlockEntity(BlockPos pos, BlockState state) { super(TechContent.REACTOR_ENTITY.get(), pos, state); }

    public EnergyBuffer energy() { return energy; }
    public ItemStackHandler items() { return items; }
    public IItemHandler automation() { return automation; }
    public int progress() { return progress; }
    public int waste() { return items.getStackInSlot(WASTE).getCount(); }
    /** Ticks left before it blows (0 when there is no meltdown). */
    public int meltdown() { return meltdown; }
    /**
     * The block's state as the world has it. The block that completes the cube forms it from inside its own placement,
     * so for a moment its block entity is handed the loose state it was placed with; the world's is always right.
     */
    private BlockState state() { return level != null ? level.getBlockState(worldPosition) : getBlockState(); }
    /** True for the block that keeps the reactor's insides: the north-west bottom corner of a formed cube. */
    public boolean master() {
        BlockState state = state();
        return state.getBlock() instanceof ReactorBlock && state.getValue(ReactorBlock.FORMED) && state.getValue(ReactorBlock.PART) == 0;
    }
    /** The master of the cube this block belongs to (null while the cube is not formed). */
    public @Nullable ReactorBlockEntity core() {
        BlockState state = state();
        if (level == null || !(state.getBlock() instanceof ReactorBlock) || !state.getValue(ReactorBlock.FORMED)) return null;
        return level.getBlockEntity(ReactorBlock.origin(worldPosition, state)) instanceof ReactorBlockEntity core && core.master() ? core : null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ReactorBlockEntity reactor) { if (reactor.master()) reactor.tick(level, pos); }

    private boolean loaded() {
        for (int slot = 0; slot < INPUTS; slot++) if (items.getStackInSlot(slot).isEmpty()) return false;
        return true;
    }
    private boolean fits() {
        ItemStack out = items.getStackInSlot(OUTPUT);
        return out.isEmpty() || out.getCount() < out.getMaxStackSize();
    }
    private Vec3 middle() { return Vec3.atLowerCornerOf(worldPosition).add(1, 1, 1); }

    private void tick(Level level, BlockPos pos) {
        Vec3 c = middle();
        if (waste() >= WASTE_LIMIT) {
            // The waste container is full: meltdown. Emptying it in time stops the countdown.
            if (meltdown == 0) {
                meltdown = MELTDOWN_TICKS;
                level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.BLOCKS, 2, 0.5F);
            }
            meltdown--;
            if (level instanceof ServerLevel server) {
                if (meltdown % 20 == 0) {
                    server.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 3, 0.5F);
                    server.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 3, 0.7F);
                }
                server.sendParticles(ALARM, c.x, c.y + 0.5, c.z, 3, 1.1, 1.1, 1.1, 0);
                server.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1.1, c.z, 2, 0.8, 0.1, 0.8, 0.02);
                if (meltdown % 5 == 0) server.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 6, 1.1, 1.1, 1.1, 0.2);
            }
            if (meltdown <= 0) { explode(level, c); return; }
            usage = 0; setLit(level, true); setChanged();
            return;
        }
        if (meltdown > 0) {   // averted
            meltdown = 0;
            level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5F, 1.2F);
        }
        boolean ready = loaded() && fits();
        boolean working = ready && energy.getEnergyStored() >= USAGE;
        usage = 0;
        if (working) {
            energy.take(USAGE);
            usage = USAGE;
            progress++;
            if (level instanceof ServerLevel server && progress % 20 == 1) {
                server.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.6F, 0.5F);
                server.sendParticles(GLOW, c.x, c.y + 1.05, c.z, 8, 0.6, 0.05, 0.6, 0.02);
            }
            if (progress >= TICKS) {
                progress = 0;
                for (int slot = 0; slot < INPUTS; slot++) items.extractItem(slot, 1, false);
                ItemStack out = items.getStackInSlot(OUTPUT);
                if (out.isEmpty()) items.setStackInSlot(OUTPUT, new ItemStack(Materials.NIOBIUM_INGOT.get())); else { out.grow(1); items.setStackInSlot(OUTPUT, out); }
                ItemStack waste = items.getStackInSlot(WASTE);
                if (waste.isEmpty()) items.setStackInSlot(WASTE, new ItemStack(TechContent.NUCLEAR_WASTE.get())); else { waste.grow(1); items.setStackInSlot(WASTE, waste); }
                if (level instanceof ServerLevel server) {
                    server.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1, 0.8F);
                    server.playSound(null, c.x, c.y, c.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1, 0.6F);
                    server.sendParticles(ParticleTypes.FLASH, c.x, c.y + 1.1, c.z, 1, 0, 0, 0, 0);
                    server.sendParticles(GLOW, c.x, c.y + 1.1, c.z, 40, 0.8, 0.3, 0.8, 0.05);
                }
            }
            setChanged();
        } else if (!ready && progress > 0) { progress = 0; setChanged(); }
        setLit(level, working);
    }
    /** Every block of the cube shows the core's light. */
    private void setLit(Level level, boolean lit) {
        if (state().getValue(ReactorBlock.LIT) == lit) return;
        for (int part = 0; part < 8; part++) {
            BlockPos other = worldPosition.offset(part & 1, part >> 1 & 1, part >> 2 & 1);
            BlockState state = level.getBlockState(other);
            if (state.getBlock() instanceof ReactorBlock && state.getValue(ReactorBlock.FORMED)) level.setBlock(other, state.setValue(ReactorBlock.LIT, lit), 3);
        }
    }
    /** Too much waste: the whole reactor goes up, and the waste spreads as a poisonous cloud. */
    private void explode(Level level, Vec3 c) {
        items.setStackInSlot(WASTE, ItemStack.EMPTY);   // the waste is what blew up
        meltdown = 0;
        for (int part = 7; part >= 0; part--) {   // the casing is blast-proof, so the reactor tears itself apart first
            BlockPos other = worldPosition.offset(part & 1, part >> 1 & 1, part >> 2 & 1);
            if (level.getBlockState(other).getBlock() instanceof ReactorBlock) level.removeBlock(other, false);
        }
        level.explode(null, c.x, c.y, c.z, BLAST, true, Level.ExplosionInteraction.BLOCK);
        AreaEffectCloud cloud = new AreaEffectCloud(level, c.x, c.y - 1, c.z);
        cloud.setRadius(7); cloud.setDuration(600); cloud.setRadiusPerTick(-7F / 600); cloud.setWaitTime(10);
        cloud.setParticle(GLOW);
        cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1));
        cloud.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
        level.addFreshEntity(cloud);
    }

    // --- menu ---
    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() & 0xFFFF; case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> CAPACITY & 0xFFFF; case 3 -> CAPACITY >>> 16;
                case 4 -> progress; case 5 -> TICKS; case 6 -> usage;
                case 7 -> waste(); case 8 -> meltdown;
                default -> 0;
            };
        }
        @Override public void set(int index, int value) { }
        @Override public int getCount() { return MachineMenu.DATA_SLOTS; }
    };
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachineMenu(id, inventory, worldPosition, MachineMenu.Kind.REACTOR, items, data);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("Progress", progress);
        tag.putInt("Meltdown", meltdown);
        tag.put("Items", items.serializeNBT(registries));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("Energy"));
        progress = tag.getInt("Progress");
        meltdown = tag.getInt("Meltdown");
        if (tag.contains("Items")) items.deserializeNBT(registries, tag.getCompound("Items"));
    }
}
