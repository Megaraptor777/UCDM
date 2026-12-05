package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.DryoskelEntity;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.megonha.ucdm.entity.XalthurionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The summonings of Dryoskel (the hunted jungle), Xal'thurion (the Forbidden Book) and Monochromatic (the end of the rainbow). */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SummonsGameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    /** A survival fake player (the gametest mock player always counts as creative, and lingers in the player list). */
    private static ServerPlayer player(GameTestHelper helper, BlockPos at, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setGameMode(GameType.SURVIVAL);
        player.getPersistentData().remove(DryoskelCall.KILLS);
        player.removeAllEffects();
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(at));
        player.moveTo(pos.x, pos.y, pos.z);
        return player;
    }
    private static AABB area(GameTestHelper helper) { return new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(80); }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "summon_dryoskel")
    public static void dryoskelRisesAfterTwentyJungleKills(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, new BlockPos(32, 2, 32), "ucdm_jungle_hunter");
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(20, 2, 20));
        helper.assertTrue(!DryoskelCall.counts(zombie), "A monster killed outside the jungle does not count");
        zombie.discard();
        // Dryoskels left behind by other tests nearby would keep a new one from rising.
        helper.getLevel().getEntitiesOfClass(DryoskelEntity.class, player.getBoundingBox().inflate(130)).forEach(DryoskelEntity::discard);
        for (int i = 0; i < 19; i++) DryoskelCall.record(player);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(DryoskelEntity.class, area(helper)).isEmpty() && player.getPersistentData().getInt(DryoskelCall.KILLS) == 19,
                "Nineteen are not enough");
        DryoskelCall.record(player);
        var bosses = helper.getLevel().getEntitiesOfClass(DryoskelEntity.class, area(helper));
        helper.assertTrue(bosses.size() == 1 && bosses.get(0).getTarget() == player && player.getPersistentData().getInt(DryoskelCall.KILLS) == 0,
                "The twentieth makes Dryoskel rise beside the player, and the count starts over: bosses " + bosses.size()
                        + (bosses.isEmpty() ? "" : ", target " + bosses.get(0).getTarget()) + ", count " + player.getPersistentData().getInt(DryoskelCall.KILLS));
        bosses.forEach(DryoskelEntity::discard); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "summon_xalthurion")
    public static void theForbiddenBookCallsXalthurionAtAnEnchantingTable(GameTestHelper helper) {
        floor(helper);
        helper.setBlock(new BlockPos(32, 2, 32), Blocks.ENCHANTING_TABLE);
        ServerPlayer player = player(helper, new BlockPos(32, 2, 30), "ucdm_book_reader");
        helper.assertTrue(ForbiddenBookItem.read(player, helper.getLevel(), helper.absolutePos(new BlockPos(32, 2, 32))), "Read at the table, the book calls him");
        var bosses = helper.getLevel().getEntitiesOfClass(XalthurionEntity.class, area(helper));
        helper.assertTrue(bosses.size() == 1 && bosses.get(0).getTarget() == player && player.hasEffect(MobEffects.DARKNESS), "Xal'thurion comes for the reader, and darkness falls");
        helper.assertTrue(!ForbiddenBookItem.read(player, helper.getLevel(), helper.absolutePos(new BlockPos(32, 2, 32))), "While he walks nearby, the book stays silent");
        var mansion = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("chests/woodland_mansion")));
        var city = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("chests/ancient_city")));
        helper.assertTrue(mansion.getPool(ForbiddenBookItem.POOL) != null && city.getPool(ForbiddenBookItem.POOL) != null, "The book can be found in mansion and ancient city chests");
        bosses.forEach(XalthurionEntity::discard); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "summon_monochromatic")
    public static void theEndOfTheRainbowCallsMonochromatic(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        ServerPlayer player = player(helper, new BlockPos(8, 2, 8), "ucdm_rainbow_chaser");
        BlockPos foot = helper.absolutePos(new BlockPos(40, 2, 40));
        var rainbow = RainbowCall.appear(level, player.position(), foot.getX() + 0.5, foot.getZ() + 0.5, 90);
        var pictures = level.getEntities(Summons.RAINBOW.get(), e -> e.shows(rainbow.x(), rainbow.z()));
        helper.assertTrue(RainbowCall.active(level).contains(rainbow) && pictures.size() == 1, "A rainbow stands in the sky, and the clients are shown it");
        helper.assertTrue(RainbowCall.reach(player, level) == null, "Far from its foot, nothing happens");
        player.moveTo(foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5);
        BlockPos pedestal = RainbowCall.reach(player, level);
        helper.assertTrue(pedestal != null && level.getBlockState(pedestal).is(Summons.PRISMATIC_PEDESTAL.get()) && !RainbowCall.active(level).contains(rainbow),
                "At its foot a prismatic pedestal rises, and the rainbow is spent");
        helper.assertTrue(pictures.get(0).isRemoved(), "Its picture fades from the sky");
        helper.assertTrue(level.getBlockState(pedestal).getDestroySpeed(level, pedestal) < 0, "The pedestal cannot be broken");
        helper.assertTrue(PrismaticPedestalBlock.awaken(level, pedestal, player), "Touching it calls the guardian");
        var bosses = level.getEntitiesOfClass(MonochromaticEntity.class, area(helper));
        helper.assertTrue(bosses.size() == 1 && bosses.get(0).getTarget() == player && level.getBlockState(pedestal).isAir(), "Monochromatic comes down, and the pedestal is spent");
        bosses.forEach(MonochromaticEntity::discard); helper.succeed();
    }
}
