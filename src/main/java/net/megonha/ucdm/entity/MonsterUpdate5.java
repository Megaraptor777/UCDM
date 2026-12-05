package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.megonha.ucdm.block.PepperCropBlock;
import net.megonha.ucdm.block.StrawberryCropBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Monster Update V (Vegetoscos): the Snakarrot, the Pipimentox and the Morangoceratops, with the pepper and the
 * strawberry they leave behind.
 */
public final class MonsterUpdate5 {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);

    // Sizes: the Snakarrot and the Pipimentox are drawn at twice their models' size; the Morangoceratops at 2.992 times
    // (its length, and its hitbox, are 64% of the Bananosaurus's: 20% smaller than it, then 20% smaller again in 0.18.2).
    public static final DeferredHolder<EntityType<?>, EntityType<SnakarrotEntity>> SNAKARROT = ENTITIES.register("snakarrot",
            () -> EntityType.Builder.of(SnakarrotEntity::new, MobCategory.MONSTER).sized(1.4F, 6.0F).eyeHeight(5.4F).clientTrackingRange(12).build("ucdm:snakarrot"));
    public static final DeferredHolder<EntityType<?>, EntityType<PipimentoxEntity>> PIPIMENTOX = ENTITIES.register("pipimentox",
            () -> EntityType.Builder.of(PipimentoxEntity::new, MobCategory.MONSTER).sized(2.2F, 6.8F).eyeHeight(5.6F).fireImmune().clientTrackingRange(12).build("ucdm:pipimentox"));
    public static final DeferredHolder<EntityType<?>, EntityType<MorangoceratopsEntity>> MORANGOCERATOPS = ENTITIES.register("morangoceratops",
            () -> EntityType.Builder.of(MorangoceratopsEntity::new, MobCategory.CREATURE).sized(2.688F, 4.84F).eyeHeight(3.68F).clientTrackingRange(16).build("ucdm:morangoceratops"));

    public static final DeferredItem<DeferredSpawnEggItem> SNAKARROT_EGG = egg("snakarrot", SNAKARROT);
    public static final DeferredItem<DeferredSpawnEggItem> PIPIMENTOX_EGG = egg("pipimentox", PIPIMENTOX);
    public static final DeferredItem<DeferredSpawnEggItem> MORANGOCERATOPS_EGG = egg("morangoceratops", MORANGOCERATOPS);
    private static DeferredItem<DeferredSpawnEggItem> egg(String name, DeferredHolder<EntityType<?>, ? extends EntityType<? extends net.minecraft.world.entity.Mob>> type) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    }

    /** Both are planted like carrots, each the seed of its own crop. */
    public static final DeferredBlock<PepperCropBlock> PEPPER_CROP = BLOCKS.register("peppers",
            () -> new PepperCropBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CARROTS)));
    public static final DeferredBlock<StrawberryCropBlock> STRAWBERRY_CROP = BLOCKS.register("strawberries",
            () -> new StrawberryCropBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CARROTS)));
    /** The Pipimentox's pepper and the Morangoceratops's strawberry: food, and planted on farmland. */
    public static final DeferredItem<Item> PEPPER = ITEMS.register("pepper", () -> new ItemNameBlockItem(PEPPER_CROP.get(), new Item.Properties().food(new FoodProperties.Builder()
            .nutrition(3).saturationModifier(0.4F).build())));
    public static final DeferredItem<Item> STRAWBERRY = ITEMS.register("strawberry", () -> new ItemNameBlockItem(STRAWBERRY_CROP.get(), new Item.Properties().food(new FoodProperties.Builder()
            .nutrition(2).saturationModifier(0.4F).fast().build())));

    private MonsterUpdate5() { }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus); ITEMS.register(bus); BLOCKS.register(bus);
        bus.addListener(MonsterUpdate5::attributes);
        bus.addListener(MonsterUpdate5::spawnPlacements);
        NeoForge.EVENT_BUS.addListener(MonsterUpdate5::dismount);
    }

    public static void tabItems(CreativeModeTab.Output output) { output.accept(PEPPER.get()); output.accept(STRAWBERRY.get()); }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(SNAKARROT.get(), SnakarrotEntity.createAttributes().build());
        event.put(PIPIMENTOX.get(), PipimentoxEntity.createAttributes().build());
        event.put(MORANGOCERATOPS.get(), MorangoceratopsEntity.createAttributes().build());
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var op = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        var ground = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        event.register(SNAKARROT.get(), SpawnPlacementTypes.ON_GROUND, ground, SnakarrotEntity::canSpawn, op);
        event.register(PIPIMENTOX.get(), SpawnPlacementTypes.ON_GROUND, ground, PipimentoxEntity::canSpawn, op);
        event.register(MORANGOCERATOPS.get(), SpawnPlacementTypes.ON_GROUND, ground, MorangoceratopsEntity::canSpawn, op);
    }

    /** Whoever is impaled on a Morangoceratops's horns, or held up by a Pipimentox, cannot just climb off. */
    private static void dismount(EntityMountEvent event) {
        if (!event.isDismounting() || event.getLevel().isClientSide()) return;
        var mount = event.getEntityBeingMounted();
        if (mount instanceof MorangoceratopsEntity morango && morango.isAlive() && morango.holds(event.getEntityMounting())) event.setCanceled(true);
        if (mount instanceof PipimentoxEntity pipimentox && pipimentox.isAlive() && pipimentox.holds(event.getEntityMounting())) event.setCanceled(true);
    }
}
