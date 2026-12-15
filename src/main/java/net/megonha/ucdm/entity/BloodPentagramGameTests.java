package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.ritual.BloodPentagram;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Scathrax's Blood Pentagram (ritual/BloodPentagram, 0.35.0). */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BloodPentagramGameTests {
    private static final String PENDING = "UcdmScathraxChallengeUntil";
    private static final BlockPos MIDDLE = new BlockPos(32, 2, 32);

    private static void floor(GameTestHelper helper) {
        for (int x = 24; x <= 40; x++) for (int z = 24; z <= 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = GroveAltarGameTests.player(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(MIDDLE.offset(4, 0, 0));
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BloodPentagram.DAGGER.get()));
        return player;
    }
    private static boolean useDagger(ServerPlayer player, BlockPos clicked) {
        return BloodPentagram.DAGGER.get().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(clicked.getCenter().add(0, 0.5, 0), Direction.UP, clicked, false))).consumesAction();
    }
    /** The great pentagram already drawn around MIDDLE, with its four black candles. */
    private static BlockPos altar(GameTestHelper helper, boolean lit) {
        floor(helper);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            helper.setBlock(MIDDLE.offset(dx, 0, dz), BloodPentagram.sigil(2 + (dx + 1) + (dz + 1) * 3));
        light(helper, lit);
        return helper.absolutePos(MIDDLE);
    }
    private static void light(GameTestHelper helper, boolean lit) {
        for (BlockPos c : new BlockPos[] {MIDDLE.north(2), MIDDLE.south(2), MIDDLE.east(2), MIDDLE.west(2)})
            helper.setBlock(c, Blocks.BLACK_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, lit));
    }
    private static void sacrificePig(GameTestHelper helper, ServerPlayer player) {
        helper.spawnWithNoFreeWill(EntityType.PIG, MIDDLE.east()).hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "blood_pentagram_drawing")
    public static void daggerCutsTheHandAndNinePentagramsJoinIntoOne(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper);
        helper.runAtTickTime(70, () -> cutAndDraw(helper, player));   // after a new player's 3 s of spawn protection
    }
    private static void cutAndDraw(GameTestHelper helper, ServerPlayer player) {
        var level = helper.getLevel();
        BlockPos floor = helper.absolutePos(MIDDLE.below()), pool = floor.above();
        // Without sneaking the dagger does nothing to the floor.
        helper.assertFalse(useDagger(player, floor), "Only sneaking cuts the hand");
        player.setShiftKeyDown(true);
        float health = player.getHealth();
        helper.assertTrue(useDagger(player, floor) && level.getBlockState(pool).is(BloodPentagram.SIGIL_BLOCK.get())
                && level.getBlockState(pool).getValue(BloodPentagram.SIGIL) == 0, "Sneak + use on the floor leaves a pool of blood");
        helper.assertTrue(player.getHealth() <= health - BloodPentagram.CUT_DAMAGE + 0.01, "The cut hurts the one holding the dagger");
        helper.assertFalse(useDagger(player, helper.absolutePos(MIDDLE.offset(1, -1, 0))), "The dagger needs a moment between cuts");
        player.setShiftKeyDown(false);
        helper.assertTrue(useDagger(player, pool) && level.getBlockState(pool).getValue(BloodPentagram.SIGIL) == 1, "Using the dagger on the pool draws a pentagram");
        // Eight more pentagrams around it and one last pool: drawing the last one joins them.
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (dx != 0 || dz != 0) helper.setBlock(MIDDLE.offset(dx, 0, dz), BloodPentagram.sigil(dx == 1 && dz == 1 ? 0 : 1));
        helper.assertFalse(BloodPentagram.great(level, pool), "Eight pentagrams are not enough");
        useDagger(player, helper.absolutePos(MIDDLE.offset(1, 0, 1)));
        helper.assertTrue(BloodPentagram.great(level, pool), "Nine pentagrams in a 3x3 join into the great pentagram");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "blood_pentagram_ritual")
    public static void sacrificeOnTheLitPentagramAsksThenScathraxRisesFromBlackBlood(GameTestHelper helper) {
        BlockPos center = altar(helper, true);
        var level = helper.getLevel();
        ServerPlayer player = player(helper);
        helper.runAtTickTime(1, () -> {
            sacrificePig(helper, player);
            helper.assertTrue(player.getPersistentData().contains(PENDING), "An animal killed on the lit pentagram asks its killer");
            helper.assertFalse(BloodPentagram.answer(player, false), "No must not summon");
            helper.assertTrue(BloodPentagram.great(level, center) && !BloodPentagram.candles(level, center), "No keeps the pentagram and puts the candles out");
            light(helper, true);
            sacrificePig(helper, player);
            helper.assertTrue(BloodPentagram.answer(player, true), "Yes must call Scathrax");
            player.setGameMode(GameType.CREATIVE);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                helper.assertTrue(level.getBlockState(center.offset(dx, 0, dz)).getValue(BloodPentagram.BLACK), "The pentagram turns black");
            helper.assertTrue(level.getEntitiesOfClass(ScathraxEntity.class, player.getBoundingBox().inflate(64)).isEmpty(), "Scathrax waits a few seconds");
        });
        helper.runAtTickTime(1 + BloodPentagram.BLACKEN_TICKS + 5, () -> {
            helper.assertFalse(level.getBlockState(center).is(BloodPentagram.SIGIL_BLOCK.get()), "The black pentagram melts away");
            helper.assertFalse(level.getEntitiesOfClass(BloodPoolEntity.class, new net.minecraft.world.phys.AABB(center).inflate(2), p -> p.radius() > 3).isEmpty(),
                    "...into a pool of black blood bigger than the pentagram");
            helper.assertTrue(level.getEntitiesOfClass(ScathraxEntity.class, player.getBoundingBox().inflate(64)).isEmpty(), "Scathrax is still below");
        });
        helper.runAtTickTime(1 + BloodPentagram.RISE_TICKS + 5, () -> {
            var bosses = level.getEntitiesOfClass(ScathraxEntity.class, player.getBoundingBox().inflate(64));
            helper.assertTrue(bosses.size() == 1 && bosses.getFirst().isEmerging() && Math.abs(bosses.getFirst().getX() - center.getX() - 0.5) < 0.01,
                    "Scathrax climbs out of the middle of the pool");
        });
        helper.runAtTickTime(1 + BloodPentagram.RISE_TICKS + 70, () -> {
            var boss = level.getEntitiesOfClass(ScathraxEntity.class, player.getBoundingBox().inflate(64)).getFirst();
            helper.assertFalse(boss.isEmerging(), "Scathrax must finish rising");
            boss.discard();
        });
        helper.runAtTickTime(1 + BloodPentagram.POOL_TICKS + 20, () -> {
            helper.assertTrue(level.getEntitiesOfClass(BloodPoolEntity.class, new net.minecraft.world.phys.AABB(center).inflate(4)).isEmpty(), "The black pool dries away");
            player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "blood_pentagram_unlit")
    public static void withoutTheFourLitCandlesASacrificeIsJustDinner(GameTestHelper helper) {
        BlockPos center = altar(helper, false);
        ServerPlayer player = player(helper);
        sacrificePig(helper, player);
        helper.assertFalse(player.getPersistentData().contains(PENDING), "Unlit candles: nothing answers");
        light(helper, true);
        helper.setBlock(MIDDLE.west(2), Blocks.AIR);
        sacrificePig(helper, player);
        helper.assertFalse(player.getPersistentData().contains(PENDING), "Three candles are not enough");
        light(helper, true);
        helper.spawnWithNoFreeWill(EntityType.PIG, MIDDLE.east(4)).hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
        helper.assertFalse(player.getPersistentData().contains(PENDING), "The sacrifice must die on the pentagram");
        helper.assertTrue(BloodPentagram.great(helper.getLevel(), center), "The pentagram stays");
        player.discard(); helper.succeed();
    }
}
