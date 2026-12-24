package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Three more bosses that can be called in survival: Dryoskel (the Poisoned Sapling, {@link DryoskelCall}), Xal'thurion
 * (the {@link ForbiddenBookItem Forbidden Book}) and Monochromatic (the {@link ColorlessStatueBlock Colorless Statue}).
 */
public final class Summons {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    public static final DeferredItem<ForbiddenBookItem> FORBIDDEN_BOOK = ITEMS.register("forbidden_book",
            () -> new ForbiddenBookItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredBlock<ColorlessStatueBlock> COLORLESS_STATUE = BLOCKS.register("colorless_statue",
            () -> new ColorlessStatueBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.5F, 6).requiresCorrectToolForDrops()
                    .sound(SoundType.STONE).lightLevel(state -> state.getValue(ColorlessStatueBlock.AWAKENING) ? 13 : 0).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> COLORLESS_STATUE_ITEM = ITEMS.registerSimpleBlockItem(COLORLESS_STATUE, new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, UCDM.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ColorlessStatueBlockEntity>> COLORLESS_STATUE_ENTITY = BLOCK_ENTITIES.register("colorless_statue",
            () -> BlockEntityType.Builder.of(ColorlessStatueBlockEntity::new, COLORLESS_STATUE.get()).build(null));

    private Summons() { }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); BLOCK_ENTITIES.register(bus);
        NeoForge.EVENT_BUS.addListener(DryoskelCall::potionImpact);
        NeoForge.EVENT_BUS.addListener(DryoskelCall::tick);
        NeoForge.EVENT_BUS.addListener(ForbiddenBookItem::lootTables);
    }
}
