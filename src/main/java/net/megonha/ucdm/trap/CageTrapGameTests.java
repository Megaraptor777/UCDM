package net.megonha.ucdm.trap;

import java.util.TreeMap;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.UCDMTabs;
import net.megonha.ucdm.entity.MonsterUpdate4;
import net.megonha.ucdm.trap.CageTrapBlock.Stage;
import net.megonha.ucdm.trap.CageTraps.Tier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public final class CageTrapGameTests {
    private CageTrapGameTests() { }
    private static final BlockPos AT = new BlockPos(24, 2, 24);
    private static void floor(GameTestHelper helper) { for (int x = 4; x <= 44; x++) for (int z = 4; z <= 44; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static CageTrapBlockEntity cage(GameTestHelper helper, Tier tier) { helper.setBlock(AT, CageTraps.CAGES.get(tier).get().defaultBlockState()); return helper.getBlockEntity(AT); }
    private static Stage stage(GameTestHelper helper) { return helper.getBlockState(AT).getValue(CageTrapBlock.STAGE); }
    private static <T extends Mob> T on(GameTestHelper helper, EntityType<T> type) { T mob = helper.spawnWithNoFreeWill(type, AT); var at = helper.absolutePos(AT).getBottomCenter(); mob.moveTo(at.x, at.y + 0.13, at.z, 0, 0); return mob; }
    private static <T extends Entity> java.util.List<T> around(GameTestHelper helper, Class<T> type) { return helper.getLevel().getEntitiesOfClass(type, new AABB(helper.absolutePos(AT)).inflate(14)); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "cage_round_trip")
    public static void aCreatureIsCarriedAwayAndComesBackTheSame(GameTestHelper helper) {
        floor(helper); cage(helper, Tier.IRON); Cow cow = on(helper, EntityType.COW); cow.setCustomName(Component.literal("Mimosa")); cow.setHealth(6); var id = cow.getUUID(); var level = helper.getLevel(); BlockPos at = helper.absolutePos(AT);
        helper.runAfterDelay(5, () -> {
            CageTrapBlockEntity cage = helper.getBlockEntity(AT); helper.assertTrue(cow.isRemoved() && cage.occupied() && stage(helper) == Stage.SHUT, "It shut on the cow"); level.destroyBlock(at, true);
            ItemStack stack = around(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(CageTrapItem::occupied).findFirst().orElse(ItemStack.EMPTY); helper.assertTrue(!stack.isEmpty(), "Broken, it keeps the cow");
            helper.assertTrue(ItemStack.isSameItemSameComponents(stack, ItemStack.parseOptional(level.registryAccess(), (net.minecraft.nbt.CompoundTag) stack.save(level.registryAccess()))), "And in a chest of a saved world");
            var player = helper.makeMockPlayer(GameType.SURVIVAL); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.copy()); player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 5);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, stack, new net.minecraft.world.phys.BlockHitResult(at.below().getCenter().add(0, 0.5, 0), Direction.UP, at.below(), false)));
            helper.assertTrue(helper.getBlockState(AT).getBlock() instanceof CageTrapBlock && ((CageTrapBlockEntity) helper.getBlockEntity(AT)).occupied() && stage(helper) == Stage.SHUT, "Set down, it is still inside");
            helper.setBlock(AT.west(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(10, () -> {
            var back = around(helper, Cow.class); helper.assertTrue(back.size() == 1, "Redstone lets it out: " + back.size()); Cow out = back.get(0);
            helper.assertTrue(out.getUUID().equals(id) && out.getHealth() == 6 && "Mimosa".equals(out.getName().getString()) && out.isPersistenceRequired(), "The very same cow, as hurt as it was");
            helper.assertTrue(!((CageTrapBlockEntity) helper.getBlockEntity(AT)).occupied() && stage(helper) == Stage.SHUT && level.noCollision(out), "The cage is empty and shut, and the cow stands clear of it"); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "cage_too_big")
    public static void oneTooBigBendsItAndAHandStraightensIt(GameTestHelper helper) {
        floor(helper); cage(helper, Tier.COPPER); IronGolem golem = on(helper, EntityType.IRON_GOLEM);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(!golem.isRemoved() && stage(helper) == Stage.BENT, "It is trodden flat, but not lost"); golem.discard(); helper.useBlock(AT); helper.assertTrue(stage(helper) == Stage.OPEN, "A click sets it again");
            on(helper, EntityType.CHICKEN); });
        helper.runAfterDelay(9, () -> { helper.assertTrue(((CageTrapBlockEntity) helper.getBlockEntity(AT)).occupied(), "And it works"); helper.useBlock(AT); });
        helper.runAfterDelay(12, () -> { helper.assertTrue(!((CageTrapBlockEntity) helper.getBlockEntity(AT)).occupied() && around(helper, net.minecraft.world.entity.animal.Chicken.class).size() == 1, "A click lets it out"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "cage_giant")
    public static void theBestOneHoldsAGiantAndNeedsRoomToLetItOut(GameTestHelper helper) {
        floor(helper); cage(helper, Tier.TITANIUM); var giant = on(helper, MonsterUpdate4.GIGA_LURKER.get());
        helper.runAfterDelay(4, () -> {
            CageTrapBlockEntity cage = helper.getBlockEntity(AT); helper.assertTrue(giant.isRemoved() && cage.occupied(), "The biggest of the Lurkers fits");
            for (BlockPos pos : BlockPos.betweenClosed(AT.offset(-1, 0, -1), AT.offset(1, 3, 1))) if (!pos.equals(AT)) helper.setBlock(pos, Blocks.STONE);
            helper.assertTrue(!cage.release(helper.getLevel()) && cage.occupied(), "Walled in, it stays where it is"); for (BlockPos pos : BlockPos.betweenClosed(AT.offset(-1, 0, -1), AT.offset(1, 3, 1))) if (!pos.equals(AT)) helper.setBlock(pos, Blocks.AIR);
            helper.assertTrue(cage.release(helper.getLevel()), "With room, it comes out"); var out = around(helper, net.megonha.ucdm.entity.GigaLurkerEntity.class); helper.assertTrue(out.size() == 1 && !cage.occupied(), "One of it"); out.get(0).discard(); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "cage_boss")
    public static void aBossBreaksItAndNoneIsEverHeld(GameTestHelper helper) {
        floor(helper); CageTrapBlockEntity cage = cage(helper, Tier.TITANIUM); var level = helper.getLevel(); var setter = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(24, 2, 36)); cage.setBy(setter); var boss = on(helper, UCDM.KAKAREKO.get()); boss.setNoAi(true); boss.setTarget(null);
        cage.stepped(level, boss); helper.assertTrue(helper.getBlockState(AT).isAir() && !boss.isRemoved() && around(helper, ItemEntity.class).isEmpty(), "It flies to pieces"); helper.assertTrue(boss.getTarget() == setter, "And the boss knows who set it"); boss.discard(); setter.discard();
        java.util.Set<Item> bosses = new java.util.HashSet<>(); for (var each : UCDMTabs.BOSSES) bosses.add(UCDMTabs.item(each.egg()));
        for (Item item : bosses) { Entity made = ((DeferredSpawnEggItem) item).getType(item.getDefaultInstance()).create(level); helper.assertTrue(made instanceof Mob mob && !CageTraps.holds(mob), "No boss is held: " + item); }
        for (var type : new EntityType<?>[]{EntityType.WITHER, EntityType.ENDER_DRAGON}) helper.assertTrue(CageTraps.boss((Mob) type.create(level)), "Nor one of the game: " + type);
        var by = new TreeMap<String, java.util.List<String>>();
        for (Item egg : UCDMTabs.mobEggs()) { Mob mob = (Mob) ((DeferredSpawnEggItem) egg).getType(egg.getDefaultInstance()).create(level); helper.assertTrue(CageTraps.holds(mob), "Every other creature is: " + egg);
            for (Tier tier : Tier.values()) if (CageTraps.fits(tier, mob)) { by.computeIfAbsent(tier.ordinal() + " " + tier.id, k -> new java.util.ArrayList<>()).add(UCDMTabs.creature((DeferredSpawnEggItem) egg)); break; } }
        helper.assertTrue(by.size() == 5 && by.values().stream().allMatch(list -> list.size() >= 3), "Each cage has its creatures: " + by); com.mojang.logging.LogUtils.getLogger().info("Cages: {}", by); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "cage_bait")
    public static void baitDrawsWhoLikesItIntoTheCage(GameTestHelper helper) {
        floor(helper); CageTrapBlockEntity cage = cage(helper, Tier.IRON); var player = helper.makeMockPlayer(GameType.SURVIVAL); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 2)); helper.useBlock(AT, player);
        helper.assertTrue(cage.bait().is(Items.WHEAT) && player.getMainHandItem().getCount() == 1, "One of them is the bait");
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(24, 2, 34)); var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(14, 2, 24)); double was = pig.getX();
        helper.assertTrue(CageTraps.likes(cow, cage.bait()) && !CageTraps.likes(pig, cage.bait()), "A cow likes wheat, a pig does not");
        helper.succeedWhen(() -> { helper.assertTrue(cow.isRemoved() && cage.occupied() && cage.bait().isEmpty(), "It walks in and eats it"); helper.assertTrue(Math.abs(pig.getX() - was) < 1, "And the other minds its own business"); });
    }
}
