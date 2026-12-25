package net.megonha.ucdm.entity;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Killer Kazuo and the Berinkong as remade in 0.69.0, and what is made of their drops. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ApeGameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); pig.setHealth(1000); return pig;
    }
    /** One that does only what it is told, looking south (+z). */
    private static <T extends ApeEntity> T tame(GameTestHelper helper, EntityType<T> type, BlockPos pos) {
        T ape = helper.spawnWithNoFreeWill(type, pos); ape.targetSelector.removeAllGoals(goal -> true);   // that leaves it choosing its own prey, and turning to it
        ape.setYRot(0); ape.setYBodyRot(0); ape.setYHeadRot(0); return ape;
    }
    private static ServerPlayer player(GameTestHelper helper, String name, BlockPos at, float yaw, float pitch) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setGameMode(GameType.SURVIVAL); player.getInventory().clearContent(); player.removeAllEffects(); Paralysis.release(player);
        BlockPos pos = helper.absolutePos(at); player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, pitch); return player;
    }
    private static float lost(LivingEntity victim) { return 1000 - victim.getHealth(); }
    private static double z(GameTestHelper helper, Entity entity) { return entity.getZ() - helper.absolutePos(BlockPos.ZERO).getZ(); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ape_blow")
    public static void theBlowLandsWithTheFistsOnWhoeverIsInFront(GameTestHelper helper) {
        floor(helper);
        var ape = tame(helper, MonsterUpdate4.KILLER_KAZUO.get(), new BlockPos(32, 2, 30));
        var ahead = pig(helper, new BlockPos(32, 2, 34)); var beside = pig(helper, new BlockPos(31, 2, 34)); var behind = pig(helper, new BlockPos(32, 2, 26));
        ape.startBlow(ahead, ApeEntity.SLAM);
        helper.runAfterDelay(ApeEntity.HIT[ApeEntity.SLAM] - 3, () -> helper.assertTrue(lost(ahead) == 0, "Nothing hurts before the fists come down"));
        helper.runAfterDelay(ApeEntity.HIT[ApeEntity.SLAM] + 2, () -> {
            helper.assertTrue(lost(ahead) >= 20 && lost(beside) >= 20 && lost(behind) == 0, "Both in front are hit and not the one behind: " + lost(ahead) + ", " + lost(beside) + ", " + lost(behind));
            helper.assertTrue(Paralysis.paralyzed(ahead) && ape.getAttributeValue(Attributes.ATTACK_DAMAGE) == 16, "Stunned, and its strength is back to normal");
            helper.succeed();
        });
    }
    /** Enemies to one another, of different kinds: each blow hurts the other ape, but never one of its own kind standing by. */
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ape_rivals")
    public static void theTwoKindsHurtEachOther(GameTestHelper helper) {
        floor(helper);
        rivals(helper, MonsterUpdate4.KILLER_KAZUO.get(), MonsterUpdate7.BERINKONG.get(), 16); rivals(helper, MonsterUpdate7.BERINKONG.get(), MonsterUpdate4.KILLER_KAZUO.get(), 46);
        helper.runAfterDelay(ApeEntity.HIT[ApeEntity.SLAM] + 4, helper::succeed);
    }
    private static void rivals(GameTestHelper helper, EntityType<? extends ApeEntity> one, EntityType<? extends ApeEntity> other, int x) {
        var ape = tame(helper, one, new BlockPos(x, 2, 30)); var rival = tame(helper, other, new BlockPos(x, 2, 34)); var kin = tame(helper, one, new BlockPos(x + 1, 2, 34));
        ape.setTarget(rival); ape.startBlow(rival, ApeEntity.SLAM);
        helper.runAfterDelay(ApeEntity.HIT[ApeEntity.SLAM] + 2, () -> helper.assertTrue(rival.getHealth() < rival.getMaxHealth() - 12 && kin.getHealth() == kin.getMaxHealth(),
                ape.getType() + " hurts the other kind and not its own: " + rival.getHealth() + "/" + rival.getMaxHealth() + ", " + kin.getHealth()));
    }
    /** Left to themselves, one hits, the other hits back. */
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "ape_fight")
    public static void theTwoKindsFight(GameTestHelper helper) {
        floor(helper);
        var kazuo = helper.spawn(MonsterUpdate4.KILLER_KAZUO.get(), new BlockPos(32, 2, 26)); var berinkong = helper.spawn(MonsterUpdate7.BERINKONG.get(), new BlockPos(32, 2, 34));
        kazuo.setTarget(berinkong);
        helper.succeedWhen(() -> helper.assertTrue(kazuo.getHealth() < 110 && berinkong.getHealth() < 120, "Both bleed: Kazuo " + kazuo.getHealth() + ", Berinkong " + berinkong.getHealth()));
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ape_dodge")
    public static void theBlowCanBeDodged(GameTestHelper helper) {
        floor(helper);
        var ape = tame(helper, MonsterUpdate7.BERINKONG.get(), new BlockPos(32, 2, 30)); var pig = pig(helper, new BlockPos(32, 2, 33));
        ape.startBlow(pig, ApeEntity.RIGHT);
        helper.runAfterDelay(6, () -> pig.moveTo(pig.getX() + 5, pig.getY(), pig.getZ()));
        helper.runAfterDelay(22, () -> { helper.assertTrue(lost(pig) == 0 && ape.action() == ApeEntity.NONE, "Out of the way in time, it takes nothing: " + lost(pig)); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "ape_stun")
    public static void nobodyIsStunnedWithoutRest(GameTestHelper helper) {
        floor(helper);
        var ape = tame(helper, MonsterUpdate7.BERINKONG.get(), new BlockPos(32, 2, 30)); var pig = pig(helper, new BlockPos(32, 2, 36));
        helper.assertTrue(ape.doHurtTarget(pig) && Paralysis.paralyzed(pig), "The first blow stuns");
        helper.runAfterDelay(ApeEntity.STUN_TICKS + 5, () -> {
            float before = pig.getHealth(); helper.assertTrue(!Paralysis.paralyzed(pig), "It comes to after a second and a half");
            helper.assertTrue(ape.doHurtTarget(pig) && pig.getHealth() < before && !Paralysis.paralyzed(pig), "Hit again at once it is hurt, but not stunned");
        });
        helper.runAfterDelay(ApeEntity.STUN_TICKS + ApeEntity.STUN_REST + 5, () -> { helper.assertTrue(ape.doHurtTarget(pig) && Paralysis.paralyzed(pig), "Four seconds later it can be stunned again"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "ape_leap")
    public static void theLeapCrushesAndThrowsAside(GameTestHelper helper) {
        floor(helper);
        var ape = tame(helper, MonsterUpdate7.BERINKONG.get(), new BlockPos(32, 2, 20)); var pig = pig(helper, new BlockPos(32, 2, 30)); double from = pig.getZ();
        ape.setTarget(pig); helper.assertTrue(ape.startLeap(pig), "Open ground, prey in sight: it leaps");
        double[] top = {0}; helper.onEachTick(() -> top[0] = Math.max(top[0], ape.getY() - helper.absolutePos(new BlockPos(0, 2, 0)).getY()));
        helper.succeedWhen(() -> {
            helper.assertTrue(lost(pig) > 5, "Crushed under it, lost " + lost(pig) + " with the ape at " + z(helper, ape));
            helper.assertTrue(top[0] > 1.5 && Math.abs(z(helper, ape) - 30.5) < 2.5, "It flew (" + top[0] + ") and came down on it, at " + z(helper, ape));
            helper.assertTrue(pig.position().subtract(ape.position()).horizontalDistance() > 1.8 || Math.abs(pig.getZ() - from) > 1, "And it was thrown aside");
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "ape_leap_wall")
    public static void itDoesNotLeapThroughWallsNorIntoLava(GameTestHelper helper) {
        floor(helper);
        var ape = tame(helper, MonsterUpdate4.KILLER_KAZUO.get(), new BlockPos(32, 2, 12)); var open = pig(helper, new BlockPos(32, 2, 22));
        helper.assertTrue(ape.leapAt(open) != null, "In the open it can leap");
        for (int x = 26; x < 39; x++) for (int y = 8; y < 14; y++) helper.setBlock(new BlockPos(x, y, 17), Blocks.STONE);   // it sees its prey under this, but its body does not fit
        helper.assertTrue(ape.leapAt(open) == null, "A lintel in the way: it does not leap into it");
        var other = tame(helper, MonsterUpdate7.BERINKONG.get(), new BlockPos(32, 2, 34)); var bathing = pig(helper, new BlockPos(32, 2, 44));
        helper.assertTrue(other.leapAt(bathing) != null, "Open here too");
        for (int x = 30; x < 35; x++) for (int z = 42; z < 47; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
        helper.assertTrue(other.leapAt(bathing) == null, "It does not leap into lava");
        var high = pig(helper, new BlockPos(24, 9, 34)); high.setNoGravity(true);
        helper.assertTrue(other.leapAt(high) == null, "Nor at prey out of its reach");
        helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ape_bound")
    public static void itHopsToTheSideButNeverIntoLava(GameTestHelper helper) {
        floor(helper);
        var ape = tame(helper, MonsterUpdate7.BERINKONG.get(), new BlockPos(16, 2, 20)); var pig = pig(helper, new BlockPos(16, 2, 32)); double x = ape.getX();
        helper.assertTrue(ape.startBound(pig), "Open ground on both sides: it hops");
        for (int i = 42; i < 47; i++) for (int z = 10; z < 40; z++) helper.setBlock(new BlockPos(i, 1, z), Blocks.LAVA);
        for (int i = 50; i < 55; i++) for (int z = 10; z < 40; z++) helper.setBlock(new BlockPos(i, 1, z), Blocks.AIR);
        var trapped = tame(helper, MonsterUpdate7.BERINKONG.get(), new BlockPos(48, 2, 20)); var bait = pig(helper, new BlockPos(48, 2, 32));
        helper.assertTrue(!trapped.startBound(bait) && trapped.action() == ApeEntity.NONE, "Lava on one side and a hole on the other: it stays on its way");
        helper.runAfterDelay(20, () -> { double moved = Math.abs(ape.getX() - x); helper.assertTrue(moved > 2 && moved < 4.5 && ape.onGround(), "A hop of about three blocks to the side, was " + moved); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "ape_roar")
    public static void itRoarsAtNewPreyOnlyNowAndThen(GameTestHelper helper) {
        floor(helper);
        var ape = tame(helper, MonsterUpdate4.KILLER_KAZUO.get(), new BlockPos(32, 2, 12)); var first = pig(helper, new BlockPos(32, 2, 32)); var second = pig(helper, new BlockPos(36, 2, 32));
        helper.runAfterDelay(2, () -> {
            ape.notice(first); helper.assertTrue(ape.action() == ApeEntity.ROAR, "It rears up and roars at its prey");
            Vec3 at = ape.position();
            helper.runAfterDelay(ApeEntity.LENGTH[ApeEntity.ROAR] + 2, () -> {
                helper.assertTrue(ape.action() == ApeEntity.NONE && ape.position().distanceTo(at) < 0.2, "It stood still for the roar, then moves on");
                ape.notice(second); helper.assertTrue(ape.action() == ApeEntity.NONE, "Not again for half a minute"); helper.succeed();
            });
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "ape_jungle")
    public static void kazuoOpensItsWayThroughTheJungle(GameTestHelper helper) {
        floor(helper);
        var wild = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        for (int x = 1; x < 63; x++) for (int y = 2; y < 12; y++) for (int z = 34; z < 38; z++) helper.setBlock(new BlockPos(x, y, z), wild);
        for (int x = 28; x < 37; x++) { helper.setBlock(new BlockPos(x, 1, 40), Blocks.DIRT); for (int y = 2; y < 7; y++) helper.setBlock(new BlockPos(x, y, 40), Blocks.BAMBOO); }
        BlockPos log = new BlockPos(32, 2, 35); helper.setBlock(log, Blocks.JUNGLE_LOG);
        helper.assertTrue(!KillerKazuoEntity.undergrowth(wild.setValue(LeavesBlock.PERSISTENT, true)) && !KillerKazuoEntity.undergrowth(Blocks.JUNGLE_LOG.defaultBlockState()), "Leaves placed by hand and logs are not undergrowth");
        var kazuo = helper.spawn(MonsterUpdate4.KILLER_KAZUO.get(), new BlockPos(32, 2, 26)); var pig = pig(helper, new BlockPos(32, 2, 50));
        kazuo.setTarget(pig);
        helper.succeedWhen(() -> { helper.assertTrue(z(helper, kazuo) > 42, "Still in the thicket at " + z(helper, kazuo)); helper.assertBlockPresent(Blocks.JUNGLE_LOG, log); });
    }

    // --- What their drops make ---
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "ape_drops")
    public static void theyLeaveWhatTheNewGearIsMadeOf(GameTestHelper helper) {
        floor(helper);
        var kazuo = tame(helper, MonsterUpdate4.KILLER_KAZUO.get(), new BlockPos(20, 2, 20)); var berinkong = tame(helper, MonsterUpdate7.BERINKONG.get(), new BlockPos(44, 2, 44));
        kazuo.kill(); berinkong.kill();
        helper.assertTrue(dropped(helper, kazuo, MonsterUpdate4.KAZUO_TENDON.get()), "The Kazuo leaves its tendons");
        helper.assertTrue(dropped(helper, berinkong, MonsterUpdate7.PURPLE_YEAST.get()), "The Berinkong leaves its yeast");
        for (String recipe : new String[]{"jungle_king_bracelet", "reinforced_grappling_hook", "aged_wine"})
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, recipe)).isPresent(), "There is a recipe for " + recipe);
        helper.succeed();
    }
    private static boolean dropped(GameTestHelper helper, Entity from, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, from.getBoundingBox().inflate(3)).stream().anyMatch(drop -> drop.getItem().is(item));
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "ape_bracelet")
    public static void theBraceletHalvesParalysis(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, "ucdm_bracelet", new BlockPos(32, 2, 32), 0, 0); long now = helper.getLevel().getGameTime();
        Paralysis.apply(player, 80);
        helper.assertTrue(player.getPersistentData().getLong(Paralysis.UNTIL) - now == 80, "Without it, the whole paralysis"); Paralysis.release(player);
        player.getInventory().add(new ItemStack(MonsterUpdate4.JUNGLE_KING_BRACELET.get()));
        Paralysis.apply(player, 80);
        helper.assertTrue(player.getPersistentData().getLong(Paralysis.UNTIL) - now == 40, "With it in the inventory, half"); Paralysis.release(player);
        player.addEffect(new MobEffectInstance(UCDM.PARALYSIS, 200));
        var effect = player.getEffect(UCDM.PARALYSIS); helper.assertTrue(effect != null && effect.getDuration() == 100, "The potion's too, is " + effect);
        player.removeAllEffects(); Paralysis.release(player); player.getInventory().clearContent(); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "ape_wine")
    public static void theAgedWineStrengthensAndMakesDizzy(GameTestHelper helper) {
        ServerPlayer player = player(helper, "ucdm_wine", new BlockPos(32, 2, 32), 0, 0);
        ItemStack left = new ItemStack(MonsterUpdate7.AGED_WINE.get()).finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(player.hasEffect(MobEffects.DAMAGE_BOOST) && player.hasEffect(MobEffects.DAMAGE_RESISTANCE) && player.hasEffect(MobEffects.CONFUSION), "Strength, resistance and a turning head");
        helper.assertTrue(player.getEffect(MobEffects.CONFUSION).getDuration() < 200 && player.getEffect(MobEffects.DAMAGE_BOOST).getDuration() >= 3000, "The dizziness is brief, the strength is not");
        helper.assertTrue(left.is(Items.GLASS_BOTTLE), "The bottle is left"); player.removeAllEffects(); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "ape_harpoon")
    public static void theReinforcedHookDragsTheLightAndOnlyWoundsTheHeavy(GameTestHelper helper) {
        floor(helper);
        ServerPlayer hunter = player(helper, "ucdm_harpoon", new BlockPos(32, 2, 10), 0, 3); ItemStack hook = new ItemStack(MonsterUpdate4.REINFORCED_GRAPPLING_HOOK.get());
        hunter.setItemInHand(InteractionHand.MAIN_HAND, hook);
        var light = pig(helper, new BlockPos(32, 2, 28));
        hook.use(helper.getLevel(), hunter, InteractionHand.MAIN_HAND);
        ServerPlayer other = player(helper, "ucdm_harpoon2", new BlockPos(50, 2, 10), 0, 0); ItemStack second = new ItemStack(MonsterUpdate4.REINFORCED_GRAPPLING_HOOK.get());
        other.setItemInHand(InteractionHand.MAIN_HAND, second);
        var heavy = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(50, 2, 28)); double stood = heavy.getZ();
        second.use(helper.getLevel(), other, InteractionHand.MAIN_HAND);
        helper.assertTrue(GrappleHookEntity.light(light) && !GrappleHookEntity.light(heavy), "A pig is light, an iron golem is not");
        helper.succeedWhen(() -> {
            helper.assertTrue(lost(light) >= 7 && heavy.getHealth() < heavy.getMaxHealth(), "Both are wounded: " + lost(light) + ", " + heavy.getHealth());
            helper.assertTrue(light.distanceTo(hunter) < 4 && GrapplingHookItem.hookOf(hunter) == null, "The pig is brought to the hunter's feet, is at " + light.distanceTo(hunter));
            helper.assertTrue(Math.abs(heavy.getZ() - stood) < 1.5 && GrapplingHookItem.hookOf(other) == null, "The golem stays where it was and the hook lets go");
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ape_hook_reach")
    public static void theReinforcedHookReachesFurther(GameTestHelper helper) {
        floor(helper);
        for (int x = 26; x < 39; x++) for (int y = 2; y < 14; y++) helper.setBlock(new BlockPos(x, y, 61), Blocks.STONE);
        ServerPlayer player = player(helper, "ucdm_reach", new BlockPos(32, 2, 4), 0, -6); ItemStack hook = new ItemStack(MonsterUpdate4.REINFORCED_GRAPPLING_HOOK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, hook); hook.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        var thrown = GrapplingHookItem.hookOf(player);
        helper.succeedWhen(() -> { helper.assertTrue(thrown != null && thrown.isStuck() && thrown.ropeLength > 50, "It bites into a wall more than fifty blocks away"); thrown.release(); });
    }
}
