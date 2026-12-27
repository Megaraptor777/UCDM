package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** No boss is immortal: /kill always kills, and one whose health was left broken (not a number) dies as it should have. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BossKillGameTests {
    private static MaterNaturaGaiaEntity gaia(GameTestHelper helper) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32)); gaia.setNoAi(true); return gaia;
    }

    @GameTest(template = "large", timeoutTicks = 100, batch = "boss_kill_burning")
    public static void killingGaiaWhileSheBurnsKillsHer(GameTestHelper helper) {
        var gaia = gaia(helper); gaia.setRemainingFireTicks(200); helper.assertTrue(gaia.isOnFire(), "She must be burning");
        gaia.kill();
        helper.assertTrue(gaia.getHealth() == 0 && gaia.isDeadOrDying(), "/kill must kill her at once: " + gaia.getHealth());
        helper.runAtTickTime(70, () -> { helper.assertTrue(gaia.isRemoved(), "And she must be gone after her death: " + gaia.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "large", timeoutTicks = 100, batch = "boss_kill_shield")
    public static void killingGaiaBehindHerShieldKillsHer(GameTestHelper helper) {
        var gaia = gaia(helper); CompoundTag saved = gaia.saveWithoutId(new CompoundTag()); saved.putInt("ShieldTicks", 200); gaia.load(saved);
        helper.assertTrue(gaia.isShielded() && !gaia.hurt(gaia.damageSources().generic(), 100), "The shield must hold any blow");
        gaia.kill(); helper.assertTrue(gaia.isDeadOrDying(), "But not /kill: " + gaia.getHealth()); gaia.discard(); helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 100, batch = "boss_kill_broken")
    public static void aGaiaAlreadyStuckInTheWorldDies(GameTestHelper helper) {
        var gaia = gaia(helper); gaia.setHealth(Float.NaN);
        helper.assertTrue(!gaia.isAlive() && !gaia.isDeadOrDying(), "Neither alive nor dying: this is how she got stuck");
        CompoundTag saved = gaia.saveWithoutId(new CompoundTag()); gaia.load(saved);   // and so she was saved
        helper.runAtTickTime(70, () -> { helper.assertTrue(gaia.isRemoved(), "She must die on her own: " + gaia.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "large", timeoutTicks = 160, batch = "boss_kill_all")
    public static void everyBossDiesToKillAndToAnyBlowHoweverHuge(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>(); List<LivingEntity> dying = new ArrayList<>();
        for (BossLadder.Boss kind : BossLadder.ALL) {
            if (!kind.inMod()) continue;
            for (int way = 0; way < 2; way++) {
                if (!(helper.spawn(kind.type().get(), new BlockPos(32, 2, 32)) instanceof Mob boss)) continue;
                boss.setNoAi(true); boss.setRemainingFireTicks(200);
                if (way == 0) boss.kill(); else boss.hurt(boss.damageSources().fellOutOfWorld(), Float.POSITIVE_INFINITY);
                if (!boss.isDeadOrDying()) { wrong.add(kind.id() + (way == 0 ? " /kill " : " infinite ") + boss.getHealth()); boss.discard(); } else dying.add(boss);
            }
        }
        helper.assertTrue(wrong.isEmpty(), "Still there: " + wrong);
        helper.runAtTickTime(XalthurionEntity.DEATH_TICKS + 10, () -> {
            for (LivingEntity boss : dying) if (!boss.isRemoved()) wrong.add(boss.getType().toShortString() + " " + boss.getHealth());
            helper.assertTrue(wrong.isEmpty(), "Never finished dying: " + wrong); helper.succeed();
        });
    }
}
