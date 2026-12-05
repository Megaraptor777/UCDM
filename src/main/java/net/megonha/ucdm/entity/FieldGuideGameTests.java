package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Field Guide entries unlocked by meeting each species, the all-species advancement, and bosses ignoring sea life. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class FieldGuideGameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "field_guide_discovery")
    public static void meetingEverySpeciesUnlocksTheGuideAndTheAdvancement(GameTestHelper helper) {
        floor(helper);
        var player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(10, 2, 10)));
        helper.spawnWithNoFreeWill(UCDM.REPOLHISO.get(), new BlockPos(14, 2, 10));
        helper.spawnWithNoFreeWill(UCDM.HARKER.get(), new BlockPos(50, 2, 50));   // too far to count
        FieldGuideDiscovery.scan(player);
        var known = FieldGuideDiscovery.discovered(player);
        helper.assertTrue(known.equals(java.util.List.of("repolhiso")), "Only the nearby Repolhiso is written down, got " + known);
        helper.assertTrue(!FieldGuideDiscovery.discover(player, "repolhiso"), "A species is only discovered once");

        var advancement = helper.getLevel().getServer().getAdvancements().get(FieldGuideDiscovery.ADVANCEMENT);
        helper.assertTrue(advancement != null, "The all-species advancement exists");
        for (var species : FieldGuideDiscovery.SPECIES) {
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(advancement).isDone(), "Not complete before " + species.id());
            FieldGuideDiscovery.discover(player, species.id());
        }
        helper.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(), "Meeting every species grants the advancement");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "field_guide_aquatic")
    public static void bossesLeaveSeaLifeAlone(GameTestHelper helper) {
        floor(helper);
        LushfiendEntity boss = helper.spawnWithNoFreeWill(UCDM.LUSHFIEND.get(), new BlockPos(32, 2, 32));
        var squid = helper.spawnWithNoFreeWill(EntityType.SQUID, new BlockPos(36, 2, 32));
        var cod = helper.spawnWithNoFreeWill(EntityType.COD, new BlockPos(28, 2, 32));
        var turtle = helper.spawnWithNoFreeWill(EntityType.TURTLE, new BlockPos(32, 2, 36));
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(32, 2, 28));
        helper.assertTrue(!BossTargeting.validVictim(boss, squid) && !BossTargeting.validVictim(boss, cod) && !BossTargeting.validVictim(boss, turtle),
                "Squid, fish and turtles are not boss prey");
        helper.assertTrue(BossTargeting.validVictim(boss, pig), "Land animals still are");
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", squid.getUUID());
        helper.assertTrue(BossTargeting.validVictim(boss, squid), "Sea life that attacks the boss may be fought back");
        helper.succeed();
    }
}
