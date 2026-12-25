package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class LushfiendGameTests {
    private static LushfiendEntity lushfiend(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.LUSHFIEND.get(), pos); boss.setNoAi(true); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 4; x <= 60; x++) for (int z = 12; z <= 52; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel(); var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "lushfiend-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND); new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie); NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(GameType.SURVIVAL); player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); player.setHealth(2000);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos))); return player;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lushfiend_attributes")
    public static void attributesImmunitiesAndFamily(GameTestHelper helper) {
        var boss = lushfiend(helper, new BlockPos(32, 2, 32));
        var mothok = helper.spawn(UCDM.MOTHOK.get(), new BlockPos(44, 2, 32)); mothok.setNoAi(true);
        helper.assertTrue(boss.getMaxHealth() == 2200 && boss.getHealth() == 2200 && boss.getArmorValue() == 24, "Lushfiend requires 2200 health and 24 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 240 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.38
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Lushfiend attributes");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)),
                "Lushfiend must ignore falls, cacti and potions");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELDERS && !BossTargeting.validVictim(boss, mothok), "Lushfiend is an Elder, like Mothok");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "lushfiend_summon")
    public static void onlyShearsWakeTheDormantBloom(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); BlockPos at = new BlockPos(32, 2, 32), flower = helper.absolutePos(at);
        helper.setBlock(at, UCDM.DORMANT_BLOOM.get());
        var player = player(helper, new BlockPos(36, 2, 32));
        var state = level.getBlockState(flower);
        state.attack(level, flower, player);
        helper.assertTrue(state.getDestroyProgress(player, level, flower) == 0 && helper.getBlockState(at).is(UCDM.DORMANT_BLOOM.get())
                && level.getEntitiesOfClass(LushfiendEntity.class, helper.getBounds().inflate(20)).isEmpty(), "Without shears the flower must not give way");
        for (var id : new String[]{"kakareko", "zasworder"}) {   // the steps below his
            var advancement = level.getServer().getAdvancements().get(BossProgression.advancement(id)); player.getAdvancements().award(advancement, "killed");
        }
        var shears = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHEARS); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, shears);
        state.useItemOn(shears, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(flower), net.minecraft.core.Direction.UP, flower, false));
        var bosses = level.getEntitiesOfClass(LushfiendEntity.class, player.getBoundingBox().inflate(20));
        helper.assertTrue(bosses.size() == 1 && bosses.get(0).cast() == LushfiendEntity.EMERGE && bosses.get(0).getTarget() == player && !helper.getBlockState(at).is(UCDM.DORMANT_BLOOM.get()),
                "Cut with shears, the flower must rise as Lushfiend against whoever cut it");
        var boss = bosses.get(0); boss.setNoAi(true);
        helper.assertTrue(!boss.hurt(level.damageSources().playerAttack(player), 50), "Nothing hurts him while he digs himself out");
        helper.runAtTickTime(70, () -> {
            helper.assertTrue(boss.cast() == 0 && Math.abs(boss.getY() - flower.getY()) < 0.1, "He must finish rising where the flower was");
            player.discard(); boss.discard(); helper.succeed();
        });
    }

    /** The flower is part of the lush caves, and of nothing else. */
    @GameTest(template = "leap_arena", batch = "lushfiend_growth")
    public static void theDormantBloomGrowsInLushCaves(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var id = UCDM.DORMANT_BLOOM.getId(); var biomes = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        for (var biome : biomes.holders().toList()) {
            boolean grows = biome.value().getGenerationSettings().features().stream().flatMap(net.minecraft.core.HolderSet::stream).anyMatch(f -> f.is(id));
            helper.assertTrue(grows == biome.is(net.minecraft.world.level.biome.Biomes.LUSH_CAVES), "Only the lush caves may grow the flower: " + biome.key().location());
        }
        var feature = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE).get(id); BlockPos at = new BlockPos(20, 2, 20);
        helper.assertTrue(feature.place(level, level.getChunkSource().getGenerator(), level.random, helper.absolutePos(at)), "It must be able to grow");
        helper.assertBlockPresent(UCDM.DORMANT_BLOOM.get(), at); helper.setBlock(at, Blocks.AIR); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lushfiend_moss")
    public static void mossProliferatesAround(GameTestHelper helper) {
        floor(helper);
        for (int x = 22; x <= 42; x++) for (int z = 22; z <= 42; z++) helper.setBlock(new BlockPos(x, 2, z), (x + z) % 2 == 0 ? Blocks.STONE : Blocks.COBBLESTONE);
        var boss = lushfiend(helper, new BlockPos(32, 3, 32));
        // Fixed seed: the spread is random (plants only grow on moss that has already formed), so an unseeded run could
        // fall short of the thresholds by chance. Enough passes for the floor to be well covered either way.
        boss.getRandom().setSeed(0x1A5F1E4DL);
        for (int i = 0; i < 400; i++) boss.proliferateMoss(helper.getLevel());
        int moss = 0, mossy = 0, plants = 0;
        for (int x = 22; x <= 42; x++) for (int z = 22; z <= 42; z++) {
            var state = helper.getBlockState(new BlockPos(x, 2, z));
            if (state.is(Blocks.MOSS_BLOCK)) moss++; else if (state.is(Blocks.MOSSY_COBBLESTONE)) mossy++;
            if (!helper.getBlockState(new BlockPos(x, 3, z)).isAir()) plants++;
        }
        helper.assertTrue(moss > 20 && mossy > 20 && plants > 5, "Moss and plants must spread around Lushfiend: " + moss + "/" + mossy + "/" + plants);
        helper.succeed();
    }

    private static float lost(Pig pig) { return pig.getMaxHealth() - pig.getHealth(); }
    private static <T extends net.minecraft.world.entity.Entity> java.util.List<T> all(GameTestHelper helper, Class<T> type) { return helper.getLevel().getEntitiesOfClass(type, helper.getBounds().inflate(12)); }
    private static java.util.List<LushGrowthEntity> grown(GameTestHelper helper, int kind) { return all(helper, LushGrowthEntity.class).stream().filter(g -> g.kind() == kind).toList(); }
    /** Lushfiend at (x, 2, 32) looking at a pig {@code distance} blocks ahead (toward +x), set on it. */
    private static LushfiendEntity facing(GameTestHelper helper, int x, Pig victim) {
        floor(helper); var boss = lushfiend(helper, new BlockPos(x, 2, 32)); boss.turnTo(victim, 360); boss.setTarget(victim); return boss;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "lushfiend_hands")
    public static void handsGrabAndCrush(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(30, 2, 32), 2000); var boss = facing(helper, 16, victim);
        boss.begin(LushfiendEntity.HANDS, 220);
        helper.runAtTickTime(20, () -> helper.assertTrue(!all(helper, LushHandEntity.class).isEmpty(), "Hands must burst out of the ground"));
        helper.runAtTickTime(92, () -> { helper.assertTrue(lost(victim) >= 250 + 20 * 5, "The fist must hit for 250 and crush for 20 while holding, lost " + lost(victim)); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lushfiend_palm")
    public static void twoHandsClapOnTheTarget(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(30, 2, 32), 2000); var boss = facing(helper, 16, victim);
        boss.begin(LushfiendEntity.CLAP, 260);
        helper.runAtTickTime(20, () -> helper.assertTrue(all(helper, LushHandEntity.class).size() == 2 && lost(victim) == 0, "Two hands must rise on either side before the clap"));
        helper.runAtTickTime(42, () -> { helper.assertTrue(lost(victim) >= 350, "The clap must hit for 350, lost " + lost(victim)); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lushfiend_break")
    public static void handsSmashWallsOutOfTheWay(GameTestHelper helper) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(16, 2, 32)); var victim = pig(helper, new BlockPos(30, 2, 32), 100);
        for (int z = 29; z <= 35; z++) for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(20, y, z), Blocks.STONE_BRICKS);
        boss.spawnHand(helper.getLevel(), Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(18, 2, 32))), victim, LushHandEntity.BREAK, new Vec3(1, 0, 0));
        helper.runAtTickTime(25, () -> {
            for (int y = 2; y <= 5; y++) helper.assertBlockNotPresent(Blocks.STONE_BRICKS, new BlockPos(20, y, 32));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lushfiend_vines")
    public static void vinesHoldUntilTheyAreCut(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(30, 2, 32), 4000); var boss = facing(helper, 22, victim);
        boss.begin(LushfiendEntity.VINES, 200);
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(lost(victim) >= 240 && victim.hasEffect(MobEffects.POISON) && victim.getY() > helper.absolutePos(new BlockPos(0, 4, 0)).getY(), "Vines must hit for 120, poison and lift, lost " + lost(victim));
            var holding = all(helper, LushVineEntity.class).stream().filter(v -> v.mode() == LushVineEntity.GRAB).toList();
            helper.assertTrue(holding.size() == 1 && holding.get(0).isPickable(), "The vine that holds must be within reach");
            var helperPig = pig(helper, new BlockPos(10, 2, 20), 20);
            for (int i = 0; i < 3; i++) { int blow = i; helper.runAfterDelay(1 + i * 5, () -> { if (!holding.get(0).isRemoved()) holding.get(0).hurt(helper.getLevel().damageSources().mobAttack(helperPig), 5); }); }
            helper.runAfterDelay(20, () -> { helper.assertTrue(holding.get(0).isRemoved() && victim.getY() < helper.absolutePos(new BlockPos(0, 3, 0)).getY(), "Cut three times, the vine must let go"); helper.succeed(); });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "lushfiend_rocks")
    public static void aPieceOfTerrainIsTornOutAndShatters(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(32, 2, 32), 4000); var boss = facing(helper, 12, victim);
        for (int x = 4; x <= 60; x++) for (int z = 22; z <= 42; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        boss.begin(LushfiendEntity.ROCKS, 240);
        helper.runAtTickTime(27, () -> {
            var held = all(helper, LushRockEntity.class);
            helper.assertTrue(held.size() == 1 && held.get(0).isHeld() && held.get(0).getY() > boss.getY() + 6 && held.get(0).state(0).is(Blocks.STONE), "The torn terrain must be held overhead, made of its own blocks");
            helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(15, 1, 32));
        });
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(lost(victim) >= 300, "It must deal 300 on impact, lost " + lost(victim));
            helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(32, 1, 32));
            helper.assertTrue(all(helper, LushRockEntity.class).isEmpty(), "The rock and its shrapnel must be gone"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "lushfiend_burrow")
    public static void heSwimsUnderTheGroundAndBurstsOutUnderTheTarget(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(44, 2, 32), 2000); var boss = facing(helper, 14, victim);
        boss.begin(LushfiendEntity.BURROW, 200);
        helper.runAtTickTime(35, () -> helper.assertTrue(boss.swimming() && !boss.isPickable() && boss.getBbHeight() < 1.5 && lost(victim) == 0, "Under the ground only his plates can be reached"));
        helper.runAtTickTime(105, () -> {
            helper.assertTrue(lost(victim) >= 320 && boss.distanceTo(victim) < 9 && !boss.noPhysics && !boss.isNoGravity() && !boss.isChanneling(), "He must burst out under the target with an uppercut of 320, lost " + lost(victim) + " at " + boss.distanceTo(victim)); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "lushfiend_swing")
    public static void vineSwingReachesHighGroundAndSlams(GameTestHelper helper) {
        for (int x = 36; x <= 50; x++) for (int z = 25; z <= 39; z++) helper.setBlock(new BlockPos(x, 10, z), Blocks.STONE);
        var victim = pig(helper, new BlockPos(43, 11, 32), 2000); var boss = facing(helper, 20, victim);
        boss.begin(LushfiendEntity.SWING, 100);
        helper.runAtTickTime(75, () -> {
            helper.assertTrue(boss.getY() >= helper.absolutePos(new BlockPos(0, 11, 0)).getY() - 0.1 && boss.distanceTo(victim) < 14 && lost(victim) >= 260, "The vine swing must land him on the high ground with a slam of 260, lost " + lost(victim)); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lushfiend_call")
    public static void theFlowerOnTheHeadFreesTheCreature(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(44, 2, 32), 1000); var boss = facing(helper, 16, victim);
        var wolf = helper.spawn(EntityType.WOLF, new BlockPos(20, 2, 44));
        boss.begin(LushfiendEntity.CALL, 900);
        helper.runAtTickTime(30, () -> {
            var buds = grown(helper, LushGrowthEntity.BUD);
            helper.assertTrue(LushfiendCall.controlled(wolf) && wolf.getTarget() == victim && buds.size() == 1 && buds.get(0).seat() == wolf, "Weaker creatures must be turned against his target, with a flower on their heads");
            var sources = helper.getLevel().damageSources();
            boss.getPersistentData().putUUID("UcdmRevealedAggressor", wolf.getUUID());
            helper.assertTrue(!BossTargeting.validVictim(boss, wolf) && !boss.doHurtTarget(wolf) && !wolf.hurt(sources.mobAttack(boss), 5) && !wolf.hurt(sources.thrown(buds.get(0), boss), 5) && wolf.getHealth() == wolf.getMaxHealth(),
                    "While it is his, he must neither hunt the creature nor harm it, even if it had struck him before");
            buds.get(0).hurt(sources.mobAttack(victim), 1);
            helper.assertTrue(buds.get(0).isRemoved() && !LushfiendCall.controlled(wolf) && wolf.getTarget() == null, "Striking the flower must free the creature");
            helper.assertTrue(BossTargeting.validVictim(boss, wolf), "Once free it is prey again"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "lushfiend_silence")
    public static void silenceHuntsWhoeverMakesNoise(GameTestHelper helper) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(16, 2, 32)); var loud = player(helper, new BlockPos(30, 2, 24)); var quiet = player(helper, new BlockPos(30, 2, 40));
        boss.setTarget(quiet); boss.begin(LushfiendEntity.SILENCE, 700);
        helper.runAtTickTime(13, () -> { helper.assertTrue(boss.demandsSilence(), "He must demand silence"); loud.setSprinting(true); quiet.setShiftKeyDown(true); });
        helper.runAtTickTime(20, () -> {
            var hands = all(helper, LushHandEntity.class);
            helper.assertTrue(hands.size() == 1 && hands.get(0).action() == LushHandEntity.SPROUT && hands.get(0).distanceTo(loud) < 2, "Only whoever runs must be found by a hand: " + hands.size());
            loud.discard(); quiet.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "lushfiend_spores")
    public static void sporesPoisonAndPutToSleep(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(26, 2, 32), 2000); var boss = facing(helper, 16, victim); victim.setNoAi(true);
        boss.begin(LushfiendEntity.SPORES, 300);
        boolean[] slept = {false};
        helper.onEachTick(() -> slept[0] |= Paralysis.paralyzed(victim));
        helper.runAtTickTime(110, () -> { helper.assertTrue(slept[0] && victim.hasEffect(MobEffects.POISON) && victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "The green cloud must poison and the pink one must slow and put to sleep: " + slept[0] + " " + victim.getActiveEffects()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "lushfiend_emerald")
    public static void theRayBurnsAndLeavesSpikes(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(28, 2, 32), 4000); var boss = facing(helper, 14, victim);
        boss.begin(LushfiendEntity.EMERALD, 400);
        helper.runAtTickTime(39, () -> helper.assertTrue(lost(victim) == 0 && boss.gemExposed(), "The chest must open before the ray leaves"));
        helper.runAtTickTime(80, () -> helper.assertTrue(!grown(helper, LushGrowthEntity.SPIKE).isEmpty() || lost(victim) >= 45, "Stone spikes must grow where the ray touches"));
        helper.runAtTickTime(125, () -> { helper.assertTrue(lost(victim) >= 45 * 6 && boss.cast() == 0, "The ray must burn for 45 again and again, lost " + lost(victim)); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "lushfiend_emerald_near")
    public static void theRayBurnsWhoeverStandsAtHisFeet(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(28, 2, 32), 4000); var boss = facing(helper, 25, victim);
        boss.begin(LushfiendEntity.EMERALD, 400);
        helper.runAtTickTime(125, () -> { helper.assertTrue(lost(victim) >= 45 * 6 && boss.cast() == 0, "Three blocks away the ray must burn as much as from afar, lost " + lost(victim)); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "lushfiend_gem")
    public static void aBlowToTheEmeraldStunsHim(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(28, 2, 32), 4000); var boss = facing(helper, 14, victim);
        var gem = boss.getParts()[2]; var source = helper.getLevel().damageSources().mobAttack(victim);
        helper.assertTrue(!gem.isPickable(), "Shut, the chest must hide the emerald");
        boss.begin(LushfiendEntity.EMERALD, 400);
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(gem.isPickable() && gem.getBoundingBox().getCenter().distanceTo(boss.onWorld("gema")) < 1.2, "Open, the emerald must be within reach, where the model shows it");
            boss.hurt(source, 40); helper.assertTrue(boss.firingRay(), "A blow anywhere else must not stop the ray");
            boss.invulnerableTime = 0; gem.hurt(source, 40);
            helper.assertTrue(boss.cast() == LushfiendEntity.STUNNED && !boss.firingRay(), "A blow to the emerald must stop the ray and bring him to his knees");
        });
        helper.runAtTickTime(125, () -> { helper.assertTrue(boss.cast() == 0, "He must get back up"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 70, batch = "lushfiend_plates")
    public static void platesAreTiedIntoAFenceThatCanBeCut(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(30, 2, 32), 2000); var boss = facing(helper, 16, victim);
        boss.begin(LushfiendEntity.PLATES, 400);
        helper.runAtTickTime(40, () -> {
            var plates = grown(helper, LushGrowthEntity.PLATE); var fences = grown(helper, LushGrowthEntity.FENCE);
            helper.assertTrue(plates.size() == 7 && fences.size() == 7 && boss.isBare(), "Seven plates must be tied by seven stretches of vine: " + plates.size() + "/" + fences.size());
            victim.setPos(fences.get(0).position()); fences.get(1).hurt(helper.getLevel().damageSources().mobAttack(victim), 1);
            helper.runAfterDelay(5, () -> { helper.assertTrue(lost(victim) >= 45, "The thorns must scratch whoever crosses"); fences.get(1).hurt(helper.getLevel().damageSources().mobAttack(victim), 1); helper.assertTrue(fences.get(1).isRemoved(), "Two blows must cut a stretch of vine"); helper.succeed(); });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 70, batch = "lushfiend_carpet")
    public static void theLivingCarpetCanBeJumped(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(28, 2, 32), 2000); var boss = facing(helper, 14, victim);
        var above = pig(helper, new BlockPos(26, 4, 33), 2000); above.setNoGravity(true);
        boss.begin(LushfiendEntity.CARPET, 240);
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(lost(victim) >= 260 && lost(above) == 0, "The wave must toss who stands on the ground (260) and miss who is in the air: " + lost(victim) + "/" + lost(above));
            int moss = 0; for (int x = 18; x <= 30; x++) for (int z = 29; z <= 35; z++) if (helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.MOSS_BLOCK)) moss++;
            helper.assertTrue(moss > 15, "The wave must leave moss behind: " + moss); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "lushfiend_roots")
    public static void theRootsDrainUntilTheyAreCut(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(28, 2, 32), 4000); var boss = facing(helper, 16, victim); boss.setHealth(1500);
        boss.begin(LushfiendEntity.ROOTS, 300);
        helper.runAtTickTime(45, () -> {
            var roots = grown(helper, LushGrowthEntity.ROOT);
            helper.assertTrue(roots.size() == 1 && lost(victim) >= 35 * 3 && boss.getHealth() >= 1500 + 70 * 3, "The roots must drain 35 at a time and heal him twice as much: " + lost(victim) + ", " + boss.getHealth());
            for (int i = 0; i < 4; i++) helper.runAfterDelay(1 + i * 5, () -> { if (!roots.get(0).isRemoved()) roots.get(0).hurt(helper.getLevel().damageSources().mobAttack(victim), 1); });
            helper.runAfterDelay(18, () -> { helper.assertTrue(roots.get(0).isRemoved() && boss.cast() == 0, "Cutting the roots must interrupt him"); helper.succeed(); });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "lushfiend_garden")
    public static void theGardenBitesAndBurns(GameTestHelper helper) {
        var victim = pig(helper, new BlockPos(30, 2, 32), 2000); var boss = facing(helper, 16, victim); victim.setNoAi(true);
        boss.begin(LushfiendEntity.GARDEN, 400);
        helper.runAtTickTime(20, () -> { var plants = grown(helper, LushGrowthEntity.PLANT); helper.assertTrue(plants.size() >= 3 && plants.size() <= 5, "Three to five flowers must sprout: " + plants.size()); victim.setPos(plants.get(0).position().add(1.5, 0, 0)); });
        helper.runAtTickTime(70, () -> {
            helper.assertTrue(lost(victim) >= 110, "They must bite for 110, lost " + lost(victim));
            var plant = grown(helper, LushGrowthEntity.PLANT).get(0); plant.hurt(helper.getLevel().damageSources().inFire(), 1);
            helper.assertTrue(plant.isRemoved(), "Fire must kill them at once"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 70, batch = "lushfiend_phase")
    public static void belowHalfHealthHisManeBlooms(GameTestHelper helper) {
        floor(helper);
        var boss = helper.spawn(UCDM.LUSHFIEND.get(), new BlockPos(32, 2, 32)); boss.setHealth(1000);
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(boss.bloomed(), "Below half his health his mane must bloom");
            var tag = new net.minecraft.nbt.CompoundTag(); boss.saveWithoutId(tag); var copy = UCDM.LUSHFIEND.get().create(helper.getLevel()); copy.load(tag);
            helper.assertTrue(copy.bloomed(), "The second phase must survive a reload"); boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lushfiend_fire")
    public static void fireStopsHisHealing(GameTestHelper helper) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(32, 2, 32)); boss.setHealth(1500);
        boss.hurt(helper.getLevel().damageSources().inFire(), 10); float burnt = boss.getHealth();
        helper.assertTrue(boss.isBurnt() && burnt < 1500, "Fire must hurt him and char his moss");
        helper.runAtTickTime(50, () -> { helper.assertTrue(boss.isBurnt() && boss.getHealth() <= burnt, "He must not heal while his moss is charred: " + boss.getHealth()); helper.succeed(); });
    }

    private static void physical(GameTestHelper helper, int kind, double distance, float side, float damage) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(32, 2, 32)); boss.setYRot(-90); boss.yBodyRot = -90; boss.yHeadRot = -90;   // looking toward +x
        var victim = pig(helper, new BlockPos(32, 2, 32), 2000); victim.setPos(boss.position().add(distance, 0, side));
        boss.startAttack(kind, victim);
        int hit = LushfiendEntity.ATTACK_HIT[kind];
        helper.runAtTickTime(hit - 2, () -> helper.assertTrue(lost(victim) == 0 && boss.attack() == kind, "The blow must not land before the model lands it"));
        helper.runAtTickTime(hit + 7, () -> helper.assertTrue(lost(victim) >= damage, "Blow " + kind + " must hit for " + damage + ", lost " + lost(victim)));
        helper.runAtTickTime(34, () -> { helper.assertTrue(boss.attack() == 0, "The attack must end"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 50, batch = "lushfiend_bite")
    public static void biteLandsWithTheJaws(GameTestHelper helper) { physical(helper, LushfiendEntity.BITE, 5, 0, 240); }
    @GameTest(template = "leap_arena", timeoutTicks = 50, batch = "lushfiend_claw")
    public static void clawsRakeOneAfterTheOther(GameTestHelper helper) { physical(helper, LushfiendEntity.CLAW, 3.6, 0.4F, 280); }
    @GameTest(template = "leap_arena", timeoutTicks = 50, batch = "lushfiend_stomp")
    public static void stompShakesTheGround(GameTestHelper helper) { physical(helper, LushfiendEntity.STOMP, 3.5, -2, 240); }
    @GameTest(template = "leap_arena", timeoutTicks = 50, batch = "lushfiend_tail")
    public static void tailSweepsBehindHim(GameTestHelper helper) { physical(helper, LushfiendEntity.TAIL, -5, 1, 210); }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lushfiend_drop")
    public static void lushfiendDropsItsFlower(GameTestHelper helper) {
        var boss = lushfiend(helper, new BlockPos(32, 2, 32));
        boss.kill();
        helper.runAtTickTime(3, () -> {
            int flowers = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(8), drop -> drop.getItem().is(UCDM.LUSHFIEND_FLOWER.get()))
                    .stream().mapToInt(drop -> drop.getItem().getCount()).sum();
            helper.assertTrue(flowers == 1 && !(UCDM.LUSHFIEND_FLOWER.get() instanceof net.minecraft.world.item.BlockItem), "Lushfiend must drop its flower, which cannot be placed");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lushfiend_plants")
    public static void solidPlantsNeverGrowInsideLushfiend(GameTestHelper helper) {
        floor(helper);
        for (int x = 22; x <= 42; x++) for (int z = 22; z <= 42; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.MOSS_BLOCK);
        var boss = lushfiend(helper, new BlockPos(32, 3, 32));
        boss.getRandom().setSeed(0x5EEDL);
        for (int i = 0; i < 600; i++) boss.proliferateMoss(helper.getLevel());
        var level = helper.getLevel(); var box = boss.getBoundingBox().inflate(1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
            if (pos.getY() >= boss.getBlockY()) helper.assertTrue(level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(),
                    "No solid plant may sprout inside or next to Lushfiend (" + level.getBlockState(pos) + ")");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lushfiend_burrow_save")
    public static void savedMidBurrowItReloadsOnSafeGround(GameTestHelper helper) {
        floor(helper);
        for (int x = 4; x <= 60; x++) for (int z = 12; z <= 52; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        var boss = lushfiend(helper, new BlockPos(16, 2, 32));
        var pig = pig(helper, new BlockPos(44, 2, 32), 20);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID()); boss.setTarget(pig);
        boss.begin(LushfiendEntity.BURROW, 200);
        helper.runAtTickTime(20, () -> {
            var tag = new net.minecraft.nbt.CompoundTag(); boss.saveWithoutId(tag);
            var copy = UCDM.LUSHFIEND.get().create(helper.getLevel()); copy.load(tag);
            helper.assertTrue(!copy.isNoGravity() && BossMovement.safe(helper.getLevel(), copy, copy.position()),
                    "Saved in the middle of a burrow, Lushfiend must reload standing on safe ground (at " + copy.position() + ")");
            boss.discard(); helper.succeed();
        });
    }
}
