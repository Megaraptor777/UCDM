package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.FlippersItem;
import net.megonha.ucdm.structure.WorksBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Bogaras's bite, its shock and what feeds it, and the flippers made of its membrane. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BogarasGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 40; x++) for (int z = 1; z < 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static BogarasEntity bogaras(GameTestHelper helper, int x, int z) {
        BogarasEntity beast = helper.spawnWithNoFreeWill(UCDM.BOGARAS.get(), new BlockPos(x, 2, z)); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, int x, int z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new BlockPos(x, 2, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); mob.setHealth(200); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "bogaras_bite")
    public static void theBiteAndItsShockBothHurt(GameTestHelper helper) {
        floor(helper);
        BogarasEntity beast = bogaras(helper, 20, 10); Mob pig = victim(helper, EntityType.PIG, 20, 13);
        beast.setTarget(pig); beast.startBite(pig);
        helper.runAfterDelay(BogarasEntity.SNAP - 2, () -> helper.assertTrue(pig.getHealth() == 200, "Nothing hurts before the jaws close, health " + pig.getHealth()));
        helper.runAfterDelay(BogarasEntity.SNAP + 4, () -> {
            float lost = 200 - pig.getHealth();
            helper.assertTrue(lost >= 22 && lost <= 24, "The bite (16) and the shock (6) both hurt, lost " + lost);
            helper.assertTrue(Paralysis.paralyzed(pig) && pig.hasEffect(MobEffects.POISON) && beast.charges() == BogarasEntity.MAX_CHARGES - 1, "and it paralyses, poisons and spends a charge");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "bogaras_dodge")
    public static void steppingAsideDodgesTheBite(GameTestHelper helper) {
        floor(helper);
        BogarasEntity beast = bogaras(helper, 20, 10); Mob pig = victim(helper, EntityType.PIG, 20, 13);
        beast.setTarget(pig); beast.startBite(pig);
        helper.runAfterDelay(BogarasEntity.COMMIT + 1, () -> pig.setPos(pig.getX() + 5, pig.getY(), pig.getZ()));
        helper.runAfterDelay(BogarasEntity.SNAP + 4, () -> {
            helper.assertTrue(pig.getHealth() == 200 && !Paralysis.paralyzed(pig), "Out of its way, neither the bite nor the shock lands, health " + pig.getHealth());
            helper.assertTrue(beast.charges() == BogarasEntity.MAX_CHARGES - 1, "and the charge is wasted");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "bogaras_steady")
    public static void nobodyIsParalysedTwiceInARow(GameTestHelper helper) {
        floor(helper);
        BogarasEntity beast = bogaras(helper, 20, 10), other = bogaras(helper, 26, 10); Mob pig = victim(helper, EntityType.PIG, 23, 16);
        beast.shock(pig);
        helper.assertTrue(Paralysis.paralyzed(pig), "The first shock paralyses");
        helper.runAfterDelay(60, () -> {
            float before = pig.getHealth(); other.shock(pig);
            helper.assertTrue(!Paralysis.paralyzed(pig), "Not again so soon, by any Bogaras");
            helper.assertTrue(pig.getHealth() <= before - 6, "though it still hurts");
        });
        helper.runAfterDelay(BogarasEntity.PARALYSIS + BogarasEntity.PARALYSIS_REST + 5, () -> { beast.shock(pig); helper.assertTrue(Paralysis.paralyzed(pig), "Four seconds after it wore off it can again"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "bogaras_walls")
    public static void theShockStopsAtWallsAndAtItsRing(GameTestHelper helper) {
        floor(helper);
        for (int x = 8; x <= 32; x++) for (int z = 8; z <= 32; z++) for (int y = 2; y <= 6; y++)
            helper.setBlock(new BlockPos(x, y, z), x == 8 || x == 32 || z == 8 || z == 32 || x == 22 ? Blocks.STONE : Blocks.WATER);
        BogarasEntity beast = bogaras(helper, 19, 20);
        Mob near = victim(helper, EntityType.PIG, 15, 20), behind = victim(helper, EntityType.PIG, 24, 20), far = victim(helper, EntityType.PIG, 11, 20);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(beast.isInWater() && beast.conducts(near), "The water carries it to whoever is inside the ring");
            helper.assertTrue(!beast.conducts(behind), "not through a wall"); helper.assertTrue(!beast.conducts(far), "nor beyond the ring");
            beast.shock(null);
            helper.assertTrue(near.getHealth() < 200 && behind.getHealth() == 200 && far.getHealth() == 200, "The discharge does what the ring says");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "bogaras_bank")
    public static void itClimbsOutOfTheWaterAfterItsPrey(GameTestHelper helper) {
        for (int x = 8; x <= 32; x++) for (int z = 4; z <= 36; z++) for (int y = 1; y <= 6; y++)
            helper.setBlock(new BlockPos(x, y, z), y == 1 || x == 8 || x == 32 || z == 4 || z > 18 ? Blocks.STONE : y < 6 ? Blocks.WATER : Blocks.AIR);
        BogarasEntity beast = helper.spawn(UCDM.BOGARAS.get(), new BlockPos(20, 3, 9));
        Mob pig = victim(helper, EntityType.PIG, 20, 28); pig.setPos(pig.getX(), helper.absolutePos(new BlockPos(20, 7, 28)).getY(), pig.getZ());
        helper.onEachTick(() -> beast.setTarget(pig));
        helper.succeedWhen(() -> helper.assertTrue(!beast.isInWater() && pig.getHealth() < 200, "It heaves itself onto the bank and bites, at " + helper.relativePos(beast.blockPosition())));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "bogaras_feed")
    public static void lightningAndCoilsFeedIt(GameTestHelper helper) {
        floor(helper);
        BogarasEntity struck = bogaras(helper, 6, 6), fed = bogaras(helper, 20, 6), hungry = bogaras(helper, 34, 6);
        helper.setBlock(new BlockPos(20, 2, 9), WorksBlocks.ELECTRIC_COIL.get());
        for (BogarasEntity beast : new BogarasEntity[]{struck, fed, hungry}) for (int i = 0; i < 4; i++) beast.shock(null);
        helper.assertTrue(struck.charges() == 0, "Three charges and no more");
        var bolt = EntityType.LIGHTNING_BOLT.create(helper.getLevel()); struck.thunderHit(helper.getLevel(), bolt);
        helper.assertTrue(struck.charges() == BogarasEntity.MAX_CHARGES && !struck.isOnFire() && !struck.hurt(helper.getLevel().damageSources().lightningBolt(), 5) && struck.getHealth() == struck.getMaxHealth(), "Lightning fills it up and does not hurt it");
        helper.runAfterDelay(48, () -> {
            helper.assertTrue(fed.charges() >= 1, "By a coil it recharges in no time"); helper.assertTrue(hungry.charges() == 0, "but not on its own"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "bogaras_flippers")
    public static void flippersSwimFasterAndInsulate(GameTestHelper helper) {
        floor(helper);
        for (int x : new int[]{10, 20}) for (BlockPos pos : BlockPos.betweenClosed(x - 1, 1, 9, x + 1, 1, 11)) helper.setBlock(pos, WorksBlocks.ELECTRIC_COIL.get());
        Mob insulated = victim(helper, EntityType.HUSK, 10, 10), bare = victim(helper, EntityType.HUSK, 20, 10);
        insulated.setItemSlot(EquipmentSlot.FEET, new ItemStack(FlippersItem.FLIPPERS.get()));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(bare.getHealth() < 200 && insulated.getHealth() == 200, "Only the bare feet are shocked, health " + bare.getHealth() + " and " + insulated.getHealth());
            double swim = insulated.getAttributeValue(NeoForgeMod.SWIM_SPEED);
            helper.assertTrue(Math.abs(swim - bare.getAttributeValue(NeoForgeMod.SWIM_SPEED) * (1 + FlippersItem.SWIM)) < 1e-6, "They swim 60% faster, " + swim);
            var recipe = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "bogaras_flippers"));
            helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(FlippersItem.FLIPPERS.get()), "They are crafted from its membrane");
            helper.succeed();
        });
    }
}
