package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.GoldBeamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import io.netty.buffer.Unpooled;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class PenasydGameTests {
    private static PenasydEntity penasyd(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.PENASYD.get(), pos); boss.setNoAi(true); return boss;
    }
    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel(); var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "penasyd-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND); new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie); NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true); player.getFoodData().setFoodLevel(10);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); player.setHealth(2000);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos))); return player;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 28; x <= 60; x++) for (int z = 24; z <= 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static void biome(GameTestHelper helper, net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> biome) {
        var level = helper.getLevel();
        var holder = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(biome);
        var result = net.minecraft.server.commands.FillBiomeCommand.fill(level,
                helper.absolutePos(new BlockPos(28, 0, 20)), helper.absolutePos(new BlockPos(60, 8, 44)), holder);
        helper.assertTrue(result.left().isPresent(), "Failed to set biome in the combat area");
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "penasyd_attributes_desert")
    public static void attributesImmunitiesAndDesertDamageMultiplier(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); var boss = penasyd(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 1000 && boss.getHealth() == 1000 && boss.getArmorValue() == 8, "Penasyd requires 1000 health and 8 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 80 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.45
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Penasyd attributes");
        helper.assertTrue(!boss.hurt(boss.damageSources().fall(), 100) && !boss.hurt(boss.damageSources().cactus(), 100)
                && !boss.hurt(boss.damageSources().mobAttack(boss), 100) && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "Penasyd immunities failed");
        helper.assertTrue(boss.getHurtSound(boss.damageSources().generic()) == net.minecraft.sounds.SoundEvents.WITHER_SKELETON_HURT, "Penasyd must use wither skeleton hurt audio");
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(36, 2, 32)); target.setNoAi(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); target.setHealth(1000);
        boss.strike(target); helper.assertTrue(target.getHealth() == 920, "Normal melee must cause 80 damage");
        biome(helper, Biomes.DESERT); target.invulnerableTime = 0; boss.strike(target);
        helper.assertTrue(boss.inDesert() && target.getHealth() == 800 && boss.scaledDamage(50) == 75
                && boss.scaledDamage(30) == 45 && boss.scaledDamage(8) == 12 && boss.scaledDamage(100) == 150, "Every attack must gain 50 percent desert damage");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "penasyd_greed")
    public static void greedConsumesDroppedInventoryAndPlacedGoldWhileStationary(GameTestHelper helper) {
        floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); boss.setHealth(500);
        var player = player(helper, new BlockPos(36, 2, 32)); player.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 10));
        var drop = helper.spawnItem(Items.GOLD_NUGGET, new BlockPos(32, 2, 32)); drop.setItem(new ItemStack(Items.GOLD_NUGGET, 2)); drop.setPickUpDelay(32767);
        Vec3 start = boss.position(); boss.begin(PenasydEntity.GREED, 160);
        helper.runAtTickTime(11, () -> helper.assertTrue(boss.getHealth() == 504 && drop.getItem().getCount() == 1, "Greed must consume one dropped object per pulse"));
        helper.runAtTickTime(31, () -> {
            helper.assertTrue(drop.isRemoved() && player.getInventory().getItem(0).getCount() == 9 && boss.getHealth() == 550, "Greed must consume nearby inventory gold after dropped gold");
            player.getInventory().setItem(0, ItemStack.EMPTY); helper.setBlock(new BlockPos(37, 2, 32), Blocks.GOLD_BLOCK);
        });
        helper.runAtTickTime(42, () -> {
            helper.assertBlockNotPresent(Blocks.GOLD_BLOCK, new BlockPos(37, 2, 32));
            helper.assertTrue(boss.getHealth() == 912 && boss.position().multiply(1, 0, 1).distanceToSqr(start.multiply(1, 0, 1)) < 0.0001,
                    "Absorbing a gold block must heal while Penasyd stays still"); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "penasyd_midas")
    public static void midasReplacesNormalLootWithAbsorbableGold(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); var boss = penasyd(helper, new BlockPos(32, 2, 32));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(36, 2, 32)); target.setNoAi(true);
        boss.strike(target);
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(8));
        int gold = drops.stream().filter(item -> item.getItem().is(Items.GOLD_INGOT)).mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(gold == 5 && drops.stream().noneMatch(item -> item.getItem().is(Items.LEATHER) || item.getItem().is(Items.BEEF)), "Midas must replace ordinary death loot with gold");
        boss.setHealth(500); helper.assertTrue(PenasydGold.consumeOne(boss) && boss.getHealth() == 540, "Midas gold must be absorbable by its owner"); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "penasyd_sandstorm")
    public static void sandstormDamagesAndBlindsWithDesertBonus(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(46, 2, 32));
        helper.runAtTickTime(65, () -> boss.sandstorm(helper.getLevel(), target));
        helper.runAtTickTime(81, () -> {
            helper.assertTrue(target.getHealth() == 1950 && target.hasEffect(MobEffects.BLINDNESS), "Normal sandstorm must deal 50 and cause blindness");
            biome(helper, Biomes.DESERT); boss.sandstorm(helper.getLevel(), target);
        });
        helper.runAtTickTime(110, () -> {
            helper.assertTrue(target.getHealth() == 1875, "Desert sandstorm must cause 75 and only hit each victim once"); target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "penasyd_spear_sequence")
    public static void spearsManifestAndLaunchSequentiallyWhileCasterStandsStill(GameTestHelper helper) {
        floor(helper); var boss = helper.spawn(UCDM.PENASYD.get(), new BlockPos(32, 2, 32));
        var target = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(52, 2, 32)); target.setNoAi(true); target.setNoGravity(true); target.setInvulnerable(true);
        boss.setTarget(target); Vec3 start = boss.position(); boss.begin(PenasydEntity.SPEARS, 180);
        int[] count = {0};
        helper.runAtTickTime(12, () -> {
            var spears = helper.getLevel().getEntitiesOfClass(GoldSpearEntity.class, boss.getBoundingBox().inflate(20)); count[0] = spears.size();
            helper.assertTrue(count[0] >= 5 && count[0] <= 8 && spears.stream().allMatch(GoldSpearEntity::isStaged), "Five to eight spears must manifest before throwing");
        });
        helper.runAtTickTime(26, () -> {
            var spears = helper.getLevel().getEntitiesOfClass(GoldSpearEntity.class, boss.getBoundingBox().inflate(40));
            helper.assertTrue(spears.stream().filter(GoldSpearEntity::isStaged).count() == count[0] - 1, "Only the first spear must be released at the first throw");
            helper.assertTrue(boss.position().multiply(1, 0, 1).distanceToSqr(start.multiply(1, 0, 1)) < 0.0001, "Caster must stay still while manifesting and throwing");
        });
        helper.runAtTickTime(86, () -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(GoldSpearEntity.class, helper.getBounds()).stream().noneMatch(GoldSpearEntity::isStaged), "All spears must be thrown in sequence"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "penasyd_gold_beam")
    public static void fourArmBeamsDealSinglePulseDamageAndSynchronizeFourOrigins(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(52, 2, 32));
        helper.runAtTickTime(65, () -> {
            boss.goldenBeam(helper.getLevel(), target); boss.goldenBeam(helper.getLevel(), target);
            helper.assertTrue(target.getHealth() == 1984, "Four arms must cause a combined 8 per pulse ignoring invulnerability");
            biome(helper, Biomes.DESERT); boss.goldenBeam(helper.getLevel(), target);
            helper.assertTrue(target.getHealth() == 1972, "Desert golden beam must deal 12 per pulse");
            var points = List.of(boss.armEmitter(0, 1), boss.armEmitter(1, 1), boss.armEmitter(2, 1), boss.armEmitter(3, 1));
            helper.assertTrue(points.stream().distinct().count() == 4, "Each beam must start at a separate arm");
            var packet = new GoldBeamPayload(boss.getId(), target.getId(), points, List.of(target.getEyePosition(), target.getEyePosition(), target.getEyePosition(), target.getEyePosition()));
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            try { GoldBeamPayload.STREAM_CODEC.encode(buffer, packet); helper.assertTrue(packet.equals(GoldBeamPayload.STREAM_CODEC.decode(buffer)), "Four arm origins and endpoints must survive multiplayer serialization"); }
            finally { buffer.release(); }
            target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 70, batch = "penasyd_sand_worm")
    public static void sandWormSubmergesAndEmergesWithoutDestroyingSand(GameTestHelper helper) {
        for (int x = 28; x <= 60; x++) for (int z = 20; z <= 44; z++) { helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE); helper.setBlock(new BlockPos(x, 1, z), Blocks.SAND); }
        var boss = penasyd(helper, new BlockPos(32, 2, 32)); var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(52, 2, 32)); target.setNoAi(true); target.setNoGravity(true);
        boss.setTarget(target); double initialY = boss.getY(); boss.begin(PenasydEntity.SAND_WORM, 160);
        helper.runAtTickTime(20, () -> helper.assertTrue(boss.noPhysics && boss.getY() < initialY, "Sand worm must submerge through sand"));
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(!boss.noPhysics && !boss.isNoGravity() && boss.distanceTo(target) < 8, "Sand worm must emerge near its target with normal collision and gravity restored");
            for (int x = 28; x <= 60; x++) for (int z = 20; z <= 44; z++) helper.assertBlockPresent(Blocks.SAND, new BlockPos(x, 1, z)); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "penasyd_greed_web")
    public static void greedWebDamagesOnEntryWithoutRepeatingEveryTick(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(42, 2, 32));
        GreedWebEntity[] web = new GreedWebEntity[1];
        helper.runAtTickTime(65, () -> { web[0] = helper.spawn(UCDM.GREED_WEB.get(), new BlockPos(32, 2, 32)); web[0].setOwner(boss); });
        helper.runAtTickTime(69, () -> {
            helper.assertTrue(target.getHealth() == 1900 && boss.getHealth() == 1000, "Web must deal 100 on entry and spare Penasyd");
            target.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(52, 2, 32)))); target.setOldPosAndRot();
        });
        helper.runAtTickTime(75, () -> { target.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(42, 2, 32)))); target.setOldPosAndRot(); });
        helper.runAtTickTime(79, () -> {
            helper.assertTrue(target.getHealth() == 1800, "Leaving and reentering the web must cause a new hit");
            web[0].discard(); biome(helper, Biomes.DESERT); var desert = helper.spawn(UCDM.GREED_WEB.get(), new BlockPos(32, 2, 32)); desert.setOwner(boss);
        });
        helper.runAtTickTime(84, () -> { helper.assertTrue(target.getHealth() == 1650, "Desert web must deal 150 on entry"); target.discard(); helper.succeed(); });
    }

    private static net.minecraft.world.entity.animal.Pig pig(GameTestHelper helper, BlockPos pos) {
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos); pig.setNoAi(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); pig.setHealth(1000); return pig;
    }
    /** Each blow lands on its own tick, not when it starts, and only on whoever is still there. */
    @GameTest(template = "leap_arena", timeoutTicks = 180, batch = "penasyd_blows")
    public static void blowsLandWithTheirAnimation(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper);
        var boss = penasyd(helper, new BlockPos(32, 2, 28)); var victim = pig(helper, new BlockPos(32, 2, 31)); boss.setTarget(victim);
        String[] animations = {"garra", "garra_m", "tesoura", "mordida", "rabada"}; int[] hits = {7, 7, 8, 7, 14};
        for (int i = 0; i < 5; i++) {
            int blow = i, start = 5 + i * 32;
            float before = 1000 - 80 * i;
            helper.runAtTickTime(start, () -> {
                victim.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 31)))); victim.invulnerableTime = 0;
                helper.assertTrue(boss.doHurtTarget(victim) && animations[blow].equals(boss.animation()), "Blow " + blow + " must be " + animations[blow] + ", is " + boss.animation());
                helper.assertTrue(!boss.doHurtTarget(victim), "One blow at a time");
            });
            helper.runAtTickTime(start + hits[blow] - 2, () -> helper.assertTrue(victim.getHealth() == before, animations[blow] + " must not hurt before it lands"));
            helper.runAtTickTime(start + hits[blow] + 2, () -> helper.assertTrue(victim.getHealth() == before - 80, animations[blow] + " must have landed, health " + victim.getHealth()));
        }
        helper.runAtTickTime(170, () -> { helper.assertTrue(boss.animation() == null, "The last blow must be over"); helper.succeed(); });
    }

    /** The club strikes everyone around, throws them outwards and leaves alone whoever is out of its reach. */
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "penasyd_tail")
    public static void tailSweepsAllAroundAndTheBodyFollowsTheModel(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper);
        var boss = penasyd(helper, new BlockPos(40, 2, 32));
        var around = List.of(pig(helper, new BlockPos(44, 2, 32)), pig(helper, new BlockPos(36, 2, 32)), pig(helper, new BlockPos(40, 2, 36))); var far = pig(helper, new BlockPos(48, 2, 32));
        boss.setTarget(around.getFirst());
        helper.runAtTickTime(5, () -> {
            Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot); var parts = boss.getParts();
            Vec3 head = parts[0].position().subtract(boss.position()), tail = parts[1].position().subtract(boss.position()), club = parts[2].position().subtract(boss.position());
            helper.assertTrue(head.dot(ahead) > 1 && head.y > 3.5 && tail.dot(ahead) < -1.4 && club.dot(ahead) < -3 && club.y < 1, "Head ahead, tail and club behind: " + head + " / " + tail + " / " + club);
            float health = boss.getHealth();
            helper.assertTrue(parts[2].hurt(helper.getLevel().damageSources().generic(), 20) && boss.getHealth() < health, "Hitting the club must hurt it");
            boss.attack(PenasydEntity.TAIL);
        });
        helper.runAtTickTime(22, () -> {
            helper.assertTrue(around.stream().allMatch(pig -> pig.getHealth() == 920) && far.getHealth() == 1000, "The club must strike everyone around it and nobody beyond");
            helper.succeed();
        });
    }

    /** The next spear leaps from its orbit to the hand that throws it. */
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "penasyd_spear_hand")
    public static void spearsAreThrownFromTheHands(GameTestHelper helper) {
        floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var target = pig(helper, new BlockPos(52, 2, 32)); target.setInvulnerable(true);
        boss.setTarget(target); boss.begin(PenasydEntity.SPEARS, 180);
        helper.runAtTickTime(PenasydEntity.FIRST_THROW - 1, () -> {
            Vec3 hand = boss.armEmitter(0, 1);
            var spears = helper.getLevel().getEntitiesOfClass(GoldSpearEntity.class, boss.getBoundingBox().inflate(20));
            helper.assertTrue("lancas".equals(boss.animation()) && spears.stream().allMatch(GoldSpearEntity::isStaged), "No spear may leave before its throw");
            helper.assertTrue(spears.stream().anyMatch(spear -> spear.position().distanceTo(hand) < 1), "A spear must be in the hand about to throw it");
            helper.succeed();
        });
    }

    /** Called by the ritual, it climbs out, roars, and only then fights. */
    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "penasyd_rising")
    public static void risingEndsWithARoar(GameTestHelper helper) {
        floor(helper); var player = player(helper, new BlockPos(50, 2, 32)); var boss = penasyd(helper, new BlockPos(32, 2, 32)); double ground = boss.getY();
        boss.beginRitualEmergence(player);
        helper.runAtTickTime(20, () -> helper.assertTrue(boss.getY() < ground - 1 && "emergir".equals(boss.animation()), "It must still be climbing"));
        helper.runAtTickTime(PenasydEntity.CLIMB_TICKS + 8, () -> helper.assertTrue(Math.abs(boss.getY() - ground) < 0.1 && !boss.noPhysics && "emergir".equals(boss.animation()), "It must stand and roar"));
        helper.runAtTickTime(PenasydEntity.CLIMB_TICKS + PenasydEntity.ROAR_TICKS + 5, () -> { helper.assertTrue(boss.animation() == null, "The roar must be over"); player.discard(); helper.succeed(); });
    }
}
