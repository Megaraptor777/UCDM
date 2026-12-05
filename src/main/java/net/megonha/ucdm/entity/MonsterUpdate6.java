package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Monster Update VI (Heavy Impact): the Anker and the Stonestake, the Anker Mace made with the fragments of an Anker's
 * club, and the grappling hook made with shards of a Stonestake's horn.
 */
public final class MonsterUpdate6 {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    /** The Anker's model is drawn at 2.5 times its size: 10% shorter than the Bananosaurus, and its hitbox 90% as wide. */
    public static final float ANKER_SCALE = 2.5F, STONESTAKE_SCALE = 2.2F;
    public static final DeferredHolder<EntityType<?>, EntityType<AnkerEntity>> ANKER = ENTITIES.register("anker",
            () -> EntityType.Builder.of(AnkerEntity::new, MobCategory.CREATURE).sized(3.78F, 4.4F).eyeHeight(2.2F).clientTrackingRange(16).build("ucdm:anker"));
    public static final DeferredHolder<EntityType<?>, EntityType<StonestakeEntity>> STONESTAKE = ENTITIES.register("stonestake",
            () -> EntityType.Builder.of(StonestakeEntity::new, MobCategory.CREATURE).sized(2.4F, 3.5F).eyeHeight(2.9F).clientTrackingRange(14).build("ucdm:stonestake"));
    public static final DeferredHolder<EntityType<?>, EntityType<GrappleHookEntity>> GRAPPLE_HOOK = ENTITIES.register("grapple_hook",
            () -> EntityType.Builder.<GrappleHookEntity>of(GrappleHookEntity::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1).noSave().build("ucdm:grapple_hook"));

    public static final DeferredItem<DeferredSpawnEggItem> ANKER_EGG = egg("anker", ANKER);
    public static final DeferredItem<DeferredSpawnEggItem> STONESTAKE_EGG = egg("stonestake", STONESTAKE);
    private static DeferredItem<DeferredSpawnEggItem> egg(String name, DeferredHolder<EntityType<?>, ? extends EntityType<? extends net.minecraft.world.entity.Mob>> type) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    }

    public static final DeferredItem<Item> CLUB_FRAGMENT = ITEMS.register("anker_club_fragment", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> HORN_SHARD = ITEMS.register("stonestake_horn_shard", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    /** The Anker Mace: a mace whose head is a piece of Anker club: 11 damage instead of 6, and twice the durability. */
    public static final DeferredItem<MaceItem> ANKER_MACE = ITEMS.register("anker_mace", () -> new AnkerMaceItem(new Item.Properties().rarity(Rarity.EPIC)
            .durability(1000).component(DataComponents.TOOL, MaceItem.createToolProperties()).attributes(AnkerMaceItem.attributes())));
    public static final DeferredItem<GrapplingHookItem> GRAPPLING_HOOK = ITEMS.register("grappling_hook", () -> new GrapplingHookItem(new Item.Properties().durability(128).rarity(Rarity.RARE)));

    static final class AnkerMaceItem extends MaceItem {
        public static final double DAMAGE = 11;
        AnkerMaceItem(Properties properties) { super(properties); }
        static ItemAttributeModifiers attributes() {
            return ItemAttributeModifiers.builder()
                    .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DAMAGE - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                    .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -3.4F, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                    .build();
        }
    }

    private MonsterUpdate6() { }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus); ITEMS.register(bus);
        bus.addListener(MonsterUpdate6::attributes);
        bus.addListener(MonsterUpdate6::spawnPlacements);
    }

    public static void tabItems(CreativeModeTab.Output output) {
        output.accept(CLUB_FRAGMENT.get()); output.accept(ANKER_MACE.get()); output.accept(HORN_SHARD.get()); output.accept(GRAPPLING_HOOK.get());
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ANKER.get(), AnkerEntity.createAttributes().build());
        event.put(STONESTAKE.get(), StonestakeEntity.createAttributes().build());
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var op = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        var ground = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        event.register(ANKER.get(), SpawnPlacementTypes.ON_GROUND, ground, AnkerEntity::canSpawn, op);
        event.register(STONESTAKE.get(), SpawnPlacementTypes.ON_GROUND, ground, StonestakeEntity::canSpawn, op);
    }
}
