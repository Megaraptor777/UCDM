package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.megonha.ucdm.item.StuffedCrabItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Monster Update XI (Swamp): the Gigahorn, the Lushzard, the Tattletoad, the Terrachio and the Turcrab, the
 * Terrachio's mud balls, their drops and the Tattletoads' huts on stilts.
 */
public final class MonsterUpdate11 {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, UCDM.MODID);

    /** The Gigahorn is drawn a little smaller than its model, the Lushzard as modelled. */
    public static final float GIGAHORN_SCALE = 0.85F;
    // The others are sized against the player, who is 1.8 blocks tall and whose model holds 1664 cubic pixels (head
    // 8x8x8, body 8x12x4, arms and legs 4x12x4): the Tattletoad is 0.6 blocks taller than the player; the Terrachio stands 3 blocks tall.
    public static final double PLAYER_HEIGHT = 1.8, PLAYER_VOLUME = 8 * 8 * 8 + 8 * 12 * 4 + 4 * (4 * 12 * 4);
    /** The models' measures, in pixels: the Tattletoad's and the Terrachio's heights. */
    public static final double TATTLETOAD_HEIGHT = 50.3, TERRACHIO_HEIGHT = 58, TERRACHIO_BLOCKS = 3;
    public static final float TATTLETOAD_SCALE = (float) ((PLAYER_HEIGHT + 0.6) * 16 / TATTLETOAD_HEIGHT),
            TERRACHIO_SCALE = (float) (TERRACHIO_BLOCKS * 16 / TERRACHIO_HEIGHT);
    public static final DeferredHolder<EntityType<?>, EntityType<GigahornEntity>> GIGAHORN = ENTITIES.register("gigahorn",
            () -> EntityType.Builder.of(GigahornEntity::new, MobCategory.MONSTER).sized(1.0F, 1.0F).eyeHeight(0.8F).clientTrackingRange(10).build("ucdm:gigahorn"));
    public static final DeferredHolder<EntityType<?>, EntityType<LushzardEntity>> LUSHZARD = ENTITIES.register("lushzard",
            () -> EntityType.Builder.of(LushzardEntity::new, MobCategory.CREATURE).sized(0.6F, 1.45F).eyeHeight(1.25F).clientTrackingRange(10).build("ucdm:lushzard"));
    public static final DeferredHolder<EntityType<?>, EntityType<TattletoadEntity>> TATTLETOAD = ENTITIES.register("tattletoad",
            () -> EntityType.Builder.of(TattletoadEntity::new, MobCategory.CREATURE).sized(0.9F, 2.4F).eyeHeight(2.15F).clientTrackingRange(10).build("ucdm:tattletoad"));
    public static final DeferredHolder<EntityType<?>, EntityType<TerrachioEntity>> TERRACHIO = ENTITIES.register("terrachio",
            () -> EntityType.Builder.of(TerrachioEntity::new, MobCategory.MONSTER).sized(2.9F, 3.0F).eyeHeight(2.5F).clientTrackingRange(10).build("ucdm:terrachio"));
    public static final DeferredHolder<EntityType<?>, EntityType<TurcrabEntity>> TURCRAB = ENTITIES.register("turcrab",
            () -> EntityType.Builder.of(TurcrabEntity::new, MobCategory.CREATURE).sized(1.4F, 1.3F).eyeHeight(0.9F).clientTrackingRange(10).build("ucdm:turcrab"));
    public static final DeferredHolder<EntityType<?>, EntityType<MudBallEntity>> MUD_BALL = ENTITIES.register("mud_ball",
            () -> EntityType.Builder.<MudBallEntity>of(MudBallEntity::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(6).updateInterval(10).build("ucdm:mud_ball"));

    public static final DeferredItem<DeferredSpawnEggItem> GIGAHORN_EGG = egg("gigahorn", GIGAHORN);
    public static final DeferredItem<DeferredSpawnEggItem> LUSHZARD_EGG = egg("lushzard", LUSHZARD);
    public static final DeferredItem<DeferredSpawnEggItem> TATTLETOAD_EGG = egg("tattletoad", TATTLETOAD);
    public static final DeferredItem<DeferredSpawnEggItem> TERRACHIO_EGG = egg("terrachio", TERRACHIO);
    public static final DeferredItem<DeferredSpawnEggItem> TURCRAB_EGG = egg("turcrab", TURCRAB);
    private static DeferredItem<DeferredSpawnEggItem> egg(String name, DeferredHolder<EntityType<?>, ? extends EntityType<? extends Mob>> type) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    }
    public static final DeferredItem<Item> PURPLE_CHITIN = ITEMS.register("purple_chitin", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> GIGAHORN_HORN = ITEMS.register("gigahorn_horn", () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<Item> TURCRAB_CARAPACE = ITEMS.register("turcrab_carapace", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> TURCRAB_MEAT = ITEMS.register("turcrab_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.2F).build())));
    public static final DeferredItem<Item> COOKED_TURCRAB_MEAT = ITEMS.register("cooked_turcrab_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build())));
    /** Its meat with seaweed, served in a piece of its carapace: whoever eats it swims like a dolphin and breathes under water for two minutes. */
    public static final DeferredItem<StuffedCrabItem> STUFFED_TURCRAB = ITEMS.register("stuffed_turcrab", () -> new StuffedCrabItem(new Item.Properties().food(new FoodProperties.Builder().nutrition(10).saturationModifier(0.8F).alwaysEdible()
            .effect(() -> new MobEffectInstance(MobEffects.WATER_BREATHING, StuffedCrabItem.SWIM_TICKS), 1).effect(() -> new MobEffectInstance(MobEffects.DOLPHINS_GRACE, StuffedCrabItem.SWIM_TICKS), 1).build())));
    public static final DeferredHolder<Feature<?>, TattletoadHutFeature> TATTLETOAD_HUT = FEATURES.register("tattletoad_hut", TattletoadHutFeature::new);

    private MonsterUpdate11() { }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus); ITEMS.register(bus); FEATURES.register(bus);
        bus.addListener(MonsterUpdate11::attributes);
        bus.addListener(MonsterUpdate11::spawnPlacements);
        NeoForge.EVENT_BUS.addListener(MonsterUpdate11::brewing);
    }

    /** A Gigahorn's nasal horn, ground into an awkward potion, makes a potion of poison. */
    private static void brewing(RegisterBrewingRecipesEvent event) {
        event.getBuilder().addMix(Potions.AWKWARD, GIGAHORN_HORN.get(), Potions.POISON);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(GIGAHORN.get(), GigahornEntity.createAttributes().build());
        event.put(LUSHZARD.get(), LushzardEntity.createAttributes().build());
        event.put(TATTLETOAD.get(), TattletoadEntity.createAttributes().build());
        event.put(TERRACHIO.get(), TerrachioEntity.createAttributes().build());
        event.put(TURCRAB.get(), TurcrabEntity.createAttributes().build());
    }
    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var op = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        var ground = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        event.register(GIGAHORN.get(), SpawnPlacementTypes.ON_GROUND, ground, GigahornEntity::canSpawn, op);
        event.register(LUSHZARD.get(), SpawnPlacementTypes.ON_GROUND, ground, LushzardEntity::canSpawn, op);
        event.register(TATTLETOAD.get(), SpawnPlacementTypes.ON_GROUND, ground, Mob::checkMobSpawnRules, op);
        event.register(TERRACHIO.get(), SpawnPlacementTypes.ON_GROUND, ground, TerrachioEntity::canSpawn, op);
        event.register(TURCRAB.get(), SpawnPlacementTypes.ON_GROUND, ground, TurcrabEntity::canSpawn, op);
    }
}
