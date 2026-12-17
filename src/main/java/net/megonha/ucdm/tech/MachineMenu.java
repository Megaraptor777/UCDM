package net.megonha.ucdm.tech;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The panel of a UCDM machine: its energy, what it is doing and its slots above the player's inventory. The combustion
 * generator has a fuel slot, the battery a charging slot, the crusher an input and an output slot, the tungsten
 * compressor and the nuclear combiner four input slots and an output (see {@link PressBlockEntity}); the nuclear
 * generator, like the combustion one, a fuel slot.
 */
public class MachineMenu extends AbstractContainerMenu {
    public static final int DATA_SLOTS = 9, SLOT_X = 80, SLOT_Y = 44;
    /** The Megalomania Reactor: five ingredients, the arrow, the niobium; its waste container up in the corner. */
    public static final int REACTOR_IN_X = 30, REACTOR_ARROW_X = 123, REACTOR_ARROW_W = 10, REACTOR_OUT_X = 144, REACTOR_WASTE_X = 152, REACTOR_WASTE_Y = 18;
    /** The crusher's slots, either side of its progress arrow. */
    public static final int CRUSHER_IN_X = 62, CRUSHER_OUT_X = 116, ARROW_X = 84, ARROW_W = 24;
    /** The compressor's four metals in a row, then its arrow and the tungsten. */
    public static final int COMPRESSOR_IN_X = 36, COMPRESSOR_ARROW_X = 112, COMPRESSOR_ARROW_W = 16, COMPRESSOR_OUT_X = 138;
    public enum Kind {
        COMBUSTION(1), GEOTHERMAL(0), FUSION(0), BATTERY(1), CRUSHER(2), COMPRESSOR(5), NUCLEAR(1), COMBINER(5), TRANSFORMER(5), REACTOR(ReactorBlockEntity.SLOTS);
        public final int slots;
        Kind(int slots) { this.slots = slots; }
        public boolean slot() { return slots > 0; }
        /** The four-ingredient machines (tungsten compressor, nuclear combiner, carbon transformer). */
        public boolean press() { return this == COMPRESSOR || this == COMBINER || this == TRANSFORMER; }
        static Kind of(GeneratorBlockEntity.Tier tier) {
            return switch (tier) { case COMBUSTION -> COMBUSTION; case GEOTHERMAL -> GEOTHERMAL; case FUSION -> FUSION; case NUCLEAR -> NUCLEAR; };
        }
    }

    private final Kind kind;
    private final BlockPos pos;
    private final ContainerData data;
    private final @Nullable IItemHandler handler;

    /** Client side: the slots and numbers are filled in by the server. */
    public MachineMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), buf.readEnum(Kind.class), null, new SimpleContainerData(DATA_SLOTS));   // arguments are read left to right
    }

    public MachineMenu(int id, Inventory inventory, BlockPos pos, Kind kind, @Nullable IItemHandler handler, ContainerData data) {
        super(TechContent.MACHINE_MENU.get(), id);
        this.kind = kind;
        this.pos = pos;
        this.data = data;
        this.handler = kind.slot() ? (handler != null ? handler : new ItemStackHandler(kind.slots)) : null;
        if (kind == Kind.CRUSHER) {
            addSlot(new SlotItemHandler(this.handler, CrusherBlockEntity.INPUT, CRUSHER_IN_X, SLOT_Y));
            addSlot(new SlotItemHandler(this.handler, CrusherBlockEntity.OUTPUT, CRUSHER_OUT_X, SLOT_Y) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }   // dust only comes out
            });
        } else if (kind.press()) {
            for (int i = 0; i < PressBlockEntity.OUTPUT; i++) addSlot(new SlotItemHandler(this.handler, i, COMPRESSOR_IN_X + i * 18, SLOT_Y));
            addSlot(new SlotItemHandler(this.handler, PressBlockEntity.OUTPUT, COMPRESSOR_OUT_X, SLOT_Y) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }   // only the ingot comes out
            });
        } else if (kind == Kind.REACTOR) {
            for (int i = 0; i < ReactorBlockEntity.INPUTS; i++) addSlot(new SlotItemHandler(this.handler, i, REACTOR_IN_X + i * 18, SLOT_Y));
            addSlot(new SlotItemHandler(this.handler, ReactorBlockEntity.OUTPUT, REACTOR_OUT_X, SLOT_Y) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }   // only the niobium comes out
            });
            addSlot(new SlotItemHandler(this.handler, ReactorBlockEntity.WASTE, REACTOR_WASTE_X, REACTOR_WASTE_Y) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }   // the waste only comes out
            });
        } else if (this.handler != null) addSlot(new SlotItemHandler(this.handler, 0, SLOT_X, SLOT_Y));
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        addDataSlots(data);
    }

    public Kind kind() { return kind; }
    public int energy() { return (data.get(0) & 0xFFFF) | (data.get(1) & 0xFFFF) << 16; }
    public int capacity() { return (data.get(2) & 0xFFFF) | (data.get(3) & 0xFFFF) << 16; }
    /**
     * Generators: fuel ticks left and the whole fuel's ticks. Batteries: FE taken in and given out last tick. Crusher:
     * ticks spent on the current item and ticks per item.
     */
    public int first() { return data.get(4); }
    public int second() { return data.get(5); }
    /** Generators: FE made last tick. Crusher: FE used last tick. */
    public int rate() { return data.get(6); }
    /** Megalomania Reactor: waste in its container, and ticks left before it blows (0 = no meltdown). */
    public int waste() { return data.get(7); }
    public int meltdown() { return data.get(8); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (handler == null) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        int machine = kind.slots;
        if (index < machine) { if (!moveItemStackTo(stack, machine, slots.size(), true)) return ItemStack.EMPTY; }
        else if (kind.press()) { if (!moveItemStackTo(stack, 0, PressBlockEntity.OUTPUT, false)) return ItemStack.EMPTY; }
        else if (kind == Kind.REACTOR) { if (!moveItemStackTo(stack, 0, ReactorBlockEntity.INPUTS, false)) return ItemStack.EMPTY; }
        else if (!handler.isItemValid(0, stack) || !moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        if (index < machine) slot.onTake(player, stack);
        return copy;
    }

    @Override public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) != null && player.distanceToSqr(pos.getCenter()) <= 64;
    }
}
