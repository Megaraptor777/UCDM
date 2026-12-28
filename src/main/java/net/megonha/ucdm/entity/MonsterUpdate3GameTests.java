package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.BananaBunchBlock;
import net.megonha.ucdm.block.BananaSaplingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Monster Update III: the six creatures' numbers and skills, the banana tree and the wing fragment potions. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterUpdate3GameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 64; x++) for (int z = 0; z < 64; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
    }
    private static boolean stats(net.minecraft.world.entity.LivingEntity mob, double health, double damage, double speed) {
        return mob.getMaxHealth() == health && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage && mob.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "m3_stats")
    public static void theNumbersAreRight(GameTestHelper helper) {
        floor(helper);
        var arkarnis = helper.spawnWithNoFreeWill(MonsterUpdate3.ARKARNIS.get(), new BlockPos(8, 2, 8));
        var arvoris = helper.spawnWithNoFreeWill(MonsterUpdate3.ARVORIS.get(), new BlockPos(20, 2, 8));
        var mm = helper.spawnWithNoFreeWill(MonsterUpdate3.MM.get(), new BlockPos(30, 2, 8));
        var dino = helper.spawnWithNoFreeWill(MonsterUpdate3.BANANOSAURUS.get(), new BlockPos(40, 2, 40));
        var shark = helper.spawnWithNoFreeWill(MonsterUpdate3.TERRASHARK.get(), new BlockPos(8, 2, 30));
        var flighter = helper.spawnWithNoFreeWill(MonsterUpdate3.FLIGHTER.get(), new BlockPos(20, 6, 30));
        helper.assertTrue(stats(arkarnis, 80, 12, 0.43) && arkarnis.getAttributeValue(Attributes.STEP_HEIGHT) == 1, "Arkarnis: 80 HP, 12 damage, 0.43 speed, step 1");
        helper.assertTrue(stats(arvoris, 40, 8, 0.45) && arvoris.getAttributeValue(Attributes.STEP_HEIGHT) == 1, "Arvoris: 40 HP, 8 damage, 0.45 speed, step 1");
        helper.assertTrue(stats(mm, 50, 10, 0.3) && mm.getAttributeValue(Attributes.STEP_HEIGHT) == 1, "MM: 50 HP, 10 damage, 0.3 speed, step 1");
        helper.assertTrue(stats(dino, 150, 20, 0.3) && dino.getAttributeValue(Attributes.STEP_HEIGHT) == 1, "Bananossauro: 150 HP, 20 damage, 0.3 speed, step 1");
        helper.assertTrue(stats(shark, 50, 12, 0.35) && shark.getAttributeValue(Attributes.STEP_HEIGHT) == 1, "Terrashark: 50 HP, 12 damage, 0.35 speed, step 1");
        helper.assertTrue(flighter.getMaxHealth() == 50 && flighter.getAttributeValue(Attributes.ATTACK_DAMAGE) == 9, "Flighter: 50 HP, 9 damage");
        // Drawn bigger than the model (the Arvoris smaller), with hitboxes to match.
        helper.assertTrue(arkarnis.getBbHeight() > 3.5 && arkarnis.getBbHeight() < 4.2 && dino.getBbHeight() == 4 && dino.getParts().length == 7, "The boxes of the Arkarnis and of the Bananossauro are their bodies; their heads and tails have theirs");
        helper.assertTrue(mm.getBbHeight() > 3, "The MM is twice its model size");
        helper.assertTrue(arvoris.getBbHeight() < 2 && arvoris.getBbWidth() < 1, "The Arvoris is smaller than before");
        helper.assertTrue(!arkarnis.addEffect(new MobEffectInstance(MobEffects.POISON, 100)) && !arkarnis.addEffect(new MobEffectInstance(MobEffects.WITHER, 100)),
                "Arkarnis ignores poison and wither");
        helper.assertTrue(!dino.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100)) && !dino.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100)),
                "The Bananossauro ignores every potion effect");
        helper.assertTrue(!shark.isPushedByFluid() && shark.canBreatheUnderwater(), "The Terrashark cannot drown and currents do not move it");
        helper.assertTrue(flighter.isNoGravity(), "The Flighter flies");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "m3_arkarnis_bite")
    public static void arkarnisBiteWithersAndWeakens(GameTestHelper helper) {
        floor(helper);
        var arkarnis = helper.spawnWithNoFreeWill(MonsterUpdate3.ARKARNIS.get(), new BlockPos(20, 2, 20));
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(24, 2, 20));
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); cow.setHealth(200);
        helper.assertTrue(arkarnis.doHurtTarget(cow), "The bite lands");
        helper.assertTrue(cow.hasEffect(MobEffects.WITHER) && cow.hasEffect(MobEffects.WEAKNESS), "It withers and weakens");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "m3_arkarnis_stalk")
    public static void arkarnisStalksTranslucentFromAfar(GameTestHelper helper) {
        floor(helper);
        var arkarnis = helper.spawn(MonsterUpdate3.ARKARNIS.get(), new BlockPos(10, 2, 32));
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(50, 2, 32));
        arkarnis.setTarget(cow);
        helper.succeedWhen(() -> helper.assertTrue(arkarnis.stalking() || arkarnis.distanceTo(cow) < 8, "Far from its prey, it stalks translucent"));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "m3_arvoris")
    public static void arvorisTamingBirthAndFear(GameTestHelper helper) {
        floor(helper);
        @SuppressWarnings("removal") var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        var adult = helper.spawnWithNoFreeWill(MonsterUpdate3.ARVORIS.get(), new BlockPos(20, 2, 20));
        var baby = helper.spawnWithNoFreeWill(MonsterUpdate3.ARVORIS.get(), new BlockPos(24, 2, 20));
        baby.setBaby(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHICKEN, 64));
        adult.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!adult.isTame() && player.getMainHandItem().getCount() == 64, "Grown Arvoris refuse the chicken");
        for (int i = 0; i < 60 && !baby.isTame(); i++) baby.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(baby.isTame() && baby.isOwnedBy(player), "Raw chicken tames a young one");
        helper.assertTrue(!adult.causeFallDamage(30, 1, helper.getLevel().damageSources().fall()), "No fall damage");
        var arkarnis = helper.spawnWithNoFreeWill(MonsterUpdate3.ARKARNIS.get(), new BlockPos(40, 2, 40));
        adult.setTarget(arkarnis);
        helper.assertTrue(adult.getTarget() == null, "An Arvoris never goes after an Arkarnis");
        int before = helper.getLevel().getEntitiesOfClass(ArvorisEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(80)).size();
        adult.birth(helper.getLevel());
        var all = helper.getLevel().getEntitiesOfClass(ArvorisEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(80));
        helper.assertTrue(all.size() == before + 1 && all.stream().filter(ArvorisEntity::isBaby).count() == 2, "A hunt can give birth to a little one");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "m3_mm")
    public static void mmHugsSleepsAndWakes(GameTestHelper helper) {
        floor(helper);
        var mm = helper.spawn(MonsterUpdate3.MM.get(), new BlockPos(20, 2, 20));   // with its AI: the hug runs in its AI step
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(22, 2, 20));
        helper.assertTrue(MmEntity.victim(zombie) && !MmEntity.victim(helper.spawnWithNoFreeWill(MonsterUpdate3.MM.get(), new BlockPos(40, 2, 40))),
                "It attacks any monster, but never another MM");
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); zombie.setHealth(100);
        mm.startHug(zombie);
        helper.assertTrue(mm.hugging(), "The deadly hug starts");
        helper.runAfterDelay(MmEntity.HUG_TICKS + 5, () -> {
            helper.assertTrue(!mm.hugging() && zombie.getHealth() <= 100 - (MmEntity.HUG_CRUSH + 2 * MmEntity.HUG_SQUEEZE), "The hug squeezes and crushes (armour softens it a little), health " + zombie.getHealth());
            mm.fallAsleep();
            helper.assertTrue(mm.sleeping(), "Worn out, it sleeps");
            mm.hurt(helper.getLevel().damageSources().generic(), 1);
            helper.assertTrue(!mm.sleeping(), "Hurting it wakes it up");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "m3_banana_regen")
    public static void bananosaurusRegeneratesUnlessBurning(GameTestHelper helper) {
        floor(helper);
        var dino = helper.spawnWithNoFreeWill(MonsterUpdate3.BANANOSAURUS.get(), new BlockPos(30, 2, 30));
        dino.setHealth(50);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(dino.getHealth() >= 54, "It heals about five health a second, has " + dino.getHealth());
            dino.setHealth(50);
            dino.igniteForSeconds(10);
        });
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(dino.scorched() && dino.getHealth() <= 50, "Fire stops its healing, has " + dino.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "m3_flighter_lifesteal")
    public static void flighterDrinksAFifth(GameTestHelper helper) {
        floor(helper);
        var flighter = helper.spawnWithNoFreeWill(MonsterUpdate3.FLIGHTER.get(), new BlockPos(20, 3, 20));
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(21, 2, 20));
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); cow.setHealth(200);
        flighter.setHealth(20);
        flighter.doHurtTarget(cow);
        float dealt = 200 - cow.getHealth();
        helper.assertTrue(dealt > 0 && Math.abs(flighter.getHealth() - (20 + dealt * FlighterEntity.LIFESTEAL)) < 0.01, "20% of " + dealt + " heals it, has " + flighter.getHealth());
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "m3_flighter_walk")
    public static void flighterWalksAndSlamsOnFoot(GameTestHelper helper) {
        floor(helper);
        var flighter = helper.spawn(MonsterUpdate3.FLIGHTER.get(), new BlockPos(20, 7, 20));
        flighter.land();
        helper.assertTrue(flighter.walking() && !flighter.isNoGravity(), "Landing, it folds its wings and falls to the ground");
        helper.succeedWhen(() -> {
            helper.assertTrue(flighter.onGround() && flighter.walking(), "It stands on the ground, at " + flighter.position());
            Vec3 spot = helper.absoluteVec(new Vec3(20.5, 2, 20.5));
            flighter.moveTo(spot.x, spot.y, spot.z, 0, 0); flighter.yBodyRot = 0;   // facing +z
            var golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(20, 2, 22));
            var kin = helper.spawnWithNoFreeWill(MonsterUpdate3.FLIGHTER.get(), new BlockPos(21, 2, 22));
            int hits = flighter.slam();
            float lost = golem.getMaxHealth() - golem.getHealth();
            helper.assertTrue(hits >= 1 && Math.abs(lost - 9 * FlighterEntity.SLAM_DAMAGE) < 0.01, "The wing slam hits what is in front for 3/4 of a bite: lost " + lost);
            helper.assertTrue(kin.getHealth() == kin.getMaxHealth(), "Never another Flighter");
            flighter.takeOff();
            helper.assertTrue(!flighter.walking() && flighter.isNoGravity(), "Taking off, it flies again");
            golem.discard(); kin.discard(); flighter.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "m3_flighter_roost")
    public static void tiredFlighterSleepsOnADarkCeiling(GameTestHelper helper) {
        floor(helper);
        // A closed stone room (dark inside) and a lone block of stone out in the open.
        for (int x = 10; x <= 16; x++) for (int y = 2; y <= 8; y++) for (int z = 10; z <= 16; z++)
            if (x == 10 || x == 16 || y == 8 || z == 10 || z == 16) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        helper.setBlock(new BlockPos(40, 8, 40), Blocks.STONE);
        BlockPos roof = helper.absolutePos(new BlockPos(13, 8, 13)), open = helper.absolutePos(new BlockPos(40, 8, 40));
        var flighter = helper.spawn(MonsterUpdate3.FLIGHTER.get(), new BlockPos(13, 4, 13));
        flighter.setStamina(0);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flighter.roosting(), "Worn out, it goes to sleep on the ceiling (at " + flighter.blockPosition()
                        + ", stamina " + flighter.stamina() + ", roof roostable " + flighter.roostable(roof) + ", sky light "
                        + helper.getLevel().getBrightness(net.minecraft.world.level.LightLayer.SKY, roof.below()) + ", sees sky " + helper.getLevel().canSeeSky(roof.below())
                        + ", found " + flighter.findCeiling() + ")"))
                .thenExecute(() -> {
                    helper.assertTrue(!flighter.roostable(open), "A ceiling out in the open is too bright to sleep under");
                    helper.assertTrue(flighter.roostable(roof), "The dark room's ceiling is a roost");
                    helper.assertTrue(Math.abs(flighter.getBoundingBox().maxY - roof.getY()) < 0.01, "It hangs right against the rock");
                    flighter.hurt(helper.getLevel().damageSources().generic(), 1);
                    helper.assertTrue(!flighter.roosting(), "Hurting it wakes it up");
                })
                .thenSucceed();
    }

    /** The nearest ceiling may be right by a wall, where its body does not quite fit: it still gets there. */
    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "m3_flighter_roost_wall")
    public static void tiredFlighterSleepsByAWall(GameTestHelper helper) {
        floor(helper);
        for (int x = 10; x <= 16; x++) for (int y = 2; y <= 8; y++) for (int z = 10; z <= 16; z++)
            if (x == 10 || x == 16 || y == 8 || z == 10 || z == 16) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        var flighter = helper.spawn(MonsterUpdate3.FLIGHTER.get(), new net.minecraft.world.phys.Vec3(11.7, 6.65, 11.7));
        flighter.setDeltaMovement(-0.4, 0.1, 0);   // it comes up against the wall, as when it wanders
        flighter.setStamina(0);
        helper.succeedWhen(() -> helper.assertTrue(flighter.roosting(), "Worn out, it goes to sleep by the wall (at " + helper.relativeVec(flighter.position()) + ")"));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "m3_banana_tree")
    public static void bananaSaplingGrowsATreeWithBunches(GameTestHelper helper) {
        floor(helper);
        @SuppressWarnings("removal") var player = helper.makeMockServerPlayerInLevel();
        BlockPos sapling = new BlockPos(20, 2, 20);
        helper.setBlock(sapling, MonsterUpdate3.BANANA_SAPLING.get());
        helper.assertTrue(BananaSaplingBlock.grow(helper.getLevel(), helper.absolutePos(sapling), helper.getLevel().random), "The sapling grows");
        helper.assertTrue(helper.getBlockState(sapling).is(MonsterUpdate3.BANANA_STEM.get()), "into a banana stem");
        int stem = 0;
        while (helper.getBlockState(sapling.above(stem)).is(MonsterUpdate3.BANANA_STEM.get())) stem++;
        helper.assertTrue(stem >= 6 && stem <= 9, "The stem is six to nine blocks tall, got " + stem);
        BlockPos bunch = null;
        for (BlockPos pos : BlockPos.betweenClosed(sapling.offset(-1, 0, -1), sapling.offset(1, 9, 1)))
            if (helper.getBlockState(pos).is(MonsterUpdate3.BANANA_BUNCH.get())) bunch = pos.immutable();
        helper.assertTrue(bunch != null, "with a bunch of bananas hanging under the leaves");
        helper.setBlock(bunch, MonsterUpdate3.BANANA_BUNCH.get().defaultBlockState().setValue(BananaBunchBlock.AGE, BananaBunchBlock.RIPE));
        var hit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(bunch)), Direction.DOWN, helper.absolutePos(bunch), false);
        helper.getBlockState(bunch).useWithoutItem(helper.getLevel(), player, hit);
        helper.assertTrue(helper.getBlockState(bunch).getValue(BananaBunchBlock.AGE) == 0, "Picking a ripe bunch starts a new one");
        int bananas = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(bunch)).inflate(2), i -> i.getItem().is(MonsterUpdate3.BANANA.get()))
                .stream().mapToInt(i -> i.getItem().getCount()).sum();
        helper.assertTrue(bananas >= 3 && bananas <= 5, "and gives three to five bananas, gave " + bananas);
        player.discard();
        BlockPos center = sapling;
        helper.runAfterDelay(5, () -> {   // every leaf of the crown is joined to the stem, so none of them withers
            int leaves = 0;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-5, 0, -5), center.offset(5, 11, 5))) {
                var state = helper.getBlockState(pos);
                if (!state.is(MonsterUpdate3.BANANA_LEAVES.get())) continue;
                leaves++;
                helper.assertTrue(state.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE) < net.minecraft.world.level.block.LeavesBlock.DECAY_DISTANCE,
                        "Leaf at " + pos + " is cut off from the stem");
            }
            helper.assertTrue(leaves >= 14, "A full crown of leaves, got " + leaves);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "m3_brewing")
    public static void wingFragmentsBrewLevitationAndSlowFalling(GameTestHelper helper) {
        var brewing = helper.getLevel().potionBrewing();
        ItemStack fragment = new ItemStack(MonsterUpdate3.WING_FRAGMENT.get());
        ItemStack awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD), thick = PotionContents.createItemStack(Items.POTION, Potions.THICK);
        helper.assertTrue(brewing.hasMix(awkward, fragment) && brewing.mix(fragment, awkward).get(net.minecraft.core.component.DataComponents.POTION_CONTENTS)
                .is(MonsterUpdate3.LEVITATION_POTION), "Awkward potion + wing fragment = levitation");
        helper.assertTrue(brewing.hasMix(thick, fragment) && brewing.mix(fragment, thick).get(net.minecraft.core.component.DataComponents.POTION_CONTENTS)
                .is(Potions.SLOW_FALLING), "Thick potion + wing fragment = slow falling");
        helper.succeed();
    }
}
