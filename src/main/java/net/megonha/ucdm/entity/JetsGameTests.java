package net.megonha.ucdm.entity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What stops jets and beams: a shield turned towards them, Fire Resistance the fire, and Cold Blood the ice. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class JetsGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 62; x++) for (int z = 1; z < 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    private static <T extends Mob> T still(GameTestHelper helper, EntityType<T> type, double x, double z, float yaw) {
        T mob = helper.spawnWithNoFreeWill(type, new BlockPos((int) x, 2, (int) z)); mob.setPos(helper.absoluteVec(new Vec3(x, 2, z))); mob.targetSelector.removeAllGoals(goal -> true); turn(mob, yaw); return mob;
    }
    private static void turn(Mob mob, float yaw) { mob.setYRot(yaw); mob.setYBodyRot(yaw); mob.setYHeadRot(yaw); mob.yRotO = mob.yBodyRotO = mob.yHeadRotO = yaw; }
    /** Hard to kill, and looking back at whoever is at a smaller z, behind a shield. */
    private static Mob shielded(GameTestHelper helper, double x, double z) {
        Mob mob = still(helper, EntityType.HUSK, x, z, 180); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(1000);
        mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD)); mob.startUsingItem(InteractionHand.OFF_HAND); return mob;
    }
    private static boolean unharmed(LivingEntity mob) {
        return mob.getHealth() == 1000 && !mob.isOnFire() && mob.getTicksFrozen() == 0 && mob.getActiveEffects().isEmpty() && !Paralysis.paralyzed(mob);
    }

    /** One jet or beam: who fires it, and how one tick of it goes from them to their prey. */
    private record Shot(EntityType<? extends Mob> type, BiConsumer<Mob, LivingEntity> fire) { }
    private static Vec3 middle(LivingEntity mob) { return mob.getBoundingBox().getCenter(); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "jets_bosses")
    public static void aShieldStopsTheJetsAndBeamsOfBosses(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel(); Mob prey = shielded(helper, 30.5, 26.5); Vec3 at = prey.position();
        Map<String, Shot> shots = new LinkedHashMap<>();
        shots.put("scathrax", new Shot(UCDM.SCATHRAX.get(), (boss, victim) -> ((ScathraxEntity) boss).jets(level, victim)));
        shots.put("dryoskel", new Shot(UCDM.DRYOSKEL.get(), (boss, victim) -> ((DryoskelEntity) boss).jets(level, victim)));
        shots.put("mothok", new Shot(UCDM.MOTHOK.get(), (boss, victim) -> ((MothokEntity) boss).bloodJet(level, victim)));
        shots.put("kakareko", new Shot(UCDM.KAKAREKO.get(), (boss, victim) -> ((KakarekoEntity) boss).eyeLaser(level, victim)));
        shots.put("penasyd", new Shot(UCDM.PENASYD.get(), (boss, victim) -> ((PenasydEntity) boss).goldenBeam(level, victim)));
        shots.put("king_lurker", new Shot(UCDM.KING_LURKER.get(), (boss, victim) -> ((KingLurkerEntity) boss).beam(level, boss.getEyePosition(), victim, 0)));
        shots.put("electronite taser", new Shot(UCDM.ELECTRONITE.get(), (boss, victim) -> ((ElectroniteEntity) boss).shock(victim)));
        shots.put("electronite discharge", new Shot(UCDM.ELECTRONITE.get(), (boss, victim) -> ((ElectroniteEntity) boss).discharge(level, victim)));
        shots.put("saurophaganax", new Shot(UCDM.SAUROPHAGANAX.get(), (boss, victim) -> ((SaurophaganaxEntity) boss).breathe(level, boss.getEyePosition(), middle(victim))));
        shots.put("pyrotitan", new Shot(UCDM.PYROTITAN.get(), (boss, victim) -> ((PyrotitanEntity) boss).jet(level, boss.position().add(0, 3, 3), middle(victim), true)));
        shots.put("monochromatic", new Shot(UCDM.MONOCHROMATIC.get(), (boss, victim) -> ((MonochromaticEntity) boss).chromaticRay(level, victim)));
        shots.put("lord_golem", new Shot(UCDM.LORD_GOLEM.get(), (boss, victim) -> ((LordGolemEntity) boss).fireLaser(level, boss.position().add(0, 6, 3), middle(victim))));
        shots.put("aerocolossus", new Shot(UCDM.AEROCOLOSSUS.get(), (boss, victim) -> ((AerocolossusEntity) boss).fireBeam(level, boss.position().add(0, 6, 3), middle(victim))));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(prey.isBlocking(), "Its shield is up");
            shots.forEach((name, shot) -> {
                Mob boss = still(helper, shot.type(), 30.5, 10.5, 0); if (!BossTargeting.validVictim(boss, prey)) boss.hurt(level.damageSources().mobAttack(prey), 1);   // some only fight whoever started it
                boss.setTarget(prey);
                ItemStack shield = prey.getOffhandItem();
                for (float yaw : new float[]{180, 0}) {
                    prey.setHealth(1000); prey.clearFire(); prey.removeAllEffects(); Paralysis.release(prey); shield.setDamageValue(0); turn(prey, yaw);
                    for (int i = 0; i < 16; i++) { prey.setPos(at); prey.setDeltaMovement(Vec3.ZERO); shot.fire().accept(boss, prey); if (prey.getHealth() < 500) break; }   // more than enough for the fire to get there
                    int worn = shield.getDamageValue();
                    if (yaw == 180) helper.assertTrue(unharmed(prey) && prey.isAlive() && worn >= 1 && worn <= 16 && prey.getDeltaMovement().horizontalDistance() < 1e-3,
                            name + ": nothing gets through the shield, health " + prey.getHealth() + ", on fire " + prey.isOnFire() + ", effects " + prey.getActiveEffects() + ", worn " + worn + ", pushed " + prey.getDeltaMovement());
                    else helper.assertTrue(prey.getHealth() < 1000 && worn == 0, name + ": from behind it hurts, health " + prey.getHealth() + ", worn " + worn);
                }
                boss.discard();
            });
            prey.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 600, batch = "jets_mobs")
    public static void aShieldStopsTheJetsOfCreatures(GameTestHelper helper) {
        floor(helper);
        FireLurkerEntity fire = still(helper, MonsterUpdate7.FIRE_LURKER.get(), 6.5, 8.5, 0); IceLurkerEntity ice = still(helper, MonsterUpdate7.ICE_LURKER.get(), 18.5, 8.5, 0);
        BoongalongEntity spits = still(helper, MonsterUpdate7.BOONGALONG.get(), 30.5, 8.5, 0); ShogallaEntity flames = still(helper, MonsterUpdate8.SHOGALLA.get(), 42.5, 8.5, 0), singes = still(helper, MonsterUpdate8.SHOGALLA.get(), 6.5, 26.5, 0);
        TurcrabEntity water = still(helper, MonsterUpdate11.TURCRAB.get(), 54.5, 8.5, 0);
        Mob[] beasts = {fire, ice, spits, flames, water}, prey = new Mob[5]; Vec3[] at = new Vec3[5]; int[] rang = new int[5];
        for (int i = 0; i < 5; i++) { prey[i] = shielded(helper, 6.5 + i * 12, i == 2 ? 12.5 : i == 3 ? 18.5 : 14); at[i] = prey[i].position(); }
        Mob proof = shielded(helper, 6.5, 36.5); proof.stopUsingItem(); proof.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000));
        helper.onEachTick(() -> { for (int i = 0; i < 5; i++) if (beasts[i].getTarget() != prey[i]) beasts[i].setTarget(prey[i]); if (singes.getTarget() != proof) singes.setTarget(proof); });
        // The clock of a test runs on while its chunks load, and then does all it missed at once: the creatures' own clocks do not.
        Mob[] all = {fire, ice, spits, flames, singes, water, prey[0], prey[1], prey[2], prey[3], prey[4], proof}; int[] began = new int[12]; boolean[] ready = {false};
        helper.onEachTick(() -> {
            if (ready[0]) return;
            for (Mob mob : all) if (mob.tickCount < 10 || !helper.getLevel().getEntitiesOfClass(Mob.class, mob.getBoundingBox()).contains(mob)) return;
            ready[0] = true; for (int i = 0; i < 12; i++) began[i] = all[i].tickCount;
            fire.breathe(3); ice.act(IceLurkerEntity.BREATH); spits.act(BoongalongEntity.SPIT); flames.act(ShogallaEntity.FLAME); singes.act(ShogallaEntity.FLAME); water.startJet(prey[4]);
        });
        helper.onEachTick(() -> { for (int i = 0; i < 5; i++) helper.assertTrue(unharmed(prey[i]), "Nothing gets through the shield, number " + i + ": " + prey[i].getHealth() + ", on fire " + prey[i].isOnFire() + ", frozen " + prey[i].getTicksFrozen() + ", " + prey[i].getActiveEffects()); });
        helper.onEachTick(() -> {
            if (!ready[0]) return;
            for (int i = 0; i < 12; i++) if (all[i].tickCount < began[i] + 100) return;
            for (int i = 0; i < 5; i++) rang[i] = prey[i].getOffhandItem().getDamageValue();
            String worn = java.util.Arrays.toString(rang);
            for (int i = 0; i < 5; i++) {
                helper.assertTrue(prey[i].position().distanceTo(at[i]) < 0.05, "nor pushes it, number " + i);
                helper.assertTrue(rang[i] >= 4 && rang[i] < 90, "but the shield wears, number " + i + ": " + worn);
            }
            helper.assertTrue(proof.getHealth() == 1000 && !proof.isOnFire(), "Fire Resistance stops all of a flame: " + proof.getHealth()); helper.succeed();
        });
    }

    /** Nor do its jets light the ground at the feet of whoever they cannot touch: again and again, in case one of them ever does. */
    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "jets_ground")
    public static void noFlameUnderWhoIsSafeFromIt(GameTestHelper helper) {
        floor(helper);
        BoongalongEntity[] beasts = new BoongalongEntity[8]; Mob[] prey = new Mob[8]; int[] lit = {0};
        for (int i = 0; i < 8; i++) {
            beasts[i] = still(helper, MonsterUpdate7.BOONGALONG.get(), 4.5 + i * 7.5, 8.5, 0); prey[i] = shielded(helper, 4.5 + i * 7.5, 12.5);
            if (i % 2 == 1) { prey[i].stopUsingItem(); prey[i].addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000)); }
        }
        for (int time = 10; time < 380; time += 90) helper.runAfterDelay(time, () -> { for (BoongalongEntity beast : beasts) beast.act(BoongalongEntity.SPIT); });
        helper.onEachTick(() -> {
            for (int i = 0; i < 8; i++) {
                if (beasts[i].getTarget() != prey[i]) beasts[i].setTarget(prey[i]);
                helper.assertTrue(prey[i].getHealth() == 1000 && !prey[i].isOnFire(), "No fire reaches it from the ground either, number " + i + ": " + prey[i].getHealth());
            }
            for (int x = 1; x < 62; x += 1) for (int z = 9; z < 22; z++) if (helper.getBlockState(new BlockPos(x, 2, z)).is(Blocks.FIRE)) lit[0]++;
        });
        helper.runAfterDelay(400, () -> { helper.assertTrue(lit[0] > 0, "Farther from them the ground still catches fire"); helper.succeed(); });
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "jets_break")
    public static void aShieldLastsAndThenBreaks(GameTestHelper helper) {
        Mob prey = shielded(helper, 4.5, 6.5), caster = still(helper, EntityType.HUSK, 4.5, 2.5, 0);
        helper.runAfterDelay(8, () -> {
            for (int i = 0; i < 80; i++) helper.assertTrue(!EnergyBeams.hit(caster, prey, 125, 5), "Four seconds of the strongest beam");
            helper.assertTrue(prey.isBlocking() && prey.getOffhandItem().getDamageValue() == 80, "wear it by 80, not by what it would have hurt: " + prey.getOffhandItem().getDamageValue());
            prey.getOffhandItem().setDamageValue(prey.getOffhandItem().getMaxDamage() - 1);
            helper.assertTrue(!EnergyBeams.hit(caster, prey, 5, 0) && prey.getOffhandItem().isEmpty() && !prey.isBlocking(), "It breaks in the end, and stops that hit too");
            helper.assertTrue(EnergyBeams.hit(caster, prey, 5, 0) && prey.getHealth() < 1000, "Without it, it hurts"); helper.succeed();
        });
    }
}
