package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.FlighterWingsItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Flighter's dive in a locked line, its fangs and its wing slam, how it fights under a low ceiling, its body and its fall; and the wings made of its wing fragments. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class FlighterGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    /** Rested, with no prey but the one it is given. */
    private static FlighterEntity beast(GameTestHelper helper, double x, double y, double z) {
        FlighterEntity beast = helper.spawn(MonsterUpdate3.FLIGHTER.get(), new Vec3(x, y, z));
        beast.targetSelector.removeAllGoals(goal -> true); beast.setStamina(FlighterEntity.STAMINA); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** Still and hard to kill. */
    private static Mob victim(GameTestHelper helper, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(1000); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "flighter_dive")
    public static void theDiveIsAStraightLineThatCanBeDodged(GameTestHelper helper) {
        floor(helper);
        FlighterEntity[] beasts = {beast(helper, 14.5, 9, 20.5), beast(helper, 48.5, 9, 20.5)}; Mob[] prey = {victim(helper, 14.5, 2, 31.5), victim(helper, 48.5, 2, 31.5)};
        int[] aimed = new int[2]; boolean[] dived = new boolean[2], over = new boolean[2]; double[] top = new double[2]; Vec3[] line = new Vec3[2];
        for (int i = 0; i < 2; i++) { beasts[i].setHealth(20); beasts[i].setTarget(prey[i]); beasts[i].swoopNow = true; }
        helper.onEachTick(() -> { for (int i = 0; i < 2; i++) {
            FlighterEntity beast = beasts[i];
            if (beast.aiming() && !dived[i]) aimed[i]++;
            if (beast.swooping() && !over[i]) {
                if (!dived[i]) { dived[i] = true; helper.assertTrue(prey[i].getHealth() == 1000 && aimed[i] >= FlighterEntity.AIM_TICKS - 1, "It opens its mouth first, for " + aimed[i]); if (i == 1) prey[i].setPos(prey[i].getX() + 3, prey[i].getY(), prey[i].getZ()); }
                else if (!beast.verticalCollision) { Vec3 v = beast.getDeltaMovement().normalize(); if (line[i] != null) helper.assertTrue(v.dot(line[i]) > 0.999, "Straight, without following anyone: " + v + " " + line[i]); line[i] = v; }
            }
            if (dived[i] && !beast.swooping()) { over[i] = true; beast.swoopNow = false; top[i] = Math.max(top[i], beast.getY() - prey[i].getY()); }
        } });
        helper.succeedWhen(() -> {
            helper.assertTrue(over[0] && over[1] && top[0] > 3 && top[1] > 3, "They dive and climb again: " + top[0] + " " + top[1]);
            helper.assertTrue(prey[0].getHealth() == 991 && Math.abs(beasts[0].getHealth() - 21.8F) < 0.01F, "Its fangs sink, 9, and it drinks a fifth: " + prey[0].getHealth() + " " + beasts[0].getHealth());
            helper.assertTrue(prey[1].getHealth() == 1000 && beasts[1].getHealth() == 20, "It misses who stepped aside");
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "flighter_foot")
    public static void onFootItBitesAndClapsItsWings(GameTestHelper helper) {
        floor(helper);
        double[] up = {0, 0, 1}, at = {3.5, 1.1, 3.5}; FlighterEntity[] beasts = new FlighterEntity[3]; Mob[] prey = new Mob[3]; float[] had = {1000, 1000, 1000}; int[] bites = new int[3], slams = new int[3];
        for (int i = 0; i < 3; i++) {
            if (up[i] > 0) for (int x = 10; x < 14; x++) for (int z = 23; z < 27; z++) helper.setBlock(new BlockPos(x + i * 16, 2, z), Blocks.OBSIDIAN);
            beasts[i] = beast(helper, 12.5 + i * 16, 2, 20.5); beasts[i].land(); prey[i] = victim(helper, 12.5 + i * 16, 2 + up[i], 20.5 + at[i]); beasts[i].setTarget(prey[i]);
        }
        helper.onEachTick(() -> { for (int i = 0; i < 3; i++) {
            float lost = had[i] - prey[i].getHealth(); had[i] = prey[i].getHealth(); int t = beasts[i].strikeTick();
            if (lost == 0) continue;
            if (lost == 9) { bites[i]++; helper.assertTrue(t == FlighterEntity.BITE_HIT, "The fangs sink as its jaws shut, not at " + t); }
            else { slams[i]++; helper.assertTrue(lost == 9 * FlighterEntity.SLAM_DAMAGE && t == FlighterEntity.SLAM_HIT, "The wings hit as they shut, for 6.75: " + lost + " at " + t); }
        } });
        helper.runAfterDelay(240, () -> {
            helper.assertTrue(bites[0] > 0 && bites[2] > 0, "It bites who is in front, and up a step: " + bites[0] + " " + bites[2]); helper.assertTrue(slams[0] + slams[1] + slams[2] > 0, "Now and then it claps its wings");
            for (int i = 0; i < 3; i++) helper.assertTrue(beasts[i].walking() && bites[i] + slams[i] >= 3, "It keeps at it on foot, number " + i + ": " + (bites[i] + slams[i])); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 500, batch = "flighter_cave")
    public static void underALowCeilingItFightsOnFoot(GameTestHelper helper) {
        floor(helper);
        for (int x = 20; x <= 42; x++) for (int z = 20; z <= 42; z++) for (int y = 2; y <= 6; y++) if (y == 6 || x == 20 || x == 42 || z == 20 || z == 42) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);
        FlighterEntity beast = beast(helper, 25.5, 3, 25.5); Mob prey = victim(helper, 36.5, 2, 36.5); beast.setTarget(prey); boolean[] landed = {false};
        helper.onEachTick(() -> landed[0] |= beast.walking());
        helper.succeedWhen(() -> { helper.assertTrue(landed[0], "With four blocks of air it lands"); helper.assertTrue(prey.getHealth() < 990, "And fights: " + prey.getHealth() + " at " + beast.position().subtract(prey.position()) + " walking " + beast.walking()); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "flighter_body")
    public static void itsBodyCanBeHitAndDyingItFalls(GameTestHelper helper) {
        floor(helper);
        FlighterEntity beast = helper.spawnWithNoFreeWill(MonsterUpdate3.FLIGHTER.get(), new Vec3(30.5, 14, 30.5)); beast.setYRot(0); beast.setYBodyRot(0); double[] low = {99}; int[] rests = {0};
        helper.runAfterDelay(5, () -> {
            PartEntity<?>[] parts = beast.getParts(); helper.assertTrue(parts.length == 4, "Its head, neck, belly and tail; not its wings");
            for (PartEntity<?> part : parts) { beast.setHealth(50); beast.invulnerableTime = 0; part.hurt(helper.getLevel().damageSources().generic(), 5); helper.assertTrue(beast.getHealth() == 45, "Each of them hurts it"); }
            helper.assertTrue(parts[0].getY() > beast.getY() + 1.3 && parts[0].getZ() > beast.getZ() + 0.9 && parts[3].getZ() < beast.getZ() - 0.9, "Where they are drawn: " + parts[0].position().subtract(beast.position()) + " " + parts[3].position().subtract(beast.position())); beast.kill();
        });
        helper.onEachTick(() -> { if (beast.isDeadOrDying() && !beast.isRemoved()) { low[0] = Math.min(low[0], helper.relativeVec(beast.position()).y); if (beast.onGround()) rests[0]++; } });
        helper.runAfterDelay(150, () -> { helper.assertTrue(beast.isRemoved() && Math.abs(low[0] - 2) < 0.01, "It plummets to the ground: " + low[0]); helper.assertTrue(Math.abs(rests[0] - FlighterEntity.DEAD_TICKS) <= 3, "And lies there for a while: " + rests[0]); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "flighter_wings")
    public static void theWingsGlideButTakeNoRockets(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL); player.setPos(helper.absoluteVec(new Vec3(30.5, 12, 30.5))); player.setOnGround(false);
        helper.assertTrue(!player.tryToStartFallFlying(), "Nobody glides without them");
        ItemStack wings = new ItemStack(FlighterWingsItem.WINGS.get()); player.setItemSlot(EquipmentSlot.CHEST, wings);
        helper.assertTrue(player.tryToStartFallFlying() && player.isFallFlying(), "They open");
        for (int i = 0; i < 100; i++) helper.assertTrue(wings.elytraFlightTick(player, i), "They hold");
        helper.assertTrue(wings.getDamageValue() == 5 && wings.getMaxDamage() < new ItemStack(Items.ELYTRA).getMaxDamage() / 2, "They wear once a second, and last less than half of what elytra do: " + wings.getDamageValue());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FIREWORK_ROCKET)); var with = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND); FlighterWingsItem.noRockets(with); helper.assertTrue(with.isCanceled(), "Rockets do not push them");
        wings.setDamageValue(wings.getMaxDamage() - 1); helper.assertTrue(!wings.canElytraFly(player), "Worn out, they no longer open, but do not break"); helper.assertTrue(FlighterWingsItem.WINGS.get().isValidRepairItem(wings, new ItemStack(MonsterUpdate3.WING_FRAGMENT.get())), "Mended with wing fragments");
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA)); var without = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND); FlighterWingsItem.noRockets(without); helper.assertTrue(!without.isCanceled(), "Elytra still take them");
        var recipe = helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "flighter_wings"));
        helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(FlighterWingsItem.WINGS.get()), "Made of wing fragments");
        player.discard(); helper.succeed();
    }
}
