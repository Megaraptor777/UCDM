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
        int[] defense = {35, 75, 67, 35};
        Item[] armor = {Materials.ULTRACARBON_HELMET.get(), Materials.ULTRACARBON_CHESTPLATE.get(), Materials.ULTRACARBON_LEGGINGS.get(), Materials.ULTRACARBON_BOOTS.get()};
        for (int i = 0; i < 4; i++) {
            ArmorItem piece = (ArmorItem) armor[i];
            helper.assertTrue(piece.getDefense() == defense[i] && piece.getToughness() == 30 && piece.getMaterial().value().knockbackResistance() == 0.5F, piece + " has its numbers");
        }
        Item[] tools = {Materials.ULTRACARBON_SWORD.get(), Materials.ULTRACARBON_SHOVEL.get(), Materials.ULTRACARBON_PICKAXE.get(), Materials.ULTRACARBON_AXE.get(), Materials.ULTRACARBON_HOE.get()};
        double[] damage = {60, 58.5, 58, 62, 1};
        for (int i = 0; i < tools.length; i++) {
            ItemStack stack = new ItemStack(tools[i]);
            double[] total = {1};
            stack.getAttributeModifiers().forEach(EquipmentSlot.MAINHAND, (attribute, modifier) -> { if (attribute.is(Attributes.ATTACK_DAMAGE)) total[0] += modifier.amount(); });
            helper.assertTrue(Math.abs(total[0] - damage[i]) < 0.01 && stack.getMaxDamage() == 50000, tools[i] + " deals " + damage[i] + " and lasts 50000 uses, got " + total[0] + "/" + stack.getMaxDamage());
        }
        helper.assertTrue(new ItemStack(Materials.ULTRACARBON_PICKAXE.get()).getDestroySpeed(Blocks.STONE.defaultBlockState()) == 400, "Efficiency 400");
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
    public static void rocketTyrantNumbersAndNoHierarchy(GameTestHelper helper) {
        floor(helper);
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 500 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 25 && boss.getArmorValue() == 6
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.42) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 1.5,
                "Rocket Tyrant: 500 health, 25 damage, 6 armor, 0.42 speed, full knockback resistance, 128 tracking, 1.5 reach");
        helper.assertTrue(BossCategory.of(boss) == null && UniversalRules.tier(boss) == -1, "Outside the hierarchy");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 50) && !boss.hurt(sources.cactus(), 50) && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)),
                "Immune to falls, cacti and potions");
        helper.assertTrue(boss.hurt(sources.magic(), 10), "But anything else hurts him");
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 320, batch = "boss_update_necromancy")
    public static void necromancyRaisesTheDeadFirst(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var cow = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(38, 2, 32));
        cow.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);   // a sheep dies near him: it will rise first
        var player = ElectroniteGameTests.player(helper, new BlockPos(10, 2, 10));
        int raised = RocketNecromancy.raise(boss, level, player);
        var risen = level.getEntitiesOfClass(Mob.class, new AABB(boss.blockPosition()).inflate(12), mob -> DryoskelRules.serves(mob, boss));
        helper.assertTrue(raised >= 4 && raised <= 8 && risen.size() == raised, "4 to 8 rise, got " + raised + "/" + risen.size());
        helper.assertTrue(risen.stream().anyMatch(mob -> mob.getType() == EntityType.SHEEP), "The sheep that died beside him rose first");
        helper.assertTrue(risen.stream().map(Mob::getType).distinct().count() == risen.size(), "All of different kinds");
        for (Mob mob : risen) {
            // vanilla makes 5% of the zombies "leaders", with extra health of their own
            mob.getAttribute(Attributes.MAX_HEALTH).removeModifier(net.minecraft.resources.ResourceLocation.withDefaultNamespace("leader_zombie_bonus"));
            mob.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(net.minecraft.resources.ResourceLocation.withDefaultNamespace("baby"));   // and some are babies, which run faster
            double base = mob.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
            helper.assertTrue(mob.hasEffect(BossUpdate.NECROMANCY) && Math.abs(mob.getMaxHealth() - base * 0.5) < 0.01
                    && mob.getAttributeValue(Attributes.MOVEMENT_SPEED) < mob.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue(), mob + " is marked, has half its health and is slower");
            var damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (damage != null) helper.assertTrue(Math.abs(damage.getValue() - damage.getBaseValue() * 1.5) < 0.01, mob + " hits 50% harder");
        }
        boss.discard(); player.discard();
        helper.runAfterDelay(5, () -> {   // without their master and with no prey, they fade within 10 s
            helper.runAfterDelay(RocketNecromancy.IDLE_LIMIT + 20, () -> {
                long left = level.getEntitiesOfClass(Mob.class, new AABB(helper.absolutePos(new BlockPos(32, 2, 32))).inflate(16), mob -> mob.hasEffect(BossUpdate.NECROMANCY)).size();
                helper.assertTrue(left == 0, "Without prey the risen vanish after 10 s, " + left + " left");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "boss_update_ray")
    public static void absorptionRayDrainsAndHeals(GameTestHelper helper) {
        floor(helper);
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var player = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 42));
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD, () -> {
            boss.setHealth(100);
            float before = player.getHealth();
            float drained = boss.ray(helper.getLevel(), player);
            helper.assertTrue(Math.abs(drained - 3) < 0.01 && Math.abs(before - player.getHealth() - 3) < 0.01, "3 per tick, through invulnerability; drained " + drained);
            player.invulnerableTime = 20;
            helper.assertTrue(boss.ray(helper.getLevel(), player) > 0, "Every tick, invulnerability or not");
            helper.assertTrue(boss.getHealth() >= 105.9F, "He heals by what he drains, now " + boss.getHealth());
            boss.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "boss_update_doppelganger")
    public static void theFallenComeBackAsDoppelgangers(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = rocket(helper, new BlockPos(32, 2, 32));
        var player = ElectroniteGameTests.player(helper, new BlockPos(40, 2, 32));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        boss.remember(player);
        helper.assertTrue(boss.remembered() == 1, "He remembers the player he killed");
        int spawned = boss.spawnDoppelgangers(level, player);
        var copies = level.getEntitiesOfClass(DoppelgangerEntity.class, new AABB(boss.blockPosition()).inflate(8));
        helper.assertTrue(spawned == 1 && copies.size() == 1, "In the next fight their shadow comes back");
        var copy = copies.get(0);
        helper.assertTrue(player.getUUID().equals(copy.original()) && copy.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE)
                && copy.getMainHandItem().is(Items.IRON_SWORD) && copy.hasEffect(BossUpdate.NECROMANCY) && DryoskelRules.serves(copy, boss),
                "With their face, armour and weapon, marked by his necromancy and fighting for him");
        helper.assertTrue(boss.spawnDoppelgangers(level, player) == 0, "Never two shadows of the same player at once");
        copy.discard(); boss.discard(); player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "boss_update_portal")
    public static void shadowPortalComesUpBehindHisPrey(GameTestHelper helper) {
        floor(helper);
        var boss = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), new BlockPos(8, 2, 8));
        var player = ElectroniteGameTests.player(helper, new BlockPos(50, 2, 50));
        player.setYRot(0);
        helper.runAfterDelay(2, () -> {
            boss.setTarget(player);
            boss.begin(RocketTyrantEntity.PORTAL, 160);
            helper.runAfterDelay(RocketTyrantEntity.PORTAL_JUMP + 3, () -> {
                helper.assertTrue(boss.distanceTo(player) < 5, "He rose right behind his prey, " + boss.distanceTo(player) + " away");
                boss.discard(); player.discard(); helper.succeed();
            });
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
        helper.assertTrue(!level.getBlockState(seal).getValue(SealedRockBlock.SEALED) && !level.getBlockState(seal.below()).getValue(BlackFireRuneBlock.LIT), "The seal breaks and the runes go dark");
        helper.assertTrue(SealedRockBlock.unseal(level, seal, player) == null, "A broken seal never frees another");
        rocket.discard(); player.discard(); helper.succeed();
    }
}
