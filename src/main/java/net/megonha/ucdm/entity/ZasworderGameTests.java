package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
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
import net.minecraft.world.entity.animal.IronGolem;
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
        helper.assertTrue(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.5 && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128
                && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect mobility attributes");
        helper.assertTrue(Math.abs(boss.getBbWidth() - 3.6) < 0.001 && Math.abs(boss.getBbHeight() - 5.375) < 0.001,
                "Zasworder's collision must match the scaled head height");
        helper.assertTrue(boss.getAmbientSound() == UCDM.ZASWORDER_AMBIENT.get(), "Zasworder must use its registered ambient audio");
        helper.assertTrue(!boss.hurt(boss.damageSources().lava(), 100) && !boss.hurt(boss.damageSources().cactus(), 100)
                && !boss.hurt(boss.damageSources().fall(), 100) && !boss.hurt(boss.damageSources().mobAttack(boss), 100), "Boss immunities failed");
        helper.assertTrue(!boss.addEffect(new MobEffectInstance(MobEffects.POISON, 200)), "Boss must reject potion effects");
        var attacker = pig(helper, new BlockPos(8, 2, 5));
        attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        for (int hit = 1; hit <= PrimordialOxidation.STAGES; hit++) {
            helper.assertTrue(attacker.getMainHandItem().is(Items.NETHERITE_SWORD) && PrimordialOxidation.stage(attacker.getMainHandItem()) == hit - 1, "The sword must rust one stage per hit");
            helper.assertTrue(!boss.hurt(boss.damageSources().fall(), 100) && PrimordialOxidation.stage(attacker.getMainHandItem()) == hit - 1, "Only a hit that lands rusts it");
            boss.invulnerableTime = 0; boss.hurt(boss.damageSources().mobAttack(attacker), 100);
        }
        helper.assertTrue(attacker.getMainHandItem().is(UCDM.RUSTED_SWORD.get()) && attacker.getMainHandItem().getMaxDamage() == 5,
                "Netherite sword must oxidize to a five-durability sword");
        attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_AXE));
        for (int hit = 0; hit < PrimordialOxidation.STAGES; hit++) { boss.invulnerableTime = 0; boss.hurt(boss.damageSources().mobAttack(attacker), 100); }
        helper.assertTrue(attacker.getMainHandItem().is(UCDM.RUST.get()), "Metal tools must turn into rust");
        attacker.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        attacker.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        attacker.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        for (int hit = 1; hit <= 2 * PrimordialOxidation.STAGES; hit++) {
            attacker.invulnerableTime = 0; attacker.setHealth(1000); boss.doHurtTarget(attacker);
            int rust = 0;
            for (var slot : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.HEAD}) { var piece = attacker.getItemBySlot(slot); rust += piece.is(UCDM.RUST.get()) ? PrimordialOxidation.STAGES : PrimordialOxidation.stage(piece); }
            helper.assertTrue(rust == hit, "Each hit must rust exactly one piece by one stage, not " + rust + " after " + hit);
        }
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

    @GameTest(template = "large", timeoutTicks = 230, batch = "rust_ritual", skyAccess = true)   // no barrier ceiling: it has to rain on the golem
    public static void fiveBlowsInTheRainRustAGolemUntilZasworderTearsItOpen(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        var level = helper.getLevel();
        var player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true); player.setInvulnerable(true);
        player.setPos(helper.absoluteVec(new Vec3(30.5, 2, 32.5)));
        IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(32, 2, 32));
        float rain = level.getRainLevel(1);
        helper.runAtTickTime(65, () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UCDM.RUSTED_SWORD.get()));
            level.setRainLevel(0);
            helper.assertTrue(!RustRitual.strike(golem, player), "Without rain the golem must not rust");
            level.setRainLevel(1);
            for (int i = 1; i <= RustRitual.HITS; i++) {
                helper.assertTrue(golem.getPersistentData().getInt(RustRitual.RUST) == i - 1, "The golem rusts one stage per blow");
                golem.invulnerableTime = 0;
                golem.hurt(golem.damageSources().playerAttack(player), 2);   // the real path: damage dealt with the Rusted Sword in hand
            }
            helper.assertTrue(golem.getPersistentData().getInt(RustRitual.RUST) == RustRitual.HITS && golem.isInvulnerable(), "The fifth blow must lock the golem");
            helper.assertTrue(!RustRitual.strike(golem, player), "A locked golem must not be struck again");
            helper.assertEntityNotPresent(UCDM.ZASWORDER.get());
            level.setRainLevel(rain);
        });
        helper.runAtTickTime(65 + RustRitual.LOCK_TICKS + 4, () -> {
            var found = level.getEntitiesOfClass(ZasworderEntity.class, helper.getBounds().inflate(0, 16, 0));
            helper.assertTrue(found.size() == 1 && found.get(0).isEmerging() && golem.isAlive(), "Zasworder must begin to come out while the golem still stands");
            helper.assertTrue(found.get(0).distanceTo(golem) < 1.5, "He must come out of the golem itself");
            helper.assertTrue(!found.get(0).hurt(found.get(0).damageSources().magic(), 10), "Untouchable while coming out");
        });
        helper.runAtTickTime(65 + RustRitual.LOCK_TICKS + RustRitual.BURST_TICKS + 6, () -> {
            helper.assertTrue(golem.isRemoved(), "The golem must burst");
            helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, helper.getBounds(), e -> e.getItem().is(UCDM.RUST.get())).size() > 0, "Its body leaves rust behind");
        });
        helper.runAtTickTime(65 + RustRitual.LOCK_TICKS + ZasworderEntity.EMERGE_TICKS + 6, () -> {
            var found = level.getEntitiesOfClass(ZasworderEntity.class, helper.getBounds().inflate(0, 16, 0));
            helper.assertTrue(found.size() == 1 && !found.get(0).isEmerging(), "Exactly one Zasworder, on his feet");
            found.forEach(net.minecraft.world.entity.Entity::discard); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 70, batch = "zasworder_rush")
    public static void cleaveRushCutsEveryoneAtOnce(GameTestHelper helper) {
        ZasworderEntity boss = boss(helper, new BlockPos(32, 2, 32));
        Pig first = pig(helper, new BlockPos(44, 2, 32)), second = pig(helper, new BlockPos(32, 2, 46));
        first.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        boss.setTarget(first); boss.begin(ZasworderEntity.RUSH, 260);
        helper.runAtTickTime(ZasworderEntity.RUSH_CUTS[0] + 2, () -> helper.assertTrue(first.getHealth() < 1000 && second.getHealth() < 1000, "The first wave must cut both at once"));
        helper.runAtTickTime(52, () -> {
            helper.assertTrue(second.getHealth() == 1000 - 12 * 45, "Six waves of two cuts of 45, left " + second.getHealth());
            helper.assertTrue(PrimordialOxidation.stage(first.getItemBySlot(EquipmentSlot.CHEST)) == 1, "One rush must rust one stage, however many cuts land");
            helper.assertTrue(boss.getHealth() == 2000 && boss.cast() == 0, "It must end unhurt");
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 40, batch = "zasworder_harvest")
    public static void harvestBurstsTheScarsThatAreStillThere(GameTestHelper helper) {
        for (int x = 24; x <= 40; x++) for (int z = 26; z <= 38; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        ZasworderEntity boss = boss(helper, new BlockPos(16, 2, 32));
        boss.slash(helper.getLevel(), boss.position().add(0, 2.4, 0), new Vec3(1, 0, 0), 18, 100, false, true);
        helper.runAtTickTime(4, () -> {
            var scars = new java.util.ArrayList<BlockPos>();
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(28, 2, 26), new BlockPos(40, 2, 38))) if (helper.getBlockState(pos).is(UCDM.RUSTED_METAL.get())) scars.add(pos.immutable());
            helper.assertTrue(scars.size() >= 4, "The slash must leave a scar");
            scars.sort(java.util.Comparator.comparingInt(BlockPos::getZ));
            BlockPos kept = scars.get(0);
            for (BlockPos pos : scars) if (!pos.equals(kept)) helper.setBlock(pos, Blocks.AIR);
            Pig near = pig(helper, kept.above()), cleared = pig(helper, scars.get(scars.size() - 1));
            boss.harvest(helper.getLevel());
            helper.assertTrue(near.getHealth() == 880, "A scar must burst for 120");
            helper.assertTrue(cleared.getHealth() == 1000, "Breaking the scar must avoid it");
            helper.assertBlockNotPresent(UCDM.RUSTED_METAL.get(), kept);
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 40, batch = "zasworder_counter")
    public static void guardReturnsBlowsAndBreaksToProjectiles(GameTestHelper helper) {
        ZasworderEntity guard = boss(helper, new BlockPos(20, 2, 20)), shot = boss(helper, new BlockPos(44, 2, 44));
        Pig fighter = pig(helper, new BlockPos(23, 2, 20)), archer = pig(helper, new BlockPos(52, 2, 44));
        guard.begin(ZasworderEntity.COUNTER, 0); shot.begin(ZasworderEntity.COUNTER, 0);
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(!guard.hurt(guard.damageSources().mobAttack(fighter), 50) && guard.getHealth() == 2000 && guard.cast() == ZasworderEntity.RIPOSTE, "A blow on the guard must do nothing and be answered");
            var arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, helper.getLevel()); arrow.setOwner(archer);
            helper.assertTrue(shot.hurt(shot.damageSources().arrow(arrow, archer), 50) && shot.getHealth() < 2000 && shot.cast() == ZasworderEntity.STUNNED, "A projectile must go through and stun him");
        });
        helper.runAtTickTime(20, () -> { helper.assertTrue(fighter.getHealth() == 800 && archer.getHealth() == 1000, "The counter must deal 200 to whoever struck"); helper.succeed(); });
    }

    @GameTest(template = "large", timeoutTicks = 40, batch = "zasworder_magnet")
    public static void magnetismPullsMetalOnly(GameTestHelper helper) {
        ZasworderEntity boss = boss(helper, new BlockPos(32, 2, 32));
        Pig iron = pig(helper, new BlockPos(44, 2, 32)), leather = pig(helper, new BlockPos(20, 2, 32));
        iron.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); iron.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        leather.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE)); leather.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        boss.begin(ZasworderEntity.MAGNET, 280);
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(iron.getDeltaMovement().x < -0.1, "Metal must be pulled towards him");
            helper.assertTrue(leather.getDeltaMovement().horizontalDistance() < 1e-6, "Leather and diamond must not be");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "zasworder_fury")
    public static void rustFuryBeginsAtFortyPercent(GameTestHelper helper) {
        ZasworderEntity boss = boss(helper, new BlockPos(5, 2, 5));
        double speed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
        boss.setHealth(900);
        helper.runAtTickTime(3, () -> { helper.assertTrue(!boss.isFurious(), "Not yet at 45%"); boss.setHealth(780); });
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(boss.isFurious() && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.2) < 1e-6, "Below 40% he must be 20% faster");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void ucdmMetalsRustButTitaniumPlatinumAndTreatedGearDoNot(GameTestHelper helper) {
        java.util.function.Function<String, ItemStack> item = id -> new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, id)));
        for (String id : new String[]{"adamantite_sword", "cobalt_chestplate", "tungsten_pickaxe", "niobium_ingot", "californium_ingot", "raw_uranium"})
            helper.assertTrue(!item.apply(id).isEmpty() && PrimordialOxidation.metallic(item.apply(id)), id + " must rust");
        for (String id : new String[]{"titanium_ingot", "titanium_sword", "titanium_chestplate", "platinum_ingot"})
            helper.assertTrue(!item.apply(id).isEmpty() && !PrimordialOxidation.metallic(item.apply(id)), id + " must not rust");
        ItemStack worn = new ItemStack(Items.IRON_SWORD); worn.set(net.megonha.ucdm.tech.TechContent.OXIDATION, 2); worn.setDamageValue(7);
        var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(worn, new ItemStack(UCDM.RUST_GEM.get())));
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow();
        ItemStack treated = recipe.value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(treated.is(Items.IRON_SWORD) && treated.getDamageValue() == 7 && PrimordialOxidation.stage(treated) == 0 && !PrimordialOxidation.metallic(treated), "A Rust Gem must clean it and make it immune");
        for (String id : new String[]{"rusted_metal_block", "rust_from_rusted_metal_block", "orange_dye_from_rust", "iron_nugget_from_rust_smelting", "iron_nugget_from_rust_blasting"})
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, id)).isPresent(), "Missing recipe " + id);
        helper.assertTrue(helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "iron_block_from_rust_gem")).isEmpty(), "The gem cleans rusted metal by hand now, not at the crafting table");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60)
    public static void theRustGemCleansEveryConnectedRustyBlock(GameTestHelper helper) {
        BlockPos first = new BlockPos(4, 3, 4);
        for (int x = 0; x < 6; x++) helper.setBlock(first.offset(x, 0, 0), UCDM.RUSTED_METAL.get());
        helper.setBlock(first.offset(6, 1, 0), net.minecraft.world.level.block.Blocks.OXIDIZED_COPPER);   // touching by an edge
        helper.setBlock(first.offset(7, 1, 0), net.minecraft.world.level.block.Blocks.WAXED_WEATHERED_CUT_COPPER_STAIRS.defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.WEST));
        helper.setBlock(first.offset(0, 0, 4), UCDM.RUSTED_METAL.get());   // on its own, three blocks away
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        ItemStack gem = new ItemStack(UCDM.RUST_GEM.get());
        BlockPos clicked = helper.absolutePos(first);
        var result = gem.useOn(new net.minecraft.world.item.context.UseOnContext(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND, gem,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(clicked), net.minecraft.core.Direction.UP, clicked, false)));
        helper.assertTrue(result.consumesAction() && gem.getCount() == 1, "The gem must work on rust and never be used up");
        helper.runAtTickTime(20, () -> {
            for (int x = 0; x < 6; x++) helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.IRON_BLOCK, first.offset(x, 0, 0));
            helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.COPPER_BLOCK, first.offset(6, 1, 0));
            var stairs = helper.getBlockState(first.offset(7, 1, 0));
            helper.assertTrue(stairs.is(net.minecraft.world.level.block.Blocks.WAXED_CUT_COPPER_STAIRS)
                    && stairs.getValue(net.minecraft.world.level.block.StairBlock.FACING) == net.minecraft.core.Direction.WEST, "Waxed copper stays waxed and turned the same way: " + stairs);
            helper.assertBlockPresent(UCDM.RUSTED_METAL.get(), first.offset(0, 0, 4));
            helper.succeed();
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
        Pig above = pig(helper, new BlockPos(72, 4, 112)), below = pig(helper, new BlockPos(72, 1, 32));   // over the ring, and down in a ditch
        boss.primordial(helper.getLevel());
        helper.runAtTickTime(8, () -> helper.assertTrue(near.getHealth() == 1000, "It must hurt only once the ring gets there"));
        helper.runAtTickTime(32, () -> {
            helper.assertTrue(near.getHealth() == 600 && far.getHealth() == 1000, "Primordial cut must deal 400 damage only within 50 blocks");
            helper.assertTrue(above.getHealth() == 1000 && below.getHealth() == 1000, "Jumping over the ring or ducking under it must avoid it");
        });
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

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "zasworder_jump_wall")
    public static void superJumpClearsAWall(GameTestHelper helper) {
        for (int x = 8; x <= 58; x++) for (int z = 24; z <= 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        for (int y = 2; y <= 14; y++) for (int z = 24; z <= 40; z++) helper.setBlock(new BlockPos(16, y, z), Blocks.OBSIDIAN);
        ZasworderEntity boss = boss(helper, new BlockPos(12, 2, 32));
        Pig target = pig(helper, new BlockPos(44, 2, 32)); boss.setTarget(target);
        boss.begin(ZasworderEntity.JUMP, 200);
        helper.runAtTickTime(80, () -> { helper.assertTrue(target.getHealth() <= 920 && Math.abs(boss.getX() - target.getX()) < 5, "A wall beside him must not spoil the leap, he is at " + helper.relativePos(boss.blockPosition())); helper.succeed(); });
    }
}
