package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.VioletRocketItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Megahorn's blows, its barrage, its guard, its fists, its cloud, its dodge, its way through walls, its post, how it comes together, and what its spoils do. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MegahornGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    /** Facing south, thinking of nothing, and never dodging. */
    private static MegahornEntity soldier(GameTestHelper helper, int x, int z) {
        MegahornEntity soldier = helper.spawnWithNoFreeWill(UCDM.MEGAHORN.get(), new BlockPos(x, 2, z)); soldier.targetSelector.removeAllGoals(goal -> true);
        soldier.dodgeCooldown = soldier.poisonCooldown = soldier.missileCooldown = 100000; soldier.setYRot(0); soldier.setYBodyRot(0); soldier.setYHeadRot(0); return soldier;
    }
    private static Mob foe(GameTestHelper helper, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x, 2, z)); mob.targetSelector.removeAllGoals(goal -> true); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); mob.getAttribute(Attributes.ARMOR).setBaseValue(0); mob.setHealth(500);
        mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY); return mob;
    }
    private static boolean strike(LivingEntity victim, LivingEntity by, float damage) { victim.invulnerableTime = 0; return victim.hurt(victim.damageSources().mobAttack(by), damage); }
    private static void is(GameTestHelper helper, double real, double wanted, double off, String what) { helper.assertTrue(Math.abs(real - wanted) <= off, what + ": " + real + ", not " + wanted); }

    @GameTest(template = "leap_arena", timeoutTicks = 150, batch = "megahorn_blows")
    public static void itsBlowsHurtWhenTheyLand(GameTestHelper helper) {
        floor(helper);
        int[] blows = {MegahornEntity.PUNCH_RIGHT, MegahornEntity.PUNCH_LEFT, MegahornEntity.HAMMER, MegahornEntity.SLASH}, when = {MegahornEntity.PUNCH_HIT, MegahornEntity.PUNCH_HIT, MegahornEntity.HAMMER_HIT, MegahornEntity.SLASH_HIT};
        for (int i = 0; i < blows.length; i++) {
            MegahornEntity soldier = soldier(helper, 8 + i * 14, 20); Mob foe = foe(helper, 8.5 + i * 14, 22.6), behind = foe(helper, 8.5 + i * 14, 18.2); int hit = when[i]; String name = MegahornEntity.clip(blows[i]);
            helper.runAfterDelay(5, () -> { foe.setPos(foe.getX(), soldier.getY(), foe.getZ()); soldier.setTarget(foe); });
            int blow = blows[i];
            helper.runAfterDelay(6, () -> soldier.begin(blow));
            helper.runAfterDelay(6 + hit - 2, () -> is(helper, foe.getHealth(), 500, 0, name + " hurts nobody before it lands"));
            helper.runAfterDelay(6 + hit + 3, () -> { is(helper, foe.getHealth(), 450, 0.5, name + " takes its 50"); is(helper, behind.getHealth(), 500, 0, name + " spares whoever stands behind"); });
        }
        helper.runAfterDelay(60, helper::succeed);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 150, batch = "megahorn_barrage")
    public static void twentyPunchesAndTheLastOneHurls(GameTestHelper helper) {
        floor(helper);
        MegahornEntity soldier = soldier(helper, 20, 20), other = soldier(helper, 26, 20); Mob foe = foe(helper, 20.5, 22.6), aside = foe(helper, 24.2, 21);
        soldier.setTarget(foe); other.setTarget(foe);
        helper.assertTrue(other.mayBarrage(foe), "Nobody batters it yet");
        soldier.begin(MegahornEntity.BARRAGE);
        helper.assertTrue(!other.mayBarrage(foe), "One at a time batters the same prey");
        helper.runAfterDelay(MegahornEntity.BARRAGE_FROM - 3, () -> is(helper, foe.getHealth(), 500, 0, "Half a second of warning"));
        helper.runAfterDelay(MegahornEntity.BARRAGE_LAST - 3, () -> helper.assertTrue(foe.distanceTo(soldier) < 4, "Until the last one it is battered, not thrown: " + foe.distanceTo(soldier)));
        helper.runAfterDelay(MegahornEntity.BARRAGE_LAST + 2, () -> {
            is(helper, 500 - foe.getHealth(), 20 * MegahornEntity.BARRAGE_DAMAGE, 0.5, "Twenty punches, none of them lost to the last"); is(helper, aside.getHealth(), 500, 0, "Whoever stands aside is spared");
        });
        helper.runAfterDelay(MegahornEntity.LASTS[MegahornEntity.BARRAGE] + 5, () -> {
            helper.assertTrue(foe.distanceTo(soldier) > 5, "The last one hurls it: " + foe.distanceTo(soldier)); helper.assertTrue(soldier.barrageCooldown > MegahornEntity.BARRAGE_REST - 10 && other.mayBarrage(foe), "And it rests for a while"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "megahorn_parry")
    public static void struckThreeTimesItParries(GameTestHelper helper) {
        floor(helper);
        MegahornEntity soldier = soldier(helper, 20, 20); Mob foe = foe(helper, 20.5, 23), aside = foe(helper, 20.5, 17.5);
        helper.runAfterDelay(3, () -> {
            strike(soldier, foe, 5); strike(soldier, foe, 5); helper.assertTrue(soldier.action() == MegahornEntity.NONE, "Twice is not enough"); strike(soldier, foe, 5);
            helper.assertTrue(soldier.action() == MegahornEntity.PARRY, "Struck three times it crosses its blades");
        });
        helper.runAfterDelay(9, () -> {
            float health = soldier.getHealth();
            helper.assertTrue(strike(soldier, aside, 10) && soldier.getHealth() < health && soldier.action() == MegahornEntity.PARRY, "A blow from behind goes in");
            health = soldier.getHealth(); Arrow arrow = new Arrow(helper.getLevel(), foe, new ItemStack(Items.ARROW), null); soldier.invulnerableTime = 0;
            helper.assertTrue(soldier.hurt(soldier.damageSources().arrow(arrow, foe), 10) && soldier.getHealth() < health && soldier.action() == MegahornEntity.PARRY, "So does an arrow from the front");
            health = soldier.getHealth(); float was = foe.getHealth();
            helper.assertTrue(!strike(soldier, foe, 200) && soldier.getHealth() == health && soldier.action() == MegahornEntity.RIPOSTE, "A blow from the front stops on the blades, and is answered");
            is(helper, was - foe.getHealth(), MegahornEntity.PARRY_MOST, 0.01, "Half of it goes back, 25 at most"); helper.assertTrue(foe.getDeltaMovement().z > 0.4, "Whoever dealt it is shoved away");
        });
        helper.runAfterDelay(30, () -> { for (int i = 0; i < 4; i++) strike(soldier, aside, 5); helper.assertTrue(soldier.action() != MegahornEntity.PARRY, "The guard takes a while to come back"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "megahorn_guard_end")
    public static void anAxeBreaksItsGuardAndWaitingOpensIt(GameTestHelper helper) {
        floor(helper);
        MegahornEntity chopped = soldier(helper, 12, 20), waited = soldier(helper, 40, 20), fistless = soldier(helper, 26, 40); Mob axe = foe(helper, 12.5, 23), patient = foe(helper, 40.5, 23), third = foe(helper, 26.5, 43);
        axe.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        helper.runAfterDelay(2, () -> { chopped.guardAgainst(axe); waited.guardAgainst(patient); fistless.fire(helper.getLevel(), true, third).discard(); for (int i = 0; i < 4; i++) strike(fistless, third, 5); helper.assertTrue(fistless.action() == MegahornEntity.NONE, "Without both fists it cannot guard"); });
        helper.runAfterDelay(9, () -> { float health = chopped.getHealth(); helper.assertTrue(strike(chopped, axe, 30) && chopped.getHealth() < health && chopped.action() == MegahornEntity.STAGGER, "An axe goes through its guard and stuns it"); });
        helper.runAfterDelay(26, () -> helper.assertTrue(waited.action() == MegahornEntity.PARRY_OPEN && strike(waited, patient, 10), "Nobody struck it: it is open for half a second"));
        helper.runAfterDelay(44, () -> helper.assertTrue(chopped.action() == MegahornEntity.STAGGER, "Stunned for two seconds"));
        helper.runAfterDelay(56, () -> { helper.assertTrue(chopped.action() == MegahornEntity.NONE, "And no longer"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "megahorn_numb")
    public static void aParriedWeaponIsNumbed(GameTestHelper helper) {
        floor(helper);
        MegahornEntity soldier = soldier(helper, 20, 20); var player = helper.makeMockPlayer(GameType.SURVIVAL); player.setPos(helper.absoluteVec(new Vec3(20.5, 2, 23)));
        ItemStack sword = new ItemStack(Items.IRON_SWORD); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword); Mob husk = foe(helper, 24, 23);
        helper.runAfterDelay(2, () -> soldier.guardAgainst(player));
        helper.runAfterDelay(8, () -> {
            soldier.invulnerableTime = 0; helper.assertTrue(!soldier.hurt(soldier.damageSources().playerAttack(player), 12), "Parried");
            helper.assertTrue(MegahornRules.numbed(player) && player.getCooldowns().isOnCooldown(Items.IRON_SWORD), "The weapon rests"); player.attack(husk); is(helper, husk.getHealth(), 500, 0, "And deals no blows meanwhile");
        });
        helper.runAfterDelay(8 + MegahornEntity.PARRY_NUMB + 2, () -> { helper.assertTrue(!MegahornRules.numbed(player), "For a second and a half"); player.attack(husk); helper.assertTrue(husk.getHealth() < 500, "Then it strikes again"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "megahorn_dodge")
    public static void withNowhereToGoItDodgesNothing(GameTestHelper helper) {
        floor(helper);
        MegahornEntity soldier = soldier(helper, 20, 20); Mob foe = foe(helper, 20.5, 24);
        for (int x = 18; x <= 22; x++) for (int y = 2; y <= 6; y++) for (int z = 18; z <= 22; z++) if (x == 18 || x == 22 || z == 18 || z == 22 || y > 4) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);
        helper.runAfterDelay(5, () -> {
            soldier.parryCooldown = 1000; int landed = 0;
            for (int i = 0; i < 200; i++) { soldier.dodgeCooldown = 0; soldier.setHealth(240); if (strike(soldier, foe, 1)) landed++; }
            helper.assertTrue(landed == 200 && !soldier.isDodging(), "Walled in, every one of 200 blows lands, not " + landed); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "megahorn_fists")
    public static void itsFistsLeaveAndGrowBack(GameTestHelper helper) {
        floor(helper);
        MegahornEntity soldier = soldier(helper, 20, 10); Mob foe = foe(helper, 20.5, 30); soldier.setTarget(foe); soldier.begin(MegahornEntity.MISSILE_BOTH);
        helper.runAfterDelay(MegahornEntity.MISSILE_FIRE - 2, () -> helper.assertTrue(soldier.hasFist(0) && soldier.hasFist(1), "They are still there while they smoke"));
        helper.runAfterDelay(MegahornEntity.MISSILE_FIRE + 2, () -> {
            helper.assertTrue(!soldier.hasFist(0) && !soldier.hasFist(1), "Both have gone"); var fists = helper.getLevel().getEntitiesOfClass(MegahornMissileEntity.class, soldier.getBoundingBox().inflate(12));
            helper.assertTrue(fists.size() == 2 && fists.get(0).isRight() != fists.get(1).isRight(), "A right one and a left one, got " + fists.size());
            soldier.strike(foe); helper.assertTrue(soldier.action() == MegahornEntity.SLASH, "Without them it has only its blade");
        });
        helper.runAfterDelay(MegahornEntity.MISSILE_FIRE + MegahornEntity.FIST_BACK + 4, () -> { helper.assertTrue(soldier.hasFist(0) && soldier.hasFist(1), "New ones have grown"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "megahorn_cloud")
    public static void theCloudComesOutOfItsHorn(GameTestHelper helper) {
        floor(helper);
        MegahornEntity soldier = soldier(helper, 20, 20); Mob ahead = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(20.5, 2, 25)), behind = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(20.5, 2, 16));   // (the undead are not poisoned)
        soldier.begin(MegahornEntity.POISON);
        helper.runAfterDelay(MegahornEntity.POISON_FIRE - 2, () -> helper.assertTrue(!soldier.cloudActive() && !ahead.hasEffect(MobEffects.POISON), "Nothing while its chest fills"));
        helper.runAfterDelay(MegahornEntity.POISON_FIRE + 1, () -> {
            Vec3 at = soldier.cloudCenter(); helper.assertTrue(at != null && at.distanceTo(soldier.position().add(0, 2.6, 0.5)) < 1.2 && soldier.cloudRadius() < 2, "It begins small, at the spike of its horn: " + at);
        });
        helper.runAfterDelay(MegahornEntity.POISON_FIRE + 20, () -> {
            helper.assertTrue(soldier.cloudCenter().z > soldier.getZ() + 2 && soldier.cloudRadius() == MegahornEntity.CLOUD_RADIUS, "It rolls ahead and spreads to four blocks");
            helper.assertTrue(ahead.hasEffect(MobEffects.POISON) && !behind.hasEffect(MobEffects.POISON), "Whoever is in it is poisoned, not whoever is behind"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "megahorn_way")
    public static void itPunchesThroughWallsWithoutStopping(GameTestHelper helper) {
        floor(helper);
        for (int x = 1; x < 63; x++) for (int y = 2; y <= 8; y++) for (int z = 18; z <= 21; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        MegahornEntity soldier = helper.spawn(UCDM.MEGAHORN.get(), new BlockPos(20, 2, 12)); Mob foe = foe(helper, 20.5, 32); foe.setNoAi(true);
        soldier.missileCooldown = soldier.poisonCooldown = 100000; soldier.setTarget(foe); int[] took = {0};
        helper.runAfterDelay(2, () -> { soldier.dodgeCooldown = 5; strike(soldier, foe, 1); });   // whoever strikes it is not forgotten behind a wall
        helper.onEachTick(() -> { if (soldier.isAlive() && soldier.getTarget() != foe) soldier.setTarget(foe); if (took[0] == 0 && soldier.getZ() >= helper.absoluteVec(new Vec3(0, 0, 22)).z) took[0] = (int) helper.getTick(); });
        helper.runAfterDelay(200, () -> { helper.assertTrue(took[0] > 0 && took[0] < 110, "Four blocks of stone hold it for " + took[0] + " ticks"); soldier.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "megahorn_flight_stages")
    public static void itCrouchesTakesOffAndLands(GameTestHelper helper) {
        floor(helper); MegahornEntity soldier = soldier(helper, 20, 20); Mob foe = foe(helper, 20.5, 40); boolean[] saw = new boolean[1]; soldier.setTarget(foe);
        helper.runAfterDelay(5, () -> { soldier.takeOff(); helper.assertTrue(soldier.action() == MegahornEntity.TAKEOFF && !soldier.isFlying(), "It crouches first"); });
        helper.runAfterDelay(25, () -> helper.assertTrue(soldier.isFlying() && soldier.getY() > helper.absolutePos(new BlockPos(0, 2, 0)).getY() + 1, "Then it is in the air"));
        helper.onEachTick(() -> { if (helper.getTick() == 40) soldier.land(); if (helper.getTick() > 40 && soldier.action() == MegahornEntity.LAND && !soldier.isFlying() && soldier.onGround()) saw[0] = true; });
        helper.runAfterDelay(130, () -> { helper.assertTrue(saw[0], "It comes down and digs its feet in"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "megahorn_post")
    public static void itsPostIsKeptWithTheWorld(GameTestHelper helper) {
        floor(helper); var king = helper.spawnWithNoFreeWill(UCDM.KING_LURKER.get(), new BlockPos(32, 2, 32)); king.targetSelector.removeAllGoals(goal -> true);
        MegahornEntity soldier = soldier(helper, 32, 22); soldier.guard(king, 2, 5); CompoundTag tag = new CompoundTag(); soldier.saveWithoutId(tag); soldier.discard();
        MegahornEntity back = UCDM.MEGAHORN.get().create(helper.getLevel()); back.load(tag); back.setUUID(java.util.UUID.randomUUID());
        helper.assertTrue(king.getUUID().equals(back.king()) && back.arriving() && back.onGuard(), "It comes back with the world still his guard");
        helper.getLevel().addFreshEntity(back); helper.runAfterDelay(30, () -> { helper.assertTrue(king.getUUID().equals(back.king()) && back.onGuard(), "And goes on to its post"); back.discard(); king.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "megahorn_fusion_stages")
    public static void itComesTogetherAndCracksApart(GameTestHelper helper) {
        floor(helper); MegahornEntity soldier = soldier(helper, 20, 20); soldier.fuseFrom(5, 45); soldier.assemble();
        helper.runAfterDelay(20, () -> helper.assertTrue(soldier.action() == MegahornEntity.FUSE, "Its body comes together first"));
        helper.runAfterDelay(35, () -> helper.assertTrue(soldier.action() == MegahornEntity.SPLIT && soldier.isAlive(), "Before it splits it shakes and cracks"));
        helper.runAfterDelay(50, () -> { helper.assertTrue(soldier.isRemoved(), "And it is a swarm again"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "megahorn_spoils")
    public static void chitinMendsElytraAndTheRocketLastsTwiceAsLong(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL); ItemStack wings = new ItemStack(Items.ELYTRA); wings.setDamageValue(300);
        var anvil = new AnvilUpdateEvent(wings, new ItemStack(MonsterUpdate11.PURPLE_CHITIN.get(), 5), null, 0, player); MegahornRules.anvil(anvil);
        int each = wings.getMaxDamage() / 4; helper.assertTrue(anvil.getOutput().is(Items.ELYTRA) && anvil.getOutput().getDamageValue() == 0 && anvil.getMaterialCost() == Math.ceilDiv(300, each) && anvil.getCost() == anvil.getMaterialCost(), "Three chitin mend 300 of an elytra, not " + anvil.getMaterialCost());
        var other = new AnvilUpdateEvent(new ItemStack(Items.IRON_SWORD), new ItemStack(MonsterUpdate11.PURPLE_CHITIN.get()), null, 0, player); MegahornRules.anvil(other); helper.assertTrue(other.getOutput().isEmpty(), "It mends nothing else");
        ItemStack violet = new ItemStack(UCDM.VIOLET_ROCKET.get()); helper.assertTrue(violet.get(DataComponents.FIREWORKS).flightDuration() + 1 == 2 * (3 + 1), "Twice as long as the best of the others");
        var recipe = helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ucdm", "violet_rocket")); helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(helper.getLevel().registryAccess()).getCount() == 6
                && recipe.get().value().getResultItem(helper.getLevel().registryAccess()).getItem() instanceof VioletRocketItem, "A gland makes six of them"); helper.succeed();
    }
}
