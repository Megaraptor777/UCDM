package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BossPursuitGameTests {
    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "pursuit-player");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos)));
        level.getChunkSource().move(player);
        return player;
    }
    private static void suppressAbilities(Mob boss) {
        CompoundTag tag = new CompoundTag(); boss.addAdditionalSaveData(tag); tag.putInt("GlobalCooldown", 10000);
        boss.readAdditionalSaveData(tag); boss.setNoAi(false);
    }

    @GameTest(template = "pursuit_arena", timeoutTicks = 30, batch = "boss_long_range_sight")
    public static void allBossesSeeToTheEdgeOfTheirRangeButRespectWalls(GameTestHelper helper) {
        var target = player(helper, new BlockPos(152, 2, 24));
        Mob[] bosses = {helper.spawn(UCDM.SAURON.get(), new BlockPos(32, 2, 20)),
                helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(32, 2, 24)), helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 28))};
        for (Mob boss : bosses) {
            boss.setNoGravity(true); boss.setNoAi(false); boss.setTarget(target);
            helper.assertTrue(boss.distanceTo(target) > 115 && boss.hasLineOfSight(target), "A boss must see almost to the edge of its 128 blocks");
            BossTargeting.validateCurrent(boss);
            helper.assertTrue(boss.getTarget() == target, "A visible player near the edge of the range must remain a valid pursuit target");
            boss.setNoAi(true);
        }
        for (int y = 1; y <= 25; y++) for (int z = 8; z <= 40; z++) helper.setBlock(new BlockPos(92, y, z), Blocks.OBSIDIAN);
        for (Mob boss : bosses) {
            helper.assertTrue(!boss.hasLineOfSight(target), "Long-range vision must still be blocked by walls");
            helper.assertTrue(boss.hurt(boss.damageSources().mobAttack(target), 100), "Player provocation must register");
            helper.assertTrue(boss.hasLineOfSight(target), "The known aggressor must remain visible through the wall");
        }
        target.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(165, 2, 24))));
        for (Mob boss : bosses) {
            boss.setNoAi(false); BossTargeting.validateCurrent(boss); boss.setNoAi(true);
            helper.assertTrue(boss.getTarget() == null, "Tracking must stop beyond the 128-block range");
            boss.discard();
        }
        target.discard(); helper.succeed();
    }

    @GameTest(template = "pursuit_arena", timeoutTicks = 150, batch = "boss_long_range_movement")
    public static void allBossesMoveTowardAPlayerAtTheEdgeOfTheirRange(GameTestHelper helper) {
        for (int x = 20; x <= 180; x++) for (int z = 12; z <= 38; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        var target = player(helper, new BlockPos(150, 2, 24));
        Mob[] bosses = {helper.spawn(UCDM.SAURON.get(), new BlockPos(32, 2, 16)),
                helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(32, 2, 24)), helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32))};
        BossPursuitActivity[] startup = new BossPursuitActivity[3];
        double[] startX = new double[3];
        for (int i = 0; i < bosses.length; i++) {
            Mob boss = bosses[i]; suppressAbilities(boss); boss.setTarget(target); startX[i] = boss.getX();
            startup[i] = new BossPursuitActivity(); startup[i].update(boss, target);
            helper.assertTrue(startup[i].isActive(), "Active pursuit must keep the boss's simulation area ticking");
            if (boss instanceof PathfinderMob ground && !(boss instanceof MaterNaturaGaiaEntity)) {
                Vec3 waypoint = LongRangeMeleeAttackGoal.nextWaypoint(ground, target);
                helper.assertTrue(waypoint.distanceTo(boss.position()) < 18 && waypoint.x > boss.getX() + 10,
                        "Ground pursuit must use a reachable local segment, not one enormous distant path");
                var goal = new LongRangeMeleeAttackGoal(ground, 1, () -> true);
                helper.assertTrue(goal.canUse(), "A distant target must start pursuit even before a full path is available");
            }
        }
        helper.runAtTickTime(120, () -> {
            for (int i = 0; i < bosses.length; i++) {
                Mob boss = bosses[i];
                helper.assertTrue(boss.getTarget() == target && boss.getX() > startX[i] + 10,
                        "Boss must continue advancing toward a distant player: " + boss.getType() + " at " + boss.position());
                boss.discard(); startup[i].clear();
                helper.assertTrue(!startup[i].isActive(), "Temporary pursuit activity must be released on cleanup");
            }
            target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 30, batch = "boss_pursuit_activity_cleanup")
    public static void activityTicketsFollowBossAndReleaseWhenTargetIsLost(GameTestHelper helper) {
        var target = player(helper, new BlockPos(52, 2, 32));
        var boss = helper.spawn(UCDM.GAIA.get(), new BlockPos(12, 2, 32)); suppressAbilities(boss); boss.setTarget(target);
        var activity = new BossPursuitActivity(); activity.update(boss, target);
        helper.assertTrue(activity.isActive() && activity.activeChunk().equals(boss.chunkPosition()), "Activity must start in the boss's current chunk");
        boss.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(36, 2, 32)))); activity.update(boss, target);
        helper.assertTrue(activity.activeChunk().equals(boss.chunkPosition()), "The activity region must move with the pursuing boss");
        boss.setNoAi(true); activity.update(boss, target);
        helper.assertTrue(!activity.isActive(), "NoAI must release the pursuit activity region");
        boss.setNoAi(false); target.discard(); activity.update(boss, target);
        helper.assertTrue(!activity.isActive(), "A dead or removed target must release pursuit activity");
        boss.discard(); helper.succeed();
    }

    /** Creatures far from every player are left alone, or the boss would follow them past the horizon and freeze there. */
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_leash")
    public static void bossesDoNotFollowCreaturesPastTheHorizon(GameTestHelper helper) {
        helper.assertTrue(BossTargeting.leash(12, 12) == 128 && BossTargeting.leash(8, 12) == 112 && BossTargeting.leash(12, 5) == 64 && BossTargeting.leash(2, 2) == 32,
                "The leash follows the smaller of the two distances, up to the tracking range");
        var level = helper.getLevel();
        var player = player(helper, new BlockPos(20, 2, 32));
        Vec3 home = player.position(), far = home.add(50000, 0, 0);   // away from the always active chunks of the tests
        var list = level.getServer().getPlayerList();
        int leash = BossTargeting.leash(Math.min(player.requestedViewDistance(), list.getViewDistance()), list.getSimulationDistance());
        player.setPos(far);
        // None of these joins the world: only the decision is under test, and nothing out there gets loaded.
        var boss = UCDM.ZASWORDER.get().create(level); var cow = EntityType.COW.create(level);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", cow.getUUID());   // known without needing to see it
        boss.setPos(far.add(leash - 10, 0, 0));
        cow.setPos(far.add(leash - 5, 0, 0));
        helper.assertTrue(BossTargeting.canTrack(boss, cow), "A creature near the player is prey");
        cow.setPos(far.add(leash + 5, 0, 0));
        helper.assertTrue(!BossTargeting.canTrack(boss, cow), "A creature beyond the leash is not, however close to the boss");
        boss.setTarget(cow); BossTargeting.validateCurrent(boss);
        helper.assertTrue(boss.getTarget() == null, "Prey that runs past the leash is given up");
        boss.setPos(far.add(leash + 60, 0, 0));
        helper.assertTrue(BossTargeting.canTrack(boss, cow), "A boss already out there may hunt its way back towards the player");
        cow.setPos(far.add(leash + 70, 0, 0));
        helper.assertTrue(!BossTargeting.canTrack(boss, cow), "but never further away");
        helper.assertTrue(BossTargeting.nearPlayers(boss, home), "Chunks that never sleep have no leash");
        player.discard(); helper.succeed();
    }

    /** Every boss: a player it has seen is chased through walls however long they hide; one it never saw is not. */
    @GameTest(template = "pursuit_arena", timeoutTicks = 30, batch = "boss_memory")
    public static void noBossForgetsAPlayerItHasSeen(GameTestHelper helper) {
        var level = helper.getLevel();
        var seen = player(helper, new BlockPos(70, 2, 24)); var stranger = player(helper, new BlockPos(74, 2, 24));
        var types = java.util.List.of(UCDM.SAURON.get(), UCDM.ZASWORDER.get(), UCDM.GAIA.get(), UCDM.MONOCHROMATIC.get(), UCDM.PENASYD.get(), UCDM.KAKAREKO.get(), UCDM.VANKYU.get(),
                UCDM.MOTHOK.get(), UCDM.LUSHFIEND.get(), UCDM.NEXUS_DRAKE.get(), UCDM.SCATHRAX.get(), UCDM.DRYOSKEL.get(), UCDM.KING_LURKER.get(), UCDM.XALTHURION.get(),
                UCDM.LORD_GOLEM.get(), UCDM.SAUROPHAGANAX.get(), UCDM.ELECTRONITE.get(), UCDM.PYROTITAN.get(), UCDM.AEROCOLOSSUS.get(), UCDM.SAGEKI.get());
        for (EntityType<? extends Mob> type : types) {
            wall(helper, Blocks.AIR);
            Mob boss = helper.spawn(type, new BlockPos(20, 2, 24)); boss.setNoGravity(true); boss.setNoAi(false);
            String name = type.getDescriptionId();
            boss.setTarget(seen); BossTargeting.validateCurrent(boss);
            helper.assertTrue(boss.getTarget() == seen, name + " must accept a player in plain sight");
            wall(helper, Blocks.OBSIDIAN);
            helper.assertTrue(!BossTargeting.canTrack(boss, seen), name + " must not see through the wall");
            boss.getPersistentData().putLong(BossTargeting.SEEN_AT, level.getGameTime() - 12000);   // ten minutes in hiding
            BossTargeting.validateCurrent(boss);
            helper.assertTrue(boss.getTarget() == seen, name + " must not forget the player behind the wall");
            helper.assertTrue(!BossTargeting.switchToVisiblePlayer(boss, level), name + " has nobody in sight to switch to");
            stranger.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(36, 2, 24))));
            helper.assertTrue(BossTargeting.switchToVisiblePlayer(boss, level) && boss.getTarget() == stranger, name + " must turn to another player in plain sight");
            stranger.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(74, 2, 24))));
            boss.setTarget(seen); BossTargeting.validateCurrent(boss);
            helper.assertTrue(boss.getTarget() == null, name + " must not know of a player it is not after and cannot see");
            boss.getPersistentData().putUUID("UcdmRevealedAggressor", seen.getUUID());
            boss.setTarget(seen); BossTargeting.validateCurrent(boss);
            helper.assertTrue(boss.getTarget() == seen, name + " must know who hurt it, even behind a wall");
            boss.discard();
        }
        seen.discard(); stranger.discard(); helper.succeed();
    }
    private static void wall(GameTestHelper helper, net.minecraft.world.level.block.Block block) {
        for (int y = 1; y <= 25; y++) for (int z = 0; z <= 47; z++) helper.setBlock(new BlockPos(48, y, z), block);
    }

    /** With her own AI: Gaia sees a player, trees and a wall come between them, and she still gets to them. */
    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "gaia_memory")
    public static void gaiaChasesAPlayerThroughTreesAndWalls(GameTestHelper helper) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(10, 3, 32));
        var player = player(helper, new BlockPos(54, 2, 32));
        suppressAbilities(gaia);
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(gaia.getTarget() == player, "Gaia must notice a player in plain sight");
            for (int x = 38; x <= 40; x++) for (int y = 1; y <= 18; y++) for (int z = 14; z <= 50; z++)
                helper.setBlock(new BlockPos(x, y, z), x == 38 ? Blocks.OBSIDIAN : Blocks.OAK_LEAVES);
        });
        boolean[] hidden = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() < 27 || !player.isAlive()) return;
            hidden[0] |= !gaia.hasLineOfSight(player);
            helper.assertTrue(gaia.getTarget() == player, "Gaia must not lose the player behind the trees (tick " + helper.getTick() + ", at " + helper.relativeVec(gaia.position()) + ")");
        });
        helper.succeedWhen(() -> helper.assertTrue(hidden[0] && !player.isAlive(), "She must have lost sight of the player and still reached them: hidden " + hidden[0] + ", at " + helper.relativeVec(gaia.position())));
    }
}
