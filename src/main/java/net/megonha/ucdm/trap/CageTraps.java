package net.megonha.ucdm.trap;

import java.util.EnumMap;
import java.util.Map;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.AmalgamEntity;
import net.megonha.ucdm.entity.BananosaurusEntity;
import net.megonha.ucdm.entity.BerinkongEntity;
import net.megonha.ucdm.entity.KillerKazuoEntity;
import net.megonha.ucdm.entity.KingLurkerRules;
import net.megonha.ucdm.entity.MegahornEntity;
import net.megonha.ucdm.entity.MonsterUpdate3;
import net.megonha.ucdm.entity.TattletoadEntity;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The cage traps (0.105.0): five cages, each of a better metal and for bigger creatures. One set on the ground shuts on whatever
 * steps into it, and is then carried about with the creature inside. A creature too big for it only bends it out of shape;
 * no boss can be held by any of them, and it is the one thing that breaks them.
 */
public final class CageTraps {
    private CageTraps() { }

    /** The metals, and the bulk (width x width x height, in blocks) of the biggest creature each of them holds. */
    public enum Tier {
        COPPER("copper", 1.05, MapColor.COLOR_ORANGE), IRON("iron", 6, MapColor.METAL), GOLD("gold", 30, MapColor.GOLD), DIAMOND("diamond", 100, MapColor.DIAMOND),
        TITANIUM("titanium", Double.MAX_VALUE, MapColor.COLOR_LIGHT_GRAY);
        public final String id; public final double most; final MapColor color;
        Tier(String id, double most, MapColor color) { this.id = id; this.most = most; this.color = color; }
        public String block() { return id + "_cage_trap"; }
    }

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, UCDM.MODID);

    /** The creature in a cage that is carried about, whole. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> CAGED = COMPONENTS.registerComponentType("caged_mob",
            builder -> builder.persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC));
    public static final Map<Tier, DeferredBlock<CageTrapBlock>> CAGES = new EnumMap<>(Tier.class);
    public static final Map<Tier, DeferredItem<CageTrapItem>> CAGE_ITEMS = new EnumMap<>(Tier.class);
    static {
        for (Tier tier : Tier.values()) {
            var block = BLOCKS.register(tier.block(), () -> new CageTrapBlock(tier, BlockBehaviour.Properties.of().mapColor(tier.color).strength(3, 1200).sound(SoundType.METAL).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false).pushReaction(PushReaction.BLOCK)));
            CAGES.put(tier, block); CAGE_ITEMS.put(tier, ITEMS.register(tier.block(), () -> new CageTrapItem(block.get(), new Item.Properties().stacksTo(16))));
        }
    }
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CageTrapBlockEntity>> BLOCK_ENTITY = BLOCK_ENTITIES.register("cage_trap",
            () -> BlockEntityType.Builder.of(CageTrapBlockEntity::new, CAGES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); BLOCK_ENTITIES.register(bus); COMPONENTS.register(bus); }

    /** The room it takes standing up: a young one takes less, and one asleep no less. */
    public static double bulk(Mob mob) { var size = mob.getDimensions(Pose.STANDING); return (double) size.width() * size.width() * size.height(); }
    public static boolean fits(Tier tier, Mob mob) { return bulk(mob) <= tier.most; }
    /** The bosses of this mod (all those of its creative tab), and whatever is one in the game or in another mod. */
    public static boolean boss(Mob mob) { return KingLurkerRules.boss(mob) || mob instanceof MegahornEntity || mob instanceof AmalgamEntity; }
    /** Whether it can be put away and brought back at all. */
    public static boolean holds(Mob mob) { return mob.isAlive() && mob.getType().canSerialize() && !boss(mob); }

    // --- The bait ---
    /** What may be left in a cage: food of any kind, for people or for animals, and what villagers, piglins and golems are fond of. */
    public static boolean bait(ItemStack stack) {
        return stack.has(DataComponents.FOOD) || stack.is(Tags.Items.ANIMAL_FOODS) || stack.is(Tags.Items.SEEDS) || stack.is(ItemTags.PIGLIN_LOVED) || stack.is(Tags.Items.GEMS_EMERALD) || stack.is(Tags.Items.INGOTS_IRON)
                || stack.is(net.minecraft.world.item.Items.HAY_BLOCK) || stack.is(net.minecraft.world.item.Items.KELP);
    }
    /** Whether this is what it would walk into a cage for. */
    public static boolean likes(Mob mob, ItemStack stack) {
        if (mob instanceof Animal animal && animal.isFood(stack)) return true;
        if (mob instanceof AbstractVillager) return stack.is(Tags.Items.GEMS_EMERALD) || stack.is(net.minecraft.world.item.Items.BREAD);
        if (mob instanceof AbstractPiglin) return stack.is(ItemTags.PIGLIN_LOVED);
        if (mob instanceof IronGolem) return stack.is(Tags.Items.INGOTS_IRON);
        if (mob instanceof TattletoadEntity || mob instanceof WaterAnimal) return stack.is(ItemTags.FISHES);
        if (mob instanceof BananosaurusEntity || mob instanceof BerinkongEntity || mob instanceof KillerKazuoEntity) return stack.is(MonsterUpdate3.BANANA.get());
        return mob instanceof Enemy && (stack.is(ItemTags.MEAT) || stack.is(ItemTags.FISHES) || stack.is(Tags.Items.FOODS_RAW_MEAT));
    }
}
