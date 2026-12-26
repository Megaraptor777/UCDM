package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Sukito: when its ice leaves its hand and whether it hits, the distance it keeps, its punches, its death, and its oranges. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SukitoGameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); pig.setHealth(1000);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return pig;
    }
    private static float lost(Mob mob) { return mob.getMaxHealth() - mob.getHealth(); }
    private static List<IceCubeEntity> ice(GameTestHelper helper, SukitoEntity sukito, double far) { return helper.getLevel().getEntitiesOfClass(IceCubeEntity.class, sukito.getBoundingBox().inflate(far)); }

    /** The old throw fell short from 15 blocks on. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "sukito_aim")
    public static void itsIceReachesFarTargets(GameTestHelper helper) {
        floor(helper);
        int[] far = {6, 10, 15, 20};
        Pig[] pigs = new Pig[far.length];
        for (int i = 0; i < far.length; i++) {
            SukitoEntity sukito = helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(8 + i * 14, 2, 10));
            sukito.setYRot(0); sukito.yBodyRot = 0;
            pigs[i] = pig(helper, new BlockPos(8 + i * 14, 2, 10 + far[i]));
            for (int k = 0; k < 6; k++) { pigs[i].invulnerableTime = 0; Pig target = pigs[i]; helper.runAfterDelay(1 + k * 11, () -> { target.setDeltaMovement(Vec3.ZERO); sukito.throwIce(target); }); }
        }
        helper.runAfterDelay(78, () -> {
            for (int i = 0; i < far.length; i++) helper.assertTrue(lost(pigs[i]) >= 3 * IceCubeEntity.DAMAGE, "From " + far[i] + " blocks most of its ice hits, but only " + lost(pigs[i]) + " damage of 30");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "sukito_throw")
    public static void theIceLeavesItsHandWhenItLetsGo(GameTestHelper helper) {
        floor(helper);
        SukitoEntity sukito = helper.spawn(UCDM.SUKITO.get(), new BlockPos(30, 2, 20));
        Pig prey = pig(helper, new BlockPos(30, 2, 30));
        int[] since = {-1};
        helper.onEachTick(() -> {
            if (since[0] >= 100) return;
            sukito.setTarget(prey);
            if (sukito.action() == SukitoEntity.THROW) since[0]++; else if (since[0] >= 0) helper.fail("The throw ended after " + since[0] + " ticks without ice");
            List<IceCubeEntity> cubes = ice(helper, sukito, 4);
            if (cubes.isEmpty()) return;
            helper.assertTrue(Math.abs(since[0] - SukitoEntity.RELEASE) <= 1, "The ice flies when the hand lets go, not " + since[0] + " ticks in");
            helper.assertTrue(cubes.get(0).getY() > sukito.getY() + 0.9, "It leaves from the hand, not from " + (cubes.get(0).getY() - sukito.getY()));
            since[0] = 100;
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "sukito_distance")
    public static void itKeepsItsDistance(GameTestHelper helper) {
        floor(helper);
        SukitoEntity sukito = helper.spawn(UCDM.SUKITO.get(), new BlockPos(30, 2, 12)), near = helper.spawn(UCDM.SUKITO.get(), new BlockPos(12, 2, 44));
        Pig prey = pig(helper, new BlockPos(30, 2, 32)), close = pig(helper, new BlockPos(12, 2, 50));
        int[] ticks = {0, 0, 0, 0};
        helper.onEachTick(() -> {
            sukito.setTarget(prey); near.setTarget(close);
            if (sukito.action() >= SukitoEntity.PUNCH_R || near.action() >= SukitoEntity.PUNCH_R) helper.fail("It punches from afar");
            if (++ticks[0] <= 120) return;
            ticks[1]++;
            if (sukito.distanceTo(prey) >= 6 && sukito.distanceTo(prey) <= 13) ticks[2]++;
            if (near.distanceTo(close) >= 6.5) ticks[3]++;
            if (ticks[1] < 280) return;
            helper.assertTrue(ticks[2] > 265, "It stays 7 to 12 blocks away, but only for " + ticks[2] + " of 280 ticks (now " + sukito.distanceTo(prey) + ")");
            helper.assertTrue(ticks[3] > 230, "Six blocks away it backs off, but it was far enough only for " + ticks[3] + " of 280 ticks (now " + near.distanceTo(close) + ")");
            helper.assertTrue(lost(prey) >= 10, "Meanwhile its ice hits: " + lost(prey));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "sukito_punch")
    public static void upCloseItPunchesWithEachArm(GameTestHelper helper) {
        floor(helper);
        SukitoEntity sukito = helper.spawn(UCDM.SUKITO.get(), new BlockPos(30, 2, 30));
        Pig prey = pig(helper, new BlockPos(30, 2, 31));
        int[] state = {SukitoEntity.NONE, 0, 0, 0};   // the last action, ticks into it, right and left punches that landed
        float[] was = {0};
        helper.onEachTick(() -> {
            sukito.setTarget(prey); prey.setDeltaMovement(Vec3.ZERO);
            int action = sukito.action();
            helper.assertTrue(action != SukitoEntity.THROW, "It does not throw at whoever is on top of it");
            state[1] = action == state[0] ? state[1] + 1 : 0; state[0] = action;
            if (lost(prey) > was[0]) {
                helper.assertTrue(lost(prey) - was[0] == 7, "Its punch does 7, not " + (lost(prey) - was[0]));
                helper.assertTrue(action != SukitoEntity.NONE && Math.abs(state[1] - SukitoEntity.PUNCH_HITS) <= 1, "The damage comes when the fist lands, not " + state[1] + " ticks in");
                was[0] = lost(prey);
                state[action]++;
            }
            if (state[SukitoEntity.PUNCH_R] >= 2 && state[SukitoEntity.PUNCH_L] >= 2) helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "sukito_death")
    public static void deadItPoursOutBeforeItGoes(GameTestHelper helper) {
        floor(helper);
        SukitoEntity sukito = helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(30, 2, 30));
        sukito.kill();
        helper.runAfterDelay(SukitoEntity.BODY_GONE, () -> helper.assertTrue(!sukito.isRemoved(), "Its puddle is still there"));
        helper.runAfterDelay(SukitoEntity.GONE + 3, () -> { helper.assertTrue(sukito.isRemoved(), "It is gone in the end"); helper.succeed(); });
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "sukito_orange")
    public static void itsOrangesMakeJuice(GameTestHelper helper) {
        ItemStack orange = new ItemStack(UCDM.ORANGE.get());
        helper.assertTrue(orange.getFoodProperties(null) != null && orange.getFoodProperties(null).nutrition() == 4, "An orange is eaten");
        var input = CraftingInput.of(2, 2, List.of(orange.copy(), orange.copy(), orange.copy(), new ItemStack(Items.GLASS_BOTTLE)));
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input, helper.getLevel().registryAccess()).is(UCDM.ORANGE_JUICE.get()), "Three oranges and a bottle make orange juice");
        var loot = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "entities/sukito")));
        SukitoEntity sukito = helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(1, 2, 1));
        int found = 0;
        for (int i = 0; i < 200; i++) for (ItemStack stack : loot.getRandomItems(new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, sukito).withParameter(LootContextParams.ORIGIN, sukito.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().generic()).create(LootContextParamSets.ENTITY))) if (stack.is(UCDM.ORANGE.get())) found += stack.getCount();
        helper.assertTrue(found > 140 && found < 260, "It drops one orange on average, got " + found + " in 200");
        helper.succeed();
    }
}
