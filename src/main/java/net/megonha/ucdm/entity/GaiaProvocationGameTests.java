package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GaiaProvocationGameTests {
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "gaia_provocation")
    public static void retaliatesAgainstAnimalsAndMonstersOnlyAfterDamage(GameTestHelper helper) {
        checkRetaliation(helper, EntityType.COW);
        checkRetaliation(helper, EntityType.ZOMBIE);
        helper.succeed();
    }

    private static void checkRetaliation(GameTestHelper helper, EntityType<? extends Mob> type) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32)); gaia.setNoAi(true);
        var attacker = helper.spawnWithNoFreeWill(type, new BlockPos(48, 2, 32)); attacker.setNoGravity(true);
        attacker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); attacker.setHealth(1000);
        var neutral = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(34, 2, 42)); neutral.setNoGravity(true);
        for (int y = 1; y <= 22; y++) for (int z = 28; z <= 36; z++) helper.setBlock(new BlockPos(40, y, z), Blocks.OBSIDIAN);
        helper.assertTrue(!gaia.hasLineOfSight(attacker) && !BossTargeting.validVictim(gaia, attacker), "Unprovoked creatures behind walls must not be targets");
        helper.assertTrue(!gaia.doHurtTarget(attacker), "Gaia must not attack a creature before provocation");
        helper.assertTrue(gaia.hurt(gaia.damageSources().mobAttack(attacker), 10), "Provocation must inflict real damage");
        helper.assertTrue(gaia.getTarget() == attacker && gaia.hasLineOfSight(attacker) && BossTargeting.canTrack(gaia, attacker),
                "Gaia must retaliate against an animal or monster through the wall after being hit");
        gaia.setNoAi(false); BossTargeting.validateCurrent(gaia); BossTargeting.acquire(gaia, helper.getLevel()); gaia.setNoAi(true);
        helper.assertTrue(gaia.getTarget() == attacker, "Retaliation target must remain selected during normal target validation");
        helper.assertTrue(gaia.doHurtTarget(attacker) && attacker.getHealth() < 1000, "Melee attacks must damage the provoker");
        helper.assertTrue(!BossTargeting.validVictim(gaia, neutral) && !gaia.doHurtTarget(neutral) && neutral.getHealth() == neutral.getMaxHealth(),
                "Neutral creatures must remain protected while Gaia retaliates");
        gaia.discard(); attacker.discard(); neutral.discard();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "gaia_provocation_projectiles")
    public static void solarAndFloralBombHitProvokerWithoutHarmingNeutralAnimals(GameTestHelper helper) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32)); gaia.setNoAi(true);
        var attacker = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(52, 2, 32)); attacker.setNoGravity(true);
        var neutral = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(52, 2, 32)); neutral.setNoGravity(true);
        attacker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); attacker.setHealth(1000);
        neutral.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); neutral.setHealth(1000);
        gaia.solarRay(helper.getLevel(), attacker);
        helper.assertTrue(attacker.getHealth() == 1000 && neutral.getHealth() == 1000, "Laser must ignore unprovoked creatures");
        gaia.hurt(gaia.damageSources().mobAttack(attacker), 10);
        gaia.solarRay(helper.getLevel(), attacker); gaia.solarRay(helper.getLevel(), attacker);
        helper.assertTrue(attacker.getHealth() == 960 && attacker.isOnFire() && neutral.getHealth() == 1000,
                "Solar ray must damage only the provoker, even with a neutral animal in the same beam");
        var bomb = helper.spawn(UCDM.FLORAL_BOMB.get(), new BlockPos(49, 2, 32));
        bomb.setOwner(gaia); bomb.setPos(attacker.position().add(-3, 0.6, 0)); bomb.setDeltaMovement(2.2, 0, 0);
        bomb.tick();
        helper.assertTrue(bomb.isRemoved() && attacker.getHealth() == 560 && attacker.hasEffect(MobEffects.POISON),
                "Floral projectile must collide with the provoker and cause 400 damage plus poison");
        helper.assertTrue(neutral.getHealth() == 1000 && !neutral.hasEffect(MobEffects.POISON), "Floral explosion must preserve neutral creatures");
        helper.succeed();
    }
}
