package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.ritual.GoldRitual;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GoldRitualGameTests {
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "gold_husk_spawn")
    public static void naturalHusksHaveRareGoldenVariantButSpawnEggsDoNot(GameTestHelper helper) {
        var level = helper.getLevel(); int shiny = 0;
        var husk = EntityType.HUSK.create(level); husk.getRandom().setSeed(12345);
        for (int i = 0; i < 1000; i++) {
            husk.getPersistentData().remove(GoldRitual.SHINY); husk.setGlowingTag(false);
            GoldRitual.spawn(new net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent(husk, level, 0, 0, 0,
                    level.getCurrentDifficultyAt(helper.absolutePos(BlockPos.ZERO)), MobSpawnType.NATURAL, null, null));
            if (husk.getPersistentData().getBoolean(GoldRitual.SHINY)) shiny++;
        }
        helper.assertTrue(shiny >= 3 && shiny <= 25, "Golden husks must be an uncommon natural variant");
        husk.getPersistentData().remove(GoldRitual.SHINY); husk.setGlowingTag(false);
        GoldRitual.spawn(new net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent(husk, level, 0, 0, 0,
                level.getCurrentDifficultyAt(helper.absolutePos(BlockPos.ZERO)), MobSpawnType.SPAWN_EGG, null, null));
        helper.assertTrue(!husk.getPersistentData().getBoolean(GoldRitual.SHINY), "Spawn eggs must not roll the rare natural variant");
        GoldRitual.mark(husk); var tag = new net.minecraft.nbt.CompoundTag(); husk.saveWithoutId(tag); husk.load(tag);
        helper.assertTrue(husk.isCurrentlyGlowing() && husk.getPersistentData().getBoolean(GoldRitual.SHINY), "Golden appearance must survive saving/loading");
        helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "gold_husk_ritual")
    public static void goldenHuskDeathOffersChallengeAndYesEmergesFromSandOnce(GameTestHelper helper) {
        for (int x = 4; x <= 60; x++) for (int z = 4; z <= 60; z++) {
            helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE); helper.setBlock(new BlockPos(x, 1, z), Blocks.SAND);
        }
        var player = NaturalReputationGameTests.player(helper);
        helper.assertTrue(!GoldRitual.answer(player, true), "A forged answer without a killed golden husk must fail");
        var husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(36, 2, 32)); GoldRitual.mark(husk);
        husk.hurt(helper.getLevel().damageSources().playerAttack(player), 100);
        helper.assertTrue(player.getPersistentData().contains("UcdmGoldChallengeUntil"), "Killing a golden husk must offer the challenge to its killer");
        helper.assertTrue(!GoldRitual.answer(player, false) && !GoldRitual.answer(player, true), "No must consume the challenge without summoning");
        GoldRitual.openChallenge(player);
        helper.assertTrue(GoldRitual.answer(player, true) && !GoldRitual.answer(player, true), "Yes must summon exactly once");
        var bosses = helper.getLevel().getEntitiesOfClass(PenasydEntity.class, player.getBoundingBox().inflate(50));
        helper.assertTrue(bosses.size() == 1, "One Penasyd must be spawned");
        var boss = bosses.getFirst(); double submergedY = boss.getY();
        helper.assertTrue(boss.noPhysics && boss.isNoGravity() && boss.getTarget() == player, "Penasyd must start submerged and recognize the player");
        var saved = new net.minecraft.nbt.CompoundTag(); boss.saveWithoutId(saved); boss.load(saved);
        helper.runAtTickTime(42, () -> {
            helper.assertTrue(boss.getY() > submergedY + 5 && !boss.noPhysics && !boss.isNoGravity(), "Penasyd must emerge with normal collision/gravity after save/load");
            helper.assertTrue(helper.getLevel().getBlockState(boss.blockPosition().below()).is(Blocks.SAND), "Emergence must preserve sand");
            boss.discard(); player.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "gold_husk_expiry")
    public static void challengeExpiresAndRequiresRealSand(GameTestHelper helper) {
        var player = NaturalReputationGameTests.player(helper);
        GoldRitual.openChallenge(player); player.getPersistentData().putLong("UcdmGoldChallengeUntil", helper.getLevel().getGameTime() - 1);
        helper.assertTrue(!GoldRitual.answer(player, true), "Expired challenges cannot summon");
        GoldRitual.openChallenge(player); helper.assertTrue(!GoldRitual.answer(player, true), "Penasyd cannot emerge without nearby sand");
        player.discard(); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_trophy_drops")
    public static void eachBossDropsOneCorrespondingTrophy(GameTestHelper helper) {
        var bosses = java.util.List.of(UCDM.SAURON.get(), UCDM.GAIA.get(), UCDM.ZASWORDER.get(), UCDM.PENASYD.get(), UCDM.MONOCHROMATIC.get());
        var items = java.util.List.of(UCDM.SAURON_EYE.get(), UCDM.GAIA_GEM.get(), UCDM.RUST_GEM.get(), UCDM.GOLD_COIN.get(), UCDM.CHROMATIC_SPIKE.get());
        for (int i = 0; i < bosses.size(); i++) {
            var boss = helper.spawn(bosses.get(i), new BlockPos(8 + i * 10, 2, 32)); boss.setNoAi(true);
            boss.hurt(helper.getLevel().damageSources().genericKill(), 1000000);
            var drops = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, boss.getBoundingBox().inflate(3));
            final var expected = items.get(i);
            int count = drops.stream().filter(drop -> drop.getItem().is(expected)).mapToInt(drop -> drop.getItem().getCount()).sum();
            helper.assertTrue(count == 1, "Each boss must drop exactly one matching trophy: " + expected);
        }
        helper.succeed();
    }
}
