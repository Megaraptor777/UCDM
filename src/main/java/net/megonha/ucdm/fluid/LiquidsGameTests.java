package net.megonha.ucdm.fluid;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The mod's liquids run, are carried in buckets, harden and hurt as liquids do. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class LiquidsGameTests {
    /** A floor with walls around it. */
    private static void basin(GameTestHelper helper, int x, int z, int sizeX, int sizeZ, int depth) {
        for (int i = -1; i <= sizeX; i++) for (int k = -1; k <= sizeZ; k++) for (int y = 1; y <= 1 + depth; y++)
            if (y == 1 || i < 0 || k < 0 || i == sizeX || k == sizeZ) helper.setBlock(new BlockPos(x + i, y, z + k), Blocks.STONE);
    }

    /** One source fills a trough, lower and lower with the distance; without it the liquid drains away. */
    @GameTest(template = "large", timeoutTicks = 500, batch = "liquids_run")
    public static void theLiquidsRunAndDrain(GameTestHelper helper) {
        for (int n = 0; n < Liquids.ALL.size(); n++) {
            basin(helper, 4, 4 + n * 4, 10, 1, 1);
            helper.setBlock(new BlockPos(4, 2, 4 + n * 4), Liquids.ALL.get(n).block().get());
        }
        helper.runAfterDelay(200, () -> {
            for (int n = 0; n < Liquids.ALL.size(); n++) {
                var liquid = Liquids.ALL.get(n);
                int z = 4 + n * 4, reach = 0;
                float before = 1;
                for (int x = 5; x < 14; x++) {
                    var state = helper.getBlockState(new BlockPos(x, 2, z)).getFluidState();
                    if (state.isEmpty()) break;
                    helper.assertTrue(state.getFluidType() == liquid.type().get() && !state.isSource() && state.getOwnHeight() < before, liquid.name() + " runs lower and lower");
                    before = state.getOwnHeight(); reach++;
                }
                helper.assertTrue(reach == (liquid == Liquids.MOLTEN_GLASS || liquid == Liquids.PEPPER_SAUCE ? 3 : 7), liquid.name() + " runs " + reach + " blocks");
                helper.setBlock(new BlockPos(4, 2, z), Blocks.AIR);
            }
            helper.runAfterDelay(260, () -> {
                for (int n = 0; n < Liquids.ALL.size(); n++) for (int x = 4; x < 14; x++)
                    helper.assertTrue(helper.getBlockState(new BlockPos(x, 2, 4 + n * 4)).isAir(), Liquids.ALL.get(n).name() + " drains without its source");
                helper.succeed();
            });
        });
    }

    /** Each liquid is taken up by an empty bucket, poured back, held as one bucket of it by other mods' tanks, and is the item that its old block was. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void theLiquidsGoInBuckets(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = new BlockPos(5, 2, 5);
        basin(helper, 5, 5, 1, 1, 1);
        for (var liquid : Liquids.ALL) {
            ItemStack bucket = new ItemStack(liquid.bucket().get());
            helper.assertTrue(liquid.bucket().get().emptyContents(null, level, helper.absolutePos(at), null, bucket), liquid.name() + " is poured");
            var state = helper.getBlockState(at);
            helper.assertTrue(state.is(liquid.block().get()) && state.getValue(LiquidBlock.LEVEL) == 0, liquid.name() + " is there");
            ItemStack taken = liquid.block().get().pickupBlock(null, level, helper.absolutePos(at), state);
            helper.assertTrue(taken.is(liquid.bucket().get()) && helper.getBlockState(at).isAir(), liquid.name() + " is taken up again, got " + taken);
            var tank = taken.getCapability(Capabilities.FluidHandler.ITEM);
            helper.assertTrue(tank != null && tank.getFluidInTank(0).is(liquid.type().get()) && tank.getFluidInTank(0).getAmount() == 1000, liquid.name() + "'s bucket holds a bucket of it");
            helper.assertTrue(taken.getCraftingRemainingItem().is(Items.BUCKET), "and leaves an empty one");
            helper.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, liquid.name())) == liquid.bucket().get(), "The old item " + liquid.name() + " is now the bucket");
            if (liquid != Liquids.RUSTED_NEON) helper.assertTrue(level.getRecipeManager().getRecipes().stream().anyMatch(recipe -> recipe.value().getResultItem(level.registryAccess()).is(liquid.bucket().get())), liquid.name() + " has a recipe");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void waterHardensMoltenGlass(GameTestHelper helper) {
        basin(helper, 3, 3, 2, 1, 1);
        helper.setBlock(new BlockPos(3, 2, 3), Liquids.MOLTEN_GLASS.block().get());
        helper.setBlock(new BlockPos(4, 2, 3), Blocks.WATER);
        helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.ORANGE_STAINED_GLASS, new BlockPos(3, 2, 3)));
    }

    /** What each does to a stranger, and that the creature at home in it neither suffers nor swims. */
    @GameTest(template = "large", timeoutTicks = 200, batch = "liquids_natives")
    public static void theLiquidsHurtOnlyStrangers(GameTestHelper helper) {
        record Case(Liquids.Liquid liquid, String creature, Predicate<LivingEntity> hurt) { }
        Predicate<LivingEntity> burnt = mob -> mob.isOnFire() || !mob.isAlive();
        var cases = List.of(new Case(Liquids.VENOM, "giga_lurker", mob -> mob.hasEffect(MobEffects.POISON)), new Case(Liquids.NEON, "sauronyx", mob -> mob.hasEffect(MonsterUpdate8.THERMOJURASSIC_VENOM) || !mob.isAlive()),
                new Case(Liquids.MOLTEN_GLASS, "shogalla", burnt), new Case(Liquids.PEPPER_SAUCE, "pipimentox", burnt), new Case(Liquids.WINE, "berinkong", mob -> mob.hasEffect(MobEffects.CONFUSION)), new Case(Liquids.RUSTED_NEON, "rusted", mob -> mob.hasEffect(MonsterUpdate8.THERMOJURASSIC_VENOM) || !mob.isAlive()));
        List<Mob> pigs = new ArrayList<>(), natives = new ArrayList<>();
        for (int n = 0; n < cases.size(); n++) {
            int x = 3 + n % 3 * 20, z = 4 + n / 3 * 24;
            basin(helper, x, z, 16, 11, 1);
            for (BlockPos pos : BlockPos.betweenClosed(x, 2, z, x + 15, 2, z + 10)) helper.setBlock(pos, cases.get(n).liquid.block().get());
            pigs.add(helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(x + 14, 2, z + 9)));
            natives.add(helper.spawnWithNoFreeWill((EntityType<? extends Mob>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, cases.get(n).creature)), new BlockPos(x + 5, 2, z + 5)));
        }
        boolean[] hurt = new boolean[cases.size()];
        for (int t = 5; t <= 60; t += 5) helper.runAfterDelay(t, () -> { for (int n = 0; n < hurt.length; n++) hurt[n] |= cases.get(n).hurt.test(pigs.get(n)); });
        helper.runAfterDelay(61, () -> {
            for (int n = 0; n < cases.size(); n++) {
                var type = cases.get(n).liquid.type().get();
                Mob at = natives.get(n);
                String name = cases.get(n).liquid.name();
                helper.assertTrue(hurt[n], name + " hurts strangers");
                helper.assertTrue(at.getFluidTypeHeight(type) > 0.5, name + " reaches " + at);
                helper.assertTrue(!cases.get(n).hurt.test(at) && at.getHealth() == at.getMaxHealth(), at + " is not hurt by its " + name);
                helper.assertTrue(at.onGround() && !type.canSwim(at) && !type.canDrownIn(at) && type.canSwim(pigs.get(n)) == (cases.get(n).liquid != Liquids.MOLTEN_GLASS), at + " stands on the bottom of its " + name);
            }
            for (int n = 0; n < 4; n++) {   // the wine is only wine: anyone wades into it, as into water
                var fluid = cases.get(n).liquid.source().get().defaultFluidState();
                var path = fluid.getBlockPathType(helper.getLevel(), natives.get(n).blockPosition(), null, true);
                helper.assertTrue(natives.get(n).getPathfindingMalus(path) == 0 && pigs.get(n).getPathfindingMalus(path) != 0, natives.get(n) + " finds its way through its " + cases.get(n).liquid.name() + ", and a pig avoids it");
            }
            natives.forEach(Mob::discard); pigs.forEach(Mob::discard);
            helper.succeed();
        });
    }
}
