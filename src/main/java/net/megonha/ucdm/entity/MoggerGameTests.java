package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Mogger: its aim, its throws, how it circles, its den and its sleep, its death, and the cold blood brewed from it. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MoggerGameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000); pig.setHealth(5000);
        return pig;
    }
    private static float lost(Mob mob) { return mob.getMaxHealth() - mob.getHealth(); }
    private static <T extends Entity> List<T> near(GameTestHelper helper, Class<T> what, Entity at, double far) { return helper.getLevel().getEntitiesOfClass(what, at.getBoundingBox().inflate(far)); }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "mogger_aim")
    public static void itsAimAllowsForTheFall(GameTestHelper helper) {
        for (double far = 3; far <= 16; far += 1) for (double up = -8; up <= 3; up += 1) for (int ice = 0; ice < 2; ice++) {
            Vec3 way = new Vec3(far, up, 0), v = MoggerEntity.aim(way, ice == 1 ? 1 : 1.5, ice == 1 ? 0.05 : 0.03), at = Vec3.ZERO;
            double off = Double.MAX_VALUE;
            for (int t = 0; t < 90; t++) {
                for (int k = 0; k < 10; k++) off = Math.min(off, at.add(v.scale(k / 10.0)).distanceTo(way));
                at = at.add(v); v = v.scale(0.99).subtract(0, ice == 1 ? 0.05 : 0.03, 0);
            }
            helper.assertTrue(off < 0.2, "Thrown " + far + " ahead and " + up + " up, " + (ice == 1 ? "ice" : "snow") + " passes " + off + " away");
        }
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "mogger_snow")
    public static void theSnowballLeavesItsHandInTime(GameTestHelper helper) {
        floor(helper);
        var mogger = helper.spawnWithNoFreeWill(MonsterUpdate7.MOGGER.get(), new BlockPos(20, 5, 32));
        var pig = pig(helper, new BlockPos(30, 2, 32));
        mogger.setTarget(pig); mogger.begin(MoggerEntity.SNOW_R);
        helper.runAfterDelay(MoggerEntity.SNOW_RELEASE - 2, () -> helper.assertTrue(near(helper, MoggerEntity.FrostSnowball.class, mogger, 3).isEmpty(), "Its arm is still going back"));
        helper.runAfterDelay(MoggerEntity.SNOW_RELEASE + 1, () -> helper.assertTrue(near(helper, MoggerEntity.FrostSnowball.class, mogger, 6).size() == 1, "The ball has left its hand"));
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(lost(pig) == MoggerEntity.SNOWBALL_DAMAGE && pig.getTicksFrozen() > 0, "The snowball hits, for 3, and freezes; it lost " + lost(pig));
            helper.assertTrue(mogger.action() == MoggerEntity.NONE, "And it is done throwing");
            mogger.discard(); pig.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "mogger_ice")
    public static void theIceTakesASecondAndFallsApartWithIt(GameTestHelper helper) {
        floor(helper);
        var mogger = helper.spawnWithNoFreeWill(MonsterUpdate7.MOGGER.get(), new BlockPos(20, 5, 20));
        var pig = pig(helper, new BlockPos(32, 2, 20));
        var other = helper.spawnWithNoFreeWill(MonsterUpdate7.MOGGER.get(), new BlockPos(20, 5, 44));
        var spared = pig(helper, new BlockPos(32, 2, 44));
        mogger.setTarget(pig); mogger.begin(MoggerEntity.ICE);
        other.setTarget(spared); other.begin(MoggerEntity.ICE);
        helper.runAfterDelay(MoggerEntity.ICE_READY, () -> { helper.assertTrue(near(helper, MoggerEntity.IceChunk.class, mogger, 14).isEmpty(), "It warns for a second first"); other.kill(); });
        helper.runAfterDelay(MoggerEntity.ICE_RELEASE + 1, () -> {
            helper.assertTrue(near(helper, MoggerEntity.IceChunk.class, mogger, 6).size() == 1, "The block flies");
            helper.assertTrue(near(helper, MoggerEntity.IceChunk.class, other, 14).isEmpty(), "Killed while it gathers it, it throws nothing");
        });
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(lost(pig) == MoggerEntity.ICE_DAMAGE && pig.getTicksFrozen() > 0, "The ice hits 12 blocks away, for 8, and freezes; it lost " + lost(pig));
            helper.assertTrue(lost(spared) == 0, "And the other pig is untouched");
            for (Mob mob : List.of(mogger, pig, other, spared)) mob.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 330, batch = "mogger_circle")
    public static void itCirclesItsPreyAndBacksOff(GameTestHelper helper) {
        floor(helper);
        var mogger = helper.spawn(MonsterUpdate7.MOGGER.get(), new BlockPos(24, 6, 32));
        var pig = pig(helper, new BlockPos(32, 2, 32));
        mogger.setTarget(pig);
        double[] seen = {0, Double.NaN, 99, 0, 0};   // angle covered, last angle, nearest, farthest, ticks free to fly
        for (int t = 1; t <= 280; t++) helper.runAfterDelay(t, () -> {
            Vec3 from = mogger.position().subtract(pig.position());
            double angle = Math.toDegrees(Math.atan2(from.z, from.x));
            if (mogger.action() == MoggerEntity.ICE) { seen[1] = Double.NaN; return; }   // it hovers in place while it gathers the ice
            seen[4]++;
            if (!Double.isNaN(seen[1])) seen[0] += Math.abs(net.minecraft.util.Mth.wrapDegrees(angle - seen[1]));
            seen[1] = angle; seen[2] = Math.min(seen[2], from.length()); seen[3] = Math.max(seen[3], from.length());
        });
        helper.runAfterDelay(282, () -> {
            helper.assertTrue(seen[0] > 270 * seen[4] / 280, "It flies round it: " + seen[0] + " degrees in " + seen[4] + " ticks");
            helper.assertTrue(seen[2] > 4 && seen[3] < 16, "At a distance: from " + seen[2] + " to " + seen[3]);
            helper.assertTrue(lost(pig) >= 6, "Throwing all the while; it took " + lost(pig));
            Vec3 at = mogger.position(); pig.setPos(at.x + 1.5, at.y - 1, at.z); pig.setNoGravity(true);
        });
        helper.runAfterDelay(325, () -> {
            helper.assertTrue(mogger.distanceTo(pig) > 4.5, "Someone close makes it back off: it is " + mogger.distanceTo(pig) + " away");
            mogger.discard(); pig.discard(); helper.succeed();
        });
    }

    private static List<MoggerEntity> den(GameTestHelper helper, BlockPos at, boolean home) {
        BlockPos den = helper.absolutePos(at);
        List<BlockPos> beds = MoggerDenFeature.build(helper.getLevel(), den, Direction.EAST);
        List<MoggerEntity> moggers = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            var mogger = helper.spawn(MonsterUpdate7.MOGGER.get(), home ? at : at.east(14).south(3 * i - 3).above(2));
            if (home) mogger.setPos(Vec3.upFromBottomCenterOf(beds.get(i), 0.07));
            mogger.setPersistenceRequired(); mogger.settle(den, beds.get(i)); moggers.add(mogger);
        }
        return moggers;
    }
    @GameTest(template = "leap_arena", timeoutTicks = 520, batch = "mogger_den_day")
    public static void theySleepByDayAndWakeTogether(GameTestHelper helper) {
        floor(helper); helper.setDayTime(3000);
        BlockPos at = new BlockPos(24, 2, 32);
        var moggers = den(helper, at, false);
        helper.assertBlockPresent(Blocks.AIR, at.east(5)); helper.assertBlockPresent(Blocks.AIR, at.east(5).above()); helper.assertBlockPresent(Blocks.BLACK_CONCRETE, at.east(5).above(4).north(3));
        helper.assertBlockPresent(Blocks.PACKED_ICE, at.above(11).south(3)); helper.assertBlockPresent(Blocks.WHITE_WOOL, at.west(3).below());
        var animal = pig(helper, new BlockPos(44, 2, 32));   // by day they leave it alone
        helper.runAfterDelay(400, () -> {
            for (var mogger : moggers) helper.assertTrue(mogger.isAsleep() && mogger.position().distanceTo(Vec3.atBottomCenterOf(mogger.bed())) < 1, "By day each flies home and sleeps in its bed; one is " + mogger.position().subtract(Vec3.atBottomCenterOf(mogger.bed())) + " from it");
            helper.assertTrue(lost(animal) == 0, "And hunts nothing");
            var intruder = pig(helper, new BlockPos(30, 2, 32));
            moggers.get(0).hurt(helper.getLevel().damageSources().mobAttack(intruder), 1);
            for (var mogger : moggers) helper.assertTrue(!mogger.isAsleep() && mogger.getTarget() == intruder, "Hurt one, and all three wake and go after whoever did it");
            helper.runAfterDelay(80, () -> {
                helper.assertTrue(lost(intruder) > 0, "They throw at the intruder");
                for (var mogger : moggers) mogger.discard();
                intruder.discard(); animal.discard(); helper.succeed();
            });
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 1400, batch = "mogger_den_night")
    public static void theyLeaveTheDenByNight(GameTestHelper helper) {
        floor(helper); helper.setDayTime(3000);
        BlockPos at = new BlockPos(24, 2, 32);
        var moggers = den(helper, at, true);
        helper.runAfterDelay(40, () -> {
            for (var mogger : moggers) helper.assertTrue(mogger.isAsleep(), "Asleep in their beds");
            MoggerEntity.onBreak(new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(helper.getLevel(), helper.absolutePos(at.above(9)), Blocks.PACKED_ICE.defaultBlockState(), helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)));
            for (var mogger : moggers) helper.assertTrue(!mogger.isAsleep() && mogger.getTarget() != null, "Breaking the den wakes them all");
            for (var mogger : moggers) mogger.setTarget(null);
            helper.setDayTime(15000);
        });
        boolean[] out = new boolean[3];
        for (int t = 60; t < 1380; t += 10) helper.runAfterDelay(t, () -> { for (int i = 0; i < 3; i++) if (!helper.absolutePos(at).closerToCenterThan(moggers.get(i).position(), 7.5)) out[i] = true; });
        helper.runAfterDelay(1385, () -> {   // each leaves when chance tells it to: half a minute was not always enough
            helper.setDayTime(1000);
            for (var mogger : moggers) mogger.discard();
            helper.assertTrue(out[0] && out[1] && out[2], "By night they all go out: " + java.util.Arrays.toString(out));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "mogger_death")
    public static void itFreezesFallsAndShatters(GameTestHelper helper) {
        floor(helper);
        var mogger = helper.spawnWithNoFreeWill(MonsterUpdate7.MOGGER.get(), new BlockPos(32, 9, 32));
        mogger.hurt(helper.getLevel().damageSources().generic(), 100);
        helper.runAfterDelay(8, () -> helper.assertTrue(!mogger.isRemoved() && !mogger.isShattered() && !mogger.isNoGravity(), "First it freezes, falling"));
        boolean[] broke = {false};
        for (int t = 9; t < 80; t++) helper.runAfterDelay(t, () -> { if (!broke[0] && mogger.isShattered()) { broke[0] = true; helper.assertTrue(mogger.onGround(), "It shatters where it lands"); } });
        helper.runAfterDelay(80, () -> { helper.assertTrue(broke[0] && mogger.isRemoved(), "Then it shatters and is gone"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "mogger_cold_blood")
    public static void coldBloodNeitherFreezesNorSlowsDown(GameTestHelper helper) {
        floor(helper);
        var pig = pig(helper, new BlockPos(20, 2, 20));
        var other = pig(helper, new BlockPos(30, 2, 20));
        pig.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200));
        pig.addEffect(new MobEffectInstance(MonsterUpdate7.COLD_BLOOD, 400));
        for (LivingEntity one : new LivingEntity[]{pig, other}) Breath.freeze(one, 100);
        var brewing = helper.getLevel().potionBrewing();
        ItemStack awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD), dust = new ItemStack(MonsterUpdate7.ICE_DUST.get());
        ItemStack brewed = brewing.mix(dust, awkward), longer = brewing.mix(new ItemStack(Items.REDSTONE), brewed);
        helper.assertTrue(brewed.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).is(MonsterUpdate7.COLD_BLOOD_POTION), "Ice dust brews cold blood");
        helper.assertTrue(longer.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).is(MonsterUpdate7.LONG_COLD_BLOOD_POTION), "And redstone makes it last");
        var mogger = helper.spawnWithNoFreeWill(MonsterUpdate7.MOGGER.get(), new BlockPos(20, 4, 40));
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("ucdm", "entities/mogger")));
        int found = 0;
        for (int i = 0; i < 100; i++) for (ItemStack stack : table.getRandomItems(new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, mogger).withParameter(LootContextParams.ORIGIN, mogger.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().generic()).create(LootContextParamSets.ENTITY))) if (stack.is(MonsterUpdate7.ICE_DUST.get())) found += stack.getCount();
        int dusts = found;
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(pig.getTicksFrozen() == 0 && !pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "With cold blood, neither frozen nor slow");
            helper.assertTrue(other.getTicksFrozen() > 0 && other.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Without it, both");
            helper.assertTrue(dusts > 25 && dusts < 75, "About one Mogger in two leaves ice dust: " + dusts + " in 100");
            for (Mob mob : List.of(pig, other, mogger)) mob.discard();
            helper.succeed();
        });
    }
}
