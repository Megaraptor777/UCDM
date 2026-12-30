package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** How the Tattletoad fights, what it does for a living, what it sells and to whom, and its village. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class TattletoadGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    /** Facing south (+z), armed with that. */
    private static TattletoadEntity toad(GameTestHelper helper, double x, double z, int outfit, Item weapon, boolean free) {
        TattletoadEntity toad = free ? helper.spawn(MonsterUpdate11.TATTLETOAD.get(), new Vec3(x, 2, z)) : helper.spawnWithNoFreeWill(MonsterUpdate11.TATTLETOAD.get(), new Vec3(x, 2, z));
        toad.setOutfit(outfit); toad.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon)); toad.setYRot(0); toad.setYBodyRot(0); toad.setYHeadRot(0); return toad;
    }
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, 2, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(1000); return mob;
    }
    private static Player customer(GameTestHelper helper, double x, double z) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL); player.setPos(helper.absoluteVec(new Vec3(x, 2, z))); return player;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "tattletoad_strikes")
    public static void tattletoadBlowsHurtAsTheyGoBy(GameTestHelper helper) {
        floor(helper);
        int[] actions = {TattletoadEntity.SLASH, TattletoadEntity.CHOP, TattletoadEntity.PUNCH_R}, hits = {TattletoadEntity.SLASH_HIT, TattletoadEntity.CHOP_HIT, TattletoadEntity.PUNCH_HIT};
        Item[] weapons = {Items.IRON_SWORD, Items.IRON_AXE, Items.AIR}; float[] damage = {7 + 5, 7 + 8, 7};
        for (int i = 0; i < 3; i++) {
            int n = i; TattletoadEntity toad = toad(helper, 10 + 12 * i, 10, 0, weapons[i], false); Mob pig = victim(helper, EntityType.PIG, 10 + 12 * i, 12);
            toad.setTarget(pig); helper.runAfterDelay(1, () -> { toad.setTarget(pig); toad.begin(actions[n]); });
            helper.runAfterDelay(hits[i], () -> helper.assertTrue(pig.getHealth() == 1000, "Not before blow " + n + " goes by: " + pig.getHealth()));
            helper.runAfterDelay(hits[i] + 3, () -> helper.assertTrue(Math.abs(1000 - pig.getHealth() - damage[n]) < 0.01, "Blow " + n + " deals " + (1000 - pig.getHealth())));
        }
        TattletoadEntity away = toad(helper, 46, 10, 0, Items.IRON_SWORD, false); Mob behind = victim(helper, EntityType.PIG, 46, 8);
        helper.runAfterDelay(1, () -> { away.setTarget(behind); away.setYHeadRot(0); away.begin(TattletoadEntity.SLASH); });
        helper.runAfterDelay(30, () -> { helper.assertTrue(behind.getHealth() == 1000, "Nothing behind it is hit"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "tattletoad_chase")
    public static void tattletoadDrawsItsWeaponRunsUpAndPutsItAwayAfterwards(GameTestHelper helper) {
        floor(helper);
        TattletoadEntity toad = toad(helper, 12, 12, 0, Items.IRON_SWORD, true); toad.targetSelector.removeAllGoals(goal -> true);
        Mob cow = victim(helper, EntityType.COW, 12, 28);
        helper.assertTrue(!toad.armed(), "At peace its weapon is on its back"); toad.setTarget(cow);
        helper.runAfterDelay(20, () -> helper.assertTrue(toad.armed(), "It draws it for a fight"));
        helper.runAfterDelay(90, () -> { helper.assertTrue(cow.getHealth() < 1000, "It is there and hitting within four seconds"); cow.discard(); toad.setTarget(null); });
        helper.runAfterDelay(185, () -> { helper.assertTrue(!toad.armed(), "And puts it back on its back"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "tattletoad_leap")
    public static void tattletoadLeapLandsOnItsPrey(GameTestHelper helper) {
        floor(helper);
        TattletoadEntity toad = toad(helper, 12, 12, 0, Items.AIR, false); Mob cow = victim(helper, EntityType.COW, 12, 18);
        helper.runAfterDelay(1, () -> { toad.setTarget(cow); toad.begin(TattletoadEntity.LEAP); });
        double[] top = {0};
        helper.onEachTick(() -> top[0] = Math.max(top[0], toad.getY() - helper.absoluteVec(new Vec3(0, 2, 0)).y));
        helper.runAfterDelay(45, () -> { helper.assertTrue(top[0] > 1.2, "Up it goes: " + top[0]); helper.assertTrue(Math.abs(1000 - cow.getHealth() - 7) < 0.01, "It lands hitting: " + (1000 - cow.getHealth()) + " at " + toad.distanceTo(cow)); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "tattletoad_bow")
    public static void tattletoadArrowsHurtAndItHopsAwayFromWhoeverComesClose(GameTestHelper helper) {
        floor(helper);
        TattletoadEntity toad = toad(helper, 12, 12, 0, Items.BOW, true); toad.targetSelector.removeAllGoals(goal -> true); Mob cow = victim(helper, EntityType.COW, 12, 22);
        toad.setTarget(cow); float[] hurt = {0}; boolean[] hopped = {false};
        helper.onEachTick(() -> { hurt[0] = Math.max(hurt[0], 1000 - cow.getHealth()); if (toad.action() == TattletoadEntity.HOP_BACK) hopped[0] = true; });
        helper.runAfterDelay(130, () -> { helper.assertTrue(hurt[0] >= 3, "Its arrows bite: " + hurt[0]); helper.assertTrue(!hopped[0], "It stands its ground from afar"); cow.setPos(toad.position().add(0, 0, 2.5)); });
        helper.runAfterDelay(131, () -> helper.onEachTick(() -> { if (hopped[0] && toad.distanceTo(cow) > 3.5) helper.succeed(); }));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "tattletoad_grudge")
    public static void tattletoadsTellOnWhoeverHurtsThemUntilPaidInFish(GameTestHelper helper) {
        floor(helper);
        TattletoadEntity hurt = toad(helper, 12, 12, 0, Items.IRON_SWORD, false), near = toad(helper, 30, 12, TattletoadEntity.MERCHANT, Items.IRON_SWORD, false), far = toad(helper, 55, 12, 0, Items.IRON_SWORD, false);
        Player bully = customer(helper, 12, 14), other = customer(helper, 30, 14);
        hurt.hurt(helper.getLevel().damageSources().playerAttack(bully), 1);
        helper.assertTrue(hurt.holdsGrudge(bully) && near.holdsGrudge(bully), "Everyone within earshot knows"); helper.assertTrue(!far.holdsGrudge(bully) && !near.holdsGrudge(other), "Those farther off do not, and nobody else is to blame");
        near.mobInteract(bully, InteractionHand.MAIN_HAND); helper.assertTrue(!near.isTrading(), "It sells nothing to the culprit");
        CompoundTag saved = new CompoundTag(); near.addAdditionalSaveData(saved); TattletoadEntity copy = MonsterUpdate11.TATTLETOAD.get().create(helper.getLevel()); copy.readAdditionalSaveData(saved);
        helper.assertTrue(copy.holdsGrudge(bully), "The grudge is saved");
        bully.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COD, 5));
        near.mobInteract(bully, InteractionHand.MAIN_HAND); helper.assertTrue(near.holdsGrudge(bully) && near.action() == TattletoadEntity.EAT, "One fish is not enough");
        helper.runAfterDelay(26, () -> near.mobInteract(bully, InteractionHand.MAIN_HAND));
        helper.runAfterDelay(52, () -> {
            near.mobInteract(bully, InteractionHand.MAIN_HAND);
            helper.assertTrue(!near.holdsGrudge(bully) && !hurt.holdsGrudge(bully), "Three are"); helper.assertTrue(bully.getMainHandItem().getCount() == 2, "And only three are eaten, not " + (5 - bully.getMainHandItem().getCount())); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "tattletoad_wares")
    public static void tattletoadWaresAreCheaperAndGoWithTheTrade(GameTestHelper helper) {
        Set<Item> seen = new HashSet<>();
        for (int outfit = 0; outfit < TattletoadEntity.OUTFITS; outfit++) for (int seed = 0; seed < 40; seed++) {
            MerchantOffers offers = new MerchantOffers(); TattletoadEntity.stock(offers, RandomSource.create(seed), outfit);
            helper.assertTrue(offers.size() == TattletoadEntity.COMMON_WARES + (outfit == 0 ? 0 : outfit == TattletoadEntity.MERCHANT ? 4 : TattletoadEntity.OWN_WARES), "Wares of " + outfit + ": " + offers.size());
            Set<Item> mine = new HashSet<>();
            for (var offer : offers) {
                helper.assertTrue(TattletoadEntity.isFish(offer.getBaseCostA()) && offer.getBaseCostA().getCount() <= 15, "For a handful of fish: " + offer.getBaseCostA());
                helper.assertTrue(mine.add(offer.getResult().getItem()) || offer.getResult().is(Items.ARROW), "Nothing twice: " + offer.getResult());
                if (offer.getResult().is(Items.IRON_SWORD)) helper.assertTrue(offer.getBaseCostA().getCount() < 7, "Cheaper than it was");
            }
            seen.addAll(mine);
        }
        helper.assertTrue(seen.size() >= 30, "Plenty to choose from: " + seen.size());
        BlockPos far = new BlockPos(500, 64, 500);
        ItemStack map = TattletoadEntity.rumourMap(helper.getLevel(), far, "mogger_den", TattletoadEntity.waters(helper.getLevel(), far));
        helper.assertTrue(map.is(Items.FILLED_MAP) && map.has(DataComponents.MAP_ID) && map.has(DataComponents.ITEM_NAME) && !map.get(DataComponents.MAP_DECORATIONS).decorations().isEmpty(), "A map with a cross on it");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 700, batch = "tattletoad_home")
    public static void tattletoadKeepsItsHomeAndWalksBackToIt(GameTestHelper helper) {
        floor(helper);
        // A fence all round: off the edge of the floor it would be stuck in the ditch.
        for (int i = 1; i <= 62; i++) for (int y = 2; y <= 4; y++) for (BlockPos pos : new BlockPos[]{new BlockPos(i, y, 1), new BlockPos(i, y, 62), new BlockPos(1, y, i), new BlockPos(62, y, i)}) helper.setBlock(pos, Blocks.GLASS);
        TattletoadEntity toad = toad(helper, 58, 58, TattletoadEntity.PLAIN, Items.IRON_SWORD, true);
        BlockPos home = helper.absolutePos(new BlockPos(14, 1, 14));
        toad.settle(home, home.above()); CompoundTag saved = new CompoundTag(); toad.addAdditionalSaveData(saved);
        TattletoadEntity copy = MonsterUpdate11.TATTLETOAD.get().create(helper.getLevel()); copy.readAdditionalSaveData(saved);
        helper.assertTrue(home.equals(copy.home()) && home.above().equals(copy.post()) && copy.hasRestriction() && copy.getRestrictCenter().equals(home), "Its home and its post are saved");
        helper.succeedWhen(() -> helper.assertTrue(home.closerToCenterThan(toad.position(), TattletoadEntity.HOME_RADIUS), "It walks home, now at " + helper.relativeVec(toad.position())));
    }

    /** One of the two leaves in the middle of a chat, whichever tick each of them thinks on: the other must cope with it. */
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "tattletoad_gossip")
    public static void tattletoadGossipMayBeCutShortAtAnyMoment(GameTestHelper helper) {
        floor(helper);
        for (int i = 0; i < 8; i++) {
            TattletoadEntity one = toad(helper, 6 + i * 7, 20, TattletoadEntity.PLAIN, Items.IRON_SWORD, true), two = toad(helper, 6 + i * 7, 21.5, TattletoadEntity.PLAIN, Items.IRON_SWORD, true);
            helper.runAfterDelay(20, () -> one.gossipWith(two));
            helper.runAfterDelay(40, () -> helper.assertTrue(one.isGossiping() && two.isGossiping(), "They chat"));
            TattletoadEntity leaves = i % 2 == 0 ? one : two, stays = i % 2 == 0 ? two : one; int way = i / 2;
            helper.runAfterDelay(41 + way, () -> { if (way < 2) leaves.hurt(leaves.damageSources().cactus(), 1); if (way < 2) leaves.setLastHurtByMob(victim(helper, EntityType.PIG, 2, 2)); else leaves.discard(); });
            helper.runAfterDelay(70, () -> helper.assertTrue(!stays.isGossiping(), "And the other one goes its own way"));
        }
        helper.runAfterDelay(75, helper::succeed);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 900, batch = "tattletoad_fisher")
    public static void tattletoadFisherFishesAtTheWatersEdge(GameTestHelper helper) {
        floor(helper);
        for (int x = 20; x <= 40; x++) for (int z = 20; z <= 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
        for (int x = 19; x <= 41; x++) for (int z = 19; z <= 41; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.OBSIDIAN);
        TattletoadEntity toad = toad(helper, 16.5, 30.5, TattletoadEntity.FISHER, Items.BOW, true);
        toad.goalSelector.getAvailableGoals().stream().map(goal -> goal.getGoal()).filter(goal -> !(goal instanceof TattletoadEntity.FishGoal)).toList().forEach(toad.goalSelector::removeGoal);
        boolean[] cast = {false};
        helper.onEachTick(() -> { if (toad.hook().isPresent()) cast[0] = true; });
        helper.succeedWhen(() -> helper.assertTrue(cast[0] && toad.action() == TattletoadEntity.EAT && TattletoadEntity.isFish(toad.shownItem()), "It casts its line, reels a fish in and eats it: " + cast[0] + " " + toad.action() + " " + toad.position()));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "tattletoad_guard")
    public static void tattletoadWarriorsKeepMonstersOff(GameTestHelper helper) {
        floor(helper);
        TattletoadEntity warrior = toad(helper, 12, 12, TattletoadEntity.WARRIOR, Items.IRON_SWORD, true), plain = toad(helper, 40, 40, TattletoadEntity.PLAIN, Items.IRON_SWORD, true);
        Mob husk = victim(helper, EntityType.HUSK, 12, 20), other = victim(helper, EntityType.HUSK, 40, 48), creeper = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(9, 2, 12));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60); husk.setHealth(60); other.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60); other.setHealth(60);
        helper.assertTrue(TattletoadEntity.intruder(husk) && !TattletoadEntity.intruder(creeper) && !TattletoadEntity.intruder(plain), "Monsters, but not those that blow up");
        helper.succeedWhen(() -> { helper.assertTrue(husk.getHealth() < 60, "The warrior goes for the monster"); helper.assertTrue(other.getHealth() == 60 && plain.getTarget() == null, "The others mind their own business"); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "tattletoad_ramp")
    public static void tattletoadsClimbBackIntoTheirVillage(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.MUD);
        BlockPos center = helper.absolutePos(new BlockPos(32, 4, 32));
        var huts = TattletoadHutFeature.village(helper.getLevel(), center, helper.getLevel().getRandom(), false);
        // the steps leave from the corner across from the stall; wherever that is, they are found
        BlockPos foot = null;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-10, -2, -10), center.offset(10, -2, 10))) if (helper.getLevel().getBlockState(pos).is(Blocks.MANGROVE_STAIRS)) { foot = pos.immutable(); break; }
        helper.assertTrue(foot != null, "There are steps down to the ground");
        Direction up = helper.getLevel().getBlockState(foot).getValue(net.minecraft.world.level.block.StairBlock.FACING);
        TattletoadEntity toad = MonsterUpdate11.TATTLETOAD.get().create(helper.getLevel()); BlockPos start = foot.relative(up.getOpposite(), 2);
        toad.moveTo(start.getX() + 0.5, start.getY() + 0.05, start.getZ() + 0.5, 0, 0); toad.goalSelector.removeAllGoals(goal -> true); helper.getLevel().addFreshEntity(toad);
        BlockPos top = center.above().relative(Direction.NORTH, 2);
        helper.onEachTick(() -> { if (toad.tickCount % 20 == 5) toad.getNavigation().moveTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, 0.8); });
        for (var hut : huts) helper.assertTrue(hut.kind() != TattletoadEntity.FISHER || hut.post() != null && helper.getLevel().getBlockState(hut.post().below()).is(Blocks.MANGROVE_PLANKS), "The fisher has a pier");
        helper.succeedWhen(() -> helper.assertTrue(toad.getY() > center.getY() + 0.9 && toad.distanceToSqr(Vec3.atBottomCenterOf(top)) < 4, "Up the steps it comes, now " + toad.position().subtract(Vec3.atBottomCenterOf(center))));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "tattletoad_people")
    public static void tattletoadHutsHaveTheirPeople(GameTestHelper helper) {
        floor(helper);
        BlockPos center = helper.absolutePos(new BlockPos(32, 4, 32)), hut = helper.absolutePos(new BlockPos(16, 4, 32));
        TattletoadHutFeature.build(helper.getLevel(), hut, Direction.EAST, TattletoadEntity.WARRIOR, helper.getLevel().getRandom());
        TattletoadHutFeature.settle(helper.getLevel(), center, new TattletoadHutFeature.Hut(hut, TattletoadEntity.WARRIOR, Direction.EAST, null), helper.getLevel().getRandom());
        List<TattletoadEntity> toads = helper.getLevel().getEntitiesOfClass(TattletoadEntity.class, new AABB(hut).inflate(6));
        helper.assertTrue(toads.size() >= 2 && toads.size() <= 3, "Two or three warriors' worth: " + toads.size());
        helper.assertTrue(toads.stream().filter(toad -> toad.outfit() == TattletoadEntity.WARRIOR).count() >= 2, "Two of them are warriors");
        helper.assertTrue(toads.stream().allMatch(toad -> center.equals(toad.home()) && toad.isPersistenceRequired()), "All of them belong there"); helper.succeed();
    }
}
