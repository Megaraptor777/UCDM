package net.megonha.ucdm.arsenal;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MonsterUpdate3;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Arsenal Update: the metal bows, the Sauronyx and Arkarnis sabers and the Arkarnis claw. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ArsenalGameTests {
    private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(at));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }
    private static Pig pig(GameTestHelper helper, BlockPos at) {
        Pig pig = helper.spawn(EntityType.PIG, at); pig.setNoAi(true);
        return pig;
    }
    private static Arrow arrow(GameTestHelper helper, ServerPlayer player, MetalBowItem.Kind kind) {
        ItemStack bow = new ItemStack(Arsenal.bow(kind).get());
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        return (Arrow) Arsenal.bow(kind).get().customArrow(arrow, new ItemStack(Items.ARROW), bow);
    }

    @GameTest(template = "large", timeoutTicks = 20)
    public static void metalBowsHitLikeSeventyPercentOfTheirSwords(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(5, 2, 5));
        for (MetalBowItem.Kind kind : MetalBowItem.Kind.values()) {
            Arrow arrow = arrow(helper, player, kind);
            double full = arrow.getBaseDamage() * 3.0 * kind.velocity;
            helper.assertTrue(Math.abs(full - kind.damage) < 0.01, kind + ": a fully drawn arrow hits for " + kind.damage + ", got " + full);
            helper.assertTrue(kind.id().equals(Arsenal.bowOf(arrow)), kind + ": the arrow remembers its bow");
            helper.assertTrue((arrow.getPierceLevel() >= 3) == (kind == MetalBowItem.Kind.ULTRACARBON), kind + ": only ultracarbon pierces three");
            arrow.discard();
        }
        helper.assertTrue(MetalBowItem.Kind.NIOBIUM.damage == 56 && MetalBowItem.Kind.TITANIUM.damage == 21, "70% of the niobium (80) and titanium (30) swords");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20)
    public static void tungstenArrowsThrowBackAndStun(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(2, 2, 2));
        Pig pig = pig(helper, new BlockPos(8, 2, 8));
        Arrow arrow = arrow(helper, player, MetalBowItem.Kind.TUNGSTEN);
        arrow.setDeltaMovement(1, 0, 0);
        pig.hurt(helper.getLevel().damageSources().arrow(arrow, player), 1);
        var slow = pig.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        helper.assertTrue(slow != null && slow.getAmplifier() == 4, "The tungsten arrow stuns");
        helper.assertTrue(pig.getDeltaMovement().x > 1, "and throws its target back along the arrow's flight");
        arrow.discard(); player.discard(); pig.discard();
        helper.succeed();
    }

    /** On its own: a monster of a test alongside could kill the pig before the cloud acts. */
    @GameTest(template = "large", timeoutTicks = 60, batch = "californium_cloud")
    public static void californiumArrowsLeaveARadioactiveCloud(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(5, 2, 5));
        Pig pig = pig(helper, new BlockPos(6, 2, 5));
        Arrow arrow = arrow(helper, player, MetalBowItem.Kind.CALIFORNIUM);
        Vec3 at = helper.absoluteVec(new Vec3(5.5, 2, 5.5));
        NeoForge.EVENT_BUS.post(new ProjectileImpactEvent(arrow, new BlockHitResult(at, Direction.UP, BlockPos.containing(at), false)));
        // Checked every tick (the cloud acts every half second), so other tests running alongside cannot spoil it later.
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.hasEffect(MobEffects.POISON) && pig.hasEffect(MobEffects.WEAKNESS), "The cloud poisons and weakens whoever stands in it (pig alive " + pig.isAlive()
                    + ", found in the level " + !helper.getLevel().getEntitiesOfClass(Pig.class, pig.getBoundingBox()).isEmpty() + ", " + pig.position().distanceTo(at) + " blocks from it)");
            helper.assertTrue(!player.hasEffect(MobEffects.POISON), "but not its shooter");
            arrow.discard(); player.discard(); pig.discard();
        });
    }

    @GameTest(template = "large", timeoutTicks = 20)
    public static void overchargedNiobiumArrowsDischarge(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        Pig hit = pig(helper, new BlockPos(8, 2, 8)), near = pig(helper, new BlockPos(9, 2, 8));
        near.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); near.setHealth(200);
        Arrow plain = arrow(helper, player, MetalBowItem.Kind.NIOBIUM);
        NeoForge.EVENT_BUS.post(new ProjectileImpactEvent(plain, new EntityHitResult(hit)));
        helper.assertTrue(near.getHealth() == 200, "A plain niobium arrow does not discharge");
        Arrow charged = arrow(helper, player, MetalBowItem.Kind.NIOBIUM);
        charged.getPersistentData().putBoolean(MetalBowItem.OVERCHARGED, true);
        NeoForge.EVENT_BUS.post(new ProjectileImpactEvent(charged, new EntityHitResult(hit)));
        helper.assertTrue(near.getHealth() <= 200 - Arsenal.DISCHARGE_DAMAGE + 0.01, "An overcharged one hurts the creatures around its target");
        helper.assertTrue(hit.getHealth() == hit.getMaxHealth(), "but leaves the arrow's own target to the arrow");
        helper.assertTrue(!charged.getPersistentData().getBoolean(MetalBowItem.OVERCHARGED), "and discharges only once");
        plain.discard(); charged.discard(); player.discard(); hit.discard(); near.discard();
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void theSabersCarryTheirMonstersAbilities(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(5, 2, 5));
        Pig pig = pig(helper, new BlockPos(6, 2, 5));
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500); pig.setHealth(500);

        new ItemStack(Arsenal.SAURONYX_SABER.get()).hurtEnemy(pig, player);
        helper.assertTrue(pig.hasEffect(MonsterUpdate8.THERMOJURASSIC_VENOM), "The Sauronyx saber poisons with thermojurassic venom");

        helper.assertTrue(Arsenal.ARKARNIS_SABER.get().getDefaultInstance().is(net.minecraft.tags.ItemTags.SWORDS), "The Arkarnis saber is a sword");
        player.discard(); pig.discard();
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20)
    public static void theArkarnisDropsItsClaws(GameTestHelper helper) {
        var arkarnis = helper.spawn(MonsterUpdate3.ARKARNIS.get(), new BlockPos(5, 2, 5)); arkarnis.setNoAi(true);
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "entities/arkarnis")));
        var params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, arkarnis)
                .withParameter(LootContextParams.ORIGIN, arkarnis.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().generic()).create(LootContextParamSets.ENTITY);
        helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("ucdm:arkarnis_fang")) == Arsenal.ARKARNIS_CLAW.get(),
                "The fangs of older worlds become claws");
        int claws = 0;
        for (int i = 0; i < 100; i++) for (ItemStack stack : table.getRandomItems(params)) if (stack.is(Arsenal.ARKARNIS_CLAW.get())) claws += stack.getCount();
        helper.assertTrue(claws >= 30 && claws <= 70, "About half of the Arkarnis drop a claw, got " + claws + " in 100");
        arkarnis.discard();
        helper.succeed();
    }
}
