package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.ColdMagmaBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class IceCaveGameTests {
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "cold_magma")
    public static void coldMagmaFreezesSlowsAndSneakingSoftensIt(GameTestHelper helper) {
        BlockPos block = new BlockPos(32, 1, 32);
        helper.setBlock(block, UCDM.COLD_MAGMA.get());
        var state = helper.getBlockState(block);
        Pig walker = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(32, 2, 32)), sneaker = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(34, 2, 32));
        for (Pig pig : new Pig[]{walker, sneaker}) { pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); pig.setHealth(100); }
        sneaker.setShiftKeyDown(true);
        var magma = (ColdMagmaBlock) state.getBlock();
        magma.stepOn(helper.getLevel(), helper.absolutePos(block), state, walker);
        magma.stepOn(helper.getLevel(), helper.absolutePos(block), state, sneaker);
        helper.assertTrue(walker.getHealth() == 96 && sneaker.getHealth() == 99, "Cold magma must deal 4 (1 while sneaking), got " + walker.getHealth() + "/" + sneaker.getHealth());
        helper.assertTrue(walker.getEffect(MobEffects.MOVEMENT_SLOWDOWN) != null && walker.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 2, "Cold magma must apply Slowness III");
        helper.assertTrue(state.getLightEmission() == Blocks.MAGMA_BLOCK.defaultBlockState().getLightEmission(), "Cold magma must glow like magma");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "ice_cave")
    public static void iceCaveIsAnOpenChamberGuardedByVankyu(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(32, 40, 32));
        helper.assertTrue(IceCaveFeature.generate(level, center, RandomSource.create(42)), "The cave must generate");
        helper.assertTrue(level.getBlockState(center.above(2)).isAir() && level.getBlockState(center.offset(6, 1, 0)).isAir(), "The cave must be open inside");
        // Room to fight: open floor at least 20 blocks out in every direction and at least 14 blocks of headroom in the middle.
        int floorY = center.getY() - 1;
        while (level.getBlockState(new BlockPos(center.getX(), floorY, center.getZ())).isAir()) floorY--;
        for (int[] d : new int[][]{{20, 0}, {-20, 0}, {0, 20}, {0, -20}})
            helper.assertTrue(level.getBlockState(new BlockPos(center.getX() + d[0], floorY + 3, center.getZ() + d[1])).isAir(), "The floor must stay open 20 blocks from the centre");
        for (int y = floorY + 1; y <= floorY + 14; y++)
            helper.assertTrue(level.getBlockState(new BlockPos(center.getX(), y, center.getZ())).isAir(), "The cave needs at least 14 blocks of headroom above Vankyu");
        int coldMagma = 0, ice = 0, rock = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-40, -22, -40), center.offset(40, 22, 40))) {
            var state = level.getBlockState(pos);
            if (state.is(UCDM.COLD_MAGMA.get())) coldMagma++;
            else if (state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE) || state.is(Blocks.SNOW_BLOCK)) ice++;
            else if (state.is(Blocks.COAL_BLOCK) || state.is(Blocks.BASALT)) rock++;
        }
        helper.assertTrue(coldMagma > 50 && ice > 500 && rock > 200, "The cave must be built of ice, snow, coal, basalt and cold magma: " + coldMagma + "/" + ice + "/" + rock);
        var guards = level.getEntitiesOfClass(VankyuEntity.class, new net.minecraft.world.phys.AABB(center).inflate(3, 10, 3));
        helper.assertTrue(guards.size() == 1 && guards.get(0).getTarget() == null, "Exactly one idle Vankyu must stand in the middle of the cave");
        guards.get(0).discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 30, batch = "pentagon_drops")
    public static void vankyuAndKakarekoDropTheirTrophies(GameTestHelper helper) {
        var vankyu = helper.spawn(UCDM.VANKYU.get(), new BlockPos(20, 2, 32)); vankyu.setNoAi(true);
        var kakareko = helper.spawn(UCDM.KAKAREKO.get(), new BlockPos(44, 2, 32)); kakareko.setNoAi(true);
        vankyu.kill(); kakareko.kill();
        helper.runAtTickTime(3, () -> {
            helper.assertTrue(count(helper, UCDM.COLD_FIRE_TOTEM.get()) == 1, "Vankyu must drop one Totem of Cold Fire");
            helper.assertTrue(count(helper, UCDM.KAKAREKO_TOTEM.get()) == 1, "Kakareko must drop its eye");
            helper.succeed();
        });
    }
    private static int count(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(8), drop -> drop.getItem().is(item))
                .stream().mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "ice_cave_spacing")
    public static void iceCavesAreOnePerRegionAndFarApart(GameTestHelper helper) {
        long seed = helper.getLevel().getSeed();
        var picks = new java.util.ArrayList<int[]>();
        int span = IceCaveFeature.REGION * 6;
        for (int x = -span; x < span; x++) for (int z = -span; z < span; z++) if (IceCaveFeature.isCaveChunk(seed, x, z)) picks.add(new int[]{x, z});
        helper.assertTrue(picks.size() == 12 * 12, "Exactly one cave chunk per region, got " + picks.size());
        int closest = Integer.MAX_VALUE;
        for (int a = 0; a < picks.size(); a++) for (int b = a + 1; b < picks.size(); b++)
            closest = Math.min(closest, Math.max(Math.abs(picks.get(a)[0] - picks.get(b)[0]), Math.abs(picks.get(a)[1] - picks.get(b)[1])));
        helper.assertTrue(closest >= IceCaveFeature.SEPARATION, "Caves must be at least " + IceCaveFeature.SEPARATION + " chunks apart, closest " + closest);
        helper.succeed();
    }
}
