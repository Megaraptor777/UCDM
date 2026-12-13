package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.BananaWood;
import net.megonha.ucdm.material.Materials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Update 0.32.0: nuggets, the banana wood and wild banana trees, the commoner ores, the new drops and recipes. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class Update032GameTests {
    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name); }
    private static String text(GameTestHelper helper, String path) {
        var file = helper.getLevel().getServer().getResourceManager().getResource(id(path));
        if (file.isEmpty()) { helper.fail("Missing " + path); return ""; }
        try (var reader = file.get().openAsReader()) { return reader.lines().reduce("", String::concat); }
        catch (java.io.IOException e) { helper.fail("Could not read " + path); return ""; }
    }
    private static ItemStack craft(GameTestHelper helper, int width, int height, List<ItemStack> grid) {
        var level = helper.getLevel();
        var input = CraftingInput.of(width, height, grid);
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).map(r -> r.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "u032_nuggets")
    public static void nuggetsMakeIngotsAndGearMeltsIntoNuggets(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int i = 0; i < Materials.NUGGETS.size(); i++) {
            String metal = Materials.NUGGETS.get(i);
            var nugget = Materials.NUGGET_ITEMS.get(i).get();
            var ingot = BuiltInRegistries.ITEM.get(id(metal + "_ingot"));
            ItemStack nine = craft(helper, 1, 1, List.of(new ItemStack(ingot)));
            helper.assertTrue(nine.is(nugget) && nine.getCount() == 9, "An ingot of " + metal + " breaks into 9 nuggets, got " + nine);
            ItemStack back = craft(helper, 3, 3, NonNullList.withSize(9, new ItemStack(nugget)));
            helper.assertTrue(back.is(ingot) && back.getCount() == 1, "Nine " + metal + " nuggets make an ingot, got " + back);
            for (String piece : List.of("sword", "pickaxe", "helmet", "boots"))
                for (var type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
                    var gear = new SingleRecipeInput(new ItemStack(BuiltInRegistries.ITEM.get(id(metal + "_" + piece))));
                    boolean melts = type == RecipeType.SMELTING
                            ? level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, gear, level).map(r -> r.value().getResultItem(level.registryAccess()).is(nugget)).orElse(false)
                            : level.getRecipeManager().getRecipeFor(RecipeType.BLASTING, gear, level).map(r -> r.value().getResultItem(level.registryAccess()).is(nugget)).orElse(false);
                    helper.assertTrue(melts, "A " + metal + " " + piece + " melts into a nugget");
                }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "u032_renames")
    public static void oldTrophiesAndTheElectricFinBecomeTheNewItems(GameTestHelper helper) {
        helper.assertTrue(BuiltInRegistries.ITEM.get(id("gold_coin")) == UCDM.PENASYD_TOTEM.get()
                && BuiltInRegistries.ITEM.get(id("kakareko_eye")) == UCDM.KAKAREKO_TOTEM.get()
                && BuiltInRegistries.ITEM.get(id("black_blood_flask")) == UCDM.SCATHRAX_TOTEM.get()
                && BuiltInRegistries.ITEM.get(id("dryoskel_seed")) == UCDM.DRYOSKEL_TOTEM.get()
                && BuiltInRegistries.ITEM.get(id("electric_fin")) == UCDM.BOGARAS_SCALE.get(), "Old items in saved worlds must turn into the new ones");
        for (String boss : List.of("kakareko", "penasyd", "scathrax", "dryoskel"))
            helper.assertTrue(text(helper, "loot_table/entities/" + boss + ".json").contains("ucdm:" + boss + "_totem"), boss + " must drop its totem");
        helper.assertTrue(text(helper, "loot_table/entities/bogaras.json").contains("ucdm:bogaras_scale"), "Bogaras must drop its scale");
        String lurker = text(helper, "loot_table/entities/grim_lurker.json");
        helper.assertTrue(lurker.contains("ucdm:lurker_hide") && lurker.contains("minecraft:killed_by_player"), "The Grim Lurker may drop a lurker hide when a player kills it");
        ItemStack leather = craft(helper, 1, 1, List.of(new ItemStack(MonsterUpdate3.LURKER_HIDE.get())));
        helper.assertTrue(leather.is(Items.LEATHER) && leather.getCount() == 2, "A lurker hide tans into two leather");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "u032_grapple")
    public static void theGrapplingHookNeedsALauncher(GameTestHelper helper) {
        ItemStack hook = craft(helper, 3, 3, List.of(ItemStack.EMPTY, new ItemStack(MonsterUpdate6.HORN_SHARD.get()), new ItemStack(MonsterUpdate6.HORN_SHARD.get()),
                new ItemStack(Items.IRON_INGOT), new ItemStack(Items.CROSSBOW), new ItemStack(MonsterUpdate6.HORN_SHARD.get()),
                new ItemStack(Items.LEATHER), new ItemStack(Items.TRIPWIRE_HOOK), new ItemStack(Items.LEAD)));
        helper.assertTrue(hook.is(MonsterUpdate6.GRAPPLING_HOOK.get()), "Horn shards, iron, a crossbow, leather, a tripwire hook and a lead make the hook");
        ItemStack old = craft(helper, 3, 3, List.of(new ItemStack(MonsterUpdate6.HORN_SHARD.get()), ItemStack.EMPTY, new ItemStack(MonsterUpdate6.HORN_SHARD.get()),
                ItemStack.EMPTY, new ItemStack(MonsterUpdate6.HORN_SHARD.get()), ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.LEAD), ItemStack.EMPTY));
        helper.assertTrue(old.isEmpty(), "The old three-shards-and-a-lead recipe is gone");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "u032_banana_wood")
    public static void bananaWoodStripsCraftsAndHoldsSigns(GameTestHelper helper) {
        var level = helper.getLevel();
        @SuppressWarnings("removal") var player = helper.makeMockServerPlayerInLevel();
        BlockPos stem = new BlockPos(3, 2, 3);
        helper.setBlock(stem, MonsterUpdate3.BANANA_STEM.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        BlockPos abs = helper.absolutePos(stem);
        var context = new UseOnContext(level, player, InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE),
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        var stripped = level.getBlockState(abs).getToolModifiedState(context, ItemAbilities.AXE_STRIP, false);
        helper.assertTrue(stripped != null && stripped.is(BananaWood.STRIPPED_STEM.get()) && stripped.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X,
                "An axe strips a banana stem, keeping its direction");
        ItemStack planks = craft(helper, 1, 1, List.of(new ItemStack(MonsterUpdate3.BANANA_STEM.get())));
        helper.assertTrue(planks.is(BananaWood.PLANKS.get().asItem()) && planks.getCount() == 4, "A banana stem makes four banana planks, got " + planks);
        ItemStack sticks = craft(helper, 1, 2, List.of(new ItemStack(BananaWood.PLANKS.get()), new ItemStack(BananaWood.PLANKS.get())));
        helper.assertTrue(sticks.is(Items.STICK), "Banana planks count as planks");
        helper.setBlock(new BlockPos(5, 2, 5), BananaWood.SIGN.get());
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(new BlockPos(5, 2, 5))) instanceof SignBlockEntity, "The banana sign keeps its text");
        helper.setBlock(new BlockPos(7, 3, 7), Blocks.OAK_PLANKS);
        helper.setBlock(new BlockPos(7, 2, 7), BananaWood.HANGING_SIGN.get());
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(new BlockPos(7, 2, 7))) instanceof HangingSignBlockEntity, "So does the hanging sign");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "u032_banana_beach")
    public static void wildBananaTreesGrowOnTheSand(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 28; x <= 36; x++) for (int z = 28; z <= 36; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.SAND);
        BlockPos at = helper.absolutePos(new BlockPos(32, 2, 32));
        ConfiguredFeature<?, ?> tree = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, id("banana_tree")));
        helper.assertTrue(tree.place(level, level.getChunkSource().getGenerator(), level.random, at), "A banana tree grows on the beach sand");
        int stem = 0;
        while (level.getBlockState(at.above(stem)).is(MonsterUpdate3.BANANA_STEM.get())) stem++;
        helper.assertTrue(stem >= 6, "The wild tree is as tall as a grown one, got " + stem);
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "u032_ores")
    public static void theRareOresNowGenerate(GameTestHelper helper) {
        var level = helper.getLevel();
        for (var ore : List.of("titanium", "platinum", "adamantite", "meganium", "cobalt")) {
            boolean nether = ore.equals("cobalt");
            for (int x = 20; x < 44; x++) for (int y = 2; y < 26; y++) for (int z = 20; z < 44; z++)
                helper.setBlock(new BlockPos(x, y, z), nether ? Blocks.NETHERRACK : Blocks.DEEPSLATE);
            ConfiguredFeature<?, ?> vein = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                    .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, id("ore_" + ore)));
            var random = net.minecraft.util.RandomSource.create(7);
            for (int i = 0; i < 10; i++) vein.place(level, level.getChunkSource().getGenerator(), random, helper.absolutePos(new BlockPos(32, 14, 32)));
            int found = 0;
            for (int x = 20; x < 44; x++) for (int y = 2; y < 26; y++) for (int z = 20; z < 44; z++)
                if (BuiltInRegistries.BLOCK.getKey(helper.getBlockState(new BlockPos(x, y, z)).getBlock()).getPath().contains(ore + "_ore")) found++;
            helper.assertTrue(found >= 15, "Ten " + ore + " veins must leave a fair amount of ore, left " + found);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "u032_sites")
    public static void denAndVillageCandidatesStayInsideTheirRegions(GameTestHelper helper) {
        long seed = helper.getLevel().getSeed();
        for (var kind : List.of(RegionSites.MOGGER_DEN, RegionSites.TATTLETOAD_VILLAGE))
            for (int rx = -3; rx <= 3; rx++) for (int rz = -3; rz <= 3; rz++) {
                ChunkPos chunk = RegionSites.candidate(seed, kind, rx, rz);
                helper.assertTrue(Math.floorDiv(chunk.x, kind.region()) == rx && Math.floorDiv(chunk.z, kind.region()) == rz
                        && Math.floorMod(chunk.x, kind.region()) < kind.region() - kind.separation(), "A candidate stays in its region, apart from its neighbours'");
                helper.assertTrue(chunk.equals(RegionSites.candidate(seed, kind, rx, rz)), "The candidate depends on the seed alone");
            }
        helper.succeed();
    }
}
