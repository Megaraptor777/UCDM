package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.ritual.GroveAltar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Altar do Bosque (ritual/GroveAltar), the only way left to call Mater Natura Gaia. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GroveAltarGameTests {
    static ServerPlayer player(GameTestHelper helper) {
        var level = helper.getLevel();
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "nature-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); player.setHealth(2000);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 32))));
        return player;
    }

    /** Dirt underneath, a moss block in the middle and the four saplings around it; returns the moss (absolute). */
    static BlockPos altar(GameTestHelper helper, Block... saplings) {
        for (int x = 31; x <= 33; x++) for (int z = 31; z <= 33; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
        helper.setBlock(new BlockPos(32, 2, 32), Blocks.MOSS_BLOCK);
        BlockPos moss = helper.absolutePos(new BlockPos(32, 2, 32));
        int i = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) helper.getLevel().setBlock(moss.relative(side), saplings[i++].defaultBlockState(), 3);
        return moss;
    }
    private static final Block[] FOUR = {Blocks.OAK_SAPLING, Blocks.BIRCH_SAPLING, Blocks.SPRUCE_SAPLING, Blocks.JUNGLE_SAPLING};
    private static ItemEntity apple(GameTestHelper helper, BlockPos moss, ServerPlayer thrower) {
        var item = new ItemEntity(helper.getLevel(), moss.getX() + 0.5, moss.getY() + 1, moss.getZ() + 0.5, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        item.setThrower(thrower); item.setNeverPickUp(); helper.getLevel().addFreshEntity(item);
        return item;
    }
    private static int apples(ServerPlayer player) { return player.getInventory().countItem(Items.ENCHANTED_GOLDEN_APPLE); }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "grove_altar_pattern")
    public static void altarNeedsMossAndFourDifferentSaplings(GameTestHelper helper) {
        BlockPos moss = altar(helper, FOUR);
        helper.assertTrue(GroveAltar.pattern(helper.getLevel(), moss), "Moss with four different saplings must be an altar");
        helper.getLevel().setBlock(moss.north(), Blocks.BIRCH_SAPLING.defaultBlockState(), 3);
        helper.assertTrue(!GroveAltar.pattern(helper.getLevel(), moss), "Two saplings of the same kind must not make an altar");
        altar(helper, Blocks.OAK_SAPLING, Blocks.BIRCH_SAPLING, Blocks.SPRUCE_SAPLING, Blocks.CHERRY_SAPLING);
        helper.getLevel().setBlock(moss, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        helper.assertTrue(!GroveAltar.pattern(helper.getLevel(), moss), "The middle must be a moss block");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "grove_altar_refusal")
    public static void refusingGivesTheAppleBackAndSummonsNothing(GameTestHelper helper) {
        var player = player(helper); BlockPos moss = altar(helper, FOUR);
        var item = apple(helper, moss, player);
        GroveAltar.offer(player, helper.getLevel(), moss, item);
        helper.assertTrue(item.isRemoved() && GroveAltar.pending(player) && apples(player) == 0, "The offer must take the apple and wait for an answer");
        helper.assertTrue(!GroveAltar.answer(player, false), "Refusing must not call Gaia");
        helper.assertTrue(apples(player) == 1 && !GroveAltar.pending(player), "Refusing must give the apple back");
        helper.assertTrue(GroveAltar.pattern(helper.getLevel(), moss), "Refusing must leave the altar untouched");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(MaterNaturaGaiaEntity.class, player.getBoundingBox().inflate(120)).isEmpty(), "Refusing must summon nothing");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "grove_altar_challenge")
    public static void acceptingWithersTheAltarAndGaiaDescendsOnce(GameTestHelper helper) {
        var player = player(helper); var level = helper.getLevel(); BlockPos moss = altar(helper, FOUR);
        GroveAltar.offer(player, level, moss, apple(helper, moss, player));
        helper.assertTrue(GroveAltar.answer(player, true), "Accepting must call Gaia");
        helper.assertTrue(level.getBlockState(moss).is(Blocks.DIRT), "The moss must turn to dirt");
        for (Direction side : Direction.Plane.HORIZONTAL)
            helper.assertTrue(level.getBlockState(moss.relative(side)).is(Blocks.DEAD_BUSH), "The saplings must wither");
        var bosses = level.getEntitiesOfClass(MaterNaturaGaiaEntity.class, player.getBoundingBox().inflate(120));
        helper.assertTrue(bosses.size() == 1, "The altar must call exactly one Gaia");
        var gaia = bosses.getFirst(); double initialY = gaia.getY();
        helper.assertTrue(initialY >= moss.getY() + 40 && gaia.getTarget() == player && BossTargeting.isRevealed(gaia, player),
                "Gaia must appear high above the altar and know the challenger");
        // A second altar while she is still alive gives its apple back.
        BlockPos again = altar(helper, FOUR);
        GroveAltar.offer(player, level, again, apple(helper, again, player));
        helper.assertTrue(!GroveAltar.answer(player, true) && apples(player) == 1, "An active Gaia must not be duplicated; the apple comes back");
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(gaia.getY() < initialY - 20 && gaia.getTarget() == player, "Gaia must visibly descend toward the challenger");
            gaia.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "grove_altar_biome")
    public static void anAppleOutsideAForestAtNightIsIgnored(GameTestHelper helper) {
        // The test world is not a forest or jungle at night, so an apple thrown on the altar must just lie there.
        var player = player(helper); BlockPos moss = altar(helper, FOUR);
        var item = apple(helper, moss, player);
        helper.runAtTickTime(40, () -> {
            if (!GroveAltar.grove(helper.getLevel(), moss))
                helper.assertTrue(!item.isRemoved() && !GroveAltar.pending(player), "Outside a grove the apple must stay where it fell");
            item.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "grove_spawn_eggs")
    public static void spawnEggsAndZasworderHeadHeight(GameTestHelper helper) {
        var boss = helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(2, 2, 2)); boss.setNoAi(true);
        helper.assertTrue(Math.abs(boss.getBbHeight() - 5.375) < 0.001 && Math.abs(boss.getBbWidth() - 3.6) < 0.001,
                "Zasworder hitbox must reach the model head without changing width");
        helper.assertTrue(UCDM.ZASWORDER_EGG.get().getType(ItemStack.EMPTY) == UCDM.ZASWORDER.get()
                && UCDM.SAURON_SPAWN_EGG.get().getType(ItemStack.EMPTY) == UCDM.SAURON.get(), "New eggs must spawn their respective bosses");
        helper.succeed();
    }
}
