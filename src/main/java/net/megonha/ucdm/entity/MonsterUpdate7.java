package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.OrangeJuiceItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Monster Update VII (Ice, Wind and Fire): the Berinkong, the Boongalong, the Fire Lurker, the Ice Lurker, the
 * Megaloraptor and the Mogger, the Mogger's snowballs and blocks of ice, its dens, and the scales two of them drop.
 */
public final class MonsterUpdate7 {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, UCDM.MODID);

    // Sizes: the Berinkong is 6 blocks tall on its knuckles and its hitbox takes in the body, not the arms at its sides. The Boongalong is
    // drawn at 1.5 times its model's size, the others at their models' own size (the Lurkers as big as a Grim Lurker).
    public static final float BOONGALONG_SIZE = 1.5F;
    public static final DeferredHolder<EntityType<?>, EntityType<BerinkongEntity>> BERINKONG = ENTITIES.register("berinkong",
            () -> EntityType.Builder.of(BerinkongEntity::new, MobCategory.MONSTER).sized(2.9F, 5.9F).eyeHeight(5.0F).clientTrackingRange(12).build("ucdm:berinkong"));
    public static final DeferredHolder<EntityType<?>, EntityType<BoongalongEntity>> BOONGALONG = ENTITIES.register("boongalong",
            () -> EntityType.Builder.of(BoongalongEntity::new, MobCategory.MONSTER).sized(1.2F, 1.4F).eyeHeight(1.0F).fireImmune().clientTrackingRange(10).build("ucdm:boongalong"));
    public static final DeferredHolder<EntityType<?>, EntityType<FireLurkerEntity>> FIRE_LURKER = ENTITIES.register("fire_lurker",
            () -> EntityType.Builder.of(FireLurkerEntity::new, MobCategory.MONSTER).sized(2.4F, 3.1F).eyeHeight(2.9F).fireImmune().clientTrackingRange(16).build("ucdm:fire_lurker"));
    public static final DeferredHolder<EntityType<?>, EntityType<IceLurkerEntity>> ICE_LURKER = ENTITIES.register("ice_lurker",
            () -> EntityType.Builder.of(IceLurkerEntity::new, MobCategory.MONSTER).sized(2.4F, 3.1F).eyeHeight(2.9F).immuneTo(Blocks.POWDER_SNOW).clientTrackingRange(16).build("ucdm:ice_lurker"));
    public static final DeferredHolder<EntityType<?>, EntityType<MegaloraptorEntity>> MEGALORAPTOR = ENTITIES.register("megaloraptor",
            () -> EntityType.Builder.of(MegaloraptorEntity::new, MobCategory.MONSTER).sized(1.0F, 2.2F).eyeHeight(1.95F).clientTrackingRange(12).build("ucdm:megaloraptor"));
    public static final DeferredHolder<EntityType<?>, EntityType<MoggerEntity>> MOGGER = ENTITIES.register("mogger",
            () -> EntityType.Builder.of(MoggerEntity::new, MobCategory.MONSTER).sized(0.7F, 1.1F).eyeHeight(0.8F).immuneTo(Blocks.POWDER_SNOW).clientTrackingRange(10).build("ucdm:mogger"));
    public static final DeferredHolder<EntityType<?>, EntityType<MoggerEntity.FrostSnowball>> FROST_SNOWBALL = ENTITIES.register("frost_snowball",
            () -> EntityType.Builder.<MoggerEntity.FrostSnowball>of(MoggerEntity.FrostSnowball::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(6).updateInterval(10).build("ucdm:frost_snowball"));
    public static final DeferredHolder<EntityType<?>, EntityType<MoggerEntity.IceChunk>> ICE_CHUNK = ENTITIES.register("ice_chunk",
            () -> EntityType.Builder.<MoggerEntity.IceChunk>of(MoggerEntity.IceChunk::new, MobCategory.MISC).sized(0.9F, 0.9F).clientTrackingRange(6).updateInterval(5).build("ucdm:ice_chunk"));

    public static final DeferredItem<DeferredSpawnEggItem> BERINKONG_EGG = egg("berinkong", BERINKONG);
    public static final DeferredItem<DeferredSpawnEggItem> BOONGALONG_EGG = egg("boongalong", BOONGALONG);
    public static final DeferredItem<DeferredSpawnEggItem> FIRE_LURKER_EGG = egg("fire_lurker", FIRE_LURKER);
    public static final DeferredItem<DeferredSpawnEggItem> ICE_LURKER_EGG = egg("ice_lurker", ICE_LURKER);
    public static final DeferredItem<DeferredSpawnEggItem> MEGALORAPTOR_EGG = egg("megaloraptor", MEGALORAPTOR);
    public static final DeferredItem<DeferredSpawnEggItem> MOGGER_EGG = egg("mogger", MOGGER);
    private static DeferredItem<DeferredSpawnEggItem> egg(String name, DeferredHolder<EntityType<?>, ? extends EntityType<? extends net.minecraft.world.entity.Mob>> type) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    }
    public static final DeferredItem<Item> BOONGALONG_SCALE = ITEMS.register("boongalong_scale", () -> new Item(new Item.Properties().fireResistant()));
    public static final DeferredItem<Item> FROZEN_SCALE = ITEMS.register("frozen_scale", () -> new Item(new Item.Properties()));

    /** The yeast that grows in a Berinkong's fur, and the wine it ages: strength and resistance, and a head that turns for a while. */
    public static final DeferredItem<Item> PURPLE_YEAST = ITEMS.register("purple_yeast", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<OrangeJuiceItem> AGED_WINE = ITEMS.register("aged_wine", () -> new OrangeJuiceItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)
            .food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.4F).alwaysEdible().usingConvertsTo(Items.GLASS_BOTTLE)
                    .effect(() -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, 3600, 0), 1).effect(() -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 3600, 0), 1)
                    .effect(() -> new MobEffectInstance(MobEffects.CONFUSION, 140, 0), 1).build())));

    public static final DeferredHolder<Feature<?>, MoggerDenFeature> MOGGER_DEN = FEATURES.register("mogger_den", MoggerDenFeature::new);

    private MonsterUpdate7() { }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus); ITEMS.register(bus); FEATURES.register(bus);
        bus.addListener(MonsterUpdate7::attributes);
        bus.addListener(MonsterUpdate7::spawnPlacements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(BERINKONG.get(), BerinkongEntity.createAttributes().build());
        event.put(BOONGALONG.get(), BoongalongEntity.createAttributes().build());
        event.put(FIRE_LURKER.get(), FireLurkerEntity.createAttributes().build());
        event.put(ICE_LURKER.get(), IceLurkerEntity.createAttributes().build());
        event.put(MEGALORAPTOR.get(), MegaloraptorEntity.createAttributes().build());
        event.put(MOGGER.get(), MoggerEntity.createAttributes().build());
    }
    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var op = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        var ground = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        event.register(BERINKONG.get(), SpawnPlacementTypes.ON_GROUND, ground, BerinkongEntity::canSpawn, op);
        event.register(BOONGALONG.get(), SpawnPlacementTypes.ON_GROUND, ground, BoongalongEntity::canSpawn, op);
        event.register(FIRE_LURKER.get(), SpawnPlacementTypes.ON_GROUND, ground, FireLurkerEntity::canSpawn, op);
        event.register(ICE_LURKER.get(), SpawnPlacementTypes.ON_GROUND, ground, IceLurkerEntity::canSpawn, op);
        event.register(MEGALORAPTOR.get(), SpawnPlacementTypes.ON_GROUND, ground, MegaloraptorEntity::canSpawn, op);
        event.register(MOGGER.get(), SpawnPlacementTypes.ON_GROUND, ground, MoggerEntity::canSpawn, op);
    }
}
