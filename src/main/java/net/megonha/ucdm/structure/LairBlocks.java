package net.megonha.ucdm.structure;

import net.megonha.ucdm.UCDM;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What the nests and open fields of the great beasts are made of: the Megaloraptors' green crystals and the Ankers' fossilized armour (the neon of the Sauronyx and the glass a Shogalla melts are liquids, {@link net.megonha.ucdm.fluid.Liquids}). Textures by
 * Recursos/cristais/gerar_cristais.py and Recursos/estruturas/gerar_texturas.py.
 */
public final class LairBlocks {
    private LairBlocks() { }
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    /** The crystals shine less than the light that stops the spawners next to them (8). */
    public static final DeferredBlock<Block> GREEN_CRYSTAL = BLOCKS.registerSimpleBlock("green_crystal_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.EMERALD).strength(1.5F).sound(SoundType.AMETHYST).requiresCorrectToolForDrops().lightLevel(state -> 6));
    public static final DeferredBlock<AmethystClusterBlock> GREEN_CLUSTER = BLOCKS.register("green_crystal_cluster", () -> new AmethystClusterBlock(11, 3,
            BlockBehaviour.Properties.of().mapColor(MapColor.EMERALD).strength(1.5F).sound(SoundType.AMETHYST_CLUSTER).forceSolidOn().noOcclusion().pushReaction(PushReaction.DESTROY).lightLevel(state -> 5)));
    public static final DeferredBlock<Block> FOSSIL_ARMOR = BLOCKS.registerSimpleBlock("fossil_armor",
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.XYLOPHONE).strength(2.5F, 6).sound(SoundType.BONE_BLOCK).requiresCorrectToolForDrops());
    /** What the cluster breaks into, as amethyst does. */
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> GREEN_SHARD = ITEMS.registerSimpleItem("green_crystal_shard");
    static {
        for (DeferredBlock<?> block : java.util.List.of(GREEN_CRYSTAL, GREEN_CLUSTER, FOSSIL_ARMOR)) ITEMS.registerSimpleBlockItem(block);
    }

    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); }
}
