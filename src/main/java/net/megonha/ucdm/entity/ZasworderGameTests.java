package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.RustedSwordItem;
import net.megonha.ucdm.ritual.RustRitual;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ZasworderGameTests {
    private static ZasworderEntity boss(GameTestHelper helper, BlockPos pos) {
        ZasworderEntity boss = helper.spawn(UCDM.ZASWORDER.get(), pos);
        boss.setNoAi(true); boss.setNoGravity(true);
        return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawn(EntityType.PIG, pos);
        pig.setNoAi(true); pig.setNoGravity(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); pig.setHealth(1000);
        return pig;
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void attributesImmunitiesAndMetalContact(GameTestHelper helper) {
        ZasworderEntity boss = boss(helper, new BlockPos(5, 2, 5));
        helper.assertTrue(boss.getMaxHealth() == 2000 && boss.getHealth() == 2000, "Zasworder must have 2000 health");
        helper.assertTrue(boss.getArmorValue() == 16 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 180, "Incorrect armor or melee damage");
        helper.assertTrue(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.5 && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 512
                && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect mobility attributes");
        helper.assertTrue(Math.abs(boss.getBbWidth() - 3.6) < 0.001 && Math.abs(boss.getBbHeight() - 5.375) < 0.001,
                "Zasworder's collision must match the scaled head height");
        helper.assertTrue(boss.getAmbientSound() == UCDM.ZASWORDER_AMBIENT.get(), "Zasworder must use its registered ambient audio");
        helper.assertTrue(!boss.hurt(boss.damageSources().lava(), 100) && !boss.hurt(boss.damageSources().cactus(), 100)
                && !boss.hurt(boss.damageSources().fall(), 100) && !boss.hurt(boss.damageSources().mobAttack(boss), 100), "Boss immunities failed");
        helper.assertTrue(!boss.addEffect(new MobEffectInstance(MobEffects.POISON, 200)), "Boss must reject potion effects");
        var attacker = pig(helper, new BlockPos(8, 2, 5));
        attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        boss.hurt(boss.damageSources().mobAttack(attacker), 100);
        helper.assertTrue(attacker.getMainHandItem().is(UCDM.RUSTED_SWORD.get()) && attacker.getMainHandItem().getMaxDamage() == 5,
                "Netherite sword must oxidize to a five-durability sword");
        attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_AXE));
        boss.invulnerableTime = 0;
        boss.hurt(boss.damageSources().mobAttack(attacker), 100);
        helper.assertTrue(attacker.getMainHandItem().is(UCDM.RUST.get()), "Metal tools must turn into rust");
        attacker.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        attacker.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        attacker.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        boss.doHurtTarget(attacker);
        helper.assertTrue(attacker.getItemBySlot(EquipmentSlot.CHEST).is(UCDM.RUST.get())
                && attacker.getItemBySlot(EquipmentSlot.HEAD).is(UCDM.RUST.get()), "Metal armor must become rust in its equipment slot");
        helper.assertTrue(attacker.getItemBySlot(EquipmentSlot.FEET).is(Items.LEATHER_BOOTS), "Nonmetal armor must survive oxidation");
        var dropped = helper.spawnItem(Items.IRON_INGOT, new BlockPos(5, 2, 5));
        PrimordialOxidation.touchingItems(boss);
        helper.assertTrue(dropped.getItem().is(UCDM.RUST.get()), "Dropped metal touching the body must oxidize");
        for (var item : new net.minecraft.world.item.Item[]{Items.COPPER_INGOT, Items.RAW_COPPER, Items.COPPER_ORE,
                Items.WAXED_OXIDIZED_COPPER, Items.COPPER_DOOR, Items.COPPER_BULB, Items.SPYGLASS, Items.LIGHTNING_ROD}) {
            helper.assertTrue(PrimordialOxidation.convert(new ItemStack(item)).is(UCDM.RUST.get()), "Copper materials must oxidize: " + item);
        }
        var copper = helper.spawnItem(Items.COPPER_INGOT, new BlockPos(5, 2, 5));
        copper.setItem(new ItemStack(Items.COPPER_INGOT, 7));
        PrimordialOxidation.touchingItems(boss);
        helper.assertTrue(copper.getItem().is(UCDM.RUST.get()) && copper.getItem().getCount() == 7,
                "Copper touching the body must become rust without losing stack quantity");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 230)
    public static void ironSwordRustsAfterTenSecondsInWater(GameTestHelper helper) {
        for (int x = 4; x <= 6; x++) for (int z = 4; z <= 6; z++) {
            helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
            for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        }
        var sword = helper.spawnItem(Items.IRON_SWORD, new BlockPos(5, 2, 5));
        sword.setNoGravity(true); sword.setUnlimitedLifetime(); sword.setPickUpDelay(32767);
        helper.onEachTick(() -> sword.setPos(helper.absoluteVec(new Vec3(5.5, 2.2, 5.5))));
        helper.runAtTickTime(199, () -> helper.assertTrue(sword.getItem().is(Items.IRON_SWORD), "Sword oxidized before 200 water ticks"));
        helper.runAtTickTime(205, () -> {
            helper.assertTrue(sword.getItem().is(UCDM.RUSTED_SWORD.get()) && sword.getItem().getMaxDamage() == 5, "Water must produce a rusted sword");
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 110, batch = "rust_ritual")
    public static void ritualRequiresFiveCutsAndExplicitYes(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        var player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true);
        player.setPos(helper.absoluteVec(new Vec3(32.5, 2, 32.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UCDM.RUSTED_SWORD.get()));
        // A newly joined player has vanilla spawn protection for 60 ticks.
        helper.runAtTickTime(65, () -> {
        helper.assertTrue(!RustRitual.answer(player, true), "Unsolicited yes must not summon a boss");
        for (int i = 1; i <= 4; i++) {
            helper.assertTrue(RustedSwordItem.selfCut(player, InteractionHand.MAIN_HAND), "Self-cut must damage its user");
            helper.assertTrue(player.getMainHandItem().getDamageValue() == i && !player.getPersistentData().contains("UcdmRustChallengeUntil"), "Prompt must wait for sword breakage");
        }
        RustedSwordItem.selfCut(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().isEmpty() && player.getHealth() == 10, "Five cuts must break the sword and deal 10 total damage");
        helper.assertTrue(player.getPersistentData().contains("UcdmRustChallengeUntil"), "Breaking by self-cut must enable the prompt");
        helper.assertTrue(!RustRitual.answer(player, false), "No must not summon a boss");
        helper.assertEntityNotPresent(UCDM.ZASWORDER.get());
        player.setHealth(20); player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UCDM.RUSTED_SWORD.get()));
        for (int i = 0; i < 5; i++) RustedSwordItem.selfCut(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(RustRitual.answer(player, true), "Yes must summon Zasworder on available terrain");
        // It now starts buried under its dark portal (below the test area) and rises from there.
        var found = helper.getLevel().getEntitiesOfClass(ZasworderEntity.class, helper.getBounds().inflate(0, 16, 0));
        helper.assertTrue(found.size() == 1 && found.get(0).isEmerging(), "Yes must summon Zasworder rising out of a portal");
        ZasworderEntity summoned = found.get(0);
        double horizontal = summoned.position().multiply(1, 0, 1).distanceTo(player.position().multiply(1, 0, 1));
        helper.assertTrue(horizontal >= 15 && horizontal <= 17, "Summon must be around 16 blocks away");
        helper.assertTrue(!RustRitual.answer(player, true), "One confirmation must not summon multiple bosses");
        summoned.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 30, batch = "boss_targeting")
    public static void bothBossesHuntAnimalsAndOtherBossesButNotTheirSpecies(GameTestHelper helper) {
        MadeInSauronEntity sauron = helper.spawn(UCDM.SAURON.get(), new BlockPos(20, 2, 32));
        MadeInSauronEntity sibling = helper.spawn(UCDM.SAURON.get(), new BlockPos(21, 2, 32));
        sauron.setNoGravity(true); sibling.setNoAi(true); sibling.setNoGravity(true);
        Pig prey = pig(helper, new BlockPos(25, 2, 32));
        ZasworderEntity zasworder = boss(helper, new BlockPos(45, 2, 32));
        ZasworderEntity second = boss(helper, new BlockPos(46, 2, 32));
        Pig otherPrey = pig(helper, new BlockPos(50, 2, 32));
        BossTargeting.acquire(sauron, helper.getLevel());
        helper.assertTrue(sauron.getTarget() == prey, "Sauron must hunt nearby animals instead of its sibling");
        zasworder.setNoAi(false); BossTargeting.acquire(zasworder, helper.getLevel());
        helper.assertTrue(zasworder.getTarget() == otherPrey, "Zasworder must hunt nearby animals instead of its sibling");
        prey.discard(); otherPrey.discard();
        BossTargeting.acquire(sauron, helper.getLevel()); BossTargeting.acquire(zasworder, helper.getLevel());
        helper.assertTrue(sauron.getTarget() instanceof ZasworderEntity && zasworder.getTarget() instanceof MadeInSauronEntity, "Different boss species must fight each other");
        helper.assertTrue(!BossTargeting.validVictim(sauron, sibling) && !BossTargeting.validVictim(zasworder, second), "Natural targeting must exclude same species");
        sauron.setNoAi(true); zasworder.setNoAi(true); helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "rust_slash")
    public static void slashDamagesCutsFluidsAndLeavesRust(GameTestHelper helper) {
        ZasworderEntity boss = boss(helper, new BlockPos(16, 2, 32));
        Pig target = pig(helper, new BlockPos(26, 2, 32));
        helper.setBlock(new BlockPos(22, 3, 32), Blocks.OBSIDIAN);
        helper.setBlock(new BlockPos(23, 3, 32), Blocks.BEDROCK);
        helper.setBlock(new BlockPos(24, 3, 32), Blocks.WATER);
        helper.setBlock(new BlockPos(25, 3, 32), Blocks.LAVA);
        for (int x = 30; x <= 38; x++) for (int z = 27; z <= 37; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        boss.slash(helper.getLevel(), boss.position().add(0, 1.5, 0), new Vec3(1, 0, 0), 18, 100, false, true);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(target.getHealth() == 900, "Slash must deal exactly 100 damage");
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, new BlockPos(22, 3, 32));
            helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(23, 3, 32));
            helper.assertBlockNotPresent(Blocks.WATER, new BlockPos(24, 3, 32));
            helper.assertBlockNotPresent(Blocks.LAVA, new BlockPos(25, 3, 32));
            boolean deposited = false;
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(32, 2, 30), new BlockPos(36, 2, 34)))
                if (helper.getBlockState(pos).is(UCDM.RUSTED_METAL.get())) deposited = true;
            helper.assertTrue(deposited, "Slash must leave rusted metal at its endpoint");
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 70, batch = "zasworder_portal")
    public static void teleportUsesTemporaryPortalsAndRestoresTerrain(GameTestHelper helper) {
        for (int x = 6; x <= 48; x++) for (int z = 20; z <= 44; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        ZasworderEntity boss = boss(helper, new BlockPos(12, 2, 32));
        Pig target = pig(helper, new BlockPos(40, 2, 32)); boss.setTarget(target);
        boss.begin(ZasworderEntity.TELEPORT, 160);
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(boss.noPhysics && boss.getY() < helper.absolutePos(new BlockPos(12, 2, 32)).getY(), "Boss must descend with no-clip");
            helper.assertBlockPresent(Blocks.BLACK_CONCRETE, new BlockPos(12, 1, 32));
            helper.assertBlockPresent(Blocks.BLACK_WOOL, new BlockPos(13, 1, 32));
            helper.assertBlockPresent(Blocks.BLACK_CONCRETE, new BlockPos(14, 1, 32));
        });
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(!boss.noPhysics && boss.distanceTo(target) <= 8, "Boss must emerge near its target with collision restored");
            for (int x = 6; x <= 48; x++) for (int z = 20; z <= 44; z++)
                helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
            helper.succeed();
        });
    }

    @GameTest(template = "large_aoe", timeoutTicks = 110, batch = "zasworder_dread")
    public static void dreadForcesLookingAndExpires(GameTestHelper helper) {
        ZasworderEntity boss = boss(helper, new BlockPos(72, 2, 72));
        Pig near = pig(helper, new BlockPos(112, 2, 72));
        Pig far = pig(helper, new BlockPos(133, 2, 72));
        boss.dread(helper.getLevel());
        helper.assertTrue(near.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && near.hasEffect(MobEffects.DIG_SLOWDOWN), "Dread must apply slow and fatigue");
        helper.assertTrue(!far.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Dread must not affect creatures beyond 60 blocks");
        helper.runAtTickTime(3, () -> {
            Vec3 expected = boss.getEyePosition().subtract(near.getEyePosition()).normalize();
            helper.assertTrue(near.getLookAngle().dot(expected) > 0.99, "Dread must continuously force victims to look at the boss");
        });
        helper.runAtTickTime(85, () -> {
            helper.assertTrue(!near.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && !near.getPersistentData().contains("UcdmDreadBoss"), "Dread must expire after four seconds");
            helper.succeed();
        });
    }

    @GameTest(template = "large_aoe", timeoutTicks = 120, batch = "zasworder_primordial")
    public static void primordialCutsWithinFiftyBlocksAndDealsFourHundred(GameTestHelper helper) {
        ZasworderEntity boss = boss(helper, new BlockPos(72, 2, 72));
        Pig near = pig(helper, new BlockPos(112, 2, 72));
        Pig far = pig(helper, new BlockPos(123, 2, 72));
        helper.setBlock(new BlockPos(112, 3, 72), Blocks.OBSIDIAN);
        helper.setBlock(new BlockPos(112, 3, 73), Blocks.BEDROCK);
        helper.setBlock(new BlockPos(123, 3, 72), Blocks.OBSIDIAN);
        boss.primordial(helper.getLevel());
        helper.assertTrue(near.getHealth() == 600 && far.getHealth() == 1000, "Primordial cut must deal 400 damage only within 50 blocks");
        helper.runAtTickTime(90, () -> {
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, new BlockPos(112, 3, 72));
            helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(112, 3, 73));
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(123, 3, 72));
            helper.assertTrue(boss.getHealth() == 2000, "Primordial cut must not damage its caster");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "zasworder_jump")
    public static void superJumpTravelsHighAndImpactsWithSmallCuts(GameTestHelper helper) {
        for (int x = 10; x <= 58; x++) for (int z = 24; z <= 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        ZasworderEntity boss = boss(helper, new BlockPos(12, 2, 32));
        Pig target = pig(helper, new BlockPos(44, 2, 32)); boss.setTarget(target);
        double initialY = boss.getY(); boss.begin(ZasworderEntity.JUMP, 200);
        helper.runAtTickTime(40, () -> helper.assertTrue(boss.getY() > initialY + 20, "Super jump must rise well above the terrain"));
        helper.runAtTickTime(65, () -> {
            helper.assertTrue(Math.abs(boss.getX() - target.getX()) < 4, "Super jump must reach the target");
            helper.assertTrue(target.getHealth() <= 920 && target.getHealth() >= 820, "Impact must deal 80 plus at most five cuts of 20");
            helper.assertTrue(boss.getHealth() == 2000, "Super jump must not damage its caster");
            helper.succeed();
        });
    }
}
