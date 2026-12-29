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

    /** Sand on stone, or stone alone, under the whole field. */
    private static void sand(GameTestHelper helper) { for (int x = 28; x <= 60; x++) for (int z = 20; z <= 44; z++) { helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE); helper.setBlock(new BlockPos(x, 1, z), Blocks.SAND); } }
    private static final int SHIELD = PyrotitanGameTests.SPAWN_SHIELD;

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "penasyd_attributes_desert")
    public static void attributesImmunitiesAndTheStrengthOfItsSand(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); sand(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 1000 && boss.getHealth() == 1000 && boss.getArmorValue() == 8, "Penasyd requires 1000 health and 8 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 22 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == PenasydEntity.SPEED
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Penasyd attributes");
        helper.assertTrue(!boss.hurt(boss.damageSources().fall(), 100) && !boss.hurt(boss.damageSources().cactus(), 100)
                && !boss.hurt(boss.damageSources().mobAttack(boss), 100) && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "Penasyd immunities failed");
        helper.assertTrue(boss.getHurtSound(boss.damageSources().generic()) == net.minecraft.sounds.SoundEvents.WITHER_SKELETON_HURT, "Penasyd must use wither skeleton hurt audio");
        helper.assertTrue(boss.scaledDamage(10) == 10, "Sand outside a desert gives it nothing");
        biome(helper, Biomes.DESERT); helper.assertTrue(Math.abs(boss.scaledDamage(10) - 12) < 0.001, "On the sand of a desert it hurts 1.2 times as much");
        helper.setBlock(new BlockPos(32, 1, 32), Blocks.STONE); helper.assertTrue(boss.inDesert() && boss.scaledDamage(10) == 10, "And off the sand, even there, it does not");
        helper.succeed();
    }

    /** Five bites of at most sixteen: whatever players carry stays theirs. */
    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "penasyd_greed")
    public static void greedEatsTheGoldOnTheGroundAndNobodysInventory(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); boss.setHealth(500);
        var player = player(helper, new BlockPos(36, 2, 32)); player.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 10));
        var drop = helper.spawnItem(Items.GOLD_INGOT, new BlockPos(32, 2, 32)); drop.setItem(new ItemStack(Items.GOLD_INGOT, 4)); drop.setPickUpDelay(32767); helper.setBlock(new BlockPos(35, 2, 34), Blocks.GOLD_BLOCK);
        boss.begin(PenasydEntity.GREED);
        helper.runAtTickTime(20, () -> helper.assertTrue(boss.getHealth() >= 516 && boss.getHealth() <= 518, "A bite heals sixteen at most, health " + boss.getHealth()));
        helper.runAtTickTime(66, () -> {
            helper.assertTrue(boss.getHealth() >= 580 && boss.getHealth() <= 587 && boss.cast() == 0, "Five bites heal eighty in three seconds, health " + boss.getHealth());
            helper.assertTrue(drop.isRemoved(), "It must have eaten the ingots"); helper.assertBlockNotPresent(Blocks.GOLD_BLOCK, new BlockPos(35, 2, 34));
            helper.assertTrue(player.getInventory().getItem(0).getCount() == 10, "Inventories are not its table"); player.discard(); helper.succeed();
        });
    }
    /** Without gold it squeezes half as much out of the sand, and a single blow makes it choke. */
    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "penasyd_choke")
    public static void anyBlowMakesItChokeOnItsGreed(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); sand(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); boss.setHealth(500); var pig = pig(helper, new BlockPos(36, 2, 32)); boss.begin(PenasydEntity.GREED);
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(boss.getHealth() >= 508 && boss.getHealth() <= 510, "Gold dust heals eight a bite, health " + boss.getHealth());
            boss.hurt(boss.damageSources().mobAttack(pig), 10); helper.assertTrue(boss.cast() == PenasydEntity.CHOKED && "engasgo".equals(boss.animation()), "A blow must make it choke");
        });
        helper.runAtTickTime(45, () -> helper.assertTrue(boss.getHealth() < 508 && boss.cast() == PenasydEntity.CHOKED, "Choking, it neither heals nor fights"));
        helper.runAtTickTime(60, () -> { helper.assertTrue(boss.cast() == 0 && boss.getHealth() < 508, "Then it is over"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "penasyd_midas")
    public static void midasTurnsMobsToUselessGoldAndLeavesPlayersTheirs(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(36, 2, 32)); target.setNoAi(true); target.setHealth(5); boss.strike(target);
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(8));
        int gold = drops.stream().filter(item -> item.getItem().is(Items.GOLD_INGOT)).mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(gold == 5 && drops.stream().noneMatch(item -> item.getItem().is(Items.LEATHER) || item.getItem().is(Items.BEEF)), "Midas must replace ordinary death loot with gold");
        boss.setHealth(500); helper.assertTrue(!PenasydGold.consumeOne(boss) && boss.getHealth() == 500, "The gold it made must not feed it");
        drops.forEach(ItemEntity::discard);
        var player = player(helper, new BlockPos(36, 2, 32)); player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 7));
        helper.runAtTickTime(SHIELD, () -> {
            player.setHealth(1); boss.strike(player); helper.assertTrue(player.isDeadOrDying(), "The player must have died");
            var left = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8));
            helper.assertTrue(left.stream().filter(item -> item.getItem().is(Items.DIAMOND)).mapToInt(item -> item.getItem().getCount()).sum() == 7 && left.stream().noneMatch(item -> item.getItem().is(Items.GOLD_INGOT)), "What a player had falls to the ground as it was");
            helper.getLevel().getServer().getPlayerList().remove(player); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "penasyd_sandstorm")
    public static void sandstormBlindsOnceAndAWallOfTwoBlocksStopsIt(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32));
        var open = pig(helper, new BlockPos(46, 2, 30)); var behind = pig(helper, new BlockPos(46, 2, 34)); var aside = pig(helper, new BlockPos(46, 2, 37));
        for (int z = 33; z <= 35; z++) for (int y = 2; y <= 3; y++) helper.setBlock(new BlockPos(42, y, z), Blocks.STONE);
        boss.sandstorm(helper.getLevel(), new Vec3(1, 0, 0).yRot((float) -Math.toRadians(helper.getTestRotation().ordinal() * 90)));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(open.getHealth() == 982 && open.hasEffect(MobEffects.BLINDNESS), "In the open it deals 18, once, and blinds, health " + open.getHealth());
            helper.assertTrue(behind.getHealth() == 1000 && aside.getHealth() == 1000, "Behind a wall two blocks high, or four blocks aside, nobody is hurt: " + behind.getHealth() + " " + aside.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "penasyd_spear_sequence")
    public static void sixSpearsGoWhereTheirPreyStoodAMomentBefore(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32));
        var target = pig(helper, new BlockPos(46, 2, 32)); boss.setTarget(target); Vec3 start = boss.position(); boss.begin(PenasydEntity.SPEARS);
        helper.runAtTickTime(14, () -> {
            var spears = helper.getLevel().getEntitiesOfClass(GoldSpearEntity.class, boss.getBoundingBox().inflate(20));
            helper.assertTrue(spears.size() == 6 && spears.stream().allMatch(GoldSpearEntity::isStaged), "Six spears must manifest before throwing, got " + spears.size());
        });
        int last = Onslaught.soon(PenasydEntity.FIRST_THROW + 5 * PenasydEntity.THROW_EVERY, PenasydEntity.FIRST_THROW);
        helper.runAtTickTime(last, () -> helper.assertTrue(target.getHealth() > 940 - 0.01 && target.getHealth() <= 960, "They hurt one by one, health " + target.getHealth()));
        // it leaps aside just before the last one is thrown: aim had been taken already
        helper.runAtTickTime(last - 2, () -> target.setPos(target.position().add(0, 0, 4)));
        helper.runAtTickTime(last + 14, () -> {
            helper.assertTrue(target.getHealth() == 950, "Five spears of 10 hit and the last one flies where it was, health " + target.getHealth());
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(GoldSpearEntity.class, helper.getBounds()).stream().noneMatch(GoldSpearEntity::isStaged) && boss.position().distanceTo(start) < 0.1 && boss.cast() == 0, "All are thrown, and it never moved"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "penasyd_gold_beam")
    public static void theBeamPulsesTenTimesAndAnyWallStopsIt(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var target = pig(helper, new BlockPos(46, 2, 32)); var beyond = pig(helper, new BlockPos(56, 2, 32));
        for (int y = 2; y <= 7; y++) for (int z = 30; z <= 34; z++) helper.setBlock(new BlockPos(52, y, z), Blocks.STONE);
        boss.setTarget(target); boss.begin(PenasydEntity.GOLD_BEAM);
        helper.runAtTickTime(Onslaught.soon(PenasydEntity.BEAM_START, PenasydEntity.BEAM_START) - 2, () -> helper.assertTrue(target.getHealth() == 1000, "It must be announced"));
        helper.runAtTickTime(112, () -> {
            helper.assertTrue(target.getHealth() == 960 && beyond.getHealth() == 1000, "Ten pulses of 4 and nothing beyond the wall: " + target.getHealth() + " " + beyond.getHealth());
            var points = List.of(boss.armEmitter(0, 1), boss.armEmitter(1, 1), boss.armEmitter(2, 1), boss.armEmitter(3, 1));
            helper.assertTrue(points.stream().distinct().count() == 4, "Each beam must start at a separate arm");
            var packet = new GoldBeamPayload(boss.getId(), points, target.getEyePosition(), beyond.getEyePosition()); var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            try { GoldBeamPayload.STREAM_CODEC.encode(buffer, packet); helper.assertTrue(packet.equals(GoldBeamPayload.STREAM_CODEC.decode(buffer)), "The beam must survive multiplayer serialization"); }
            finally { buffer.release(); }
            helper.succeed();
        });
    }
    /** Whoever keeps running across it is always ahead of it. */
    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "penasyd_beam_sweep")
    public static void theBeamTurnsSlowerThanItsPreyRuns(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var target = pig(helper, new BlockPos(44, 2, 24)); boss.setTarget(target); boss.begin(PenasydEntity.GOLD_BEAM);
        int fires = Onslaught.soon(PenasydEntity.BEAM_START, PenasydEntity.BEAM_START); for (int t = fires; t < fires + 60; t++) helper.runAtTickTime(t, () -> target.setPos(target.position().add(0, 0, 0.26)));
        helper.runAtTickTime(fires + 60, () -> { helper.assertTrue(target.getHealth() >= 988, "Running, three pulses at most may touch it, health " + target.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "penasyd_sand_worm")
    public static void theSandSwellsBeforeTheWormBurstsOut(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); sand(helper); var boss = penasyd(helper, new BlockPos(34, 2, 32)); var target = pig(helper, new BlockPos(52, 2, 32)); boss.setTarget(target); double initialY = boss.getY(); boss.begin(PenasydEntity.SAND_WORM);
        int out = PenasydEntity.UNDER + SandMoundEntity.SWELL;
        helper.runAtTickTime(20, () -> helper.assertTrue(boss.noPhysics && boss.getY() < initialY, "Sand worm must submerge through sand"));
        helper.runAtTickTime(out - 3, () -> helper.assertTrue(target.getHealth() == 1000 && boss.phase() == 1 && !helper.getLevel().getEntitiesOfClass(SandMoundEntity.class, target.getBoundingBox().inflate(3)).isEmpty(), "The sand must swell under its prey for 0.7 s first"));
        helper.runAtTickTime(out + 6, () -> helper.assertTrue(target.getHealth() == 976 && "irromper".equals(boss.animation()), "The hook must deal 24, health " + target.getHealth()));
        helper.runAtTickTime(out + PenasydEntity.BURST + 6, () -> {
            helper.assertTrue(!boss.noPhysics && !boss.isNoGravity() && boss.cast() == 0 && boss.distanceTo(target) < 8, "It must stand near its prey with normal collision and gravity restored");
            for (int x = 28; x <= 60; x++) for (int z = 20; z <= 44; z++) helper.assertBlockPresent(Blocks.SAND, new BlockPos(x, 1, z)); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "penasyd_greed_web")
    public static void theWebWarnsHurtsOnceAndThenOnlySlows(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(40, 2, 32)); var in = walker(helper, new BlockPos(46, 2, 32)); var out = walker(helper, new BlockPos(50, 2, 32));
        var item = helper.spawnItem(Items.DIAMOND, new BlockPos(43, 2, 32)); helper.runAtTickTime(5, () -> boss.greedWeb(helper.getLevel())); int tight = 5 + GreedWebEntity.WARNING;
        helper.runAtTickTime(tight - 2, () -> helper.assertTrue(in.getHealth() == 1000 && !GreedWebEntity.holds(in), "The threads must only creep for a second and a half"));
        helper.runAtTickTime(tight + 3, () -> helper.assertTrue(in.getHealth() == 985 && GreedWebEntity.holds(in) && out.getHealth() == 1000 && !GreedWebEntity.holds(out) && boss.getHealth() == 1000, "Then 15 to whoever is on it, health " + in.getHealth()));
        helper.runAtTickTime(tight + 45, () -> {
            helper.assertTrue(in.getHealth() == 985 && GreedWebEntity.holds(in) && item.isAlive(), "After that it only slows, and leaves items alone");
            in.setPos(out.position());
        });
        helper.runAtTickTime(tight + 48, () -> { helper.assertTrue(!GreedWebEntity.holds(in), "And lets go of whoever walks out"); helper.succeed(); });
    }

    // --- The skills of 0.99.0 ---
    /** Takes a sword out of a player's hand; what happens then is up to the test. */
    private static ServerPlayer robbed(GameTestHelper helper, PenasydEntity boss) {
        var player = player(helper, new BlockPos(32, 2, 35)); var sword = new ItemStack(Items.DIAMOND_SWORD); sword.setDamageValue(77); player.getInventory().selected = 2; player.getInventory().setItem(2, sword); player.getInventory().setItem(5, new ItemStack(Items.BREAD, 9));
        helper.runAtTickTime(SHIELD, () -> { boss.setTarget(player); boss.begin(PenasydEntity.THEFT); });
        helper.runAtTickTime(SHIELD + PenasydEntity.GRAB + 2, () -> {
            helper.assertTrue(player.getInventory().getItem(2).isEmpty() && PenasydTheft.robbed(player) && boss.loot().is(Items.DIAMOND_SWORD) && boss.loot().getDamageValue() == 77 && boss.robs(player), "The sword must be in its hand");
            helper.assertTrue(player.getInventory().getItem(5).getCount() == 9, "And nothing else");
        });
        return player;
    }
    private static boolean back(ServerPlayer player) { var sword = player.getInventory().getItem(2); return sword.is(Items.DIAMOND_SWORD) && sword.getDamageValue() == 77 && !PenasydTheft.robbed(player); }
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "penasyd_theft_blows")
    public static void threeBlowsBringTheStolenItemBack(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var player = robbed(helper, boss); int from = SHIELD + 30;
        for (int i = 0; i < 3; i++) { int blow = i; helper.runAtTickTime(from + i * 12, () -> {
            player.doTick(); helper.assertTrue(PenasydTheft.robbed(player), "Only the third blow opens its hand"); boss.invulnerableTime = 0; boss.hurt(boss.damageSources().playerAttack(player), 2);
            player.doTick(); helper.assertTrue(back(player) == (blow == 2) && boss.loot().isEmpty() == (blow == 2), "After blow " + (blow + 1)); }); }
        helper.runAtTickTime(from + 30, () -> { player.discard(); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "penasyd_theft_ends")
    public static void theStolenItemComesBackByItselfInEveryCase(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var player = robbed(helper, boss);
        helper.runAtTickTime(SHIELD + 50, () -> {
            for (int i = 0; i < 290; i++) player.doTick(); helper.assertTrue(PenasydTheft.robbed(player), "It keeps it for fifteen seconds");
            for (int i = 0; i < 12; i++) player.doTick(); helper.assertTrue(back(player) && boss.loot().isEmpty(), "And not a moment longer");
            helper.assertTrue(!PenasydTheft.steal(boss, player, 300).isEmpty(), "Again"); var other = player.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            helper.assertTrue(other.toString().contains("UcdmStolenByPenasyd"), "It is saved with its owner"); player.getInventory().setItem(2, new ItemStack(Items.STICK));
            player.setHealth(1); player.invulnerableTime = 0; player.hurt(player.damageSources().genericKill(), 1e6F);
            var left = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8));
            helper.assertTrue(!PenasydTheft.robbed(player) && left.stream().filter(item -> item.getItem().is(Items.DIAMOND_SWORD)).count() == 1 && left.stream().anyMatch(item -> item.getItem().is(Items.STICK)), "A dead owner drops it with the rest");
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
        var second = player(helper, new BlockPos(36, 2, 35));
        helper.runAtTickTime(SHIELD + 60, () -> {
            second.getInventory().selected = 0; second.getInventory().setItem(0, new ItemStack(Items.ELYTRA)); helper.assertTrue(!PenasydTheft.steal(boss, second, 300).isEmpty() && second.getInventory().getItem(0).isEmpty(), "Taken");
            boss.discard(); second.doTick(); helper.assertTrue(second.getInventory().getItem(0).is(Items.ELYTRA), "When it is gone, so is the theft"); second.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "penasyd_lance")
    public static void theLanceThrustsThreeTimesInAStraightLine(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(34, 2, 32)); var target = pig(helper, new BlockPos(40, 2, 32)); var aside = pig(helper, new BlockPos(39, 2, 34)); var far = pig(helper, new BlockPos(45, 2, 32));
        boss.setTarget(target); boss.begin(PenasydEntity.LANCE);
        for (int i = 0; i < 3; i++) { int hit = i; helper.runAtTickTime(Onslaught.soon(PenasydEntity.THRUSTS[i], PenasydEntity.THRUSTS[2]) + 3, () -> helper.assertTrue(target.getHealth() == 978 - 22 * hit, "Thrust " + (hit + 1) + " deals 22, health " + target.getHealth())); }
        helper.runAtTickTime(Onslaught.soon(PenasydEntity.LANCE_END, PenasydEntity.THRUSTS[2]) + 4, () -> { helper.assertTrue(aside.getHealth() == 1000 && far.getHealth() == 1000 && boss.cast() == 0, "A step aside is enough: " + aside.getHealth() + " " + far.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "penasyd_statue")
    public static void theGoldenBreathTurnsWhoeverIsInFrontToGold(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(40, 2, 32)); var front = pig(helper, new BlockPos(45, 2, 32)); var back = pig(helper, new BlockPos(36, 2, 32)); var side = pig(helper, new BlockPos(42, 2, 36));
        boss.setTarget(front); boss.begin(PenasydEntity.BREATH);
        helper.runAtTickTime(PenasydEntity.BREATH_START - 2, () -> helper.assertTrue(front.getHealth() == 1000 && !Gilding.holds(front), "It breathes in first"));
        helper.runAtTickTime(PenasydEntity.BREATH_STOP + 2, () -> helper.assertTrue(front.getHealth() == 990 && Gilding.holds(front) && back.getHealth() == 1000 && side.getHealth() == 1000 && !Gilding.holds(side), "Ten once, and only in its cone, health " + front.getHealth()));
        helper.runAtTickTime(PenasydEntity.BREATH_START + 36, () -> { helper.assertTrue(!Gilding.holds(front) && front.getHealth() == 990, "A second and a half later the gold falls off"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "penasyd_voice")
    public static void theVoiceWalksTheirLegsIntoItsClaws(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(34, 2, 32)); var target = walker(helper, new BlockPos(43, 2, 32)); boss.setTarget(target); boss.begin(PenasydEntity.VOICE);
        helper.runAtTickTime(PenasydEntity.VOICE_START - 2, () -> helper.assertTrue(boss.distanceTo(target) > 8.5, "Not before it speaks"));
        helper.runAtTickTime(PenasydEntity.VOICE_END + 1, () -> helper.assertTrue(boss.distanceTo(target) < 4 && target.getHealth() == 1000 && "tesoura".equals(boss.animation()), "It must have come, and the claws close, at " + boss.distanceTo(target)));
        helper.runAtTickTime(PenasydEntity.VOICE_END + 14, () -> { helper.assertTrue(target.getHealth() == 976, "The scissors deal 24, health " + target.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "penasyd_funnel")
    public static void theFunnelPullsCrushesOnceAndSpitsOut(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var target = walker(helper, new BlockPos(47, 2, 32)); target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0); var far = walker(helper, new BlockPos(52, 2, 32));
        PenasydSpellEntity.cast(helper.getLevel(), UCDM.SAND_FUNNEL.get(), boss, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(44, 2, 32))), SandFunnelEntity.WARNING + SandFunnelEntity.PULLS + SandFunnelEntity.CLOSE); Vec3 start = target.position(), other = far.position(); float[] least = {1000};
        helper.runAtTickTime(SandFunnelEntity.WARNING - 2, () -> helper.assertTrue(target.position().distanceTo(start) < 0.1, "It turns for a second before it pulls"));
        helper.runAtTickTime(SandFunnelEntity.WARNING + 45, () -> least[0] = target.getHealth());
        helper.runAtTickTime(140, () -> { helper.assertTrue(least[0] == 984 && target.getHealth() == 984 && far.position().distanceTo(other) < 0.1, "Sixteen in the middle, once, and nothing outside: " + least[0] + " " + target.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "penasyd_fools_gold")
    public static void foolsGoldBlowsUpUnderfootOrFromAfar(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(34, 2, 32)); var target = pig(helper, new BlockPos(46, 2, 32)); boss.setTarget(target); boss.begin(PenasydEntity.FOOL);
        helper.runAtTickTime(PenasydEntity.TOSS + FoolsGoldEntity.ARMED + 4, () -> {
            var heaps = helper.getLevel().getEntitiesOfClass(FoolsGoldEntity.class, helper.getBounds()); helper.assertTrue(heaps.size() == 5 && target.getHealth() == 1000, "Five heaps, none on its prey, got " + heaps.size());
            var heap = heaps.getFirst(); heap.hurt(helper.getLevel().damageSources().mobAttack(target), 1); helper.assertTrue(heap.isRemoved() && target.getHealth() == 1000, "Struck from afar it blows up for nothing");
            target.setPos(heaps.get(1).position());
        });
        helper.runAtTickTime(PenasydEntity.TOSS + FoolsGoldEntity.ARMED + 7, () -> {
            helper.assertTrue(target.getHealth() == 986 && helper.getLevel().getEntitiesOfClass(FoolsGoldEntity.class, helper.getBounds()).size() == 3, "Stepped on, it deals 14, health " + target.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "penasyd_rain")
    public static void theRainFallsWhereItsCirclesAre(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(34, 2, 32)); var target = pig(helper, new BlockPos(46, 2, 32)); boss.setTarget(target); boss.begin(PenasydEntity.RAIN);
        helper.runAtTickTime(PenasydEntity.RAIN_CALL + PenasydEntity.RAIN_FALLS - 5, () -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(GoldRainEntity.class, helper.getBounds().inflate(8)).size() == 8 && target.getHealth() == 1000, "Eight circles first"));
        helper.runAtTickTime(80, () -> { helper.assertTrue(target.getHealth() == 986, "One of them was on its prey, for 14, health " + target.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "penasyd_runes")
    public static void burningRunesGiveEachBlowBack(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(34, 2, 32)); var pig = pig(helper, new BlockPos(38, 2, 32)); boss.setTarget(pig); boss.begin(PenasydEntity.RUNES); var source = boss.damageSources().mobAttack(pig);
        helper.runAtTickTime(6, () -> { boss.hurt(source, 10); helper.assertTrue(pig.getHealth() == 1000 && boss.getHealth() < 1000, "Not lit yet"); });
        helper.runAtTickTime(40, () -> { float before = boss.getHealth(); boss.invulnerableTime = 0; pig.invulnerableTime = 0; boss.hurt(source, 10); helper.assertTrue(pig.getHealth() == 992 && boss.getHealth() < before, "Lit, they give back 8 and it is hurt all the same, health " + pig.getHealth()); });
        helper.runAtTickTime(PenasydEntity.RUNES_STOP + 3, () -> { boss.invulnerableTime = 0; pig.invulnerableTime = 0; boss.hurt(source, 10); helper.assertTrue(pig.getHealth() == 992, "Out again"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "penasyd_storm")
    public static void onlyTheEyeOfTheStormIsSafe(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = penasyd(helper, new BlockPos(34, 2, 32)); var in = pig(helper, new BlockPos(44, 2, 32)); var out = pig(helper, new BlockPos(58, 2, 32));
        var storm = PenasydSpellEntity.cast(helper.getLevel(), UCDM.STORM_EYE.get(), boss, in.position(), StormEyeEntity.GATHER + StormEyeEntity.BLOWS + StormEyeEntity.SETTLE);
        for (int t = 1; t < 100; t++) helper.runAtTickTime(t, () -> in.setPos(storm.position()));   // it walks along with the eye
        helper.runAtTickTime(StormEyeEntity.GATHER - 2, () -> helper.assertTrue(out.getHealth() == 1000, "It gathers for two seconds first"));
        helper.runAtTickTime(StormEyeEntity.GATHER + 45, () -> {
            helper.assertTrue(in.getHealth() == 1000 && out.getHealth() <= 984 && out.getHealth() >= 976, "Four every half second outside, nothing inside: " + in.getHealth() + " " + out.getHealth());
            boss.discard(); helper.runAfterDelay(12, () -> { helper.assertTrue(storm.isRemoved(), "It does not outlive it"); helper.succeed(); });
        });
    }

    /** Left to itself, it goes through its order. */
    @GameTest(template = "leap_arena", timeoutTicks = 520, batch = "penasyd_order")
    public static void itFightsInItsOrder(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper); var boss = helper.spawn(UCDM.PENASYD.get(), new BlockPos(38, 2, 32)); var target = pig(helper, new BlockPos(42, 2, 32)); target.setInvulnerable(true); boss.setTarget(target);
        var casts = new java.util.ArrayList<Integer>(); int[] was = {0};
        for (int t = 1; t < 500; t++) helper.runAtTickTime(t, () -> { int now = boss.cast(); if (now != was[0] && now != 0) casts.add(now); was[0] = now; });
        helper.runAtTickTime(505, () -> { helper.assertTrue(casts.size() >= 4 && casts.subList(0, 4).equals(List.of(PenasydEntity.SPEARS, PenasydEntity.LANCE, PenasydEntity.REST, PenasydEntity.SANDSTORM)), "Its order must be blows, spears, lance, rest, blows, sandstorm; was " + casts); helper.succeed(); });
    }
    /** At 70% it feeds, if it can, and changes its order; at 40% it calls the storm. */
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "penasyd_phases")
    public static void itFeedsAt70AndCallsTheStormAt40(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); sand(helper); var boss = helper.spawn(UCDM.PENASYD.get(), new BlockPos(38, 2, 32)); var target = pig(helper, new BlockPos(42, 2, 32)); target.setInvulnerable(true); boss.setTarget(target); boss.setHealth(690);
        var casts = new java.util.HashSet<Integer>(); for (int t = 1; t < 240; t++) helper.runAtTickTime(t, () -> casts.add(boss.cast()));
        helper.runAtTickTime(130, () -> { helper.assertTrue(casts.contains(PenasydEntity.GREED) && boss.wounded() && !casts.contains(PenasydEntity.STORM), "It must have fed first: " + casts); boss.setHealth(390); });
        helper.runAtTickTime(245, () -> { helper.assertTrue(casts.contains(PenasydEntity.STORM) && !helper.getLevel().getEntitiesOfClass(StormEyeEntity.class, boss.getBoundingBox().inflate(40)).isEmpty(), "And then the storm: " + casts); helper.succeed(); });
    }

    private static net.minecraft.world.entity.animal.Pig pig(GameTestHelper helper, BlockPos pos) {
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos); pig.setNoAi(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); pig.setHealth(1000); return pig;
    }
    /** One with legs of its own, that is, whose body moves and touches the ground. */
    private static net.minecraft.world.entity.animal.Pig walker(GameTestHelper helper, BlockPos pos) { var pig = pig(helper, pos); pig.setNoAi(false); pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig; }
    /** Each blow lands on its own tick, not when it starts, and only on whoever is still there. */
    @GameTest(template = "leap_arena", timeoutTicks = 180, batch = "penasyd_blows")
    public static void blowsLandWithTheirAnimation(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS); floor(helper);
        var boss = penasyd(helper, new BlockPos(32, 2, 28)); var victim = pig(helper, new BlockPos(32, 2, 31)); boss.setTarget(victim);
        String[] animations = {"garra", "garra_m", "tesoura", "mordida", "rabada"}; int[] hits = {7, 7, 11, 7, 17}, damage = {22, 22, 24, 26, 30};
        float health = 1000;
        for (int i = 0; i < 5; i++) {
            int blow = i, start = 5 + i * 32;
            float before = health; health -= damage[i]; float after = health;
            helper.runAtTickTime(start, () -> {
                victim.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 31)))); victim.invulnerableTime = 0;
                helper.assertTrue(boss.doHurtTarget(victim) && animations[blow].equals(boss.animation()), "Blow " + blow + " must be " + animations[blow] + ", is " + boss.animation());
                helper.assertTrue(!boss.doHurtTarget(victim), "One blow at a time");
            });
            helper.runAtTickTime(start + hits[blow] - 2, () -> helper.assertTrue(victim.getHealth() == before, animations[blow] + " must not hurt before it lands"));
            helper.runAtTickTime(start + hits[blow] + 2, () -> helper.assertTrue(victim.getHealth() == after, animations[blow] + " must have landed, health " + victim.getHealth()));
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
            helper.assertTrue(around.stream().allMatch(pig -> pig.getHealth() == 970) && far.getHealth() == 1000, "The club must strike everyone around it and nobody beyond");
            helper.succeed();
        });
    }

    /** The next spear leaps from its orbit to the hand that throws it. */
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "penasyd_spear_hand")
    public static void spearsAreThrownFromTheHands(GameTestHelper helper) {
        floor(helper); var boss = penasyd(helper, new BlockPos(32, 2, 32)); var target = pig(helper, new BlockPos(52, 2, 32)); target.setInvulnerable(true);
        boss.setTarget(target); boss.begin(PenasydEntity.SPEARS);
        helper.runAtTickTime(Onslaught.soon(PenasydEntity.FIRST_THROW, PenasydEntity.FIRST_THROW) - 2, () -> {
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
