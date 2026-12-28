package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.BananaBunchBlock;
import net.megonha.ucdm.block.BananaSaplingBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Monster Update III: Arkarnis, Arvoris, MM, Bananossauro, Terrashark and Flighter, their drops, the banana tree and
 * the levitation potions brewed from Flighter wing fragments.
 */
public final class MonsterUpdate3 {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister<net.minecraft.world.effect.MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, UCDM.MODID);
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, UCDM.MODID);

    // Sizes: the Bananossauro at 2.8 times its model's size (twice, +40% since 0.18.0); the MM at twice, the Arvoris at 70%.
    public static final DeferredHolder<EntityType<?>, EntityType<ArkarnisEntity>> ARKARNIS = ENTITIES.register("arkarnis",
            () -> EntityType.Builder.of(ArkarnisEntity::new, MobCategory.MONSTER).sized(1.9F, 3.9F).eyeHeight(3.55F).clientTrackingRange(16).build("ucdm:arkarnis"));
    public static final DeferredHolder<EntityType<?>, EntityType<ArvorisEntity>> ARVORIS = ENTITIES.register("arvoris",
            () -> EntityType.Builder.of(ArvorisEntity::new, MobCategory.MONSTER).sized(0.8F, 1.8F).eyeHeight(1.65F).clientTrackingRange(16).build("ucdm:arvoris"));
    public static final DeferredHolder<EntityType<?>, EntityType<MmEntity>> MM = ENTITIES.register("mm",
            () -> EntityType.Builder.of(MmEntity::new, MobCategory.MONSTER).sized(2.4F, 3.4F).eyeHeight(2.7F).clientTrackingRange(12).build("ucdm:mm"));
    public static final DeferredHolder<EntityType<?>, EntityType<BananosaurusEntity>> BANANOSAURUS = ENTITIES.register("bananosaurus",
            () -> EntityType.Builder.of(BananosaurusEntity::new, MobCategory.CREATURE).sized(3.4F, 4).eyeHeight(3.8F).clientTrackingRange(16).build("ucdm:bananosaurus"));
    public static final DeferredHolder<EntityType<?>, EntityType<TerrasharkEntity>> TERRASHARK = ENTITIES.register("terrashark",
            () -> EntityType.Builder.of(TerrasharkEntity::new, MobCategory.MONSTER).sized(2.2F, 2.2F).eyeHeight(1.7F).clientTrackingRange(12).build("ucdm:terrashark"));
    public static final DeferredHolder<EntityType<?>, EntityType<FlighterEntity>> FLIGHTER = ENTITIES.register("flighter",
            () -> EntityType.Builder.of(FlighterEntity::new, MobCategory.MONSTER).sized(1.3F, 1.3F).eyeHeight(0.95F).clientTrackingRange(16).build("ucdm:flighter"));

    public static final net.neoforged.neoforge.registries.DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES =
            net.neoforged.neoforge.registries.DeferredRegister.create(Registries.FEATURE, UCDM.MODID);
    /** Wild banana trees on the beaches (0.32.0). */
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, BananaTreeFeature> BANANA_TREE = FEATURES.register("banana_tree", BananaTreeFeature::new);

    public static final DeferredBlock<RotatedPillarBlock> BANANA_STEM = BLOCKS.register("banana_stem",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_LOG).mapColor(MapColor.COLOR_LIGHT_GREEN)));
    public static final DeferredBlock<LeavesBlock> BANANA_LEAVES = BLOCKS.register("banana_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_LEAVES)));
    public static final DeferredBlock<BananaSaplingBlock> BANANA_SAPLING = BLOCKS.register("banana_sapling",
            () -> new BananaSaplingBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_SAPLING)));
    public static final DeferredBlock<BananaBunchBlock> BANANA_BUNCH = BLOCKS.register("banana_bunch",
            () -> new BananaBunchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.3F).sound(SoundType.CROP)
                    .noOcclusion().randomTicks().pushReaction(PushReaction.DESTROY)));

    public static final DeferredItem<Item> ARKARNIS_HIDE = ITEMS.registerSimpleItem("arkarnis_hide");
    /** The Grim Lurker's green-furred hide (0.32.0); tans into leather like the Arkarnis hide. */
    public static final DeferredItem<Item> LURKER_HIDE = ITEMS.registerSimpleItem("lurker_hide");
    public static final DeferredItem<Item> CHEWING_GUM = ITEMS.register("chewing_gum", () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
            .nutrition(2).saturationModifier(0.1F).alwaysEdible().fast().effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 0), 1).build())));
    public static final DeferredItem<Item> BANANA = ITEMS.register("banana", () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
            .nutrition(4).saturationModifier(0.5F).build())));
    public static final DeferredItem<BlockItem> BANANA_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(BANANA_SAPLING);
    public static final DeferredItem<BlockItem> BANANA_STEM_ITEM = ITEMS.registerSimpleBlockItem(BANANA_STEM);
    public static final DeferredItem<BlockItem> BANANA_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(BANANA_LEAVES);
    public static final DeferredItem<Item> WING_FRAGMENT = ITEMS.registerSimpleItem("flighter_wing_fragment");

    public static final DeferredItem<DeferredSpawnEggItem> ARKARNIS_EGG = egg("arkarnis", ARKARNIS);
    public static final DeferredItem<DeferredSpawnEggItem> ARVORIS_EGG = egg("arvoris", ARVORIS);
    public static final DeferredItem<DeferredSpawnEggItem> MM_EGG = egg("mm", MM);
    public static final DeferredItem<DeferredSpawnEggItem> BANANOSAURUS_EGG = egg("bananosaurus", BANANOSAURUS);
    public static final DeferredItem<DeferredSpawnEggItem> TERRASHARK_EGG = egg("terrashark", TERRASHARK);
    public static final DeferredItem<DeferredSpawnEggItem> FLIGHTER_EGG = egg("flighter", FLIGHTER);
    private static DeferredItem<DeferredSpawnEggItem> egg(String name, DeferredHolder<EntityType<?>, ? extends EntityType<? extends net.minecraft.world.entity.Mob>> type) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    }

    public static final DeferredHolder<Potion, Potion> LEVITATION_POTION = POTIONS.register("levitation",
            () -> new Potion("levitation", new MobEffectInstance(MobEffects.LEVITATION, 200)));
    public static final DeferredHolder<Potion, Potion> LONG_LEVITATION_POTION = POTIONS.register("long_levitation",
            () -> new Potion("levitation", new MobEffectInstance(MobEffects.LEVITATION, 600)));

    /** What an Arkarnis's hide brews: its stealth. */
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, StalkEffect> STALK = MOB_EFFECTS.register("stalk", StalkEffect::new);
    public static final DeferredHolder<Potion, Potion> STALK_POTION = POTIONS.register("stalk", () -> new Potion("stalk", new MobEffectInstance(STALK, 3600)));
    public static final DeferredHolder<Potion, Potion> LONG_STALK_POTION = POTIONS.register("long_stalk", () -> new Potion("stalk", new MobEffectInstance(STALK, 9600)));

    private MonsterUpdate3() { }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus); BLOCKS.register(bus); ITEMS.register(bus); MOB_EFFECTS.register(bus); POTIONS.register(bus); FEATURES.register(bus);
        net.megonha.ucdm.block.BananaWood.register(bus);
        bus.addListener(MonsterUpdate3::attributes);
        bus.addListener(MonsterUpdate3::spawnPlacements);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MonsterUpdate3::brewing);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(StalkEffect::onSeen);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(StalkEffect::onDamage);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ARKARNIS.get(), ArkarnisEntity.createAttributes().build());
        event.put(ARVORIS.get(), ArvorisEntity.createAttributes().build());
        event.put(MM.get(), MmEntity.createAttributes().build());
        event.put(BANANOSAURUS.get(), BananosaurusEntity.createAttributes().build());
        event.put(TERRASHARK.get(), TerrasharkEntity.createAttributes().build());
        event.put(FLIGHTER.get(), FlighterEntity.createAttributes().build());
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var op = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        var ground = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        event.register(ARKARNIS.get(), SpawnPlacementTypes.ON_GROUND, ground, ArkarnisEntity::canSpawn, op);
        event.register(ARVORIS.get(), SpawnPlacementTypes.ON_GROUND, ground, ArvorisEntity::canSpawn, op);
        event.register(MM.get(), SpawnPlacementTypes.ON_GROUND, ground, MmEntity::canSpawn, op);
        event.register(BANANOSAURUS.get(), SpawnPlacementTypes.ON_GROUND, ground, BananosaurusEntity::canSpawn, op);
        event.register(TERRASHARK.get(), SpawnPlacementTypes.NO_RESTRICTIONS, ground, TerrasharkEntity::canSpawn, op);
        event.register(FLIGHTER.get(), SpawnPlacementTypes.ON_GROUND, ground, FlighterEntity::canSpawn, op);
    }

    /** Wing fragments: awkward potions become levitation, thick ones slow falling. An Arkarnis hide: stealth. Redstone makes them last. */
    private static void brewing(RegisterBrewingRecipesEvent event) {
        var builder = event.getBuilder();
        builder.addMix(Potions.AWKWARD, WING_FRAGMENT.get(), LEVITATION_POTION);
        builder.addMix(Potions.THICK, WING_FRAGMENT.get(), Potions.SLOW_FALLING);
        builder.addMix(LEVITATION_POTION, Items.REDSTONE, LONG_LEVITATION_POTION);
        builder.addMix(Potions.AWKWARD, ARKARNIS_HIDE.get(), STALK_POTION);
        builder.addMix(STALK_POTION, Items.REDSTONE, LONG_STALK_POTION);
    }

    /** For the Monster Update creative tab, gentlest to deadliest like the rest of it. */

    /**
     * Swimming as fast as walking: the ground movement formula (acceleration scaled by the friction it would have on
     * land, then that friction) applied in water. The move control's vertical input lets it rise and dive.
     */
    static void landSpeedSwim(LivingEntity mob, Vec3 input) {
        mob.moveRelative(mob.getSpeed() * 1.327F, input);
        mob.move(MoverType.SELF, mob.getDeltaMovement());
        Vec3 v = mob.getDeltaMovement();
        double vy = input.y != 0 ? v.y : v.y - 0.005;   // a lazy swimmer slowly settles
        mob.setDeltaMovement(v.x * 0.546, vy * 0.8, v.z * 0.546);
    }
}
