package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Monster Update IV: Applenite, Beterabix, Killer Kazuo, Giga Lurker and Speedon. */
public final class MonsterUpdate4 {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    // Sizes: the Applenite and the Beterabix are drawn at their models' own size, the Giga Lurker ten and a half blocks tall and the Killer Kazuo 5.4 blocks tall on its knuckles.
    public static final DeferredHolder<EntityType<?>, EntityType<AppleniteEntity>> APPLENITE = ENTITIES.register("applenite",
            () -> EntityType.Builder.of(AppleniteEntity::new, MobCategory.CREATURE).sized(0.9F, 1.5F).eyeHeight(1.0F).clientTrackingRange(10).build("ucdm:applenite"));
    public static final DeferredHolder<EntityType<?>, EntityType<BeterabixEntity>> BETERABIX = ENTITIES.register("beterabix",
            () -> EntityType.Builder.of(BeterabixEntity::new, MobCategory.CREATURE).sized(0.8F, 1.4F).eyeHeight(1.0F).clientTrackingRange(10).build("ucdm:beterabix"));
    public static final DeferredHolder<EntityType<?>, EntityType<KillerKazuoEntity>> KILLER_KAZUO = ENTITIES.register("killer_kazuo",
            () -> EntityType.Builder.of(KillerKazuoEntity::new, MobCategory.MONSTER).sized(3.6F, 4.5F).eyeHeight(3.8F).clientTrackingRange(12).build("ucdm:killer_kazuo"));
    public static final DeferredHolder<EntityType<?>, EntityType<GigaLurkerEntity>> GIGA_LURKER = ENTITIES.register("giga_lurker",
            () -> EntityType.Builder.of(GigaLurkerEntity::new, MobCategory.MONSTER).sized(6, 5.4F).eyeHeight(5.2F).clientTrackingRange(16).build("ucdm:giga_lurker"));
    public static final DeferredHolder<EntityType<?>, EntityType<VenomBallEntity>> VENOM_BALL = ENTITIES.register("venom_ball",
            () -> EntityType.Builder.<VenomBallEntity>of(VenomBallEntity::new, MobCategory.MISC).noSave().sized(1.5F, 1.5F).clientTrackingRange(8).updateInterval(2).build("ucdm:venom_ball"));
    public static final DeferredHolder<EntityType<?>, EntityType<VenomPoolEntity>> VENOM_POOL = ENTITIES.register("venom_pool",
            () -> EntityType.Builder.<VenomPoolEntity>of(VenomPoolEntity::new, MobCategory.MISC).noSave().sized(6.4F, 0.3F).clientTrackingRange(8).updateInterval(40).build("ucdm:venom_pool"));
    public static final DeferredHolder<EntityType<?>, EntityType<VenomFlaskEntity>> VENOM_FLASK_ENTITY = ENTITIES.register("venom_flask",
            () -> EntityType.Builder.<VenomFlaskEntity>of(VenomFlaskEntity::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(10).build("ucdm:venom_flask"));
    public static final DeferredHolder<EntityType<?>, EntityType<SpeedonEntity>> SPEEDON = ENTITIES.register("speedon",
            () -> EntityType.Builder.of(SpeedonEntity::new, MobCategory.MONSTER).sized(1.1F, 1.75F).eyeHeight(1.7F).clientTrackingRange(12).build("ucdm:speedon"));

    public static final DeferredItem<DeferredSpawnEggItem> APPLENITE_EGG = egg("applenite", APPLENITE);
    public static final DeferredItem<DeferredSpawnEggItem> BETERABIX_EGG = egg("beterabix", BETERABIX);
    public static final DeferredItem<DeferredSpawnEggItem> KILLER_KAZUO_EGG = egg("killer_kazuo", KILLER_KAZUO);
    public static final DeferredItem<DeferredSpawnEggItem> GIGA_LURKER_EGG = egg("giga_lurker", GIGA_LURKER);
    public static final DeferredItem<DeferredSpawnEggItem> SPEEDON_EGG = egg("speedon", SPEEDON);
    private static DeferredItem<DeferredSpawnEggItem> egg(String name, DeferredHolder<EntityType<?>, ? extends EntityType<? extends net.minecraft.world.entity.Mob>> type) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    }

    /** What a Giga Lurker leaves: now and then a horn, which makes the trumpet everything small runs from; and the gland its venom comes from, bottled in flasks to throw. */
    public static final DeferredItem<Item> GIGA_LURKER_HORN = ITEMS.register("giga_lurker_horn", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<net.megonha.ucdm.item.GigaLurkerTrumpetItem> GIGA_LURKER_TRUMPET = ITEMS.register("giga_lurker_trumpet", net.megonha.ucdm.item.GigaLurkerTrumpetItem::new);
    public static final DeferredItem<Item> VENOM_GLAND = ITEMS.register("venom_gland", () -> new Item(new Item.Properties()));
    public static final DeferredItem<VenomFlaskEntity.Flask> VENOM_FLASK = ITEMS.register("venom_flask", VenomFlaskEntity.Flask::new);

    /** The Killer Kazuo's tendon, and what is made of it: the bracelet that halves paralysis and the hook that harpoons. */
    public static final DeferredItem<Item> KAZUO_TENDON = ITEMS.register("kazuo_tendon", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> JUNGLE_KING_BRACELET = ITEMS.register("jungle_king_bracelet", () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)) {
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("item.ucdm.jungle_king_bracelet.hint").withStyle(ChatFormatting.GRAY));
        }
    });
    public static final DeferredItem<GrapplingHookItem> REINFORCED_GRAPPLING_HOOK = ITEMS.register("reinforced_grappling_hook",
            () -> new GrapplingHookItem(new Item.Properties().durability(384).rarity(Rarity.EPIC), true));

    private MonsterUpdate4() { }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus); ITEMS.register(bus);
        bus.addListener(MonsterUpdate4::attributes);
        bus.addListener(MonsterUpdate4::spawnPlacements);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GigaLurkerEntity::joined);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GigaLurkerEntity::drops);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(APPLENITE.get(), AppleniteEntity.createAttributes().build());
        event.put(BETERABIX.get(), BeterabixEntity.createAttributes().build());
        event.put(KILLER_KAZUO.get(), KillerKazuoEntity.createAttributes().build());
        event.put(GIGA_LURKER.get(), GigaLurkerEntity.createAttributes().build());
        event.put(SPEEDON.get(), SpeedonEntity.createAttributes().build());
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var op = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        var ground = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        event.register(APPLENITE.get(), SpawnPlacementTypes.ON_GROUND, ground, Animal::checkAnimalSpawnRules, op);
        event.register(BETERABIX.get(), SpawnPlacementTypes.ON_GROUND, ground, Animal::checkAnimalSpawnRules, op);
        event.register(KILLER_KAZUO.get(), SpawnPlacementTypes.ON_GROUND, ground, KillerKazuoEntity::canSpawn, op);
        event.register(GIGA_LURKER.get(), SpawnPlacementTypes.ON_GROUND, ground, GigaLurkerEntity::canSpawn, op);
        event.register(SPEEDON.get(), SpawnPlacementTypes.ON_GROUND, ground, SpeedonEntity::canSpawn, op);
    }
}
