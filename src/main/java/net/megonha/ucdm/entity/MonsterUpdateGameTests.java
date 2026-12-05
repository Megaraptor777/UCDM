package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Monster Update creatures and items, and the Part II changes to Mothok, Vankyu, Zasworder and the cave locator. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterUpdateGameTests {
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos); pig.setNoGravity(true); return pig;
    }
    private static void floor(GameTestHelper helper, int size) {
        for (int x = 1; x < size; x++) for (int z = 1; z < size; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static boolean attributes(LivingEntity mob, double health, double damage, double speed, double step) {
        return mob.getMaxHealth() == health && (damage < 0 || mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage)
                && Math.abs(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1e-6 && mob.getAttributeValue(Attributes.STEP_HEIGHT) >= step;
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "monster_attributes")
    public static void creaturesHaveTheirSpecifiedNumbers(GameTestHelper helper) {
        floor(helper, 63);
        helper.assertTrue(attributes(helper.spawnWithNoFreeWill(UCDM.REPOLHISO.get(), new BlockPos(10, 2, 10)), 4, -1, 0.4, 0), "Repolhiso: 4 health, 0.4 speed");
        helper.assertTrue(attributes(helper.spawnWithNoFreeWill(UCDM.ABACAXITOS.get(), new BlockPos(20, 2, 10)), 10, 4, 0.3, 0), "Abacaxitos: 10 health, 4 damage, 0.3 speed");
        helper.assertTrue(attributes(helper.spawnWithNoFreeWill(UCDM.CHUPACABRA.get(), new BlockPos(30, 2, 10)), 30, 6, 0.4, 1), "Chupacabra: 30 health, 6 damage, 0.4 speed, step 1");
        helper.assertTrue(attributes(helper.spawnWithNoFreeWill(UCDM.HARKER.get(), new BlockPos(40, 2, 10)), 50, 9, 0.37, 1), "Harker: 50 health, 9 damage, 0.37 speed, step 1");
        helper.assertTrue(attributes(helper.spawnWithNoFreeWill(UCDM.GRIM_LURKER.get(), new BlockPos(32, 2, 40)), 100, 14, 0.45, 1), "Grim Lurker: 100 health, 14 damage, 0.45 speed, step 1");
        for (var type : java.util.List.of(UCDM.REPOLHISO.get(), UCDM.ABACAXITOS.get(), UCDM.CHUPACABRA.get(), UCDM.HARKER.get(), UCDM.GRIM_LURKER.get()))
            helper.assertTrue(SpawnPlacements.getPlacementType(type) == SpawnPlacementTypes.ON_GROUND, "Every creature spawns on the ground: " + type);
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "monster_food")
    public static void seedsBreedTheVegetablesAndMeatTheHarker(GameTestHelper helper) {
        floor(helper, 63);
        var cabbage = helper.spawnWithNoFreeWill(UCDM.REPOLHISO.get(), new BlockPos(10, 2, 10));
        var pineapple = helper.spawnWithNoFreeWill(UCDM.ABACAXITOS.get(), new BlockPos(20, 2, 10));
        var harker = helper.spawnWithNoFreeWill(UCDM.HARKER.get(), new BlockPos(30, 2, 10));
        for (var seed : new net.minecraft.world.item.Item[]{Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.TORCHFLOWER_SEEDS})
            helper.assertTrue(cabbage.isFood(new ItemStack(seed)) && pineapple.isFood(new ItemStack(seed)), "Any seed breeds the vegetable folk: " + seed);
        for (var meat : new net.minecraft.world.item.Item[]{Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.CHICKEN, Items.RABBIT})
            helper.assertTrue(harker.isFood(new ItemStack(meat)), "Raw meat feeds the Harker: " + meat);
        helper.assertTrue(!harker.isFood(new ItemStack(Items.COOKED_BEEF)), "Cooked meat does not count");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "monster_lifesteal")
    public static void chupacabraAndItsDaggerStealHalfTheDamage(GameTestHelper helper) {
        floor(helper, 63);
        ChupacabraEntity chupacabra = helper.spawnWithNoFreeWill(UCDM.CHUPACABRA.get(), new BlockPos(20, 2, 20));
        chupacabra.setHealth(10);
        Pig pig = pig(helper, new BlockPos(21, 2, 20));
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40); pig.setHealth(40);
        helper.assertTrue(chupacabra.doHurtTarget(pig), "The bite must land");
        helper.assertTrue(Math.abs(pig.getHealth() - 34) < 0.01 && Math.abs(chupacabra.getHealth() - 13) < 0.01,
                "A 6 damage bite heals the Chupacabra by 3 (pig " + pig.getHealth() + ", chupacabra " + chupacabra.getHealth() + ")");

        var player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        player.setGameMode(GameType.SURVIVAL); player.setHealth(6);
        ItemStack dagger = new ItemStack(UCDM.CHUPACABRA_DAGGER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, dagger);
        pig.invulnerableTime = 0;
        pig.hurt(player.damageSources().playerAttack(player), 5);
        helper.assertTrue(Math.abs(player.getHealth() - 8.5) < 0.01, "The dagger heals half of its 5 damage, got " + player.getHealth());
        var modifiers = dagger.get(DataComponents.ATTRIBUTE_MODIFIERS);
        double damage = 1, speed = 4;
        for (var entry : modifiers.modifiers()) {
            if (entry.attribute().is(Attributes.ATTACK_DAMAGE)) damage += entry.modifier().amount();
            if (entry.attribute().is(Attributes.ATTACK_SPEED)) speed += entry.modifier().amount();
        }
        helper.assertTrue(damage == 5 && speed == 2 && dagger.getMaxDamage() == 100, "Dagger: 5 damage, 2 attack speed, 100 uses (" + damage + ", " + speed + ", " + dagger.getMaxDamage() + ")");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 60, batch = "monster_venom")
    public static void grimLurkerPoisonsAndShrugsPoisonOff(GameTestHelper helper) {
        floor(helper, 63);
        GrimLurkerEntity lurker = helper.spawnWithNoFreeWill(UCDM.GRIM_LURKER.get(), new BlockPos(16, 2, 32));
        helper.assertTrue(!lurker.addEffect(new MobEffectInstance(MobEffects.POISON, 100)) && !lurker.hasEffect(MobEffects.POISON), "Grim Lurker is immune to poison");
        Pig bitten = pig(helper, new BlockPos(19, 2, 32));
        bitten.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); bitten.setHealth(100);
        helper.assertTrue(lurker.doHurtTarget(bitten) && bitten.hasEffect(MobEffects.POISON), "Every bite poisons");
        Pig target = pig(helper, new BlockPos(16, 2, 44));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); target.setHealth(100);
        lurker.setYRot(0); lurker.setYBodyRot(0);
        lurker.spit(target);
        helper.succeedWhen(() -> helper.assertTrue(target.hasEffect(MobEffects.POISON) && target.getHealth() < 100, "The venom spit must hit and poison"));
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "monster_neutral")
    public static void abacaxitosDefendEachOther(GameTestHelper helper) {
        floor(helper, 63);
        var first = helper.spawnWithNoFreeWill(UCDM.ABACAXITOS.get(), new BlockPos(20, 2, 20));
        var second = helper.spawnWithNoFreeWill(UCDM.ABACAXITOS.get(), new BlockPos(24, 2, 20));
        var far = helper.spawnWithNoFreeWill(UCDM.ABACAXITOS.get(), new BlockPos(20, 2, 60));
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(28, 2, 28));
        helper.assertTrue(first.getTarget() == null && second.getTarget() == null, "Neutral until provoked");
        first.hurt(zombie.damageSources().mobAttack(zombie), 1);
        helper.assertTrue(first.getTarget() == zombie && second.getTarget() == zombie, "Hurting one turns the whole bunch nearby against the attacker");
        helper.assertTrue(far.getTarget() == null, "Pineapples too far away do not notice");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40, batch = "harker_taming")
    public static void harkersAreTamedWithLotsOfMeatAndTakeOrders(GameTestHelper helper) {
        floor(helper, 63);
        HarkerEntity harker = helper.spawnWithNoFreeWill(UCDM.HARKER.get(), new BlockPos(32, 2, 32));
        var player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        player.setGameMode(GameType.SURVIVAL); player.setPos(helper.absoluteVec(new Vec3(34.5, 2, 32.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 64));
        int fed = 0;
        while (!harker.isTame() && fed < 40) { harker.mobInteract(player, InteractionHand.MAIN_HAND); fed++; }
        helper.assertTrue(harker.isTame() && harker.isOwnedBy(player) && fed >= 15 && fed <= 25, "It takes 15 to 25 pieces of raw meat, took " + fed);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        harker.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(harker.mode() == HarkerEntity.PATROL, "Sneak + empty hand: patrol");
        harker.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(harker.mode() == HarkerEntity.SIT && harker.isOrderedToSit(), "Then sit");
        harker.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(harker.mode() == HarkerEntity.FOLLOW && !harker.isOrderedToSit(), "Then follow again");
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        harker.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(harker.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_SWORD) && player.getMainHandItem().isEmpty(), "Any sword goes into its jaws");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(harker.getAttributeValue(Attributes.ATTACK_DAMAGE) > 9, "The sword adds to its bite");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
            harker.mobInteract(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(!harker.hasSword() && player.getInventory().countItem(Items.DIAMOND_SWORD) == 1, "Shears take the sword back");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            harker.mobInteract(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getVehicle() == harker && harker.getControllingPassenger() == player, "An empty hand rides it");
            player.stopRiding(); player.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "harker_pack")
    public static void harkersSpawnInPacksAndDuelForAlpha(GameTestHelper helper) {
        floor(helper, 63);
        var level = helper.getLevel();
        HarkerEntity leader = UCDM.HARKER.get().create(level);
        leader.moveTo(helper.absoluteVec(new Vec3(32.5, 2, 32.5)));
        leader.finalizeSpawn(level, level.getCurrentDifficultyAt(leader.blockPosition()), MobSpawnType.NATURAL, null);
        level.addFreshEntity(leader);
        var pack = leader.pack();
        helper.assertTrue(pack.size() >= 4 && pack.size() <= 6, "A natural spawn brings a pack of four to six, got " + pack.size());
        helper.assertTrue(pack.stream().filter(HarkerEntity::isAlpha).count() == 1 && leader.isAlpha(), "Exactly one alpha, the leader");
        HarkerEntity challenger = pack.stream().filter(h -> h != leader).findFirst().orElseThrow();
        HarkerEntity.startDuel(challenger, leader);
        helper.assertTrue(challenger.isDueling() && leader.isDueling(), "Both are dueling");
        leader.invulnerableTime = 0;
        leader.hurt(leader.damageSources().mobAttack(challenger), 1000);
        helper.assertTrue(leader.isAlive() && leader.getHealth() <= leader.getMaxHealth() * 0.36F, "A duel is never to the death");
        helper.assertTrue(challenger.isAlpha() && !leader.isAlpha() && !challenger.isDueling() && !leader.isDueling(), "The winner is the new alpha");
        for (HarkerEntity member : pack) member.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 700, batch = "mothok_resleep")
    public static void mothokSleepsAfterThirtySecondsWithoutPreyAndHidesItsBar(GameTestHelper helper) {
        // A sealed obsidian cell: no prey can be seen and the lair (where it woke up) is out of reach.
        for (int x = 20; x <= 44; x++) for (int z = 20; z <= 44; z++) for (int y = 1; y <= 14; y++) {
            boolean shell = x == 20 || x == 44 || z == 20 || z == 44 || y == 1 || y == 14;
            helper.setBlock(new BlockPos(x, y, z), shell ? Blocks.OBSIDIAN : Blocks.AIR);
        }
        MothokEntity mothok = helper.spawn(UCDM.MOTHOK.get(), new BlockPos(32, 2, 32));
        helper.runAtTickTime(2, () -> {
            helper.assertTrue(!mothok.isSleeping() && !mothok.bossBarVisible(), "Awake but idle: no boss bar");
            var prey = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(38, 2, 32));
            mothok.setTarget(prey);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(mothok.bossBarVisible(), "Hunting: the boss bar shows");
                prey.discard();
            });
        });
        helper.runAtTickTime(680, () -> {
            helper.assertTrue(mothok.isSleeping(), "Thirty seconds without a target puts Mothok back to sleep");
            helper.assertTrue(!mothok.bossBarVisible(), "Asleep: the boss bar is hidden");
            mothok.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "large_aoe", timeoutTicks = 40, batch = "vankyu_slam")
    public static void vankyuGlacialSlamHitsTheAreaAndFreezesTheGround(GameTestHelper helper) {
        for (int x = 30; x < 110; x++) for (int z = 30; z < 110; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        VankyuEntity vankyu = helper.spawn(UCDM.VANKYU.get(), new BlockPos(72, 2, 72));
        vankyu.setNoAi(true);
        helper.runAtTickTime(2, () -> {
            helper.assertTrue(!vankyu.bossBarVisible(), "Standing guard: no boss bar");
            vankyu.setYRot(0); vankyu.setYBodyRot(0);
            Vec3 impact = vankyu.slamPoint();
            var golem = EntityType.IRON_GOLEM.create(helper.getLevel());
            golem.moveTo(impact.x + 2, impact.y, impact.z); golem.setNoAi(true); helper.getLevel().addFreshEntity(golem);
            var outside = EntityType.IRON_GOLEM.create(helper.getLevel());
            outside.moveTo(impact.x + 12, impact.y, impact.z); outside.setNoAi(true); helper.getLevel().addFreshEntity(outside);
            vankyu.glacialSlam(helper.getLevel());
            helper.assertTrue(!golem.isAlive() || golem.getHealth() <= golem.getMaxHealth() - 100, "150 damage to everything around the impact");
            helper.assertTrue(outside.getHealth() == outside.getMaxHealth(), "Nothing outside the area is hit");
            int frozen = 0;
            BlockPos center = BlockPos.containing(impact).below();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-7, 0, -7), center.offset(7, 0, 7))) {
                var state = helper.getLevel().getBlockState(pos);
                if (state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.SNOW_BLOCK)) frozen++;
            }
            helper.assertTrue(frozen > 40 && frozen < 200 && vankyu.hasFrozenGround(), "Part of the ground freezes, got " + frozen);
            vankyu.discard();   // removal thaws the ground back
            int left = 0;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-7, 0, -7), center.offset(7, 0, 7))) {
                var state = helper.getLevel().getBlockState(pos);
                if (state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.SNOW_BLOCK)) left++;
            }
            helper.assertTrue(left == 0, "The frozen ground thaws back, " + left + " left");
            golem.discard(); outside.discard();
            VankyuEntity guard = helper.spawn(UCDM.VANKYU.get(), new BlockPos(40, 2, 40));
            guard.setNoAi(true);
            var provoker = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(44, 2, 40));
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(!guard.bossBarVisible(), "A fresh sentinel shows no bar");
                guard.hurt(guard.damageSources().mobAttack(provoker), 1);
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(guard.bossBarVisible(), "Provoked: the boss bar appears");
                    guard.discard(); provoker.discard(); helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "large", timeoutTicks = 140, batch = "zasworder_emerge")
    public static void zasworderRisesSlowlyOutOfADarkPortal(GameTestHelper helper) {
        floor(helper, 63);
        ZasworderEntity zasworder = helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(32, 2, 32));
        zasworder.setNoAi(true);
        helper.runAtTickTime(2, () -> {
            double ground = zasworder.getY();
            zasworder.beginEmergence();
            helper.assertTrue(zasworder.isEmerging() && zasworder.getY() < ground - zasworder.getBbHeight(), "It starts buried under the portal");
            helper.assertTrue(helper.getLevel().getBlockState(zasworder.blockPosition().atY((int) ground - 1)).is(Blocks.BLACK_CONCRETE)
                    || helper.getLevel().getBlockState(zasworder.blockPosition().atY((int) ground - 1)).is(Blocks.BLACK_WOOL), "A dark portal opens on the ground");
            helper.assertTrue(!zasworder.hurt(zasworder.damageSources().magic(), 10), "Untouchable while rising");
            helper.runAfterDelay(40, () -> helper.assertTrue(zasworder.isEmerging() && zasworder.getY() < ground && zasworder.getY() > ground - zasworder.getBbHeight() - 1,
                    "Halfway through it is still rising"));
            helper.runAfterDelay(90, () -> {
                helper.assertTrue(!zasworder.isEmerging() && Math.abs(zasworder.getY() - ground) < 0.01, "It ends standing on the ground");
                helper.assertTrue(helper.getLevel().getBlockState(zasworder.blockPosition().below()).is(Blocks.STONE), "The portal closes back into the ground");
                zasworder.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "cave_locator")
    public static void caveLocatorFindsTheSeededCaves(GameTestHelper helper) {
        var level = helper.getLevel(); long seed = level.getSeed();
        var mothok = CaveLocator.mothokCaves(level, helper.absolutePos(BlockPos.ZERO), 3);
        helper.assertTrue(mothok.size() == 3, "Three Mothok caves nearby, got " + mothok.size());
        for (BlockPos pos : mothok) helper.assertTrue(MothokCaveFeature.isCaveChunk(seed, pos.getX() >> 4, pos.getZ() >> 4), "Each found Mothok cave is a seeded cave chunk");
        helper.assertTrue(CaveLocator.distance(helper.absolutePos(BlockPos.ZERO), mothok.get(0)) <= CaveLocator.distance(helper.absolutePos(BlockPos.ZERO), mothok.get(2)), "Nearest first");
        for (BlockPos pos : CaveLocator.iceCaves(level, helper.absolutePos(BlockPos.ZERO), 3))
            helper.assertTrue(IceCaveFeature.isCaveChunk(seed, pos.getX() >> 4, pos.getZ() >> 4), "Each found ice cave is a seeded cave chunk");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "monster_recipes")
    public static void bestiaryFieldGuideAndDaggerHaveRecipes(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String id : new String[]{"boss_guide", "field_guide", "chupacabra_dagger"})
            helper.assertTrue(recipes.byKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, id)).isPresent(), "Missing recipe " + id);
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "monster_drops")
    public static void creaturesDropTheirLoot(GameTestHelper helper) {
        floor(helper, 63);
        Object[][] expected = {{UCDM.REPOLHISO.get(), UCDM.CABBAGE.get()}, {UCDM.ABACAXITOS.get(), UCDM.PINEAPPLE.get()},
                {UCDM.CHUPACABRA.get(), UCDM.CHUPACABRA_FANG.get()}};
        int x = 8;
        for (Object[] pair : expected) {
            @SuppressWarnings("unchecked") Mob mob = helper.spawnWithNoFreeWill((EntityType<? extends Mob>) pair[0], new BlockPos(x, 2, 20));
            mob.kill(); x += 12;
        }
        helper.runAfterDelay(3, () -> {
            for (Object[] pair : expected) {
                var item = (net.minecraft.world.item.Item) pair[1];
                helper.assertTrue(!helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(80),
                        drop -> drop.getItem().is(item)).isEmpty(), "Missing drop " + item);
            }
            helper.succeed();
        });
    }
}
