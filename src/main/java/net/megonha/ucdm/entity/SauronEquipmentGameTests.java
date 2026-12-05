package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.ExtinctionBladeItem;
import net.megonha.ucdm.item.SauronEquipment;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SauronEquipmentGameTests {
    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name); }
    private static void equip(net.minecraft.world.entity.LivingEntity entity) {
        entity.setItemSlot(EquipmentSlot.HEAD, new ItemStack(UCDM.SAURON_HELMET.get()));
        entity.setItemSlot(EquipmentSlot.CHEST, new ItemStack(UCDM.SAURON_CHESTPLATE.get()));
        entity.setItemSlot(EquipmentSlot.LEGS, new ItemStack(UCDM.SAURON_LEGGINGS.get()));
        entity.setItemSlot(EquipmentSlot.FEET, new ItemStack(UCDM.SAURON_BOOTS.get()));
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "sauron_equipment_attributes")
    public static void armorHasTripleNetheriteStatsAndCannotOxidize(GameTestHelper helper) {
        var mob = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(32, 2, 32)); mob.setNoAi(true);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0); equip(mob);
        helper.runAtTickTime(3, () -> {
            helper.assertTrue(mob.getArmorValue() == 60 && mob.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 36
                    && mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Full Sauron armor must provide 60 armor, 36 toughness and 1 knockback resistance");
            for (var stack : mob.getArmorSlots()) helper.assertTrue(stack.has(DataComponents.UNBREAKABLE)
                    && !stack.isDamageableItem() && !PrimordialOxidation.metallic(stack), "Sauron armor must be unbreakable and exempt from oxidation");
            PrimordialOxidation.armor(mob);
            helper.assertTrue(mob.getItemBySlot(EquipmentSlot.CHEST).is(UCDM.SAURON_CHESTPLATE.get()), "Oxidation must preserve Sauron equipment");
            helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "sauron_equipment_recipes")
    public static void ingotSwordAndSmithingRecipesPreserveEnchantments(GameTestHelper helper) {
        var level = helper.getLevel(); var lookup = level.registryAccess();
        var ingot = (ShapelessRecipe) level.getRecipeManager().byKey(id("sauron_ingot")).orElseThrow().value();
        var ingredients = List.of(new ItemStack(UCDM.SAURON_SCALE.get()), new ItemStack(Items.NETHERITE_INGOT),
                new ItemStack(UCDM.SAURON_SCALE.get()), new ItemStack(Items.NETHERITE_INGOT),
                new ItemStack(UCDM.SAURON_SCALE.get()), new ItemStack(Items.NETHERITE_INGOT),
                new ItemStack(UCDM.SAURON_SCALE.get()), new ItemStack(Items.NETHERITE_INGOT), ItemStack.EMPTY);
        var input = CraftingInput.of(3, 3, ingredients);
        helper.assertTrue(ingot.matches(input, level) && ingot.assemble(input, lookup).is(UCDM.SAURON_INGOT.get()), "Four scales and four netherite ingots must craft one Sauron ingot shapelessly");
        var bladeRecipe = (ShapedRecipe) level.getRecipeManager().byKey(id("extinction_blade")).orElseThrow().value();
        var swordInput = CraftingInput.of(3, 3, List.of(ItemStack.EMPTY, new ItemStack(UCDM.SAURON_INGOT.get()), new ItemStack(UCDM.SAURON_INGOT.get()),
                ItemStack.EMPTY, new ItemStack(UCDM.SAURON_INGOT.get()), new ItemStack(UCDM.SAURON_INGOT.get()),
                new ItemStack(Items.NETHERITE_INGOT), ItemStack.EMPTY, ItemStack.EMPTY));
        helper.assertTrue(bladeRecipe.matches(swordInput, level), "Extinction Blade must use the requested upper-right 2x2 and lower-left netherite pattern");
        var sword = bladeRecipe.assemble(swordInput, lookup);
        var enchantments = lookup.lookupOrThrow(Registries.ENCHANTMENT);
        helper.assertTrue(sword.getEnchantments().getLevel(enchantments.getOrThrow(Enchantments.FIRE_ASPECT)) == 1
                && sword.getEnchantments().getLevel(enchantments.getOrThrow(Enchantments.KNOCKBACK)) == 5, "Crafted blade must already carry Fire Aspect I and Knockback V");
        var bases = List.of(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);
        var outputs = List.of(UCDM.SAURON_HELMET.get(), UCDM.SAURON_CHESTPLATE.get(), UCDM.SAURON_LEGGINGS.get(), UCDM.SAURON_BOOTS.get());
        var names = List.of("sauron_helmet", "sauron_chestplate", "sauron_leggings", "sauron_boots");
        for (int i = 0; i < 4; i++) {
            var recipe = (SmithingTransformRecipe) level.getRecipeManager().byKey(id(names.get(i))).orElseThrow().value();
            var base = new ItemStack(bases.get(i)); base.setDamageValue(100); base.set(DataComponents.CUSTOM_NAME, Component.literal("Test armor"));
            base.enchant(enchantments.getOrThrow(Enchantments.PROTECTION), 4);
            var smithing = new SmithingRecipeInput(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), base, new ItemStack(UCDM.SAURON_INGOT.get()));
            helper.assertTrue(recipe.matches(smithing, level), "Smithing must accept the same netherite upgrade template");
            var output = recipe.assemble(smithing, lookup);
            helper.assertTrue(output.is(outputs.get(i)) && output.getDamageValue() == 0 && !output.isDamageableItem()
                    && output.getHoverName().getString().equals("Test armor")
                    && output.getEnchantments().getLevel(enchantments.getOrThrow(Enchantments.PROTECTION)) == 4,
                    "Smithing must preserve names/enchantments and produce undamaged unbreakable armor");
        }
        helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "sauron_equipment_protection")
    public static void chestProtectsWearerAndDroppedGearSurvivesFireAndExplosions(GameTestHelper helper) {
        var player = NaturalReputationGameTests.player(helper); player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(UCDM.SAURON_CHESTPLATE.get()));
        helper.assertTrue(!player.hurt(player.damageSources().lava(), 100) && !player.hurt(player.damageSources().onFire(), 100)
                && !player.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE), "Chestplate must prevent fire damage without a potion effect");
        var items = List.of(UCDM.SAURON_HELMET.get(), UCDM.SAURON_CHESTPLATE.get(), UCDM.SAURON_LEGGINGS.get(), UCDM.SAURON_BOOTS.get(), UCDM.EXTINCTION_BLADE.get());
        for (var item : items) {
            var drop = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), player.getX() + 6, player.getY(), player.getZ(), new ItemStack(item));
            helper.getLevel().addFreshEntity(drop);
            helper.assertTrue(!drop.hurt(drop.damageSources().lava(), 100) && !drop.hurt(drop.damageSources().explosion(null, null), 100)
                    && drop.isAlive(), "Dropped Sauron equipment must resist lava and explosion damage"); drop.discard();
        }
        player.discard(); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "sauron_lava_walk")
    public static void bootsCreateCollisionOnLavaWithoutChangingTerrain(GameTestHelper helper) {
        for (int x = 28; x <= 40; x++) for (int z = 28; z <= 36; z++) {
            helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE); helper.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
        }
        var player = NaturalReputationGameTests.player(helper); player.setItemSlot(EquipmentSlot.FEET, new ItemStack(UCDM.SAURON_BOOTS.get()));
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 32))));
        helper.assertTrue(player.canStandOnFluid(Blocks.LAVA.defaultBlockState().getFluidState()), "Sauron boots must enable vanilla fluid-surface collision");
        player.move(MoverType.SELF, new Vec3(0, -1, 0));
        double surfaceY = helper.absolutePos(new BlockPos(32, 1, 32)).getY() + 8.0 / 9.0;
        helper.assertTrue(Math.abs(player.getY() - surfaceY) < 0.001 && SauronEquipment.onLavaSurface(player), "Boots must stop the player on top of lava instead of sinking");
        helper.assertTrue(!player.hurt(player.damageSources().lava(), 100), "Surface walking must not burn the boots' wearer");
        player.move(MoverType.SELF, new Vec3(1, 0, 0)); player.move(MoverType.SELF, new Vec3(0, -0.1, 0));
        helper.assertTrue(Math.abs(player.getY() - surfaceY) < 0.001, "Walking horizontally must maintain lava support");
        helper.assertBlockPresent(Blocks.LAVA, new BlockPos(32, 1, 32));
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        helper.assertTrue(!player.canStandOnFluid(Blocks.LAVA.defaultBlockState().getFluidState()), "Removing boots must restore ordinary lava behavior");
        player.discard(); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "sauron_blade_combat")
    public static void bladeProvidesDamageSpeedReachAndCannotRust(GameTestHelper helper) {
        var player = NaturalReputationGameTests.player(helper);
        var sword = ExtinctionBladeItem.enchantedStack(helper.getLevel().registryAccess()); player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        for (int i = 0; i < 25; i++) player.doTick();
        helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == 50
                && Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - 1.4) < 0.00001
                && player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 8, "Blade must provide 50 damage, 1.4 attack speed and 5 extra entity reach");
        helper.assertTrue(!sword.isDamageableItem() && !PrimordialOxidation.metallic(sword), "Blade must be indestructible and excluded from rust");
        PrimordialOxidation.weapon(player); helper.assertTrue(player.getMainHandItem().is(UCDM.EXTINCTION_BLADE.get()), "Zasworder must not convert the blade");
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(38, 2, 32)); target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); target.setHealth(200);
        player.attack(target);
        helper.assertTrue(Math.abs(target.getHealth() - 150) < 0.001 && target.isOnFire() && target.getDeltaMovement().lengthSqr() > 1,
                "Actual attacks must deal 50, ignite the target and apply strong knockback");
        player.discard(); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "sauron_scale_drop")
    public static void sauronDropsEighteenToTwentySevenScalesAndAnEye(GameTestHelper helper) {
        var boss = helper.spawn(UCDM.SAURON.get(), new BlockPos(32, 2, 32)); boss.setNoAi(true);
        boss.hurt(helper.getLevel().damageSources().genericKill(), 1000000);
        var drops = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, boss.getBoundingBox().inflate(3));
        int scales = drops.stream().filter(drop -> drop.getItem().is(UCDM.SAURON_SCALE.get())).mapToInt(drop -> drop.getItem().getCount()).sum();
        int eyes = drops.stream().filter(drop -> drop.getItem().is(UCDM.SAURON_EYE.get())).mapToInt(drop -> drop.getItem().getCount()).sum();
        helper.assertTrue(scales >= 18 && scales <= 27 && eyes == 1, "Sauron must drop 18-27 scales in addition to its eye"); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "sauron_volcanic_panic")
    public static void volcanicPanicRequiresAllFourPiecesAndTheBlade(GameTestHelper helper) {
        var player = NaturalReputationGameTests.player(helper);
        var advancement = helper.getLevel().getServer().getAdvancements().get(id("volcanic_panic"));
        helper.assertTrue(advancement != null, "Volcanic Panic advancement must load");
        equip(player); CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), player.getItemBySlot(EquipmentSlot.CHEST));
        helper.assertTrue(!player.getAdvancements().getOrStartProgress(advancement).isDone(), "Armor alone must not complete the challenge");
        var blade = ExtinctionBladeItem.enchantedStack(helper.getLevel().registryAccess()); player.getInventory().setItem(0, blade);
        CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), blade);
        helper.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(), "Full armor plus blade must complete Volcanic Panic");
        player.discard(); helper.succeed();
    }
}
