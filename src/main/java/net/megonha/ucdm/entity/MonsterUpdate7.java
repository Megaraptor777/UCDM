package net.megonha.ucdm.entity;

import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.effect.MobEffect;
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
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, UCDM.MODID);
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, UCDM.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, UCDM.MODID);

    // Sizes: the Berinkong is 6 blocks tall on its knuckles and its hitbox takes in the body, not the arms at its sides; the
    // Boongalong's, its trunk, and its head, neck and tail are parts of their own, as the Lurkers' heads, necks and abdomens are.
    public static final DeferredHolder<EntityType<?>, EntityType<BerinkongEntity>> BERINKONG = ENTITIES.register("berinkong",
            () -> EntityType.Builder.of(BerinkongEntity::new, MobCategory.MONSTER).sized(2.9F, 5.9F).eyeHeight(5.0F).clientTrackingRange(12).build("ucdm:berinkong"));
    public static final DeferredHolder<EntityType<?>, EntityType<BoongalongEntity>> BOONGALONG = ENTITIES.register("boongalong",
            () -> EntityType.Builder.of(BoongalongEntity::new, MobCategory.MONSTER).sized(1.2F, 1.4F).eyeHeight(1.0F).fireImmune().clientTrackingRange(10).build("ucdm:boongalong"));
    public static final DeferredHolder<EntityType<?>, EntityType<FireLurkerEntity>> FIRE_LURKER = ENTITIES.register("fire_lurker",
            () -> EntityType.Builder.of(FireLurkerEntity::new, MobCategory.MONSTER).sized(2.4F, 3.1F).eyeHeight(2.9F).fireImmune().clientTrackingRange(16).build("ucdm:fire_lurker"));
    public static final DeferredHolder<EntityType<?>, EntityType<IceLurkerEntity>> ICE_LURKER = ENTITIES.register("ice_lurker",
            () -> EntityType.Builder.of(IceLurkerEntity::new, MobCategory.MONSTER).sized(2.4F, 2.4F).eyeHeight(2.3F).immuneTo(Blocks.POWDER_SNOW).clientTrackingRange(16).build("ucdm:ice_lurker"));
    public static final DeferredHolder<EntityType<?>, EntityType<MegaloraptorEntity>> MEGALORAPTOR = ENTITIES.register("megaloraptor",
            () -> EntityType.Builder.of(MegaloraptorEntity::new, MobCategory.MONSTER).sized(1.0F, 1.9F).eyeHeight(1.75F).clientTrackingRange(12).build("ucdm:megaloraptor"));
    public static final DeferredHolder<EntityType<?>, EntityType<UltravenatorEntity>> ULTRAVENATOR = ENTITIES.register("ultravenator",
            () -> EntityType.Builder.of(UltravenatorEntity::new, MobCategory.MONSTER).sized(1.3F, 2.45F).eyeHeight(2.28F).clientTrackingRange(14).build("ucdm:ultravenator"));
    public static final DeferredHolder<EntityType<?>, EntityType<MoggerEntity>> MOGGER = ENTITIES.register("mogger",
            () -> EntityType.Builder.of(MoggerEntity::new, MobCategory.MONSTER).sized(0.8F, 1.5F).eyeHeight(1.1F).immuneTo(Blocks.POWDER_SNOW).clientTrackingRange(10).build("ucdm:mogger"));
    public static final DeferredHolder<EntityType<?>, EntityType<MoggerEntity.FrostSnowball>> FROST_SNOWBALL = ENTITIES.register("frost_snowball",
            () -> EntityType.Builder.<MoggerEntity.FrostSnowball>of(MoggerEntity.FrostSnowball::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(6).updateInterval(10).build("ucdm:frost_snowball"));
    public static final DeferredHolder<EntityType<?>, EntityType<MoggerEntity.IceChunk>> ICE_CHUNK = ENTITIES.register("ice_chunk",
            () -> EntityType.Builder.<MoggerEntity.IceChunk>of(MoggerEntity.IceChunk::new, MobCategory.MISC).sized(0.9F, 0.9F).clientTrackingRange(6).updateInterval(5).build("ucdm:ice_chunk"));

    public static final DeferredHolder<EntityType<?>, EntityType<IceBombEntity>> ICE_BOMB_ENTITY = ENTITIES.register("ice_bomb",
            () -> EntityType.Builder.<IceBombEntity>of(IceBombEntity::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(10).build("ucdm:ice_bomb"));

    public static final DeferredItem<DeferredSpawnEggItem> BERINKONG_EGG = egg("berinkong", BERINKONG);
    public static final DeferredItem<DeferredSpawnEggItem> BOONGALONG_EGG = egg("boongalong", BOONGALONG);
    public static final DeferredItem<DeferredSpawnEggItem> FIRE_LURKER_EGG = egg("fire_lurker", FIRE_LURKER);
    public static final DeferredItem<DeferredSpawnEggItem> ICE_LURKER_EGG = egg("ice_lurker", ICE_LURKER);
    public static final DeferredItem<DeferredSpawnEggItem> MEGALORAPTOR_EGG = egg("megaloraptor", MEGALORAPTOR);
    public static final DeferredItem<DeferredSpawnEggItem> ULTRAVENATOR_EGG = egg("ultravenator", ULTRAVENATOR);
    public static final DeferredItem<DeferredSpawnEggItem> MOGGER_EGG = egg("mogger", MOGGER);
    private static DeferredItem<DeferredSpawnEggItem> egg(String name, DeferredHolder<EntityType<?>, ? extends EntityType<? extends net.minecraft.world.entity.Mob>> type) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    }
    public static final DeferredItem<Item> BOONGALONG_SCALE = ITEMS.register("boongalong_scale", () -> new Item(new Item.Properties().fireResistant()));
    public static final DeferredItem<Item> FROZEN_SCALE = ITEMS.register("frozen_scale", () -> new Item(new Item.Properties()));
    public static final DeferredItem<IceBombEntity.Bomb> ICE_BOMB = ITEMS.register("ice_bomb", IceBombEntity.Bomb::new);

    /** What is left of a Mogger, and what it brews: cold blood, which nothing freezes or slows down. */
    public static final DeferredItem<Item> ICE_DUST = ITEMS.register("ice_dust", () -> new Item(new Item.Properties()));
    public static final DeferredHolder<MobEffect, ColdBloodEffect> COLD_BLOOD = MOB_EFFECTS.register("cold_blood", ColdBloodEffect::new);
    public static final DeferredHolder<Potion, Potion> COLD_BLOOD_POTION = POTIONS.register("cold_blood", () -> new Potion("cold_blood", new MobEffectInstance(COLD_BLOOD, 3600)));
    public static final DeferredHolder<Potion, Potion> LONG_COLD_BLOOD_POTION = POTIONS.register("long_cold_blood", () -> new Potion("cold_blood", new MobEffectInstance(COLD_BLOOD, 9600)));

    /** What a Boongalong's pink scale brews: the salamander's gift, to swim in lava and see through it. */
    public static final DeferredHolder<MobEffect, SalamanderEffect> SALAMANDER = MOB_EFFECTS.register("salamander", SalamanderEffect::new);
    public static final DeferredHolder<Potion, Potion> SALAMANDER_POTION = POTIONS.register("salamander", () -> new Potion("salamander", new MobEffectInstance(SALAMANDER, 3600)));
    public static final DeferredHolder<Potion, Potion> LONG_SALAMANDER_POTION = POTIONS.register("long_salamander", () -> new Potion("salamander", new MobEffectInstance(SALAMANDER, 9600)));

    /** The yeast that grows in a Berinkong's fur, and the wine it ages: strength and resistance, and a head that turns for a while. */
    public static final DeferredItem<Item> PURPLE_YEAST = ITEMS.register("purple_yeast", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<OrangeJuiceItem> AGED_WINE = ITEMS.register("aged_wine", () -> new OrangeJuiceItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)
            .food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.4F).alwaysEdible().usingConvertsTo(Items.GLASS_BOTTLE)
                    .effect(() -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, 3600, 0), 1).effect(() -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 3600, 0), 1)
                    .effect(() -> new MobEffectInstance(MobEffects.CONFUSION, 140, 0), 1).build())));

    public static final DeferredHolder<Feature<?>, MoggerDenFeature> MOGGER_DEN = FEATURES.register("mogger_den", MoggerDenFeature::new);

    private MonsterUpdate7() { }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus); ITEMS.register(bus); FEATURES.register(bus); MOB_EFFECTS.register(bus); POTIONS.register(bus);
        NeoForge.EVENT_BUS.addListener(MonsterUpdate7::brewing);
        NeoForge.EVENT_BUS.addListener(ColdBloodEffect::onApplicable);
        NeoForge.EVENT_BUS.addListener(SalamanderEffect::swim);
        NeoForge.EVENT_BUS.addListener(MoggerEntity::onBreak);
        NeoForge.EVENT_BUS.addListener(MoggerEntity::onExplosion);
        bus.addListener(MonsterUpdate7::attributes);
        bus.addListener(MonsterUpdate7::spawnPlacements);
    }

    /** Ice dust makes awkward potions into cold blood, and a pink scale into the salamander's gift; redstone makes them last. */
    private static void brewing(RegisterBrewingRecipesEvent event) {
        event.getBuilder().addMix(Potions.AWKWARD, ICE_DUST.get(), COLD_BLOOD_POTION);
        event.getBuilder().addMix(COLD_BLOOD_POTION, Items.REDSTONE, LONG_COLD_BLOOD_POTION);
        event.getBuilder().addMix(Potions.AWKWARD, BOONGALONG_SCALE.get(), SALAMANDER_POTION);
        event.getBuilder().addMix(SALAMANDER_POTION, Items.REDSTONE, LONG_SALAMANDER_POTION);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(BERINKONG.get(), BerinkongEntity.createAttributes().build());
        event.put(BOONGALONG.get(), BoongalongEntity.createAttributes().build());
        event.put(FIRE_LURKER.get(), FireLurkerEntity.createAttributes().build());
        event.put(ICE_LURKER.get(), IceLurkerEntity.createAttributes().build());
        event.put(MEGALORAPTOR.get(), MegaloraptorEntity.createAttributes().build());
        event.put(ULTRAVENATOR.get(), UltravenatorEntity.createAttributes().build());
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
        event.register(ULTRAVENATOR.get(), SpawnPlacementTypes.ON_GROUND, ground, MegaloraptorEntity::canSpawn, op);
        event.register(MOGGER.get(), SpawnPlacementTypes.ON_GROUND, ground, MoggerEntity::canSpawn, op);
    }
}
