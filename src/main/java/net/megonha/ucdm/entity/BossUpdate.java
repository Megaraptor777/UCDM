package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.BlackFireRuneBlock;
import net.megonha.ucdm.block.SealedRockBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Boss Update: Rocket Tyrant, the necromancer sealed in a rock (with his dark doppelgangers and his shadow portals),
 * the Black Fire Rock Cave he sleeps in, its runes and its sealed rock. Ultracarbon and the carbon transformer live
 * with the other materials and machines (Materials, TechContent).
 */
public final class BossUpdate {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, UCDM.MODID);
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, UCDM.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<RocketTyrantEntity>> ROCKET_TYRANT = ENTITIES.register("rocket_tyrant",
            () -> EntityType.Builder.of(RocketTyrantEntity::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(16).updateInterval(1).build("ucdm:rocket_tyrant"));
    public static final DeferredHolder<EntityType<?>, EntityType<DoppelgangerEntity>> DOPPELGANGER = ENTITIES.register("doppelganger",
            () -> EntityType.Builder.of(DoppelgangerEntity::new, MobCategory.MONSTER).sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(16).build("ucdm:doppelganger"));
    public static final DeferredHolder<EntityType<?>, EntityType<ShadowPortalEntity>> SHADOW_PORTAL = ENTITIES.register("shadow_portal",
            () -> EntityType.Builder.<ShadowPortalEntity>of(ShadowPortalEntity::new, MobCategory.MISC).sized(2.4F, 0.2F).clientTrackingRange(10).updateInterval(5).build("ucdm:shadow_portal"));
    /** What his skills leave in the world for a while; none of it is ever saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<GraveHandsEntity>> GRAVE_HANDS = spell("grave_hands", GraveHandsEntity::new, 3.2F, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<BoneRibEntity>> BONE_RIB = spell("bone_rib", BoneRibEntity::new, 1, 2.2F);
    public static final DeferredHolder<EntityType<?>, EntityType<NegativeOrbEntity>> NEGATIVE_ORB = spell("negative_orb", NegativeOrbEntity::new, 0.8F, 0.8F);
    public static final DeferredHolder<EntityType<?>, EntityType<NegativePulseEntity>> NEGATIVE_PULSE = spell("negative_pulse", NegativePulseEntity::new, 1, 0.3F);
    private static <T extends RocketSpellEntity> DeferredHolder<EntityType<?>, EntityType<T>> spell(String name, EntityType.EntityFactory<T> factory, float width, float height) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height).clientTrackingRange(10).updateInterval(1).fireImmune().noSave().noSummon().build("ucdm:" + name));
    }

    public static final DeferredHolder<MobEffect, NecromancyEffect> NECROMANCY = MOB_EFFECTS.register("necromancy", NecromancyEffect::new);

    private static BlockBehaviour.Properties rock() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.POLISHED_DEEPSLATE).requiresCorrectToolForDrops();
    }
    /** The runes carved around the seal, purple and white, glowing until the seal is broken. */
    public static final DeferredBlock<BlackFireRuneBlock> PURPLE_RUNE = BLOCKS.register("black_fire_rune_purple",
            () -> new BlackFireRuneBlock(rock().strength(-1, 3600000).noLootTable().pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(BlackFireRuneBlock.LIT) ? 8 : 0)));
    public static final DeferredBlock<BlackFireRuneBlock> WHITE_RUNE = BLOCKS.register("black_fire_rune_white",
            () -> new BlackFireRuneBlock(rock().strength(-1, 3600000).noLootTable().pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(BlackFireRuneBlock.LIT) ? 8 : 0)));
    /** The rock Rocket Tyrant is sealed in: touch it and the seal breaks. */
    public static final DeferredBlock<SealedRockBlock> SEALED_ROCK = BLOCKS.register("sealed_rock",
            () -> new SealedRockBlock(rock().strength(-1, 3600000).noLootTable().pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(SealedRockBlock.SEALED) ? 12 : 2)));
    public static final DeferredItem<BlockItem> PURPLE_RUNE_ITEM = ITEMS.registerSimpleBlockItem(PURPLE_RUNE, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> WHITE_RUNE_ITEM = ITEMS.registerSimpleBlockItem(WHITE_RUNE, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> SEALED_ROCK_ITEM = ITEMS.registerSimpleBlockItem(SEALED_ROCK, new Item.Properties().rarity(Rarity.EPIC));

    public static final DeferredItem<DeferredSpawnEggItem> ROCKET_TYRANT_EGG = ITEMS.register("rocket_tyrant_spawn_egg",
            () -> new DeferredSpawnEggItem(ROCKET_TYRANT, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    /** Rocket Tyrant's trophy: a shard of the seal the four mages made, its runes gone dark. */
    public static final DeferredItem<Item> SEAL_FRAGMENT = ITEMS.register("seal_fragment",
            () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().rarity(Rarity.EPIC), net.minecraft.ChatFormatting.DARK_PURPLE));

    public static final DeferredHolder<Feature<?>, BlackFireCaveFeature> BLACK_FIRE_CAVE = FEATURES.register("black_fire_cave", BlackFireCaveFeature::new);

    private BossUpdate() { }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus); ITEMS.register(bus); BLOCKS.register(bus); FEATURES.register(bus); MOB_EFFECTS.register(bus);
        bus.addListener(BossUpdate::attributes);
        NeoForge.EVENT_BUS.addListener(RocketNecromancy::onDeath);
        NeoForge.EVENT_BUS.addListener(RocketNecromancy::minionTick);
        NeoForge.EVENT_BUS.addListener(RocketNecromancy::startTracking);
        NeoForge.EVENT_BUS.addListener(RocketNecromancy::drops);
        NeoForge.EVENT_BUS.addListener(RocketNecromancy::experience);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, RocketNecromancy::shadowBlow);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ROCKET_TYRANT.get(), RocketTyrantEntity.createAttributes().build());
        event.put(DOPPELGANGER.get(), DoppelgangerEntity.createAttributes().build());
    }
}
