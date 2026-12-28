package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.BlackFireRuneBlock;
import net.megonha.ucdm.block.SealedRockBlock;
import net.megonha.ucdm.material.Materials;
import net.megonha.ucdm.tech.PressBlockEntity;
import net.megonha.ucdm.tech.TechContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Boss Update: ultracarbon and the carbon transformer, Rocket Tyrant and his necromancy, and the Black Fire Rock Cave. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BossUpdateGameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static RocketTyrantEntity rocket(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), pos); boss.setNoAi(true); return boss;
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "boss_update_ultracarbon")
    public static void ultracarbonHasItsNumbersAndKeepsEnchantments(GameTestHelper helper) {
        int[] defense = {5, 12, 10, 5};
        Item[] armor = {Materials.ULTRACARBON_HELMET.get(), Materials.ULTRACARBON_CHESTPLATE.get(), Materials.ULTRACARBON_LEGGINGS.get(), Materials.ULTRACARBON_BOOTS.get()};
        for (int i = 0; i < 4; i++) {
            ArmorItem piece = (ArmorItem) armor[i];
            helper.assertTrue(piece.getDefense() == defense[i] && piece.getToughness() == 5.5F && piece.getMaterial().value().knockbackResistance() == 0.2F, piece + " has its numbers");
        }
        Item[] tools = {Materials.ULTRACARBON_SWORD.get(), Materials.ULTRACARBON_SHOVEL.get(), Materials.ULTRACARBON_PICKAXE.get(), Materials.ULTRACARBON_AXE.get(), Materials.ULTRACARBON_HOE.get()};
        double[] damage = {23, 21.5, 21, 25, 1};
        for (int i = 0; i < tools.length; i++) {
            ItemStack stack = new ItemStack(tools[i]);
            double[] total = {1};
            stack.getAttributeModifiers().forEach(EquipmentSlot.MAINHAND, (attribute, modifier) -> { if (attribute.is(Attributes.ATTACK_DAMAGE)) total[0] += modifier.amount(); });
            helper.assertTrue(Math.abs(total[0] - damage[i]) < 0.01 && stack.getMaxDamage() == 5000, tools[i] + " deals " + damage[i] + " and lasts 5000 uses, got " + total[0] + "/" + stack.getMaxDamage());
        }
        helper.assertTrue(new ItemStack(Materials.ULTRACARBON_PICKAXE.get()).getDestroySpeed(Blocks.STONE.defaultBlockState()) == 27, "Efficiency 27");
        var level = helper.getLevel();
        var sharpness = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        ItemStack sword = new ItemStack(Materials.CALIFORNIUM_SWORD.get()); sword.enchant(sharpness, 5);
        ItemStack ingot = new ItemStack(Materials.ULTRACARBON_INGOT.get());
        var grid = CraftingInput.of(3, 1, List.of(sword, ingot, ingot));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        helper.assertTrue(recipe.isPresent(), "A californium sword and two ultracarbon ingots make an ultracarbon sword");
        ItemStack result = recipe.get().value().assemble(grid, level.registryAccess());
        helper.assertTrue(result.is(Materials.ULTRACARBON_SWORD.get()) && result.getEnchantmentLevel(sharpness) == 5, "Crafted on top of californium, keeping its enchantments: " + result);
        var smelt = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(Materials.CARBON_DUST.get())), level);
        helper.assertTrue(smelt.isPresent() && smelt.get().value().getResultItem(level.registryAccess()).is(Materials.CARBON_INGOT.get()), "Carbon dust smelts into a carbon ingot");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 500, batch = "boss_update_transformer")
    public static void carbonTransformerMakesUltracarbon(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, TechContent.CARBON_TRANSFORMER.get());
        PressBlockEntity transformer = helper.getBlockEntity(pos);
        var pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        List<Item> inputs = List.of(Materials.CALIFORNIUM_INGOT.get(), Materials.CARBON_INGOT.get(), Items.NETHERITE_SCRAP, Items.DIAMOND);
        for (int i = 0; i < 4; i++) pipe.insertItem(i, new ItemStack(inputs.get(i)), false);
        transformer.energy().set(PressBlockEntity.Press.ULTRACARBON.capacity);
        var level = helper.getLevel();
        var blueprint = level.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "carbon_transformer"));
        helper.assertTrue(blueprint.isPresent() && blueprint.get().value().getIngredients().stream().anyMatch(ingredient -> ingredient.test(new ItemStack(TechContent.ULTRACARBON_BLUEPRINT.get()))),
                "The transformer is built with its blueprint");
        helper.succeedWhen(() -> {
            ItemStack out = transformer.items().getStackInSlot(PressBlockEntity.OUTPUT);
            helper.assertTrue(out.is(Materials.ULTRACARBON_INGOT.get()) && out.getCount() == 1, "One ultracarbon ingot, got " + out);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_update_rocket")
    public static void rocketTyrantNumbersAndFirstStepOfTheHierarchy(GameTestHelper helper) {
        floor(helper);
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 500 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 14 && boss.getArmorValue() == 6
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.42) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 1.5,
                "Rocket Tyrant: 500 health, 14 damage, 6 armor, 0.42 speed, full knockback resistance, 128 tracking, 1.5 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.COMMON_BOSSES && UniversalRules.tier(boss) == 0 && Math.abs(UniversalRules.percent(0) - 0.5) < 1e-6,
                "The first step of the hierarchy, with half a percent of its victim's health per hit");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 50) && !boss.hurt(sources.cactus(), 50) && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)),
                "Immune to falls, cacti and potions");
        helper.assertTrue(boss.hurt(sources.magic(), 10), "But anything else hurts him");
        boss.discard(); helper.succeed();
    }

    /** A player hardy enough to watch a whole round. */
    private static net.minecraft.server.level.ServerPlayer hardy(GameTestHelper helper, BlockPos pos) {
        var player = ElectroniteGameTests.player(helper, pos);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); player.setHealth(1000); player.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return player;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 640, batch = "boss_update_order")
    public static void hisFightAlwaysRunsInTheSameOrder(GameTestHelper helper) {
        floor(helper);
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD, () -> boss.setNoAi(false));
        var player = hardy(helper, new BlockPos(32, 2, 38));
        var casts = new java.util.ArrayList<Integer>(); var hurtInRest = new boolean[1]; var lost = new float[]{0, 1000};
        helper.onEachTick(() -> {
            if (boss.isRemoved()) return;
            for (Mob mob : helper.getLevel().getEntitiesOfClass(Mob.class, boss.getBoundingBox().inflate(40), mob -> DryoskelRules.serves(mob, boss))) mob.setNoAi(true);   // only his own blows are measured here
            int cast = boss.cast();
            if (cast != 0 && (casts.isEmpty() || casts.get(casts.size() - 1) != cast)) casts.add(cast);
            if (cast == RocketTyrantEntity.REST && player.getHealth() < lost[1]) hurtInRest[0] = true;
            if (casts.size() <= 6) lost[0] += Math.max(0, lost[1] - player.getHealth());
            lost[1] = player.getHealth();
            if (casts.size() < 7) return;
            helper.assertTrue(casts.equals(List.of(RocketTyrantEntity.BLOWS, RocketTyrantEntity.PULSE, RocketTyrantEntity.RAY, RocketTyrantEntity.WALL, RocketTyrantEntity.NECROMANCY, RocketTyrantEntity.REST, RocketTyrantEntity.BLOWS)),
                    "Blows, pulse, ray, wall, necromancy, rest and round again, got " + casts);
            helper.assertTrue(!hurtInRest[0], "He strikes nobody while he rests");
            helper.assertTrue(lost[0] > 40 && lost[0] <= 14 + 14 + 18 + 8 + 18 + 0.1F, "A whole round on someone who never moves takes 72 before armour, took " + lost[0]);
            boss.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 320, batch = "boss_update_necromancy")
    public static void necromancyRaisesTheDeadFirst(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var sheep = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(38, 2, 32));
        sheep.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);   // a sheep dies near him: it will rise first
        var player = ElectroniteGameTests.player(helper, new BlockPos(10, 2, 10));
        int raised = RocketNecromancy.raise(boss, level, player);
        var risen = level.getEntitiesOfClass(Mob.class, new AABB(boss.blockPosition()).inflate(12), mob -> DryoskelRules.serves(mob, boss));
        helper.assertTrue(raised == 4 && risen.size() == 4 && boss.minions(level) == 4, "Always four, got " + raised + "/" + risen.size());
        helper.assertTrue(risen.stream().map(Mob::getType).collect(java.util.stream.Collectors.toSet()).equals(java.util.Set.of(EntityType.SHEEP, EntityType.ZOMBIE, EntityType.SKELETON, EntityType.HUSK)),
                "The sheep that died beside him, and the usual ones: " + risen);
        for (Mob mob : risen) {
            // vanilla makes 5% of the zombies "leaders", with extra health of their own
            mob.getAttribute(Attributes.MAX_HEALTH).removeModifier(net.minecraft.resources.ResourceLocation.withDefaultNamespace("leader_zombie_bonus"));
            double base = mob.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
            helper.assertTrue(mob.hasEffect(BossUpdate.NECROMANCY) && !mob.isBaby() && Math.abs(mob.getMaxHealth() - base * 0.5) < 0.01
                    && mob.getAttributeValue(Attributes.MOVEMENT_SPEED) < mob.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue(), mob + " is marked, has half its health and is slower");
            var damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (damage != null) helper.assertTrue(damage.getModifier(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "necromancy_damage")) == null, mob + " hits no harder than it did alive");
            helper.assertTrue(mob.isNoAi() && RocketNecromancy.rising(mob) > 0, mob + " is still climbing out of the ground");
        }
        helper.runAfterDelay(RocketNecromancy.RISE + 3, () -> {
            helper.assertTrue(risen.stream().noneMatch(Mob::isNoAi), "A second and a half later they are up");
            var husk = risen.stream().filter(mob -> mob.getType() == EntityType.HUSK).findFirst().orElseThrow();
            husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND)); husk.setDropChance(EquipmentSlot.MAINHAND, 2);
            var around = husk.getBoundingBox().inflate(6);
            int before = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around).size();   // the wool of the sheep, which died alive
            husk.hurt(level.damageSources().playerAttack(player), 1000);
            helper.assertTrue(husk.isDeadOrDying() && level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around).size() == before, "The dead leave nothing behind");
            boss.discard(); player.discard();
        });
        helper.runAfterDelay(RocketNecromancy.RISE + RocketNecromancy.IDLE_LIMIT + 30, () -> {   // without their master and with no prey, they fade within 10 s
            long left = level.getEntitiesOfClass(Mob.class, new AABB(helper.absolutePos(new BlockPos(32, 2, 32))).inflate(16), mob -> mob.hasEffect(BossUpdate.NECROMANCY)).size();
            helper.assertTrue(left == 0, "Without prey the risen vanish after 10 s, " + left + " left");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "boss_update_broken_spell")
    public static void aBlowBreaksTheNecromancy(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), new BlockPos(32, 2, 32));
        var player = hardy(helper, new BlockPos(32, 2, 40));
        helper.runAfterDelay(5, () -> { boss.setTarget(player); boss.begin(RocketTyrantEntity.NECROMANCY); });
        helper.runAfterDelay(20, () -> {
            boss.hurt(level.damageSources().magic(), 1);
            helper.assertTrue(boss.cast() == RocketTyrantEntity.NECROMANCY, "Harm that nobody dealt does not break it");
            boss.invulnerableTime = 0; boss.hurt(level.damageSources().playerAttack(player), 5);
            helper.assertTrue(boss.cast() == RocketTyrantEntity.BROKEN, "A blow does");
        });
        helper.runAfterDelay(20 + RocketTyrantEntity.BROKEN_CAST + 4, () -> helper.assertTrue(boss.cast() == RocketTyrantEntity.REST, "And leaves him spent at once, doing " + boss.cast()));
        helper.runAfterDelay(75, () -> {
            helper.assertTrue(boss.minions(level) == 0, "Nobody rose");
            boss.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "boss_update_ray")
    public static void absorptionRayDrainsAndHeals(GameTestHelper helper) {
        floor(helper);
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var player = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 42));
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD, () -> {
            boss.setHealth(100); boss.setYRot(0); boss.setYBodyRot(0); boss.setXRot(0); boss.setTarget(player);
            Vec3 lane = boss.hand();
            player.setPos(lane.x, player.getY(), player.getZ());
            float drained = boss.ray(helper.getLevel(), true);
            helper.assertTrue(Math.abs(drained - 2) < 0.01, "2 per pulse; drained " + drained);
            helper.assertTrue(boss.ray(helper.getLevel(), false) == 0, "Nothing between pulses");
            player.invulnerableTime = 20;
            helper.assertTrue(boss.ray(helper.getLevel(), true) > 0, "Every pulse, invulnerability or not");
            helper.assertTrue(Math.abs(boss.getHealth() - 102) < 0.1F, "He heals by half of what he drains, now " + boss.getHealth());
            player.setPos(lane.x + 1.5, player.getY(), player.getZ());
            helper.assertTrue(boss.ray(helper.getLevel(), true) == 0, "It goes straight: a step aside is out of it");
            boss.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "boss_update_ray_dodge")
    public static void whoRunsAsideEscapesTheRay(GameTestHelper helper) {
        floor(helper);
        var boss = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), new BlockPos(32, 2, 20));
        var runner = hardy(helper, new BlockPos(20, 2, 32));
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD, () -> {   // he was free until now: both back to where they started, or it would not be running aside
            boss.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(32.5, 2, 20.5))); runner.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(20.5, 2, 32.5))); runner.setHealth(runner.getMaxHealth());
            boss.setTarget(runner); boss.begin(RocketTyrantEntity.RAY);
        });
        helper.onEachTick(() -> {
            if (boss.isRemoved() || boss.cast() != RocketTyrantEntity.RAY) return;
            runner.setPos(runner.getX() + 0.28, runner.getY(), runner.getZ());   // a sprint, straight across
        });
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD + 85, () -> {
            float lost = 1000 - runner.getHealth();
            helper.assertTrue(lost <= 6, "Running aside, most of its nine pulses miss; lost " + lost);
            boss.discard(); runner.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "boss_update_doppelganger")
    public static void theFallenComeBackAsDoppelgangers(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var player = ElectroniteGameTests.player(helper, new BlockPos(40, 2, 32)); var other = ElectroniteGameTests.player(helper, new BlockPos(10, 2, 10));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Materials.NIOBIUM_SWORD.get()));
        boss.remember(player); boss.remember(other);
        helper.assertTrue(boss.remembered() == 2, "He remembers the players he killed");
        int spawned = boss.spawnDoppelgangers(level, player);
        var copies = level.getEntitiesOfClass(DoppelgangerEntity.class, new AABB(boss.blockPosition()).inflate(8));
        helper.assertTrue(spawned == 1 && copies.size() == 1, "In the next fight one shadow comes back");
        var copy = copies.get(0);
        helper.assertTrue(player.getUUID().equals(copy.original()) && copy.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE)
                && copy.getMainHandItem().is(Materials.NIOBIUM_SWORD.get()) && copy.hasEffect(BossUpdate.NECROMANCY) && DryoskelRules.serves(copy, boss),
                "That of the player he is fighting, with their face, armour and weapon, marked by his necromancy and fighting for him");
        helper.assertTrue(boss.spawnDoppelgangers(level, player) == 0, "Never two shadows at once");
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(20, 2, 20));
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); pig.setHealth(200);
        copy.doHurtTarget(pig);
        helper.assertTrue(pig.getHealth() < 200 && pig.getHealth() >= 190, "It strikes with a niobium sword, but takes 10 at most: " + (200 - pig.getHealth()));
        pig.discard(); copy.discard(); boss.discard(); player.discard(); other.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "boss_update_one_shadow")
    public static void aBeatenShadowStaysDownForTheWholeFight(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), new BlockPos(32, 2, 32));
        var player = hardy(helper, new BlockPos(32, 2, 44));
        boss.remember(player); boss.setTarget(player);
        helper.runAfterDelay(5, () -> {
            var copies = level.getEntitiesOfClass(DoppelgangerEntity.class, boss.getBoundingBox().inflate(20));
            helper.assertTrue(copies.size() == 1, "One shadow as the fight begins, " + copies.size());
            copies.get(0).discard();
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);   // he loses sight of his prey for a while
        });
        helper.runAfterDelay(130, () -> { player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); boss.setTarget(player); });
        helper.runAfterDelay(150, () -> {
            helper.assertTrue(level.getEntitiesOfClass(DoppelgangerEntity.class, boss.getBoundingBox().inflate(40)).isEmpty(), "Once beaten, it does not come back in the same fight");
            boss.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "boss_update_portal")
    public static void shadowPortalOpensBehindHisPreyBeforeHeRises(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), new BlockPos(8, 2, 8));
        var player = hardy(helper, new BlockPos(50, 2, 50));
        player.setYRot(0);
        helper.runAfterDelay(2, () -> {
            boss.setTarget(player); boss.begin(RocketTyrantEntity.PORTAL);
            helper.runAfterDelay(RocketTyrantEntity.PORTAL_EXIT + 2, () -> {
                helper.assertTrue(boss.distanceTo(player) > 40 && level.getEntitiesOfClass(ShadowPortalEntity.class, player.getBoundingBox().inflate(5)).size() == 1, "His way out opens behind his prey first");
            });
            helper.runAfterDelay(RocketTyrantEntity.PORTAL_UNDER + 2, () -> {
                helper.assertTrue(boss.untouchable() && !boss.hurt(level.damageSources().playerAttack(player), 50) && boss.getHealth() == boss.getMaxHealth(), "Under the ground nothing touches him");
            });
            helper.runAfterDelay(RocketTyrantEntity.PORTAL_CAST + 2, () -> {
                helper.assertTrue(boss.distanceTo(player) < 5 && !boss.untouchable(), "He rose right behind his prey, " + boss.distanceTo(player) + " away");
            });
            helper.runAfterDelay(RocketTyrantEntity.PORTAL_CAST + RocketTyrantEntity.AFTER_PORTAL, () -> {
                helper.assertTrue(player.getHealth() == 1000 && boss.cast() == 0, "And holds back for a second");
                boss.discard(); player.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "boss_update_leash")
    public static void heGoesBackToHisTotemAndHealsWhenTheyRun(GameTestHelper helper) {
        floor(helper);
        var boss = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), new BlockPos(8, 2, 8));
        var player = hardy(helper, new BlockPos(12, 2, 8));
        Vec3 totem = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8, 2, 8)));
        helper.runAfterDelay(4, () -> {
            boss.setHealth(200); boss.setTarget(player);
            player.setPos(totem.x + 45, totem.y, totem.z + 45);   // 63 blocks from the totem
            boss.setPos(totem.x + 40, totem.y, totem.z + 40);
        });
        helper.runAfterDelay(240, () -> {
            helper.assertTrue(boss.getTarget() == null && boss.position().distanceTo(totem) < 3, "He gave them up and went home, " + boss.position().distanceTo(totem) + " from it");
            helper.assertTrue(boss.getHealth() > 280, "And heals there, now " + boss.getHealth());
            boss.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "boss_update_cave")
    public static void blackFireCaveHoldsTheSealAndItsRooms(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(32, 30, 32));
        var cave = BlackFireCaveFeature.generate(level, center, RandomSource.create(7));
        BlockPos seal = cave.sealedRock();
        helper.assertTrue(level.getBlockState(seal).getBlock() instanceof SealedRockBlock && level.getBlockState(seal).getValue(SealedRockBlock.SEALED), "The sealed rock stands in the totem");
        helper.assertTrue(level.getBlockState(seal.below()).getValue(BlackFireRuneBlock.LIT) && level.getBlockState(seal.above()).getValue(BlackFireRuneBlock.LIT), "Its runes glow");
        helper.assertTrue(level.getBlockState(seal.offset(4, 0, 0)).isAir() && level.getBlockState(seal.offset(0, 2, 8)).isAir(), "The hall is open around the totem");
        int chests = 0, barrels = 0, lecterns = 0, vaults = 0, blackstone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-30, -8, -30), center.offset(30, 10, 30))) {
            var state = level.getBlockState(pos);
            if (state.is(Blocks.CHEST)) { chests++; if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest && BlackFireCaveFeature.VAULT.equals(chest.getLootTable())) vaults++; }
            else if (state.is(Blocks.BARREL)) barrels++;
            else if (state.is(Blocks.LECTERN)) { lecterns++; helper.assertTrue(level.getBlockEntity(pos) instanceof LecternBlockEntity lectern && lectern.hasBook(), "The lectern holds the book"); }
            else if (state.is(Blocks.BLACKSTONE) || state.is(Blocks.POLISHED_BLACKSTONE_BRICKS) || state.is(Blocks.DEEPSLATE)) blackstone++;
        }
        helper.assertTrue(chests == 3 && vaults == 1 && barrels >= 6 && lecterns == 1 && blackstone > 500,
                "Three chests (one with the blueprint), barrels, a library and walls of black stone: " + chests + "/" + vaults + "/" + barrels + "/" + lecterns + "/" + blackstone);
        var player = ElectroniteGameTests.player(helper, new BlockPos(32, 31, 38));
        player.setPos(seal.getX() + 0.5, cave.floorY + 1, seal.getZ() + 6.5);
        var rocket = SealedRockBlock.unseal(level, seal, player);
        helper.assertTrue(rocket != null && rocket.isAlive() && rocket.getTarget() == player, "Touching the rock frees him, facing whoever did");
        helper.assertTrue(rocket.cast() == RocketTyrantEntity.EMERGE && !rocket.hurt(level.damageSources().playerAttack(player), 50), "He pushes his way out of it first, untouchable and harmless");
        helper.assertTrue(!level.getBlockState(seal).getValue(SealedRockBlock.SEALED) && !level.getBlockState(seal.below()).getValue(BlackFireRuneBlock.LIT), "The seal breaks and the runes go dark");
        helper.assertTrue(SealedRockBlock.unseal(level, seal, player) == null, "A broken seal never frees another");
        rocket.discard(); player.discard(); helper.succeed();
    }

    // --- 0.97.0: the skills of necromancy and negative energy ---
    @GameTest(template = "leap_arena", timeoutTicks = 800, batch = "boss_update_second_half")
    public static void theSecondHalfBringsTheHandsTheOfferingAndTheOrb(GameTestHelper helper) {
        floor(helper);
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD, () -> { boss.setHealth(100); boss.setNoAi(false); });
        var player = hardy(helper, new BlockPos(32, 2, 38));
        var casts = new java.util.ArrayList<Integer>();
        helper.onEachTick(() -> {
            if (boss.isRemoved()) return;
            for (Mob mob : helper.getLevel().getEntitiesOfClass(Mob.class, boss.getBoundingBox().inflate(40), mob -> DryoskelRules.serves(mob, boss))) mob.setNoAi(true);
            int cast = boss.cast();
            if (cast != 0 && (casts.isEmpty() || casts.get(casts.size() - 1) != cast)) casts.add(cast);
            if (casts.size() < 9) return;
            helper.assertTrue(casts.equals(List.of(RocketTyrantEntity.BLOWS, RocketTyrantEntity.PULSE, RocketTyrantEntity.HANDS, RocketTyrantEntity.RAY, RocketTyrantEntity.WALL,
                    RocketTyrantEntity.NECROMANCY, RocketTyrantEntity.OFFERING, RocketTyrantEntity.ORB, RocketTyrantEntity.REST)), "The whole order of the second half, got " + casts);
            helper.assertTrue(boss.minions(helper.getLevel()) == 3, "One of the four paid with its soul, " + boss.minions(helper.getLevel()) + " left");
            boss.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "boss_update_pulse")
    public static void aJumpClearsTheNegativePulse(GameTestHelper helper) {
        floor(helper);
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var standing = hardy(helper, new BlockPos(32, 2, 37)); var jumping = hardy(helper, new BlockPos(27, 2, 32)); var far = hardy(helper, new BlockPos(32, 2, 45));
        double y = jumping.getY();
        helper.onEachTick(() -> { if (!jumping.isRemoved()) { jumping.setPos(jumping.getX(), y + 0.9, jumping.getZ()); jumping.setOnGround(false); } });
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD, () -> {
            boss.setTarget(standing);
            helper.getLevel().addFreshEntity(RocketSpellEntity.cast(BossUpdate.NEGATIVE_PULSE.get(), boss, boss.position(), 0, NegativePulseEntity.RUN + NegativePulseEntity.FADE));
            helper.runAfterDelay(4, () -> helper.assertTrue(standing.getHealth() == 1000, "It has to get there first"));
            helper.runAfterDelay(NegativePulseEntity.RUN + 8, () -> {
                helper.assertTrue(Math.abs(standing.getHealth() - 992) < 0.01, "8 to whoever stands on the ground, once: " + standing.getHealth());
                helper.assertTrue(jumping.getHealth() == 1000 && far.getHealth() == 1000, "Nothing to who is off the ground or beyond ten blocks");
                boss.discard(); standing.discard(); jumping.discard(); far.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "boss_update_hands")
    public static void theHandsHoldWhoStaysOnTheCircle(GameTestHelper helper) {
        floor(helper);
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var slow = hardy(helper, new BlockPos(32, 2, 42)); var quick = hardy(helper, new BlockPos(33, 2, 42));
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD, () -> {
            boss.setTarget(slow);
            Vec3 at = slow.position();
            helper.getLevel().addFreshEntity(RocketSpellEntity.cast(BossUpdate.GRAVE_HANDS.get(), boss, at, 0, GraveHandsEntity.WARNING + 30 + GraveHandsEntity.SINK));
            helper.runAfterDelay(GraveHandsEntity.WARNING - 3, () -> {
                helper.assertTrue(slow.getHealth() == 1000 && quick.getHealth() == 1000, "A whole second of warning");
                quick.setPos(at.x + 3, at.y, at.z);
            });
            helper.runAfterDelay(GraveHandsEntity.WARNING + 4, () -> {
                helper.assertTrue(Math.abs(slow.getHealth() - 994) < 0.01 && GraveHandsEntity.holds(slow) && slow.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "6, and held: " + slow.getHealth());
                helper.assertTrue(quick.getHealth() == 1000 && !GraveHandsEntity.holds(quick), "Who left the circle is free");
            });
            helper.runAfterDelay(GraveHandsEntity.WARNING + 34, () -> {
                helper.assertTrue(!GraveHandsEntity.holds(slow) && slow.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0 && slow.getHealth() > 993.9, "Let go a second and a half later, hurt only once");
                boss.discard(); slow.discard(); quick.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "boss_update_wall")
    public static void theWallOfBonesStopsAndBreaks(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var player = hardy(helper, new BlockPos(32, 2, 40));
        int raised = BoneRibEntity.raise(boss, level, 0);
        var ribs = level.getEntitiesOfClass(BoneRibEntity.class, boss.getBoundingBox().inflate(5));
        helper.assertTrue(raised == 3 && ribs.size() == 3, "Three blocks of it, got " + raised);
        helper.runAfterDelay(BoneRibEntity.RISE + 4, () -> {
            helper.assertTrue(ribs.stream().allMatch(BoneRibEntity::canBeCollidedWith), "Nobody walks through it once it is up");
            var rib = ribs.get(1);
            helper.assertTrue(!rib.hurt(level.damageSources().mobAttack(boss), 50) && rib.isAlive(), "His own side does not harm it");
            helper.assertTrue(rib.hurt(level.damageSources().playerAttack(player), 8) && rib.isAlive() && rib.hurt(level.damageSources().playerAttack(player), 8) && rib.isRemoved(), "12 of damage break a block of it");
        });
        helper.runAfterDelay(126, () -> {
            helper.assertTrue(ribs.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved), "The rest sinks after six seconds");
            boss.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 330, batch = "boss_update_orb")
    public static void aBlowSendsTheNegativeOrbBack(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var player = hardy(helper, new BlockPos(32, 2, 40));
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD, () -> {
            boss.setTarget(player); boss.setHealth(300);
            var first = RocketSpellEntity.cast(BossUpdate.NEGATIVE_ORB.get(), boss, boss.palms(), 0, 60); level.addFreshEntity(first); first.release(player);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(first.isRemoved() && Math.abs(player.getHealth() - 990) < 0.01, "It reaches who stands still and takes 10: " + player.getHealth());
                var second = RocketSpellEntity.cast(BossUpdate.NEGATIVE_ORB.get(), boss, boss.palms(), 0, 60); level.addFreshEntity(second); second.release(player);
                helper.runAfterDelay(15, () -> {
                    helper.assertTrue(!second.hurt(level.damageSources().mobAttack(boss), 5) && second.state() == NegativeOrbEntity.HUNTING, "His own side does not send it back");
                    helper.assertTrue(second.hurt(level.damageSources().playerAttack(player), 1) && second.state() == NegativeOrbEntity.RETURNED, "Any blow does");
                    float before = boss.getHealth();
                    helper.runAfterDelay(20, () -> {
                        float lost = before - boss.getHealth();
                        helper.assertTrue(second.isRemoved() && lost > 21 && lost <= 25, "25 to him (less a second of healing), lost " + lost);
                        helper.assertTrue(player.getHealth() > 989.9, "And nothing more to them");
                        boss.discard(); player.discard(); helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "boss_update_offering")
    public static void killingTheOfferedLeavesHimWithNothing(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), new BlockPos(32, 2, 32));
        var player = hardy(helper, new BlockPos(32, 2, 44));
        boss.setNoAi(true); RocketNecromancy.raise(boss, level, player);
        int[] fed = {0}; float[] before = {0};
        helper.runAfterDelay(RocketNecromancy.RISE + 3, () -> {
            boss.setHealth(100); boss.setTarget(player); boss.offer(level, player); before[0] = boss.getHealth();
            helper.assertTrue(boss.cast() == RocketTyrantEntity.OFFERING && boss.offeredSoul() instanceof Mob one && one.isNoAi(), "One of them stands still, its soul leaving it");
        });
        helper.runAfterDelay(RocketNecromancy.RISE + 3 + RocketTyrantEntity.OFFERING_DRAW + 2, () -> {
            helper.assertTrue(boss.minions(level) == 3 && boss.getHealth() >= before[0] + 25, "It is gone, and he healed 25: " + boss.getHealth());
            fed[0] = 1;
        });
        helper.runAfterDelay(RocketNecromancy.RISE + 3 + RocketTyrantEntity.OFFERING_DRAW + RocketTyrantEntity.OFFERING_AFTER + 4, () -> {
            boss.offer(level, player); before[0] = boss.getHealth();
            var soul = (Mob) boss.offeredSoul();
            helper.assertTrue(soul != null, "Another is offered");
            helper.runAfterDelay(15, () -> soul.hurt(level.damageSources().playerAttack(player), 1000));
            helper.runAfterDelay(18, () -> helper.assertTrue(boss.cast() == RocketTyrantEntity.BROKEN && boss.getHealth() < before[0] + 5, "Killed in time, it gives him nothing: " + boss.cast()));
            helper.runAfterDelay(50, () -> {
                helper.assertTrue(fed[0] == 1 && boss.getHealth() < before[0] + 8, "Nor later");
                boss.discard(); player.discard(); helper.succeed();
            });
        });
    }
}
