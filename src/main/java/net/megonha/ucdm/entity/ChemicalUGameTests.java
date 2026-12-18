package net.megonha.ucdm.entity;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.ChemicalUBrewing;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Chemical U Update: mod weapons and Cosmic Transcendence pass the damage cap, the Chemical U itself, and the cosmic hierarchy ladder. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ChemicalUGameTests {
    /** The helper's mock player is always creative; the ladder needs one that is not. */
    private static ServerPlayer survivalPlayer(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-survivor"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);   // the test server places players in creative
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        return player;
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "universal_rules")
    public static void modWeaponsAndCosmicTranscendenceIgnoreTheCap(GameTestHelper helper) {
        var victim = helper.spawn(UCDM.KAKAREKO.get(), new BlockPos(10, 2, 10)); victim.setNoAi(true);
        var player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        var sources = helper.getLevel().damageSources();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        helper.assertTrue(UniversalRules.capped(victim, sources.playerAttack(player)), "A vanilla sword is still capped");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UCDM.UPSCALE.get()));
        helper.assertTrue(UniversalRules.capped(victim, sources.playerAttack(player)), "A mod item that is no weapon (a scale) is still capped");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UCDM.RUSTED_SWORD.get()));
        helper.assertTrue(!UniversalRules.capped(victim, sources.playerAttack(player)), "A mod weapon ignores the cap");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        player.addEffect(new MobEffectInstance(UCDM.COSMIC_TRANSCENDENCE, 200));
        helper.assertTrue(!UniversalRules.capped(victim, sources.playerAttack(player)), "Cosmic Transcendence lets any weapon ignore the cap");
        player.discard(); victim.discard();
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20)
    public static void upscaleAndStrengthTwoBrewTheChemicalU(GameTestHelper helper) {
        var recipe = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "upscale"));
        helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(UCDM.UPSCALE.get()),
                "The four scales craft the Upscale");
        ChemicalUBrewing brewing = new ChemicalUBrewing();
        ItemStack strong = PotionContents.createItemStack(Items.POTION, Potions.STRONG_STRENGTH), weak = PotionContents.createItemStack(Items.POTION, Potions.STRENGTH);
        ItemStack upscale = new ItemStack(UCDM.UPSCALE.get());
        helper.assertTrue(brewing.getOutput(strong, upscale).is(UCDM.CHEMICAL_U.get()), "Strength II + Upscale brews the Chemical U");
        helper.assertTrue(brewing.getOutput(weak, upscale).isEmpty(), "Strength I does not");
        helper.assertTrue(brewing.getOutput(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_STRENGTH), upscale).isEmpty(), "Splash potions do not");

        ServerPlayer player = survivalPlayer(helper);
        ItemStack drink = new ItemStack(UCDM.CHEMICAL_U.get());
        ItemStack left = drink.finishUsingItem(helper.getLevel(), player);
        var effect = player.getEffect(UCDM.COSMIC_TRANSCENDENCE);
        helper.assertTrue(effect != null && effect.getDuration() == 3600, "Drinking it gives 3 minutes of Cosmic Transcendence");
        helper.assertTrue(left.is(Items.GLASS_BOTTLE), "It leaves the bottle");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20)
    public static void theLadderOpensStepByStepAndInStrengthOrder(GameTestHelper helper) {
        helper.assertTrue(BossLadder.unlocked(List.of(), BossLadder.Step.COMMON), "Common bosses are always open");
        helper.assertTrue(!BossLadder.unlocked(List.of(), BossLadder.Step.PENTAGON), "The Pentagon needs a common boss");
        helper.assertTrue(BossLadder.unlocked(List.of("rocket_tyrant"), BossLadder.Step.PENTAGON)
                && !BossLadder.unlocked(List.of("rocket_tyrant"), BossLadder.Step.PRIMORDIAL), "One step at a time");
        helper.assertTrue(BossLadder.unlocked(List.of("aerocolossus"), BossLadder.Step.SENTINELS), "Sentinels need a guardian");
        for (BossLadder.Step step : BossLadder.Step.values()) {
            List<BossLadder.Boss> list = BossLadder.of(step);
            helper.assertTrue(!list.isEmpty(), step + " has bosses");
            for (int i = 1; i < list.size(); i++) {
                BossLadder.Boss a = list.get(i - 1), b = list.get(i);
                if (!a.inMod() || !b.inMod()) continue;
                helper.assertTrue(a.health() < b.health() || a.health() == b.health() && a.damage() <= b.damage(), a.id() + " comes before " + b.id());
            }
            // bosses not in the mod yet close their tab
            boolean soon = false;
            for (BossLadder.Boss boss : list) { if (!boss.inMod()) soon = true; else helper.assertTrue(!soon, boss.id() + " must come before the coming-soon bosses"); }
        }
        var advancements = helper.getLevel().getServer().getAdvancements();
        for (BossLadder.Boss boss : BossLadder.ALL) {
            if (!boss.inMod()) continue;
            helper.assertTrue(advancements.get(BossProgression.advancement(boss.id())) != null, "Advancement for " + boss.id());
            helper.assertTrue(BossLadder.of(boss.type().get()) == boss, "Type lookup for " + boss.id());
        }
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40, batch = "boss_progression")
    public static void lockedBossesShrugOffTheUnworthyUntilTheyClimb(GameTestHelper helper) {
        BossProgression.inTests = true;   // this batch runs alone, so the switch cannot leak into other tests
        try { climb(helper); } finally { BossProgression.inTests = false; }
    }
    private static void climb(GameTestHelper helper) {
        ServerPlayer survivor = survivalPlayer(helper);
        var spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(20, 2, 20));
        survivor.teleportTo(spot.x, spot.y, spot.z);
        var creative = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(creative.connection.getConnection());
        var kakareko = helper.spawn(UCDM.KAKAREKO.get(), new BlockPos(10, 2, 10)); kakareko.setNoAi(true);
        helper.assertTrue(!BossProgression.mayFace(survivor, UCDM.KAKAREKO.get()), "A fresh player cannot face a Pentagon Demon");
        helper.assertTrue(!BossProgression.mayCall(survivor, UCDM.KAKAREKO.get()), "...nor summon one");
        helper.assertTrue(BossProgression.mayFace(survivor, BossUpdate.ROCKET_TYRANT.get()), "Common bosses are free");
        helper.assertTrue(BossProgression.mayFace(creative, UCDM.KAKAREKO.get()), "Creative players face anything");
        float before = kakareko.getHealth();
        kakareko.hurt(kakareko.damageSources().playerAttack(survivor), 20);
        helper.assertTrue(kakareko.getHealth() == before, "A locked boss takes nothing from the unworthy");
        kakareko.invulnerableTime = 0;
        kakareko.hurt(kakareko.damageSources().playerAttack(creative), 20);
        helper.assertTrue(kakareko.getHealth() < before, "...but a creative player can hurt it");

        // a Rocket Tyrant dies next to the survivor: being there is enough to be credited
        var tyrant = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), new BlockPos(30, 2, 30)); tyrant.setNoAi(true);
        tyrant.kill();
        helper.assertTrue(BossProgression.defeated(survivor, "rocket_tyrant"), "Standing near a boss's death counts as a defeat");
        helper.assertTrue(BossProgression.mayFace(survivor, UCDM.KAKAREKO.get()) && !BossProgression.mayFace(survivor, UCDM.ZASWORDER.get()),
                "The Pentagon opens, the Primordial Demons stay closed");
        kakareko.invulnerableTime = 0;
        float mid = kakareko.getHealth();
        kakareko.hurt(kakareko.damageSources().playerAttack(survivor), 20);
        helper.assertTrue(kakareko.getHealth() < mid, "Now the survivor can hurt the demon");
        survivor.discard(); creative.discard(); kakareko.discard();
        helper.succeed();
    }
}
