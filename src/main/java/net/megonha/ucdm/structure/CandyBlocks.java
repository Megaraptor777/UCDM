package net.megonha.ucdm.structure;

import net.megonha.ucdm.UCDM;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the MM's candy house is made of: gingerbread walls, icing and candy canes. Textures by Recursos/estruturas/gerar_texturas.py. */
public final class CandyBlocks {
    private CandyBlocks() { }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    public static final DeferredBlock<Block> GINGERBREAD = BLOCKS.registerSimpleBlock("gingerbread_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1, 2).sound(SoundType.MUD_BRICKS));
    public static final DeferredBlock<Block> ICING = BLOCKS.registerSimpleBlock("icing_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.6F).sound(SoundType.HONEY_BLOCK));
    public static final DeferredBlock<RotatedPillarBlock> CANDY_CANE = BLOCKS.register("candy_cane_block", () -> new RotatedPillarBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(1, 2).sound(SoundType.CALCITE)));
    public static final DeferredItem<BlockItem> GINGERBREAD_ITEM = ITEMS.registerSimpleBlockItem(GINGERBREAD);
    public static final DeferredItem<BlockItem> ICING_ITEM = ITEMS.registerSimpleBlockItem(ICING);
    public static final DeferredItem<BlockItem> CANDY_CANE_ITEM = ITEMS.registerSimpleBlockItem(CANDY_CANE);

    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); }
}
