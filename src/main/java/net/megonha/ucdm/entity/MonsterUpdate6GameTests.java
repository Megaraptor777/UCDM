package net.megonha.ucdm.entity;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Monster Update VI (Heavy Impact): the Anker and the Stonestake, the Anker Mace and the grappling hook. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterUpdate6GameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000); pig.setHealth(5000);
        return pig;
    }
    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }
    private static boolean stats(LivingEntity mob, double health, double damage, double armor, double speed) {
        return mob.getMaxHealth() == health && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage && mob.getAttributeValue(Attributes.ARMOR) == armor
                && Math.abs(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1e-6 && mob.getAttributeValue(Attributes.STEP_HEIGHT) == 1;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster6_attributes")
    public static void attributesSizesAndArmour(GameTestHelper helper) {
        floor(helper);
        var anker = helper.spawnWithNoFreeWill(MonsterUpdate6.ANKER.get(), new BlockPos(12, 2, 12));
        var stone = helper.spawnWithNoFreeWill(MonsterUpdate6.STONESTAKE.get(), new BlockPos(40, 2, 12));
        var banana = helper.spawnWithNoFreeWill(MonsterUpdate3.BANANOSAURUS.get(), new BlockPos(32, 2, 44));
        helper.assertTrue(stats(anker, 140, 21, 30, 0.3), "Anker: 140 health, 21 damage, 30 armour, 0.3 speed, steps of 1");
        helper.assertTrue(stats(stone, 110, 20, 12, 0.37), "Stonestake: 110 health, 20 damage, 12 armour, 0.37 speed, steps of 1");
        double ratio = 84.1 * MonsterUpdate6.ANKER_SCALE / (85.4 * 2.8);   // the models' lengths, as drawn
        helper.assertTrue(ratio > 0.85 && ratio < 0.95, "The Anker is about 10% shorter than the Bananosaurus, got " + ratio);
        helper.assertTrue(anker.getParts().length == 4 && anker.getParts()[0].getId() == anker.getId() + 1, "Its head and tail have hitboxes of their own");
        var pig = pig(helper, new BlockPos(30, 2, 30));
        helper.assertTrue(!anker.hurt(helper.getLevel().damageSources().thrown(pig, null), 50) && anker.getHealth() == 140, "Projectiles glance off the Anker");
        helper.assertTrue(!stone.hurt(helper.getLevel().damageSources().thrown(pig, null), 50) && stone.getHealth() == 110, "Projectiles glance off the Stonestake");
        helper.assertTrue(anker.isFood(new ItemStack(Items.HAY_BLOCK)) && stone.isFood(new ItemStack(Items.HAY_BLOCK)), "Both breed with hay bales");
        for (var mob : new Mob[]{anker, stone, banana, pig}) mob.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster6_anker")
    public static void ankerToleratesWhoFedItAndSwingsItsClub(GameTestHelper helper) {
        floor(helper);
        var anker = helper.spawnWithNoFreeWill(MonsterUpdate6.ANKER.get(), new BlockPos(32, 2, 32));
        ServerPlayer player = player(helper, "ucdm_anker_friend");
        player.moveTo(anker.getX() + 3, anker.getY(), anker.getZ());
        helper.assertTrue(anker.tooClose(player), "A stranger this close is attacked");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HAY_BLOCK, 4));
        anker.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(anker.trusts(player) && !anker.tooClose(player), "Fed hay, it lets that player come close");
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(36, 2, 32));
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(32, 2, 36));
        helper.assertTrue(anker.tooClose(zombie) && !anker.tooClose(cow), "Monsters that come close are attacked; animals are left alone");
        zombie.discard(); cow.discard();
        anker.discard();
        helper.succeed();
    }

    private static AnkerEntity ankerFacingSouth(GameTestHelper helper, BlockPos pos) {
        var anker = helper.spawnWithNoFreeWill(MonsterUpdate6.ANKER.get(), pos);
        anker.setYRot(0); anker.yBodyRot = 0; anker.yHeadRot = 0;
        return anker;
    }
    private static float lost(LivingEntity pig) { return 5000 - pig.getHealth(); }

    /** The whirl goes all the way round and hits each once; it never touches another Anker nor what is out of reach. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "monster6_anker_spin")
    public static void ankerWhirlsItsClubAllAround(GameTestHelper helper) {
        floor(helper);
        var anker = ankerFacingSouth(helper, new BlockPos(32, 2, 32));
        Pig[] around = {pig(helper, new BlockPos(32, 2, 38)), pig(helper, new BlockPos(38, 2, 32)), pig(helper, new BlockPos(32, 2, 26))};
        var far = pig(helper, new BlockPos(32, 2, 50));
        var kin = helper.spawnWithNoFreeWill(MonsterUpdate6.ANKER.get(), new BlockPos(26, 2, 32));
        anker.startAttack(AnkerEntity.SPIN, null);
        helper.runAfterDelay(10, () -> { for (Pig pig : around) helper.assertTrue(lost(pig) == 0, "Nothing is hit before the club comes round"); });
        helper.runAfterDelay(45, () -> {
            for (Pig pig : around) helper.assertTrue(lost(pig) >= AnkerEntity.TAIL_DAMAGE && lost(pig) < 2 * AnkerEntity.TAIL_DAMAGE, "The club hits each once, for 30; lost " + lost(pig));
            helper.assertTrue(far.getHealth() == 5000, "Nothing beyond its reach");
            helper.assertTrue(kin.getHealth() == kin.getMaxHealth(), "Never another Anker");
            helper.assertTrue(anker.attack() == 0, "And then it is over");
            helper.succeed();
        });
    }

    /** Each blow lands on its own tick and only where the model strikes. */
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "monster6_anker_blows")
    public static void ankerStrikesWhereItsBodyDoes(GameTestHelper helper) {
        floor(helper);
        int[] kinds = {AnkerEntity.HEADBUTT, AnkerEntity.CLAW, AnkerEntity.SMASH, AnkerEntity.SWIPE};
        // Where the target stands (its left/right, ahead) for each blow; the smash is behind and the swipe at its left side.
        int[][] at = {{0, 5}, {0, 3}, {0, -7}, {5, -4}};
        BlockPos[] places = {new BlockPos(12, 2, 14), new BlockPos(48, 2, 14), new BlockPos(12, 2, 48), new BlockPos(46, 2, 48)};
        Pig[] pigs = new Pig[4], safe = new Pig[4];
        for (int i = 0; i < 4; i++) {
            var anker = ankerFacingSouth(helper, places[i]);
            pigs[i] = pig(helper, places[i].offset(at[i][0], 0, at[i][1]));
            safe[i] = pig(helper, places[i].offset(-at[i][0], 0, -at[i][1]));   // on the opposite side
            anker.setTarget(pigs[i]);
            anker.startAttack(kinds[i], pigs[i]);
        }
        helper.runAfterDelay(9, () -> { for (Pig pig : pigs) helper.assertTrue(lost(pig) == 0, "The blow has not landed yet"); });
        helper.runAfterDelay(30, () -> {
            for (int i = 0; i < 4; i++) {
                float least = i < 2 ? 21 : AnkerEntity.TAIL_DAMAGE;
                helper.assertTrue(lost(pigs[i]) >= least && lost(pigs[i]) < least * 2, "Blow " + kinds[i] + " hits once for " + least + ", lost " + lost(pigs[i]));
                helper.assertTrue(lost(safe[i]) == 0, "Blow " + kinds[i] + " spares the other side, lost " + lost(safe[i]));
            }
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster6_stonestake")
    public static void stonestakeHornGrowsAndSmashesThroughStone(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        var stone = helper.spawnWithNoFreeWill(MonsterUpdate6.STONESTAKE.get(), new BlockPos(20, 2, 32));
        helper.assertTrue(stone.horn() == 1 && stone.hornDamage() == 1, "The horn starts at its normal size");
        stone.grow();
        helper.assertTrue(stone.horn() == 2 && stone.hornDamage() == 1.5F, "Twice the size: 1.5 times the damage");
        stone.grow();
        helper.assertTrue(stone.horn() == 3 && stone.hornDamage() == 2F, "Three times: double the damage");
        stone.grow();
        helper.assertTrue(stone.horn() == 3, "Never more than three times");
        var pig = pig(helper, new BlockPos(23, 2, 32));
        helper.assertTrue(stone.doHurtTarget(pig) && 5000 - pig.getHealth() >= 40 && pig.getDeltaMovement().horizontalDistance() > 2, "40 damage with the grown horn, and flung far away");
        pig.discard();
        // A wall of stone, deepslate and obsidian ahead: the first two give way.
        Vec3 east = new Vec3(1, 0, 0);
        BlockPos at = BlockPos.containing(stone.position()).offset(3, 0, 0);
        BlockPos rel = new BlockPos(at.getX() - helper.absolutePos(BlockPos.ZERO).getX(), at.getY() - helper.absolutePos(BlockPos.ZERO).getY(), at.getZ() - helper.absolutePos(BlockPos.ZERO).getZ());
        helper.setBlock(rel.above(), Blocks.STONE); helper.setBlock(rel.above(2), Blocks.DEEPSLATE); helper.setBlock(rel.above(3), Blocks.OBSIDIAN);
        stone.horn(1);
        stone.smash(level, east);
        helper.assertBlockPresent(Blocks.AIR, rel.above()); helper.assertBlockPresent(Blocks.AIR, rel.above(2));
        helper.assertBlockPresent(Blocks.OBSIDIAN, rel.above(3));
        // A tree in the way comes down.
        helper.setBlock(rel.above(3), Blocks.AIR);
        for (int y = 1; y <= 6; y++) helper.setBlock(rel.above(y), Blocks.OAK_LOG);
        stone.smash(level, east);
        helper.assertBlockPresent(Blocks.AIR, rel.above(6));
        stone.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "monster6_mace")
    public static void ankerMaceHitsHarderAndLastsTwiceAsLong(GameTestHelper helper) {
        ItemStack mace = new ItemStack(MonsterUpdate6.ANKER_MACE.get());
        double[] damage = {0};
        mace.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> { if (attribute.is(Attributes.ATTACK_DAMAGE)) damage[0] += modifier.amount(); });
        helper.assertTrue(damage[0] + 1 == 11 && mace.getMaxDamage() == 1000 && new ItemStack(Items.MACE).getMaxDamage() == 500, "11 damage (6 for a mace) and 1000 uses (500)");
        ItemStack old = new ItemStack(Items.MACE);
        old.set(DataComponents.CUSTOM_NAME, Component.literal("Velha"));
        List<ItemStack> grid = new ArrayList<>();
        grid.add(old);
        for (int i = 0; i < 8; i++) grid.add(new ItemStack(MonsterUpdate6.CLUB_FRAGMENT.get()));
        CraftingInput input = CraftingInput.of(3, 3, grid);
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "A mace and eight club fragments make an Anker Mace");
        ItemStack made = recipe.get().value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(made.is(MonsterUpdate6.ANKER_MACE.get()) && "Velha".equals(made.getHoverName().getString()), "The mace itself is turned into it, keeping what it carried");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monster6_hook")
    public static void grapplingHookBitesAndLetsGo(GameTestHelper helper) {
        floor(helper);
        for (int y = 2; y < 12; y++) for (int z = 28; z < 37; z++) helper.setBlock(new BlockPos(44, y, z), Blocks.STONE);
        ServerPlayer player = player(helper, "ucdm_hook");
        BlockPos start = helper.absolutePos(new BlockPos(30, 2, 32));
        player.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -90, -10);   // looking east, at the wall
        ItemStack hook = new ItemStack(MonsterUpdate6.GRAPPLING_HOOK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, hook);
        hook.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        var thrown = GrapplingHookItem.hookOf(player);
        helper.assertTrue(thrown != null && hook.getDamageValue() == 1, "Thrown, and the hook wears a little");
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(thrown.isStuck() && thrown.getX() > start.getX() + 10, "It bites into the wall");
            helper.assertTrue(thrown.ropeLength > 10, "The rope is as long as the distance to it");
            player.setShiftKeyDown(true);
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(thrown.isRemoved(), "Sneaking lets go");
                helper.succeed();
            });
        });
    }
}
