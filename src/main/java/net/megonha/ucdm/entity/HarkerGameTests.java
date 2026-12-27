package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Harker's jaws, sword and pounce, how a pack hunts, duels, takes in loners and stands by while one is fed, the tame ones, the whistle and its body. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class HarkerGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    /** Facing south (+z), and minding nobody. */
    private static HarkerEntity harker(GameTestHelper helper, double x, double z, boolean free) {
        HarkerEntity harker = free ? helper.spawn(UCDM.HARKER.get(), new Vec3(x, 2, z)) : helper.spawnWithNoFreeWill(UCDM.HARKER.get(), new Vec3(x, 2, z));
        harker.targetSelector.removeAllGoals(goal -> true);
        harker.setYRot(0); harker.setYBodyRot(0); harker.setYHeadRot(0); return harker;
    }
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(1000); return mob;
    }
    private static ServerPlayer player(GameTestHelper helper, double x, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel(); net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        player.setGameMode(GameType.SURVIVAL); player.setPos(helper.absoluteVec(new Vec3(x, 2, z))); return player;
    }
    private static int count(GameTestHelper helper, Item item) { return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum(); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "harker_bite")
    public static void theBiteOnlyHurtsAsItsJawsShut(GameTestHelper helper) {
        floor(helper);
        Mob[] stay = new Mob[4]; double[] at = {1.4, 1.9, 1.7, 1.6};
        for (int i = 0; i < 4; i++) {   // near, far, up on a ledge, a small one
            if (i == 2) helper.setBlock(new BlockPos(6 + i * 12, 2, 8), Blocks.OBSIDIAN);
            HarkerEntity harker = harker(helper, 6.5 + i * 12, 6.5, false); stay[i] = victim(helper, i == 3 ? EntityType.CHICKEN : EntityType.VILLAGER, 6.5 + i * 12, i == 2 ? 3 : 2, 6.5 + at[i]); harker.setTarget(stay[i]); harker.startStrike(stay[i]);
        }
        HarkerEntity other = harker(helper, 30.5, 36.5, false); Mob leaves = victim(helper, EntityType.VILLAGER, 30.5, 2, 38.2); other.setTarget(leaves); other.startStrike(leaves);
        HarkerEntity walled = harker(helper, 10.5, 36.5, false); Mob safe = victim(helper, EntityType.VILLAGER, 10.5, 2, 38.9); for (int x = 8; x < 14; x++) for (int y = 2; y < 6; y++) helper.setBlock(new BlockPos(x, y, 37), Blocks.IRON_BARS); walled.setTarget(safe); walled.startStrike(safe);
        for (int x = 8; x < 14; x++) for (int y = 2; y < 6; y++) helper.setBlock(new BlockPos(x, y, 37), Blocks.OBSIDIAN);
        helper.runAfterDelay(5, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It opens its jaws first"); leaves.setPos(leaves.getX() + 2.5, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(10, () -> {
            for (int i = 0; i < 4; i++) helper.assertTrue(Math.abs(stay[i].getHealth() - 993) < 0.01, "It bites for 7, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000 && safe.getHealth() == 1000, "Not who stepped aside, nor behind a wall"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "harker_sword")
    public static void theSwordCutsAsTheBladeGoesBy(GameTestHelper helper) {
        floor(helper);
        Mob[] prey = new Mob[2];
        for (int i = 0; i < 2; i++) {
            HarkerEntity harker = harker(helper, 12.5 + i * 20, 12.5, false); harker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            prey[i] = victim(helper, EntityType.VILLAGER, 12.5 + i * 20, 2, 14.8); harker.setTarget(prey[i]); harker.beginStrike(HarkerEntity.SLASH_RIGHT + i);
        }
        helper.runAfterDelay(4, () -> helper.assertTrue(prey[0].getHealth() == 1000 && prey[1].getHealth() == 1000, "It draws the blade back first"));
        helper.runAfterDelay(10, () -> { for (Mob mob : prey) helper.assertTrue(Math.abs(mob.getHealth() - 987) < 1.01, "7 and the sword's 6: " + mob.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "harker_pounce")
    public static void itCrouchesLeapsAndComesDownBiting(GameTestHelper helper) {
        floor(helper);
        HarkerEntity harker = harker(helper, 30.5, 12.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 18.5); harker.setTarget(prey);
        helper.assertTrue(harker.startPounce(prey) && harker.action() == HarkerEntity.CROUCH, "It crouches"); boolean[] seen = {false}; Vec3 from = harker.position();
        helper.onEachTick(() -> { if (harker.action() == HarkerEntity.CROUCH) helper.assertTrue(harker.position().distanceTo(from) < 0.1, "still"); if (harker.action() == HarkerEntity.LEAP && !harker.onGround()) seen[0] = true; if (!seen[0]) helper.assertTrue(prey.getHealth() == 1000, "Nobody is hurt before it jumps"); });
        helper.succeedWhen(() -> helper.assertTrue(seen[0] && prey.getHealth() <= 993.01F && harker.onGround(), "Then it leaps and bites: " + prey.getHealth()));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "harker_siege")
    public static void eachOfThePackTakesASide(GameTestHelper helper) {
        floor(helper);
        Mob prey = victim(helper, EntityType.VILLAGER, 32.5, 2, 32.5); List<HarkerEntity> pack = new ArrayList<>(); for (int i = 0; i < 4; i++) pack.add(harker(helper, 28.5 + i * 2, 20.5, true));
        int[] good = {0}, bites = {0};
        helper.onEachTick(() -> {
            for (HarkerEntity h : pack) if (h.getTarget() != prey) h.setTarget(prey);
            if (prey.getHealth() < 1000) { bites[0]++; prey.setHealth(1000); }
            double[] a = pack.stream().mapToDouble(h -> Math.atan2(h.getZ() - prey.getZ(), h.getX() - prey.getX())).sorted().toArray(); double most = 0; for (int i = 0; i < 4; i++) most = Math.max(most, i == 3 ? a[0] + Math.PI * 2 - a[3] : a[i + 1] - a[i]);
            good[0] = most < 2.5 && pack.stream().allMatch(h -> h.distanceTo(prey) < 5) ? good[0] + 1 : 0;
        });
        helper.succeedWhen(() -> helper.assertTrue(good[0] > 20 && bites[0] > 3, "They surround it, and bite: " + good[0] + " " + bites[0]));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 900, batch = "harker_duel")
    public static void aDuelIsStagedFromTheStareToTheHowl(GameTestHelper helper) {
        floor(helper);
        List<HarkerEntity> pack = new ArrayList<>(); for (int i = 0; i < 4; i++) pack.add(helper.spawn(UCDM.HARKER.get(), new Vec3(26.5 + i * 4, 2, 30.5)));
        for (int i = 1; i < 4; i++) { pack.get(i).joinPack(pack.get(0)); }
        HarkerEntity one = pack.get(0), two = pack.get(1); helper.assertTrue(one.isAlpha() && one.pack().size() == 4, "A pack of four");
        HarkerEntity.startDuel(two, one); int[] t = {0}, howled = {0}, over = {0}; float[] left = {0, 0}; boolean[] sat = {false};
        helper.onEachTick(() -> {
            t[0]++;
            if (t[0] < HarkerEntity.FACE_OFF) helper.assertTrue(one.getHealth() == 50 && two.getHealth() == 50, "They only stare at first");
            if (t[0] > 60 && one.isDueling() && pack.get(2).isWatching() && pack.get(3).isWatching()) sat[0] = true;
            for (int i = 2; i < 4; i++) if (pack.get(i).action() == HarkerEntity.HOWL && pack.get(i).isWatching()) howled[0]++;
        });
        boolean[] end = {false};
        helper.onEachTick(() -> { if (!end[0]) { left[0] = one.getHealth(); left[1] = two.getHealth(); } else over[0]++; });
        helper.succeedWhen(() -> {
            if (!one.isDueling() && !end[0]) {
                HarkerEntity winner = one.isAlpha() ? one : two, loser = winner == one ? two : one;
                helper.assertTrue(winner.isAlpha() && !loser.isAlpha() && winner.action() == HarkerEntity.HOWL && loser.action() == HarkerEntity.SUBMIT, "One howls, the other cowers"); helper.assertTrue(loser.getHealth() > 0 && loser.getHealth() <= 18, "Beaten, not dead"); end[0] = true;
            }
            helper.assertTrue(over[0] > 200 && one.getHealth() >= left[0] && two.getHealth() >= left[1] && one.getTarget() == null && two.getTarget() == null, "And it stays settled");
            helper.assertTrue(end[0] && sat[0] && howled[0] > 5, "The others sat and howled along: " + end[0] + " " + sat[0] + " " + howled[0]);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "harker_loners")
    public static void lonersMakeAPackOfSixAtMost(GameTestHelper helper) {
        floor(helper);
        List<HarkerEntity> all = new ArrayList<>(); for (int i = 0; i < 7; i++) all.add(harker(helper, 20.5 + i * 3, 30.5, true));
        helper.runAfterDelay(170, () -> {
            for (HarkerEntity h : all) { int size = h.pack().size(); helper.assertTrue(size <= 6, "Six at most: " + size); if (size > 1) helper.assertTrue(h.pack().stream().filter(HarkerEntity::isAlpha).count() == 1, "One alpha each"); }
            helper.assertTrue(all.stream().filter(h -> h.pack().size() > 1).count() >= 6, "They found each other: " + all.stream().map(h -> h.pack().size()).toList()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "harker_guard")
    public static void aTameOneOnPatrolSeesOffWildOnesAndPupsStayOut(GameTestHelper helper) {
        floor(helper);
        ServerPlayer owner = player(helper, 12.5, 32.5); HarkerEntity guard = helper.spawn(UCDM.HARKER.get(), new Vec3(30.5, 2, 30.5)), pup = helper.spawn(UCDM.HARKER.get(), new Vec3(27.5, 2, 30.5)); pup.setBaby(true);
        for (HarkerEntity h : new HarkerEntity[]{guard, pup}) { h.tame(owner); h.setMode(HarkerEntity.PATROL); }
        HarkerEntity wild = harker(helper, 38.5, 30.5, false);
        helper.onEachTick(() -> helper.assertTrue(pup.getTarget() == null, "Pups do not fight"));
        helper.succeedWhen(() -> { helper.assertTrue(guard.getTarget() == wild && wild.getHealth() < 50, "The guard goes for the wild one"); owner.discard(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "harker_feeding")
    public static void thePackStandsByWhileOneIsFed(GameTestHelper helper) {
        floor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL); player.setPos(helper.absoluteVec(new Vec3(30.5, 2, 33.5))); List<HarkerEntity> pack = new ArrayList<>(); for (int i = 0; i < 4; i++) pack.add(helper.spawn(UCDM.HARKER.get(), new Vec3(26.5 + i * 3, 2, 30.5)));
        for (int i = 1; i < 4; i++) pack.get(i).joinPack(pack.get(0));
        for (HarkerEntity h : pack) h.setTarget(player); player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 8)); pack.get(1).mobInteract(player, InteractionHand.MAIN_HAND); helper.assertTrue(pack.get(1).action() == HarkerEntity.EAT, "It eats");
        Vec3[] at = new Vec3[4]; float health = player.getHealth();
        helper.runAfterDelay(8, () -> { for (int i = 0; i < 4; i++) at[i] = pack.get(i).position(); });
        helper.runAfterDelay(60, () -> {
            for (int i = 0; i < 4; i++) helper.assertTrue(pack.get(i).getTarget() == null && pack.get(i).position().distanceTo(at[i]) < 1, "They all stop and watch");
            helper.assertTrue(player.getHealth() == health, "Nobody bites the hand"); pack.get(2).hurt(player.damageSources().playerAttack(player), 1);
            for (HarkerEntity h : pack) helper.assertTrue(h.getTarget() == player, "Unless it strikes one of them"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "harker_body")
    public static void itsHeadCountsAndItDiesItsOwnDeath(GameTestHelper helper) {
        floor(helper);
        HarkerEntity plain = harker(helper, 12.5, 12.5, false), alpha = harker(helper, 32.5, 12.5, false); alpha.setAlpha(true); int[] gone = {0};
        helper.runAfterDelay(3, () -> {
            var head = plain.getParts()[0]; helper.assertTrue(head.getZ() > plain.getZ() + 0.7 && head.getBoundingBox().maxZ > plain.getBoundingBox().maxZ + 0.4, "Its head is out of its body's box"); helper.assertTrue(plain.getParts()[1].getBoundingBox().minZ < plain.getBoundingBox().minZ - 0.5, "And so is its rump");
            helper.assertTrue(head.hurt(plain.damageSources().generic(), 5) && plain.getHealth() == 45, "And counts"); helper.assertTrue(Math.abs(alpha.getParts()[0].getZ() - alpha.getZ() - 1.18 * (head.getZ() - plain.getZ())) < 0.05 && Math.abs(alpha.getParts()[0].getBbWidth() - 1.18 * head.getBbWidth()) < 0.01, "The alpha's is as much bigger as it is");
            plain.kill(); alpha.discard();
        });
        helper.onEachTick(() -> { if (plain.isDeadOrDying() && !plain.isRemoved()) gone[0]++; });
        helper.succeedWhen(() -> helper.assertTrue(plain.isRemoved() && gone[0] >= HarkerEntity.DEATH_TICKS - 2 && gone[0] <= HarkerEntity.DEATH_TICKS + 2, "It takes 1.6 s to fall: " + gone[0]));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "harker_drops")
    public static void onlyTheAlphaLeavesItsFang(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        for (int i = 0; i < 12; i++) harker(helper, 10.5 + i * 3, 20.5, false).hurt(player.damageSources().playerAttack(player), 1000);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(count(helper, UCDM.ALPHA_FANG.get()) == 0 && count(helper, Items.STRING) == 0 && count(helper, Items.BONE) > 0, "Bones, no string, and no fang");
            HarkerEntity alpha = harker(helper, 30.5, 40.5, false); alpha.setAlpha(true); alpha.hurt(player.damageSources().playerAttack(player), 1000);
        });
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(count(helper, UCDM.ALPHA_FANG.get()) == 1, "The alpha's: " + count(helper, UCDM.ALPHA_FANG.get()));
            var grid = CraftingInput.of(2, 1, List.of(new ItemStack(UCDM.ALPHA_FANG.get()), new ItemStack(Items.STRING))); var made = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel());
            helper.assertTrue(made.isPresent() && made.get().value().assemble(grid, helper.getLevel().registryAccess()).is(UCDM.ALPHA_WHISTLE.get()), "With a string it is a whistle");
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).forEach(ItemEntity::discard); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "harker_whistle")
    public static void theWhistleCallsAndSendsThem(GameTestHelper helper) {
        floor(helper);
        ServerPlayer owner = player(helper, 12.5, 12.5); owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UCDM.ALPHA_WHISTLE.get())); List<HarkerEntity> own = new ArrayList<>();
        for (int i = 0; i < 2; i++) { HarkerEntity h = helper.spawn(UCDM.HARKER.get(), new Vec3(30.5 + i * 4, 2, 30.5)); h.tame(owner); h.setMode(i == 0 ? HarkerEntity.SIT : HarkerEntity.PATROL); own.add(h); }
        Mob prey = victim(helper, EntityType.COW, 12.5, 2, 24.5); owner.setYRot(0); owner.setXRot(5); owner.setYHeadRot(0);
        owner.getMainHandItem().use(helper.getLevel(), owner, InteractionHand.MAIN_HAND);
        for (HarkerEntity h : own) helper.assertTrue(h.getTarget() == prey && !h.isOrderedToSit(), "They go for who it is aimed at");
        int[] t = {0}; java.util.Set<HarkerEntity> came = new java.util.HashSet<>();
        helper.succeedWhen(() -> {
            if (t[0] == 0) { helper.assertTrue(prey.getHealth() < 1000, "and bite"); prey.discard(); owner.setYRot(180); owner.setYHeadRot(180); owner.getMainHandItem().use(helper.getLevel(), owner, InteractionHand.MAIN_HAND); for (HarkerEntity h : own) helper.assertTrue(h.getTarget() == null && h.mode() == HarkerEntity.FOLLOW, "Aimed at nobody it calls them back"); t[0] = 1; }
            for (HarkerEntity h : own) if (h.distanceTo(owner) < 4) came.add(h);   // once there, each may wander off again
            helper.assertTrue(came.size() == 2, "They come"); owner.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "harker_seat")
    public static void theRiderSitsOnItsBack(GameTestHelper helper) {
        floor(helper);
        ServerPlayer owner = player(helper, 12.5, 12.5); HarkerEntity harker = harker(helper, 14.5, 12.5, false); harker.tame(owner); owner.startRiding(harker);
        helper.runAfterDelay(3, () -> {
            Vec3 seat = owner.position().add(owner.getVehicleAttachmentPoint(harker)).subtract(harker.position()); helper.assertTrue(owner.getVehicle() == harker && Math.abs(seat.y - 1.48) < 0.08 && seat.z < -0.3 && seat.z > -0.65, "On its back, behind the shoulders: " + seat);
            helper.assertTrue(!harker.getParts()[0].isPickable(), "Its head does not get in the way of its rider's sword"); owner.stopRiding(); owner.discard(); helper.succeed();
        });
    }
}
