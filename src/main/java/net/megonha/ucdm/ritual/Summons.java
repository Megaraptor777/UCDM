package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Three more bosses that can be called in survival: Dryoskel (the hunted jungle, {@link DryoskelCall}), Xal'thurion
 * (the {@link ForbiddenBookItem Forbidden Book}) and Monochromatic (the end of the rainbow, {@link RainbowCall}).
 */
public final class Summons {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    public static final DeferredItem<ForbiddenBookItem> FORBIDDEN_BOOK = ITEMS.register("forbidden_book",
            () -> new ForbiddenBookItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredBlock<PrismaticPedestalBlock> PRISMATIC_PEDESTAL = BLOCKS.register("prismatic_pedestal",
            () -> new PrismaticPedestalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(-1, 3_600_000).noLootTable()
                    .sound(SoundType.AMETHYST).lightLevel(state -> 12).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> PRISMATIC_PEDESTAL_ITEM = ITEMS.registerSimpleBlockItem(PRISMATIC_PEDESTAL, new Item.Properties().rarity(Rarity.EPIC));

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, UCDM.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<RainbowEntity>> RAINBOW = ENTITIES.register("rainbow",
            () -> EntityType.Builder.<RainbowEntity>of(RainbowEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSummon()
                    .clientTrackingRange(16).updateInterval(200).build("ucdm:rainbow"));

    private Summons() { }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DryoskelCall::killed);
        NeoForge.EVENT_BUS.addListener(DryoskelCall::playerTick);
        NeoForge.EVENT_BUS.addListener(ForbiddenBookItem::lootTables);
        NeoForge.EVENT_BUS.addListener(RainbowCall::levelTick);
        NeoForge.EVENT_BUS.addListener(RainbowCall::playerTick);
    }
}
