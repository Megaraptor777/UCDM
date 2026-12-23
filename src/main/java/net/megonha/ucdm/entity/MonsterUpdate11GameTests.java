package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Monster Update XI (Swamp): the five creatures' numbers, the Gigahorns' poison and fusion into a Megahorn, the
 * Turcrab's theft and water jet, the Terrachio's rubber arms and mud, the Tattletoads' trades, clothes and solidarity,
 * the Lushzard's climbing, and the huts.
 */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterUpdate11GameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000); pig.setHealth(5000);
        return pig;
    }
    private static boolean stats(LivingEntity mob, double health, double damage, double armor, double speed, double step) {
        return mob.getMaxHealth() == health && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage && mob.getAttributeValue(Attributes.ARMOR) == armor
                && Math.abs(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1e-6 && mob.getAttributeValue(Attributes.STEP_HEIGHT) == step;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster11_attributes")
    public static void attributesAndSwimming(GameTestHelper helper) {
        floor(helper);
        var gigahorn = helper.spawnWithNoFreeWill(MonsterUpdate11.GIGAHORN.get(), new BlockPos(8, 2, 8));
        var lushzard = helper.spawnWithNoFreeWill(MonsterUpdate11.LUSHZARD.get(), new BlockPos(16, 2, 8));
        var toad = helper.spawnWithNoFreeWill(MonsterUpdate11.TATTLETOAD.get(), new BlockPos(24, 2, 8));
        var golem = helper.spawnWithNoFreeWill(MonsterUpdate11.TERRACHIO.get(), new BlockPos(32, 2, 8));
        var crab = helper.spawnWithNoFreeWill(MonsterUpdate11.TURCRAB.get(), new BlockPos(40, 2, 8));
        helper.assertTrue(stats(gigahorn, 16, 6, 0, 0.4, 1), "Gigahorn: 16 health, 6 damage, 0.4 speed, steps of 1");
        helper.assertTrue(stats(lushzard, 12, 4, 0, 0.4, 1), "Lushzard: 12 health, 4 damage, 0.4 speed, steps of 1");
        helper.assertTrue(stats(toad, 40, 7, 0, 0.32, 1), "Tattletoad: 40 health, 7 base damage, 0.32 speed, steps of 1");
        helper.assertTrue(stats(golem, 80, 15.6, 0, 0.3, 1), "Terrachio: 80 health, 15.6 damage, 0.3 speed, steps of 1");
        helper.assertTrue(stats(crab, 40, 11, 24, 0.22, 1), "Turcrab: 40 health, 11 damage, 24 armour, 0.22 speed, steps of 1");
        // Swimming faster than walking: full speed in water, times the swim speed.
        for (LivingEntity swimmer : List.<LivingEntity>of(toad, golem, crab))
            helper.assertTrue(swimmer.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) == 1 && swimmer.getAttributeValue(NeoForgeMod.SWIM_SPEED) >= 2,
                    swimmer.getType().getDescriptionId() + " swims faster than it walks");
        helper.assertTrue(crab.getAttributeValue(NeoForgeMod.SWIM_SPEED) > toad.getAttributeValue(NeoForgeMod.SWIM_SPEED), "The Turcrab swims much faster still");
        helper.assertTrue(toad.getAttributeValue(Attributes.JUMP_STRENGTH) > 0.7, "The Tattletoad jumps high");
        helper.assertTrue(lushzard.getNavigation() instanceof WallClimberNavigation, "The Lushzard climbs walls");
        helper.assertTrue(lushzard.isFood(new ItemStack(Items.GLOW_BERRIES)) && crab.isFood(new ItemStack(Items.KELP)), "Glow berries and kelp make them breed");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "monster11_attributes")
    public static void sizesAgainstThePlayer(GameTestHelper helper) {
        double player = MonsterUpdate11.PLAYER_HEIGHT;
        helper.assertTrue(Math.abs(MonsterUpdate11.TURCRAB_LENGTH * MonsterUpdate11.TURCRAB_SCALE / 16 - 1.25 * player) < 1e-4, "The Turcrab is 1.25 times as long as the player is tall");
        helper.assertTrue(Math.abs(MonsterUpdate11.TATTLETOAD_HEIGHT * MonsterUpdate11.TATTLETOAD_SCALE / 16 - (player + 0.6)) < 1e-4, "The Tattletoad stands 0.6 blocks taller than the player");
        helper.assertTrue(Math.abs(MonsterUpdate11.TERRACHIO_HEIGHT * MonsterUpdate11.TERRACHIO_SCALE / 16 - 3) < 1e-4, "The Terrachio stands 3 blocks tall");
        helper.assertTrue(MonsterUpdate11.TERRACHIO.get().getHeight() == 3F, "Its hitbox fits its height");
        helper.assertTrue(MonsterUpdate11.TATTLETOAD.get().getHeight() == 2.4F, "The Tattletoad's hitbox fits its height");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster11_gigahorn")
    public static void gigahornJabPoisonsAndHornBrewsPoison(GameTestHelper helper) {
        floor(helper);
        var gigahorn = helper.spawnWithNoFreeWill(MonsterUpdate11.GIGAHORN.get(), new BlockPos(10, 2, 10));
        var victim = pig(helper, new BlockPos(11, 2, 10));
        helper.assertTrue(gigahorn.doHurtTarget(victim), "The jab lands");
        helper.assertTrue(victim.hasEffect(MobEffects.POISON), "The horn's jab poisons");
        PotionBrewing brewing = helper.getLevel().potionBrewing();
        ItemStack awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD);
        ItemStack brewed = brewing.mix(new ItemStack(MonsterUpdate11.GIGAHORN_HORN.get()), awkward);
        helper.assertTrue(brewed.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).is(Potions.POISON), "Its horn brews poison");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monster11_fusion")
    public static void gigahornsFuseIntoAMegahornAndSplitBack(GameTestHelper helper) {
        floor(helper);
        var few = List.of(helper.spawnWithNoFreeWill(MonsterUpdate11.GIGAHORN.get(), new BlockPos(50, 2, 50)), helper.spawnWithNoFreeWill(MonsterUpdate11.GIGAHORN.get(), new BlockPos(51, 2, 50)),
                helper.spawnWithNoFreeWill(MonsterUpdate11.GIGAHORN.get(), new BlockPos(52, 2, 50)));
        helper.assertTrue(!few.get(0).tryToFuse(), "Three Gigahorns are too few to fuse");
        java.util.List<GigahornEntity> swarm = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) swarm.add(helper.spawnWithNoFreeWill(MonsterUpdate11.GIGAHORN.get(), new BlockPos(8 + i, 2, 10)));
        helper.assertTrue(swarm.get(0).tryToFuse() && swarm.stream().allMatch(GigahornEntity::isFusing), "Five threatened Gigahorns gather to fuse");
        MegahornEntity megahorn = swarm.get(0).fuse(helper.getLevel(), swarm);
        helper.assertTrue(megahorn != null && megahorn.isFused() && megahorn.fusedCount() == 5 && megahorn.fusionTicks() == GigahornEntity.FUSION_TICKS,
                "They become a Megahorn for half a minute");
        helper.assertTrue(swarm.stream().allMatch(GigahornEntity::isRemoved), "The Gigahorns are gone into it");
        helper.assertTrue(megahorn.getMaxHealth() == 240 && megahorn.getAttributeValue(Attributes.ATTACK_DAMAGE) == 50, "A full Megahorn");
        megahorn.setNoAi(true);
        megahorn.setHealth(120);   // half hurt
        megahorn.fuseFrom(5, 3);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(megahorn.isRemoved(), "Its time up, the Megahorn splits apart");
            var back = helper.getLevel().getEntitiesOfClass(GigahornEntity.class, new AABB(megahorn.blockPosition()).inflate(4));
            helper.assertTrue(back.size() == 5, "Into its five Gigahorns, got " + back.size());
            helper.assertTrue(back.stream().allMatch(g -> Math.abs(g.getHealth() - 8) < 0.01 && g.fuseCooldown() > 0), "As hurt as the Megahorn was, and not fusing again for a while");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "monster11_turcrab")
    public static void turcrabStealsHitsHarderAndDropsTheLoot(GameTestHelper helper) {
        floor(helper);
        var crab = helper.spawnWithNoFreeWill(MonsterUpdate11.TURCRAB.get(), new BlockPos(10, 2, 10));
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        helper.assertTrue(crab.steal(player), "It snatches the sword");
        helper.assertTrue(player.getMainHandItem().isEmpty() && crab.stolen().is(Items.DIAMOND_SWORD), "The sword is in its claw");
        helper.assertTrue(!crab.steal(player), "Its claws are full");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(crab.getAttributeValue(Attributes.ATTACK_DAMAGE) > 11, "A stolen weapon makes it hit harder, got " + crab.getAttributeValue(Attributes.ATTACK_DAMAGE));
            crab.hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
            helper.runAfterDelay(2, () -> {
                var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, crab.getBoundingBox().inflate(3), item -> item.getItem().is(Items.DIAMOND_SWORD));
                helper.assertTrue(drops.size() == 1, "It drops the stolen sword when it dies");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster11_turcrab")
    public static void turcrabJetGoesThroughInvulnerability(GameTestHelper helper) {
        floor(helper);
        var crab = helper.spawnWithNoFreeWill(MonsterUpdate11.TURCRAB.get(), new BlockPos(10, 2, 10));
        var victim = pig(helper, new BlockPos(16, 2, 10));
        crab.setYRot(-90); crab.yBodyRot = -90;
        for (int i = 0; i < 3; i++) {
            victim.invulnerableTime = 20;
            helper.assertTrue(crab.spray(victim, 1 + i % 2), "Pulse " + i + " of the jet hits through the invulnerability");
        }
        helper.assertTrue(Math.abs(victim.getHealth() - 4997) < 0.01, "1 damage a pulse, got " + victim.getHealth());
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "monster11_terrachio")
    public static void terrachioHaulsInAndPeltsWithMud(GameTestHelper helper) {
        floor(helper);
        var grabber = helper.spawnWithNoFreeWill(MonsterUpdate11.TERRACHIO.get(), new BlockPos(10, 2, 40));
        grabber.setYRot(-90); grabber.yBodyRot = -90;   // facing the pig, 7 blocks east
        var near = pig(helper, new BlockPos(17, 2, 40));
        helper.assertTrue(!grabber.grab(pig(helper, new BlockPos(10, 2, 54))), "The rubber arms do not reach 14 blocks away");
        grabber.setTarget(near);
        grabber.startGrab(near);
        helper.runAfterDelay(14, () -> helper.assertTrue(near.getHealth() == 5000 && near.distanceTo(grabber) > 6, "The hands have not got there yet"));
        helper.runAfterDelay(36, () -> {
            helper.assertTrue(near.getHealth() < 5000, "They grab it");
            helper.assertTrue(near.distanceTo(grabber) < 3.2, "And haul it to the golem's feet, now at " + near.distanceTo(grabber));
        });
        var golem = helper.spawnWithNoFreeWill(MonsterUpdate11.TERRACHIO.get(), new BlockPos(10, 2, 10));
        var target = pig(helper, new BlockPos(10, 2, 18));
        MudBallEntity small = golem.hurl(target, false);
        helper.assertTrue(small.damage() == 7.8F && !small.isBig(), "Small mud balls hit for 7.8");
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 40 && target.getHealth() <= 5000 - 7.8F, "The mud ball lands, got " + target.getHealth());
            helper.assertTrue(new MudBallEntity(helper.getLevel(), golem, true).damage() == 14.3F, "Big ones hit for 14.3");
        });
    }

    /** The fist falls half a second in, on whoever is still before it. */
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monster11_terrachio_punch")
    public static void terrachioPunchLandsWithItsFist(GameTestHelper helper) {
        floor(helper);
        var golem = helper.spawnWithNoFreeWill(MonsterUpdate11.TERRACHIO.get(), new BlockPos(20, 2, 20));
        golem.setYRot(0); golem.yBodyRot = 0;
        var close = pig(helper, new BlockPos(20, 2, 23));
        golem.setTarget(close);
        golem.startPunch();
        helper.runAfterDelay(7, () -> helper.assertTrue(close.getHealth() == 5000, "The fist is still in the air"));
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(Math.abs(5000 - close.getHealth() - 15.6) < 0.01, "It hits for 15.6, got " + (5000 - close.getHealth()));
            close.moveTo(close.getX(), close.getY(), close.getZ() + 5);
        });
        helper.runAfterDelay(25, golem::startPunch);
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(Math.abs(5000 - close.getHealth() - 15.6) < 0.01, "Out of its reach, the next one misses");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "monster11_tattletoad")
    public static void tattletoadsTradeForFishAndStandTogether(GameTestHelper helper) {
        floor(helper);
        var merchant = helper.spawnWithNoFreeWill(MonsterUpdate11.TATTLETOAD.get(), new BlockPos(30, 2, 30));
        merchant.setOutfit(TattletoadEntity.MERCHANT);
        var offers = merchant.getOffers();
        helper.assertTrue(offers.size() == 6, "Four common wares and two of a merchant's, got " + offers.size());
        for (var offer : offers) {
            ItemStack cost = offer.getBaseCostA();
            helper.assertTrue(cost.is(Items.COD) || cost.is(Items.SALMON) || cost.is(Items.TROPICAL_FISH), "Paid in fish, not " + cost);
            ItemStack ware = offer.getResult();
            helper.assertTrue(ware.is(Items.STONE_SWORD) || ware.is(Items.IRON_SWORD) || ware.is(Items.DIAMOND_SWORD) || ware.is(Items.STONE_AXE) || ware.is(Items.IRON_AXE)
                    || ware.is(Items.DIAMOND_AXE) || ware.is(Items.BOW) || ware.is(Items.ARROW), "Sells weapons, not " + ware);
        }
        CompoundTag saved = new CompoundTag();
        merchant.addAdditionalSaveData(saved);
        var copy = MonsterUpdate11.TATTLETOAD.get().create(helper.getLevel());
        copy.readAdditionalSaveData(saved);
        helper.assertTrue(copy.outfit() == TattletoadEntity.MERCHANT && copy.getOffers().size() == 6, "Its outfit and wares are saved");
        // Hurt one, and they all go for the attacker.
        var toads = List.of(helper.spawn(MonsterUpdate11.TATTLETOAD.get(), new BlockPos(8, 2, 8)), helper.spawn(MonsterUpdate11.TATTLETOAD.get(), new BlockPos(10, 2, 8)),
                helper.spawn(MonsterUpdate11.TATTLETOAD.get(), new BlockPos(12, 2, 8)));
        var bully = pig(helper, new BlockPos(10, 2, 14));
        toads.get(0).hurt(helper.getLevel().damageSources().mobAttack(bully), 1);
        helper.succeedWhen(() -> helper.assertTrue(toads.stream().allMatch(toad -> toad.getTarget() == bully), "Every Tattletoad takes on the same foe"));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster11_tattletoad")
    public static void tattletoadHutOnStilts(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.MUD);
        BlockPos floor = new BlockPos(20, 5, 20);
        TattletoadHutFeature.build(helper.getLevel(), helper.absolutePos(floor), Direction.NORTH);
        helper.assertBlockPresent(Blocks.MANGROVE_PLANKS, floor);
        helper.assertBlockPresent(Blocks.MANGROVE_LOG, floor.offset(4, -1, 4));
        helper.assertBlockPresent(Blocks.MANGROVE_LOG, floor.offset(-4, -3, -4));   // the stilts reach the mud
        for (int y = 1; y <= 3; y++) helper.assertBlockPresent(Blocks.AIR, floor.north(4).above(y));   // a doorway three high: the toads are 2.4 tall
        helper.assertBlockPresent(Blocks.MANGROVE_PLANKS, floor.north(4).above(4));
        helper.assertBlockPresent(Blocks.LANTERN, floor.above(4));
        helper.assertBlockPresent(Blocks.BARREL, floor.offset(-3, 1, 3));
        helper.assertBlockState(floor.offset(3, 1, 3), state -> state.is(Blocks.WATER_CAULDRON) && state.getValue(LayeredCauldronBlock.LEVEL) == 3, () -> "A cauldron of water");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster11_village")
    public static void tattletoadVillageOfHutsAroundAPlatform(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.MUD);
        BlockPos center = new BlockPos(32, 5, 32);
        var huts = TattletoadHutFeature.village(helper.getLevel(), helper.absolutePos(center), helper.getLevel().getRandom(), false);
        helper.assertTrue(huts.size() == 3 || huts.size() == 4, "Three or four huts, got " + huts.size());
        helper.assertBlockPresent(Blocks.MANGROVE_PLANKS, center);
        helper.assertBlockPresent(Blocks.LANTERN, center.offset(2, 2, 2));
        helper.assertBlockPresent(Blocks.LADDER, center.offset(2, 0, 3));
        helper.assertBlockPresent(Blocks.LADDER, center.offset(2, -3, 3));   // down to the mud
        for (BlockPos hut : huts) {
            BlockPos local = hut.subtract(helper.absolutePos(BlockPos.ZERO));   // (relativePos turns positions half round)
            Direction toward = Direction.getNearest(center.getX() - local.getX(), 0, center.getZ() - local.getZ());
            for (int y = 1; y <= 3; y++) helper.assertBlockPresent(Blocks.AIR, local.relative(toward, 4).above(y));   // its doorway faces the platform
            for (int d = 3; d <= 5; d++) {   // and a boardwalk joins them
                BlockPos walk = center.relative(toward.getOpposite(), d);
                helper.assertTrue(helper.getBlockState(walk).is(Blocks.MANGROVE_PLANKS), "A boardwalk at " + walk + " for the hut at " + local);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monster11_tattletoad_peace")
    public static void tattletoadsShrugOffEachOthersArrowsAndPickUpBetterWeapons(GameTestHelper helper) {
        floor(helper);
        var archer = helper.spawnWithNoFreeWill(MonsterUpdate11.TATTLETOAD.get(), new BlockPos(10, 2, 10));
        archer.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        var friend = helper.spawn(MonsterUpdate11.TATTLETOAD.get(), new BlockPos(14, 2, 10));
        var arrow = net.minecraft.world.entity.projectile.ProjectileUtil.getMobArrow(archer, new ItemStack(Items.ARROW), 1, new ItemStack(Items.BOW));
        float health = friend.getHealth();
        helper.assertTrue(!friend.hurt(helper.getLevel().damageSources().arrow(arrow, archer), 6), "Another Tattletoad's arrow does it no harm");
        helper.assertTrue(friend.getHealth() == health && friend.getLastHurtByMob() == null && !friend.canAttack(archer), "And it does not turn on the archer");
        // Weapons: a better blade for a blade, a better bow for a bow, never a worse one.
        friend.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
        helper.assertTrue(friend.wantsToPickUp(new ItemStack(Items.IRON_AXE)) && friend.wantsToPickUp(new ItemStack(Items.DIAMOND_SWORD)), "An iron axe or a diamond sword beats a stone sword");
        helper.assertTrue(!friend.wantsToPickUp(new ItemStack(Items.WOODEN_SWORD)) && !friend.wantsToPickUp(new ItemStack(Items.BOW)) && !friend.wantsToPickUp(new ItemStack(Items.COD)),
                "But not a wooden sword, a bow or a fish");
        ItemStack powered = new ItemStack(Items.BOW);
        powered.enchant(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.POWER), 2);
        helper.assertTrue(archer.wantsToPickUp(powered) && !archer.wantsToPickUp(new ItemStack(Items.BOW)), "An archer swaps for an enchanted bow, not a plain one");
        var loot = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), friend.getX(), friend.getY(), friend.getZ(), new ItemStack(Items.IRON_SWORD));
        helper.getLevel().addFreshEntity(loot);
        helper.succeedWhen(() -> helper.assertTrue(friend.getMainHandItem().is(Items.IRON_SWORD), "It picks the iron sword up off the ground, holding " + friend.getMainHandItem()));
    }

    /** The landing plays out even with its prey at hand, and ordinary jumps are animated too. */
    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "monster11_terrachio_jump")
    public static void terrachioJumpsAndLandingsPlayOut(GameTestHelper helper) {
        floor(helper);
        var golem = helper.spawn(MonsterUpdate11.TERRACHIO.get(), new BlockPos(20, 2, 20));   // with its wits about it
        golem.setTarget(pig(helper, new BlockPos(20, 2, 25)));
        golem.leap();
        var hopper = helper.spawnWithNoFreeWill(MonsterUpdate11.TERRACHIO.get(), new BlockPos(45, 2, 45));
        int[] landing = {0, 0, 0};
        helper.onEachTick(() -> {
            if (golem.action() == TerrachioEntity.LAND) landing[0]++;
            if (hopper.action() == TerrachioEntity.HOP) landing[1]++;
            if (hopper.action() == TerrachioEntity.TOUCHDOWN) landing[2]++;
        });
        helper.runAfterDelay(5, hopper::jumpFromGround);
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(landing[0] >= TerrachioEntity.LAND_TICKS - 2, "Nothing cuts the landing short, it lasted " + landing[0]);
            helper.assertTrue(landing[1] >= 4 && landing[2] >= TerrachioEntity.TOUCHDOWN_TICKS - 2, "An ordinary jump is animated up and down, got " + landing[1] + " and " + landing[2]);
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster11_terrachio_slam")
    public static void terrachioLandingSlamsAllButTerrachios(GameTestHelper helper) {
        floor(helper);
        var golem = helper.spawnWithNoFreeWill(MonsterUpdate11.TERRACHIO.get(), new BlockPos(20, 2, 20));
        var close = pig(helper, new BlockPos(22, 2, 20));
        var away = pig(helper, new BlockPos(30, 2, 20));
        var brother = helper.spawnWithNoFreeWill(MonsterUpdate11.TERRACHIO.get(), new BlockPos(20, 2, 22));
        golem.slam();
        helper.assertTrue(close.getHealth() < 5000 && close.getHealth() >= 5000 - TerrachioEntity.SLAM_DAMAGE, "The slam hurts what is near, got " + close.getHealth());
        helper.assertTrue(away.getHealth() == 5000, "But not 10 blocks away");
        helper.assertTrue(brother.getHealth() == brother.getMaxHealth(), "And never another Terrachio");
        helper.succeed();
    }
}
