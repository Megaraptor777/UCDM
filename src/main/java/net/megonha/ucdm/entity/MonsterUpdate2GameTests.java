package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterUpdate2GameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static void stats(GameTestHelper helper, Mob mob, double health, double damage, double speed) {
        String name = mob.getType().toShortString();
        helper.assertTrue(mob.getMaxHealth() == health, name + " health " + mob.getMaxHealth());
        if (damage > 0) helper.assertTrue(mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage, name + " damage " + mob.getAttributeValue(Attributes.ATTACK_DAMAGE));
        helper.assertTrue(Math.abs(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1e-6, name + " speed " + mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
        if (damage > 0) helper.assertTrue(mob.getAttributeValue(Attributes.STEP_HEIGHT) == 1, name + " climbs one-block steps");
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mu2_stats")
    public static void statsAndImmunities(GameTestHelper helper) {
        floor(helper);
        BogarasEntity bogaras = helper.spawnWithNoFreeWill(UCDM.BOGARAS.get(), new BlockPos(10, 2, 10));
        KokoSekoEntity koko = helper.spawnWithNoFreeWill(UCDM.KOKO_SEKO.get(), new BlockPos(20, 2, 10));
        JumpyLurkerEntity jumpy = helper.spawnWithNoFreeWill(UCDM.JUMPY_LURKER.get(), new BlockPos(30, 2, 10));
        PancakeEntity pancake = helper.spawnWithNoFreeWill(UCDM.PANCAKE_MONSTER.get(), new BlockPos(40, 2, 10));
        SukitoEntity sukito = helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(50, 2, 10));
        stats(helper, bogaras, 120, 16, 0.35); stats(helper, koko, 4, 0, 0.25); stats(helper, jumpy, 40, 7, 0.47);
        stats(helper, pancake, 50, 9, 0.3); stats(helper, sukito, 40, 7, 0.35);
        helper.assertTrue(bogaras.getBbWidth() > 2 && bogaras.getBbHeight() > 3 && pancake.getBbHeight() > 4, "Bogaras and Pancake are twice the model's size");

        helper.assertTrue(bogaras.canBreatheUnderwater(), "Bogaras breathes under water");
        bogaras.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
        bogaras.addEffect(new MobEffectInstance(UCDM.PARALYSIS, 100));
        Paralysis.apply(bogaras, 40);
        helper.assertTrue(!bogaras.hasEffect(MobEffects.POISON) && !bogaras.hasEffect(UCDM.PARALYSIS) && !Paralysis.paralyzed(bogaras), "Bogaras is immune to poison and paralysis");
        jumpy.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
        helper.assertTrue(!jumpy.hasEffect(MobEffects.POISON), "The Jumpy Lurker is immune to poison");
        var fall = helper.getLevel().damageSources().fall();
        helper.assertTrue(!jumpy.causeFallDamage(30, 1, fall) && !pancake.causeFallDamage(30, 1, fall), "Jumpy Lurker and Pancake take no fall damage");
        helper.assertTrue(!sukito.canFreeze(), "The Sukito never freezes");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mu2_sea")
    public static void bogarasHuntsSeaCreatures(GameTestHelper helper) {
        floor(helper);
        var squid = helper.spawnWithNoFreeWill(EntityType.SQUID, new BlockPos(10, 2, 10));
        var cod = helper.spawnWithNoFreeWill(EntityType.COD, new BlockPos(12, 2, 10));
        var turtle = helper.spawnWithNoFreeWill(EntityType.TURTLE, new BlockPos(14, 2, 10));
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(16, 2, 10));
        helper.assertTrue(BogarasEntity.seaPrey(squid) && BogarasEntity.seaPrey(cod) && BogarasEntity.seaPrey(turtle), "Squids, fish and turtles are its prey");
        helper.assertTrue(!BogarasEntity.seaPrey(zombie), "Monsters are not");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "mu2_bogaras")
    public static void bogarasShocksWhatItTouches(GameTestHelper helper) {
        floor(helper);
        BogarasEntity bogaras = helper.spawnWithNoFreeWill(UCDM.BOGARAS.get(), new BlockPos(20, 2, 20));
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(21, 2, 20));
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); pig.setHealth(200);
        bogaras.setTarget(pig);
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(bogaras.charges() == BogarasEntity.MAX_CHARGES - 1, "Touching its prey spends one charge, left " + bogaras.charges());
            helper.assertTrue(Paralysis.paralyzed(pig) && pig.hasEffect(MobEffects.POISON) && pig.getHealth() < 200, "The shock paralyses, poisons and hurts");
            helper.succeed();
        });
    }

    /** A lake eight blocks deep along x, ending in a bank {@code rise} blocks above the water's level. */
    private static void lake(GameTestHelper helper, int rise) {
        floor(helper);
        for (int x = 1; x < 63; x++) for (int z = 13; z <= 27; z++) for (int y = 2; y <= 11; y++) {
            boolean wall = x == 1 || z == 13 || z == 27;
            helper.setBlock(new BlockPos(x, y, z), wall || x >= 52 && y < 10 + rise ? Blocks.STONE : y >= 10 ? Blocks.AIR : Blocks.WATER);
        }
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "mu2_bogaras_swim")
    public static void bogarasSwimsFastUnderTheSurface(GameTestHelper helper) {
        lake(helper, 0);
        // No free will: only the move control steers it, as when it chases its prey.
        BogarasEntity bogaras = helper.spawnWithNoFreeWill(UCDM.BOGARAS.get(), new BlockPos(6, 5, 20));
        double startX = bogaras.getX(), surface = helper.absolutePos(new BlockPos(0, 10, 0)).getY();
        double[] highest = {0};
        helper.onEachTick(() -> {
            var goal = helper.absolutePos(new BlockPos(48, 5, 20));
            if (bogaras.getNavigation().isDone()) bogaras.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 1.2);
            bogaras.getNavigation().tick(); bogaras.getMoveControl().tick();
            highest[0] = Math.max(highest[0], bogaras.getBoundingBox().maxY - surface);
        });
        helper.runAfterDelay(40, () -> {
            double swum = bogaras.getX() - startX;
            helper.assertTrue(swum > 14, "Bogaras swims very fast, swam " + swum + " blocks in 2 seconds");
            helper.assertTrue(highest[0] < 0.7, "Bogaras never rises out of the water while swimming, its back got " + highest[0] + " above the surface");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "mu2_bogaras_bank")
    public static void bogarasClimbsOutOntoTheBank(GameTestHelper helper) {
        lake(helper, 0);
        BogarasEntity bogaras = helper.spawnWithNoFreeWill(UCDM.BOGARAS.get(), new BlockPos(44, 4, 20));
        var goal = helper.absolutePos(new BlockPos(58, 10, 20));
        helper.onEachTick(() -> {
            if (bogaras.getNavigation().isDone()) bogaras.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 1.2);
            bogaras.getNavigation().tick(); bogaras.getMoveControl().tick(); bogaras.getJumpControl().tick();
        });
        helper.succeedWhen(() -> helper.assertTrue(bogaras.onGround() && !bogaras.isInWater() && bogaras.getY() >= goal.getY() - 0.01,
                "Bogaras must climb out of the water onto the bank, at " + helper.relativeVec(bogaras.position())));
    }
    /** Its prey waits on a bank one block above the water, which the pathfinder alone cannot get it up. */
    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "mu2_bogaras_high_bank")
    public static void bogarasClimbsOutAfterItsPrey(GameTestHelper helper) {
        lake(helper, 1);
        BogarasEntity bogaras = helper.spawn(UCDM.BOGARAS.get(), new BlockPos(44, 4, 20));
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(57, 11, 20));
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); pig.setHealth(1000);
        helper.onEachTick(() -> bogaras.setTarget(pig));
        helper.succeedWhen(() -> helper.assertTrue(bogaras.onGround() && !bogaras.isInWater() && bogaras.getY() >= pig.getY() - 0.01,
                "Bogaras must climb out of the water after its prey, at " + helper.relativeVec(bogaras.position())));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "mu2_bogaras_player")
    public static void bogarasShocksPlayers(GameTestHelper helper) {
        floor(helper);
        for (int x = 18; x <= 24; x++) for (int z = 18; z <= 24; z++) for (int y = 2; y <= 6; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        BogarasEntity bogaras = helper.spawnWithNoFreeWill(UCDM.BOGARAS.get(), new BlockPos(20, 2, 20));
        var player = ElectroniteGameTests.player(helper, new BlockPos(21, 2, 20));
        bogaras.setTarget(player);
        helper.runAfterDelay(5, () -> {
            bogaras.shock(player); bogaras.shock(player);
            helper.assertTrue(bogaras.charges() < BogarasEntity.MAX_CHARGES && Paralysis.paralyzed(player) && player.hasEffect(MobEffects.POISON),
                    "Bogaras shocks a player without crashing, charges " + bogaras.charges());
            player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mu2_skills")
    public static void leapsMealsAndIce(GameTestHelper helper) {
        floor(helper);
        JumpyLurkerEntity jumpy = helper.spawnWithNoFreeWill(UCDM.JUMPY_LURKER.get(), new BlockPos(10, 2, 10));
        Pig far = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(10, 2, 22));
        jumpy.leapAt(far);
        helper.assertTrue(jumpy.getDeltaMovement().y > 0.5 && jumpy.getDeltaMovement().z > 0.6, "The Jumpy Lurker leaps high and far, got " + jumpy.getDeltaMovement());

        PancakeEntity pancake = helper.spawnWithNoFreeWill(UCDM.PANCAKE_MONSTER.get(), new BlockPos(30, 2, 30));
        Pig meal = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(33, 2, 30));
        pancake.setHealth(20);
        helper.assertTrue(pancake.hungry(), "A hurt Pancake is hungry");
        pancake.eat(meal);
        helper.assertTrue(meal.isRemoved() && pancake.getHealth() == 40 && !pancake.hungry(), "It swallows the pig whole and heals twice its health, got " + pancake.getHealth());

        SukitoEntity sukito = helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(50, 2, 50));
        Pig target = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(50, 2, 58));
        sukito.throwIce(target);
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(IceCubeEntity.class, sukito.getBoundingBox().inflate(3)).isEmpty(), "The Sukito throws an ice cube");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mu2_pack")
    public static void hostileCreaturesAttackInPacks(GameTestHelper helper) {
        floor(helper);
        SukitoEntity first = helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(20, 2, 20));
        SukitoEntity second = helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(26, 2, 20));
        SukitoEntity third = helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(20, 2, 30));
        SukitoEntity faraway = helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(60, 2, 60));
        KokoSekoEntity koko = helper.spawnWithNoFreeWill(UCDM.KOKO_SEKO.get(), new BlockPos(24, 2, 24));
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(18, 2, 18));
        first.hurt(helper.getLevel().damageSources().mobAttack(zombie), 1);
        helper.assertTrue(second.getTarget() == zombie && third.getTarget() == zombie, "The whole pack turns on whoever provoked one of them");
        helper.assertTrue(faraway.getTarget() != zombie, "Only the pack within 24 blocks answers");
        helper.assertTrue(!MonsterUpdate.hunter(koko), "Peaceful creatures do not form packs");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mu2_items")
    @SuppressWarnings("removal")
    public static void fertilizerFoodsAxeAndPotions(GameTestHelper helper) {
        floor(helper);
        for (int x = 9; x <= 11; x++) for (int z = 9; z <= 11; z++) {
            helper.setBlock(new BlockPos(x, 1, z), Blocks.FARMLAND);
            helper.setBlock(new BlockPos(x, 2, z), Blocks.WHEAT.defaultBlockState());
        }
        BlockPos center = helper.absolutePos(new BlockPos(10, 2, 10));
        var result = UCDM.FERTILIZER.get().useOn(new UseOnContext(helper.getLevel(), null, InteractionHand.MAIN_HAND, new ItemStack(UCDM.FERTILIZER.get()),
                new BlockHitResult(Vec3.atCenterOf(center), Direction.UP, center, false)));
        helper.assertTrue(result.consumesAction(), "The fertilizer works on wheat");
        for (int x = 9; x <= 11; x++) for (int z = 9; z <= 11; z++) {
            var state = helper.getBlockState(new BlockPos(x, 2, z));
            helper.assertTrue(((CropBlock) Blocks.WHEAT).isMaxAge(state), "Every crop of the 3x3 area is ripe");
        }

        ItemStack axe = new ItemStack(UCDM.PANCAKE_AXE.get());
        var modifiers = axe.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers();
        double damage = modifiers.stream().filter(m -> m.attribute().is(Attributes.ATTACK_DAMAGE)).mapToDouble(m -> m.modifier().amount()).sum() + 1;
        double speed = modifiers.stream().filter(m -> m.attribute().is(Attributes.ATTACK_SPEED)).mapToDouble(m -> m.modifier().amount()).sum() + 4;
        helper.assertTrue(damage == 11 && Math.abs(speed - 0.9) < 1e-6 && axe.getMaxDamage() == 120, "Pancake axe: 11 damage, 0.9 speed, 120 uses, got " + damage + "/" + speed);

        var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack juice = new ItemStack(UCDM.ORANGE_JUICE.get());
        helper.assertTrue(juice.getUseAnimation() == UseAnim.DRINK, "Orange juice is drunk");
        ItemStack left = juice.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(left.is(Items.GLASS_BOTTLE), "Drinking it leaves the bottle, got " + left);
        helper.assertTrue(new ItemStack(UCDM.PANCAKE.get()).has(DataComponents.FOOD), "Pancakes are food");
        player.discard();

        var brewing = helper.getLevel().potionBrewing();
        ItemStack paralysis = brewing.mix(new ItemStack(UCDM.BOGARAS_SCALE.get()), PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
        helper.assertTrue(paralysis.get(DataComponents.POTION_CONTENTS).is(UCDM.PARALYSIS_POTION), "Electric fins brew paralysis");
        ItemStack poison = brewing.mix(new ItemStack(UCDM.BOGARAS_SCALE.get()), PotionContents.createItemStack(Items.POTION, Potions.THICK));
        helper.assertTrue(poison.get(DataComponents.POTION_CONTENTS).is(Potions.POISON), "Electric fins brew poison from thick potions");
        ItemStack toxic = brewing.mix(new ItemStack(Items.SPIDER_EYE), paralysis);
        helper.assertTrue(toxic.get(DataComponents.POTION_CONTENTS).is(UCDM.TOXIC_PARALYSIS_POTION), "Spider eyes make paralysis toxic");
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(30, 2, 30));
        pig.addEffect(new MobEffectInstance(UCDM.PARALYSIS, 60));
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(Paralysis.paralyzed(pig), "The paralysis effect holds its victim");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mu2_guide")
    @SuppressWarnings("removal")
    public static void everyCreatureIsInTheGuideWithItsAdvancement(GameTestHelper helper) {
        floor(helper);
        helper.assertTrue(FieldGuideDiscovery.SPECIES.size() == 43, "Forty-three creatures in the guide");
        var player = helper.makeMockServerPlayerInLevel();
        var advancements = helper.getLevel().getServer().getAdvancements();
        for (var species : FieldGuideDiscovery.SPECIES) {
            var advancement = advancements.get(FieldGuideDiscovery.advancement(species.id()));
            helper.assertTrue(advancement != null, "Advancement for " + species.id());
        }
        FieldGuideDiscovery.discover(player, "bogaras");
        var bogaras = advancements.get(FieldGuideDiscovery.advancement("bogaras"));
        helper.assertTrue(player.getAdvancements().getOrStartProgress(bogaras).isDone(), "Meeting a Bogaras grants its advancement");
        var sukito = advancements.get(FieldGuideDiscovery.advancement("sukito"));
        helper.assertTrue(!player.getAdvancements().getOrStartProgress(sukito).isDone(), "Creatures not met stay locked");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "bogaras_territory")
    public static void bogarasDoNotCrowdARiver(GameTestHelper helper) {
        BlockPos here = helper.absolutePos(new BlockPos(20, 2, 20)); var level = helper.getLevel();
        level.getEntitiesOfClass(BogarasEntity.class, new net.minecraft.world.phys.AABB(here).inflate(BogarasEntity.TERRITORY)).forEach(net.minecraft.world.entity.Entity::discard);
        helper.assertTrue(!BogarasEntity.crowded(level, here), "An empty river has room");
        BogarasEntity one = helper.spawnWithNoFreeWill(UCDM.BOGARAS.get(), new BlockPos(6, 2, 6));
        helper.assertTrue(!BogarasEntity.crowded(level, here), "One neighbour still leaves room");
        BogarasEntity two = helper.spawnWithNoFreeWill(UCDM.BOGARAS.get(), new BlockPos(40, 2, 40));
        helper.assertTrue(BogarasEntity.crowded(level, here), "Two within 64 blocks are enough");
        helper.assertTrue(BogarasEntity.canSpawn(UCDM.BOGARAS.get(), level, net.minecraft.world.entity.MobSpawnType.SPAWNER, here, level.random), "Spawners do not mind");
        one.discard(); helper.assertTrue(!BogarasEntity.crowded(level, here), "And there is room again once one is gone"); two.discard(); helper.succeed();
    }
}
