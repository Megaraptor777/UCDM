package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Percentage damage, the per-hit damage cap and the boss hierarchy that limits both. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class UniversalRulesGameTests {
    private static Pig pig(GameTestHelper helper, BlockPos pos, double health, double armor) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth((float) health);
        pig.getAttribute(Attributes.ARMOR).setBaseValue(armor); pig.setNoGravity(true);
        return pig;
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "universal_rules")
    public static void hierarchyDecidesPercentDamageAndTheCap(GameTestHelper helper) {
        var kakareko = helper.spawn(UCDM.KAKAREKO.get(), new BlockPos(10, 2, 10)); kakareko.setNoAi(true);
        var mothok = helper.spawn(UCDM.MOTHOK.get(), new BlockPos(40, 2, 40)); mothok.setNoAi(true);
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(UniversalRules.tier(kakareko) == 0 && UniversalRules.tier(mothok) == 2, "Pentagon Demons rank 0, Elders 2");
        var pig = pig(helper, new BlockPos(20, 2, 20), 100, 0);
        helper.assertTrue(Math.abs(UniversalRules.bonus(kakareko, pig) - 1) < 1e-4, "A Pentagon Demon adds 1% of its victim's max health");
        helper.assertTrue(Math.abs(UniversalRules.bonus(mothok, kakareko) - kakareko.getMaxHealth() * 0.02F) < 1e-3, "An Elder adds 2% against a demon");
        helper.assertTrue(UniversalRules.bonus(kakareko, mothok) == 0, "A demon adds nothing against a boss above it");
        helper.assertTrue(UniversalRules.capped(mothok, sources.mobAttack(kakareko)), "A demon's hit on an Elder is capped");
        helper.assertTrue(!UniversalRules.capped(kakareko, sources.mobAttack(mothok)), "An Elder's hit on a demon is not capped");
        helper.assertTrue(UniversalRules.capped(kakareko, sources.mobAttack(pig)) && !UniversalRules.capped(kakareko, sources.genericKill()),
                "Anything else is capped, except kill commands");
        kakareko.discard(); mothok.discard(); pig.discard();
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "universal_rules_damage")
    public static void percentDamageStillMeetsArmourAndBossesCannotBeOneShot(GameTestHelper helper) {
        UniversalRules.inTests = true;   // this batch runs alone, so the switch cannot leak into other tests
        try { measure(helper); } finally { UniversalRules.inTests = false; }
    }
    private static void measure(GameTestHelper helper) {
        var kakareko = helper.spawn(UCDM.KAKAREKO.get(), new BlockPos(10, 2, 10)); kakareko.setNoAi(true);
        var bare = pig(helper, new BlockPos(20, 2, 20), 1000, 0);
        var armoured = pig(helper, new BlockPos(24, 2, 20), 1000, 20);
        bare.hurt(kakareko.damageSources().mobAttack(kakareko), 10);
        armoured.hurt(kakareko.damageSources().mobAttack(kakareko), 10);
        float bareLoss = 1000 - bare.getHealth(), armouredLoss = 1000 - armoured.getHealth();
        helper.assertTrue(Math.abs(bareLoss - 20) < 0.01, "10 damage + 1% of 1000 health = 20, got " + bareLoss);
        helper.assertTrue(armouredLoss < bareLoss * 0.7F, "Armour still reduces the percentage damage (" + armouredLoss + ")");

        var victim = helper.spawn(UCDM.KAKAREKO.get(), new BlockPos(40, 2, 40)); victim.setNoAi(true);
        var player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        float before = victim.getHealth();
        victim.hurt(victim.damageSources().playerAttack(player), 100000);
        float lost = before - victim.getHealth();
        helper.assertTrue(lost > 0 && lost <= UniversalRules.cap(victim) + 0.01F, "A boss loses at most 3% of its max health per hit, lost " + lost);
        victim.invulnerableTime = 0;
        victim.hurt(victim.damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(!victim.isAlive() || victim.getHealth() <= 0, "Kill commands still kill");
        player.discard(); kakareko.discard(); bare.discard(); armoured.discard(); victim.discard();
        helper.succeed();
    }
}
