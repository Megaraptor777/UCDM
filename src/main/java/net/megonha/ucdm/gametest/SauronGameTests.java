package net.megonha.ucdm.gametest;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SauronGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void attributesAndImmunities(GameTestHelper helper) {
        MadeInSauronEntity boss = helper.spawn(UCDM.SAURON.get(), new BlockPos(5, 2, 5));
        helper.assertTrue(boss.getMaxHealth() == 4000 && boss.getHealth() == 4000, "Health must be 4000, not the vanilla cap");
        helper.assertTrue(boss.getArmorValue() == 40, "Armor must be 40");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 400, "Melee damage must be 400");
        helper.assertTrue(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.425, "Speed must be 0.425");
        helper.assertTrue(boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Knockback resistance must be 1");
        helper.assertTrue(boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128, "Follow range must be 128");
        helper.assertTrue(!boss.hurt(boss.damageSources().lava(), 100), "Lava must not damage the boss");
        helper.assertTrue(!boss.hurt(boss.damageSources().cactus(), 100), "Cactus must not damage the boss");
        helper.assertTrue(!boss.hurt(boss.damageSources().fall(), 100), "Fall must not damage the boss");
        helper.assertTrue(!boss.hurt(boss.damageSources().mobAttack(boss), 100), "Own skills must not damage the boss");
        helper.assertTrue(!boss.addEffect(new MobEffectInstance(MobEffects.POISON, 200)), "Potion effects must be rejected");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 440)
    public static void adaptationExpiresAndHeatHeals(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos.below(), Blocks.MAGMA_BLOCK);
        MadeInSauronEntity boss = helper.spawn(UCDM.SAURON.get(), pos);
        boss.setNoAi(true);
        boss.setNoGravity(true);
        float[] expected = {100, 100, 100, 75, 75, 75, 50, 50, 50, 25, 25, 25};
        for (float damage : expected) {
            float before = boss.getHealth();
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().generic(), 100);
            helper.assertTrue(Math.abs((before - boss.getHealth()) - damage) < 0.01, "Adaptation level reduced damage incorrectly");
        }
        float adaptedHealth = boss.getHealth();
        boss.invulnerableTime = 0;
        helper.assertTrue(boss.hurt(boss.damageSources().generic(), 100) && Math.abs(adaptedHealth - 25 - boss.getHealth()) < 0.01, "It never adapts beyond 75%");
        helper.assertTrue(boss.adaptation(4) == 3 && boss.adaptation(0) == 0, "And shows it: other damage, third level");
        float hurt = boss.getHealth();
        helper.runAtTickTime(22, () -> {
            helper.assertTrue(boss.getHealth() >= hurt + 120, "Magma contact must heal 3% plus regeneration");
            helper.assertBlockPresent(Blocks.BLACKSTONE, pos.below());
        });
        helper.runAtTickTime(82, () -> helper.assertTrue(boss.getHealth() < hurt + 140, "Once the magma has gone cold it heals no more, but for its regeneration: " + (boss.getHealth() - hurt)));
        helper.runAtTickTime(405, () -> {
            float before = boss.getHealth();
            boss.invulnerableTime = 0;
            helper.assertTrue(boss.adaptation(4) == 0 && boss.hurt(boss.damageSources().generic(), 100), "Adaptation must expire after 20 seconds");
            helper.assertTrue(Math.abs(before - boss.getHealth() - 100) < 0.01, "Expired adaptation must restore full incoming damage");
            helper.succeed();
        });
    }
}
