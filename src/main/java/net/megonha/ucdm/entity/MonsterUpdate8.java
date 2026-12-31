package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.StegasStakesBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Monster Update VIII (Mesozoic): the Sauronyx, the Shogalla, the Stegas and the Ulliemurus, the Stegas's spikes and
 * the Shogalla's fireballs, their drops, and thermojurassic venom (the effect, and the potions brewed from Sauronyx
 * teeth).
 */
public final class MonsterUpdate8 {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, UCDM.MODID);
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, UCDM.MODID);

    // Sizes of the creatures as drawn (not of their hitboxes), each against the creature it is measured by: the Sauronyx
    // 10% bigger than the Bananossauro, the Shogalla 10% bigger than the Giga Lurker, the Stegas as its image asks,
    // 5.4 blocks tall and 12.5 long; the Ulliemurus, 18.3 blocks tall, is the biggest. A model's size is that of its side view, the square root of its height
    // times its length (so a long, low model and a tall, short one compare fairly).
    public static final float SHOGALLA_SCALE = 3.0662F, ULLIEMURUS_SCALE = 3.33F;
    /** Side view of a model drawn at a scale, in blocks: the square root of its height times its length (both in model pixels). */
    public static double drawnSize(double scale, double height, double length) { return scale * Math.sqrt(height * length) / 16; }
    public static final DeferredHolder<EntityType<?>, EntityType<SauronyxEntity>> SAURONYX = ENTITIES.register("sauronyx",
            () -> EntityType.Builder.of(SauronyxEntity::new, MobCategory.MONSTER).sized(4.6F, 7.0F).eyeHeight(6.6F).clientTrackingRange(16).build("ucdm:sauronyx"));
    public static final DeferredHolder<EntityType<?>, EntityType<RustedEntity>> RUSTED = ENTITIES.register("rusted",
            () -> EntityType.Builder.of(RustedEntity::new, MobCategory.MONSTER).sized(4.6F, 7.0F).eyeHeight(6.6F).clientTrackingRange(16).build("ucdm:rusted"));
    public static final DeferredHolder<EntityType<?>, EntityType<NeonSpitEntity>> NEON_SPIT = ENTITIES.register("neon_spit",
            () -> EntityType.Builder.<NeonSpitEntity>of(NeonSpitEntity::new, MobCategory.MISC).noSave().sized(0.7F, 0.7F).clientTrackingRange(8).updateInterval(5).build("ucdm:neon_spit"));
    public static final DeferredHolder<EntityType<?>, EntityType<NeonPuddleEntity>> NEON_PUDDLE = ENTITIES.register("neon_puddle",
            () -> EntityType.Builder.<NeonPuddleEntity>of(NeonPuddleEntity::new, MobCategory.MISC).noSave().sized(3.6F, 0.3F).clientTrackingRange(8).updateInterval(40).build("ucdm:neon_puddle"));
    public static final DeferredHolder<EntityType<?>, EntityType<ShogallaEntity>> SHOGALLA = ENTITIES.register("shogalla",
            () -> EntityType.Builder.of(ShogallaEntity::new, MobCategory.MONSTER).sized(5.7F, 12.7F).eyeHeight(12.2F).fireImmune().clientTrackingRange(16).build("ucdm:shogalla"));
    public static final DeferredHolder<EntityType<?>, EntityType<StegasEntity>> STEGAS = ENTITIES.register("stegas",
            () -> EntityType.Builder.of(StegasEntity::new, MobCategory.CREATURE).sized(3.3F, 4.1F).eyeHeight(3).clientTrackingRange(16).build("ucdm:stegas"));
    public static final DeferredHolder<EntityType<?>, EntityType<UlliemurusEntity>> ULLIEMURUS = ENTITIES.register("ulliemurus",
            () -> EntityType.Builder.of(UlliemurusEntity::new, MobCategory.CREATURE).sized(4.6F, 10.2F).eyeHeight(15.8F).clientTrackingRange(16).build("ucdm:ulliemurus"));
    public static final DeferredHolder<EntityType<?>, EntityType<StegasSpikeEntity>> STEGAS_SPIKE = ENTITIES.register("stegas_spike",
            () -> EntityType.Builder.<StegasSpikeEntity>of(StegasSpikeEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(20).build("ucdm:stegas_spike"));
    public static final DeferredHolder<EntityType<?>, EntityType<ShogallaFireballEntity>> SHOGALLA_FIREBALL = ENTITIES.register("shogalla_fireball",
            () -> EntityType.Builder.<ShogallaFireballEntity>of(ShogallaFireballEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).clientTrackingRange(8).updateInterval(5).build("ucdm:shogalla_fireball"));

    public static final DeferredItem<DeferredSpawnEggItem> SAURONYX_EGG = egg("sauronyx", SAURONYX);
    public static final DeferredItem<DeferredSpawnEggItem> RUSTED_EGG = egg("rusted", RUSTED);
    public static final DeferredItem<DeferredSpawnEggItem> SHOGALLA_EGG = egg("shogalla", SHOGALLA);
    public static final DeferredItem<DeferredSpawnEggItem> STEGAS_EGG = egg("stegas", STEGAS);
    public static final DeferredItem<DeferredSpawnEggItem> ULLIEMURUS_EGG = egg("ulliemurus", ULLIEMURUS);
    private static DeferredItem<DeferredSpawnEggItem> egg(String name, DeferredHolder<EntityType<?>, ? extends EntityType<? extends net.minecraft.world.entity.Mob>> type) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    }
    public static final DeferredItem<Item> SAURONYX_SCALE_ITEM = ITEMS.register("sauronyx_scale", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SAURONYX_TOOTH = ITEMS.register("sauronyx_tooth", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SHOGALLA_SCALE_ITEM = ITEMS.register("shogalla_scale", () -> new Item(new Item.Properties().fireResistant()));
    /** How long the Shogalla's meat keeps fire from hurting whoever eats it: a minute. */
    public static final int STEAK_TICKS = 1200;
    public static final DeferredItem<Item> SHOGALLA_STEAK = ITEMS.register("shogalla_steak", () -> described(new Item.Properties().fireResistant().food(new FoodProperties.Builder().nutrition(12).saturationModifier(0.9F)
            .effect(() -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, STEAK_TICKS), 1).alwaysEdible().build())));
    /** What its fire comes from: it burns in a furnace twice as long as a bucket of lava (data_maps/item/furnace_fuels.json). */
    public static final DeferredItem<Item> FIRE_GLAND = ITEMS.register("fire_gland", () -> described(new Item.Properties().fireResistant()));
    /** An item that says in blue what it does. */
    private static Item described(Item.Properties properties) {
        return new Item(properties) {
            @Override public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
                tooltip.add(net.minecraft.network.chat.Component.translatable(getDescriptionId() + ".desc").withStyle(net.minecraft.ChatFormatting.BLUE));
            }
        };
    }
    public static final DeferredItem<Item> STEGAS_PLATE_FRAGMENT = ITEMS.register("stegas_plate_fragment", () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<Item> STEGAS_MEAT = ITEMS.register("stegas_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.3F).build())));
    public static final DeferredItem<Item> COOKED_STEGAS_MEAT = ITEMS.register("cooked_stegas_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(11).saturationModifier(0.8F).build())));
    /** Splinters of its plates on a board: they hurt whoever steps on them. */
    public static final DeferredBlock<StegasStakesBlock> STEGAS_STAKES = BLOCKS.register("stegas_stakes", () -> new StegasStakesBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5F, 4).sound(SoundType.WOOD)
            .noCollission().noOcclusion().pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<BlockItem> STEGAS_STAKES_ITEM = ITEMS.registerSimpleBlockItem(STEGAS_STAKES);
    public static final DeferredItem<Item> ULLIEMURUS_SCALE_ITEM = ITEMS.register("ulliemurus_scale", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> ULLIEMURUS_MEAT = ITEMS.register("ulliemurus_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.3F).build())));
    public static final DeferredItem<Item> COOKED_ULLIEMURUS_MEAT = ITEMS.register("cooked_ulliemurus_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(14).saturationModifier(0.8F).build())));

    public static final DeferredHolder<MobEffect, ThermojurassicVenomEffect> THERMOJURASSIC_VENOM = MOB_EFFECTS.register("thermojurassic_venom", ThermojurassicVenomEffect::new);
    public static final DeferredHolder<Potion, Potion> VENOM_POTION = POTIONS.register("thermojurassic_venom",
            () -> new Potion("thermojurassic_venom", new MobEffectInstance(THERMOJURASSIC_VENOM, 900)));
    public static final DeferredHolder<Potion, Potion> LONG_VENOM_POTION = POTIONS.register("long_thermojurassic_venom",
            () -> new Potion("thermojurassic_venom", new MobEffectInstance(THERMOJURASSIC_VENOM, 1800)));
    public static final DeferredHolder<Potion, Potion> STRONG_VENOM_POTION = POTIONS.register("strong_thermojurassic_venom",
            () -> new Potion("thermojurassic_venom", new MobEffectInstance(THERMOJURASSIC_VENOM, 432, 1)));

    private MonsterUpdate8() { }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus); BLOCKS.register(bus); ITEMS.register(bus); MOB_EFFECTS.register(bus); POTIONS.register(bus);
        bus.addListener(MonsterUpdate8::attributes);
        bus.addListener(MonsterUpdate8::spawnPlacements);
        NeoForge.EVENT_BUS.addListener(MonsterUpdate8::brewing);
    }

    /** Sauronyx teeth make awkward potions into thermojurassic venom; redstone makes it last, glowstone makes it stronger. */
    private static void brewing(RegisterBrewingRecipesEvent event) {
        var builder = event.getBuilder();
        builder.addMix(Potions.AWKWARD, SAURONYX_TOOTH.get(), VENOM_POTION);
        builder.addMix(VENOM_POTION, Items.REDSTONE, LONG_VENOM_POTION);
        builder.addMix(VENOM_POTION, Items.GLOWSTONE_DUST, STRONG_VENOM_POTION);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(SAURONYX.get(), SauronyxEntity.createAttributes().build());
        event.put(RUSTED.get(), SauronyxEntity.createAttributes().build());
        event.put(SHOGALLA.get(), ShogallaEntity.createAttributes().build());
        event.put(STEGAS.get(), StegasEntity.createAttributes().build());
        event.put(ULLIEMURUS.get(), UlliemurusEntity.createAttributes().build());
    }
    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var op = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        var ground = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        event.register(SAURONYX.get(), SpawnPlacementTypes.ON_GROUND, ground, SauronyxEntity::canSpawn, op);
        event.register(RUSTED.get(), SpawnPlacementTypes.ON_GROUND, ground, SauronyxEntity::canSpawn, op);
        event.register(SHOGALLA.get(), SpawnPlacementTypes.ON_GROUND, ground, ShogallaEntity::canSpawn, op);
        event.register(STEGAS.get(), SpawnPlacementTypes.ON_GROUND, ground, StegasEntity::canSpawn, op);
        event.register(ULLIEMURUS.get(), SpawnPlacementTypes.ON_GROUND, ground, UlliemurusEntity::canSpawn, op);
    }
}
