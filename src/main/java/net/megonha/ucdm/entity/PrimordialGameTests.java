package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.tech.Specimens;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The releases of primordial energy and what keeps them off. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public final class PrimordialGameTests {
    private PrimordialGameTests() { }
    /** From the weakest to the strongest. */
    private static final String[] METALS = {"meganium", "adamantite", "platinum", "titanium", "tungsten", "californium", "ultracarbon", "niobium"};
    private static ItemStack piece(String metal, String part) { return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, metal + "_" + part))); }
    private static Mob wearing(GameTestHelper helper, BlockPos pos, String metal) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, pos); mob.setNoAi(true); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(1000); mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        if (metal != null) {
            mob.setItemSlot(EquipmentSlot.HEAD, piece(metal, "helmet")); mob.setItemSlot(EquipmentSlot.CHEST, piece(metal, "chestplate"));
            mob.setItemSlot(EquipmentSlot.LEGS, piece(metal, "leggings")); mob.setItemSlot(EquipmentSlot.FEET, piece(metal, "boots"));
        }
        return mob;
    }
    private static float lost(LivingEntity victim, Runnable blow) { victim.setHealth(1000); victim.invulnerableTime = 0; blow.run(); return 1000 - victim.getHealth(); }
    private static boolean about(double a, double b) { return Math.abs(a - b) < 0.05; }

    /** Each metal is better than the one before it at everything, and by enough to be seen. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "primordial_steps")
    public static void eachArmourIsNotablyBetterThanTheLast(GameTestHelper helper) {
        int[] armour = {24, 28, 32, 37, 43, 50, 58, 70}; float[] tough = {12, 16, 20, 24, 30, 36, 44, 56};
        for (int i = 0, worn = 0; i < METALS.length; i++) {
            int total = 0; float toughness = 0;
            for (String part : new String[]{"helmet", "chestplate", "leggings", "boots"}) { ArmorItem item = (ArmorItem) piece(METALS[i], part).getItem(); total += item.getDefense(); toughness += item.getToughness(); }
            helper.assertTrue(total == armour[i] && toughness == tough[i], METALS[i] + ": " + total + " armour, " + toughness + " toughness");
            int life = piece(METALS[i], "chestplate").getMaxDamage(); helper.assertTrue(life > worn, METALS[i] + " lasts longer than the one before it: " + life + ", " + worn); worn = life;
        }
        helper.succeed();
    }
    /** From titanium on; never less against anything than the metal before it. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "primordial_inherits")
    public static void eachMetalKeepsWhatTheLastOneResisted(GameTestHelper helper) {
        float[] before = new float[Release.values().length]; int guarded = 0;
        for (int i = 0; i < METALS.length; i++) {
            Mob mob = wearing(helper, new BlockPos(1, 2, 1), METALS[i]); int more = 0;
            for (Release release : Release.values()) {
                float now = PrimordialEnergy.resistance(mob, release), every = Math.max(0, (i - 2) * 10); boolean special = now > every + 1; if (special) more++;
                helper.assertTrue(i < 3 ? now == 0 : about(now, special ? every + 15 : every) && now >= before[release.ordinal()] + 9.9, METALS[i] + " against " + release + ": " + now + ", before " + before[release.ordinal()]); before[release.ordinal()] = now;
            }
            helper.assertTrue(more == Math.max(0, i - 2), METALS[i] + " is best against " + more); mob.discard(); guarded = more;
        }
        helper.assertTrue(guarded == 5, "Niobium has all five"); helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40, batch = "primordial_blows")
    public static void onlyPrimordialBlowsAreResisted(GameTestHelper helper) {
        Mob niobium = wearing(helper, new BlockPos(1, 2, 1), "niobium"), bare = wearing(helper, new BlockPos(3, 2, 1), null), striker = wearing(helper, new BlockPos(1, 2, 3), null);
        helper.runAfterDelay(5, () -> {
            var blow = striker.damageSources().mobAttack(striker);
            float steel = lost(niobium, () -> niobium.hurt(blow, 90)), soul = lost(niobium, () -> PrimordialEnergy.hurt(niobium, blow, 90, Release.SOUL)), fire = lost(niobium, () -> PrimordialEnergy.hurt(niobium, blow, 90, Release.FIRE));
            helper.assertTrue(about(steel, 18) && about(soul, 9) && about(fire, 18 * 0.35), "Armour, then energy: " + steel + ", " + soul + ", " + fire);
            helper.assertTrue(about(lost(bare, () -> PrimordialEnergy.hurt(bare, blow, 90, Release.FIRE)), 90), "Nothing without it");
            niobium.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY); helper.assertTrue(about(PrimordialEnergy.resistance(niobium, Release.FIRE), 65 * 0.75), "A quarter each");
            helper.assertTrue(PrimordialEnergy.of(blow) == null, "And nothing of it lasts longer than the blow"); helper.succeed();
        });
    }
    /** What a boss is casting tells what its blows are made of; its claws are only claws. */
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "primordial_bosses")
    public static void theSkillTellsTheRelease(GameTestHelper helper) {
        var scathrax = helper.spawnWithNoFreeWill(UCDM.SCATHRAX.get(), new BlockPos(20, 2, 20)); scathrax.setNoAi(true);
        var dryoskel = helper.spawnWithNoFreeWill(UCDM.DRYOSKEL.get(), new BlockPos(44, 2, 20)); dryoskel.setNoAi(true);
        var claws = scathrax.damageSources().mobAttack(scathrax); var his = dryoskel.damageSources().mobAttack(dryoskel);
        helper.assertTrue(PrimordialEnergy.of(claws) == null && PrimordialEnergy.of(his) == null, "A blow is only a blow");
        scathrax.begin(ScathraxEntity.JET, 0); helper.assertTrue(PrimordialEnergy.of(claws) == Release.BLOOD, "His jet is blood");
        dryoskel.begin(DryoskelEntity.JET, 0); helper.assertTrue(PrimordialEnergy.of(his) == Release.POISON, "and that one's is poison");
        dryoskel.begin(DryoskelEntity.TREE_CLUB, 0); helper.assertTrue(PrimordialEnergy.of(his) == null, "A trunk is only a trunk");
        var spit = new PoisonSpitEntity(UCDM.POISON_SPIT.get(), helper.getLevel()); helper.assertTrue(PrimordialEnergy.of(helper.getLevel().damageSources().mobProjectile(spit, null)) == Release.POISON, "Spit is known by itself");
        scathrax.discard(); dryoskel.discard(); helper.succeed();
    }
    /** What goes on after he is done casting is still what it was: a slash of blood thrown with nothing being cast. */
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "primordial_late")
    public static void whatOutlivesTheCastKeepsItsRelease(GameTestHelper helper) {
        var scathrax = helper.spawnWithNoFreeWill(UCDM.SCATHRAX.get(), new BlockPos(20, 2, 20)); scathrax.setNoAi(true); Mob niobium = wearing(helper, new BlockPos(20, 2, 26), "niobium"), steel = wearing(helper, new BlockPos(26, 2, 20), "platinum");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(scathrax.cast() == 0, "Casting nothing");
            float weak = lost(steel, () -> scathrax.scald(steel, "blood_jet")), strong = lost(niobium, () -> scathrax.scald(niobium, "blood_jet")), claw = lost(niobium, () -> scathrax.harm(niobium, scathrax.skill("blood_jet")));
            helper.assertTrue(strong > 0 && about(strong * 2, claw) && strong < weak, "Blood is halved, a claw is not: " + strong + ", " + claw + ", on platinum " + weak); scathrax.discard(); helper.succeed();
        });
    }
    /** Steel and explosives are not energy; what their emitters shoot is. */
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "primordial_machines")
    public static void machinesOnlyHaveTheirBeams(GameTestHelper helper) {
        var electronite = helper.spawnWithNoFreeWill(UCDM.ELECTRONITE.get(), new BlockPos(32, 2, 32)); electronite.setNoAi(true);
        helper.assertTrue(PrimordialEnergy.of(EnergyBeams.source(electronite)) == Release.THUNDER && PrimordialEnergy.of(electronite.damageSources().mobAttack(electronite)) == null, "The beam, not the arm");
        helper.assertTrue(Releases.of(UCDM.ELECTRONITE.get()).equals(List.of(Release.THUNDER)) && Releases.of(UCDM.NEXUS_DRAKE.get()).equals(List.of(Release.THUNDER)), "and nothing else"); electronite.discard(); helper.succeed();
    }
    /** A niobium set against a real skill, struck the way the game does it: a common beast's flame, and the turn of a spell of blood. */
    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "primordial_real")
    public static void aRealFlameHurtsLess(GameTestHelper helper) {
        var beast = helper.spawnWithNoFreeWill(MonsterUpdate7.FIRE_LURKER.get(), new BlockPos(20, 2, 20)); beast.setYRot(0); beast.yBodyRot = 0; beast.yHeadRot = 0;
        Mob victim = wearing(helper, new BlockPos(20, 2, 25), "titanium"); List<Float> hits = new ArrayList<>(); float[] was = {1000};
        helper.onEachTick(() -> { beast.setTarget(victim); if (victim.getHealth() < was[0]) hits.add(was[0] - victim.getHealth()); was[0] = victim.getHealth(); victim.clearFire(); });
        helper.runAfterDelay(10, () -> beast.breathe(1));
        helper.runAfterDelay(90, () -> {
            helper.assertTrue(!hits.isEmpty() && hits.stream().anyMatch(lost -> about(lost, 0.9)), "Five, a fifth of it after armour, a tenth less of that: " + hits); beast.discard(); victim.discard(); helper.succeed();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 20, batch = "primordial_book")
    public static void theBookKnowsWhoUsesWhat(GameTestHelper helper) {
        var used = EnumSet.noneOf(Release.class); int users = 0;
        for (var specimen : Specimens.ALL) { var releases = Releases.of(specimen.type().get()); used.addAll(releases); if (!releases.isEmpty()) users++; }
        helper.assertTrue(used.equals(EnumSet.complementOf(EnumSet.of(Release.CANDY, Release.EGO, Release.CHAOS, Release.SOUL))), "Every release but the four that wait for theirs: " + used);
        helper.assertTrue(users >= 35, "A good many users: " + users); helper.assertTrue(Releases.of(EntityType.ZOMBIE).isEmpty(), "Nobody else's");
        List<Component> lines = new ArrayList<>(); PrimordialEnergy.tooltip(new ItemTooltipEvent(piece("niobium", "helmet"), null, lines, TooltipFlag.NORMAL, net.minecraft.world.item.Item.TooltipContext.EMPTY));
        helper.assertTrue(lines.size() == 3, "Written on the armour"); lines.clear(); PrimordialEnergy.tooltip(new ItemTooltipEvent(piece("platinum", "helmet"), null, lines, TooltipFlag.NORMAL, net.minecraft.world.item.Item.TooltipContext.EMPTY)); helper.assertTrue(lines.isEmpty(), "but not on platinum");
        helper.succeed();
    }
}
