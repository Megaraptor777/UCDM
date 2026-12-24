package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Royal Saurophaganax, an Anomaly: numbers, passives and skills. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SaurophaganaxGameTests {
    private static SaurophaganaxEntity sauro(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.SAUROPHAGANAX.get(), pos); boss.setNoAi(true); boss.setYRot(0); boss.setYBodyRot(0); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static int count(GameTestHelper helper, net.minecraft.world.level.block.Block block, BlockPos center, int radius) {
        int found = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius)))
            if (helper.getLevel().getBlockState(helper.absolutePos(pos)).is(block)) found++;
        return found;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "saurophaganax_attributes")
    public static void attributesCategorySizeAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = sauro(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 3200 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 380 && boss.getArmorValue() == 25
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.55) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "Royal Saurophaganax: 3200 health, 380 damage, 25 armor, 0.55 speed, full knockback resistance, 128 tracking, 3 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ANOMALIES && Math.abs(boss.getBbHeight() - 5.7) < 0.01 && Math.abs(boss.getBbWidth() - 4) < 0.01
                && boss.isMultipartEntity() && boss.getParts().length == 7, "An Anomaly whose hitbox fits the body, with the head, the neck, the chest and the tail apart");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.hurt(sources.inFire(), 100) && !boss.hurt(sources.lava(), 100) && boss.fireImmune()
                && !boss.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100)), "Immune to falls, cacti, explosions, fire and potions");
        for (var elder : new Config.BossSettings[]{Config.KING_LURKER, Config.XALTHURION, Config.LUSHFIEND, Config.MOTHOK, Config.LORD_GOLEM})
            helper.assertTrue(Config.SAUROPHAGANAX.regeneration() > elder.regeneration(), "It heals faster than the Elders");
        boss.setHealth(1000);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(boss.getHealth() >= 1009, "Continuous regeneration, 20 health per second, got " + boss.getHealth());
            boss.discard(); helper.succeed();
        });
    }

    /** Each physical attack wounds what its model touches, on the tick it does, and nothing behind its back. */
    private static void strikes(GameTestHelper helper, int kind, Vec3 where, float expected, boolean alight, boolean up) {
        floor(helper);
        var boss = sauro(helper, new BlockPos(32, 2, 32));
        Vec3 at = boss.position().add(where.x, 0, where.z);
        var pig = pig(helper, new BlockPos(32, 2, 40), 5000); pig.moveTo(at.x, at.y, at.z);
        var away = pig(helper, new BlockPos(32, 2, 40), 5000); away.moveTo(boss.getX() - where.x * 0.9, at.y, boss.getZ() - where.z * 1.5);
        boss.startAttack(kind, pig);
        String animation = boss.acting();
        helper.assertTrue(animation != null && animation.startsWith("attack_"), "It has an animation of its own");
        int hit = SaurophaganaxEntity.ATTACK_HIT[kind];
        helper.runAfterDelay(hit - 4, () -> helper.assertTrue(pig.getHealth() == 5000, "Nothing is felt before the blow lands"));
        helper.runAfterDelay(hit + 5, () -> {
            float lost = 5000 - pig.getHealth();
            helper.assertTrue(Math.abs(lost - expected) < 12, animation + " takes " + expected + ", took " + lost);
            helper.assertTrue(!alight || pig.isOnFire(), "The burning crest sets its prey alight");
            helper.assertTrue(!up || pig.getY() > at.y + 0.3 || pig.getDeltaMovement().y > 0, "It is thrown up");
            helper.assertTrue(away.getHealth() == 5000, "What stands on the other side is not touched");
        });
        helper.runAfterDelay(32, () -> {
            helper.assertTrue(boss.attack() == 0 && boss.acting() == null, "The attack ends with its animation");
            boss.discard(); pig.discard(); away.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "saurophaganax_bite")
    public static void biteWoundsWhatIsInItsJaws(GameTestHelper helper) { strikes(helper, SaurophaganaxEntity.BITE, new Vec3(0, 0, 7), 380, false, false); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "saurophaganax_crest")
    public static void crestSetsAlightAndTosses(GameTestHelper helper) { strikes(helper, SaurophaganaxEntity.CREST, new Vec3(0, 0, 7), 380, true, true); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "saurophaganax_claw")
    public static void bothClawsRakeHalfTheDamageEach(GameTestHelper helper) { strikes(helper, SaurophaganaxEntity.CLAW, new Vec3(0, 0, 5), 380, false, false); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "saurophaganax_tail")
    public static void tailSweepsWhatIsBehind(GameTestHelper helper) { strikes(helper, SaurophaganaxEntity.TAIL, new Vec3(0, 0, -7), 380, false, true); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "saurophaganax_stomp")
    public static void stompShakesTheGroundAroundItsFoot(GameTestHelper helper) { strikes(helper, SaurophaganaxEntity.STOMP, new Vec3(-1.2, 0, 5.5), 380, false, true); }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "saurophaganax_parts")
    public static void headAndTailCanBeHitAndFollowTheModel(GameTestHelper helper) {
        floor(helper);
        var boss = sauro(helper, new BlockPos(32, 2, 32));
        helper.runAfterDelay(5, () -> {
            var head = boss.getParts()[0]; var tip = boss.getParts()[6];
            helper.assertTrue(head.getZ() > boss.getZ() + 4.5 && head.getY() > boss.getY() + 3.5, "The head is ahead of the body");
            helper.assertTrue(tip.getZ() < boss.getZ() - 7, "The end of the tail is far behind it");
            float before = boss.getHealth();
            helper.assertTrue(head.hurt(helper.getLevel().damageSources().generic(), 100) && boss.getHealth() < before, "A blow to the head wounds it");
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "saurophaganax_heat")
    public static void heatAbsorptionHealsOnMagma(GameTestHelper helper) {
        floor(helper);
        for (int x = 28; x <= 36; x++) for (int z = 28; z <= 36; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.MAGMA_BLOCK);
        var boss = sauro(helper, new BlockPos(32, 2, 32));
        boss.setHealth(1000);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(boss.getHealth() >= 1000 + 3200 * 0.03F + 10, "Standing on magma heals 3% of its health; got " + boss.getHealth());
            helper.assertTrue(boss.getHealth() == boss.getMaxHealth() || boss.getHealth() < 1000 + 3200 * 0.03F * 2 + 40, "Once a second, not every tick");
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "saurophaganax_flame")
    public static void flamethrowerBurnsAndCarbonizesEverythingInTheCone(GameTestHelper helper) {
        floor(helper);
        var boss = sauro(helper, new BlockPos(32, 2, 8));
        Pig first = pig(helper, new BlockPos(32, 6, 28), 5000), second = pig(helper, new BlockPos(33, 6, 38), 5000);   // one behind the other, in the air
        first.setNoGravity(true); second.setNoGravity(true);
        boss.setTarget(first);
        boss.begin(SaurophaganaxEntity.FLAME, 240);
        helper.runAfterDelay(SaurophaganaxEntity.FLAME_START + 10, () -> {
            for (Pig pig : new Pig[]{first, second}) {
                float lost = 5000 - pig.getHealth();
                helper.assertTrue(lost >= 18 * 9 && pig.hasEffect(UCDM.CARBONIZED) && pig.isOnFire(),
                        "18 damage per tick, ignoring invulnerability, carbonized and set alight, through the whole wide cone; lost " + lost);
            }
            boss.discard(); first.discard(); second.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "saurophaganax_scorch")
    public static void flamesCarbonizeTheGround(GameTestHelper helper) {
        floor(helper);
        for (int x = 30; x <= 34; x++) for (int z = 30; z <= 34; z++) { helper.setBlock(new BlockPos(x, 1, z), Blocks.DIRT); helper.setBlock(new BlockPos(x, 2, z), Blocks.OAK_LOG); }
        helper.setBlock(new BlockPos(32, 1, 32), Blocks.BEDROCK);
        var boss = sauro(helper, new BlockPos(10, 2, 10));
        int changed = 0;
        for (int i = 0; i < 6; i++) changed += boss.scorch(helper.getLevel(), Vec3.atCenterOf(helper.absolutePos(new BlockPos(32, 2, 32))), 3);
        helper.assertTrue(changed > 10 && count(helper, Blocks.COAL_BLOCK, new BlockPos(32, 2, 32), 2) > 0 && count(helper, Blocks.BLACKSTONE, new BlockPos(32, 1, 32), 2) > 0,
                "Wood is charred to charcoal and the soil to blackstone, " + changed + " blocks");
        helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(32, 1, 32));
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "saurophaganax_fireballs")
    public static void fireballsHitAndExplode(GameTestHelper helper) {
        floor(helper);
        var boss = sauro(helper, new BlockPos(32, 2, 10));
        var pig = pig(helper, new BlockPos(32, 2, 26), 5000);
        boss.setTarget(pig);
        boss.begin(SaurophaganaxEntity.FIREBALLS, 160);
        helper.assertTrue(boss.fireballCount() >= 3 && boss.fireballCount() <= 5, "A volley of 3 to 5 fireballs");
        var ball = boss.spit(helper.getLevel(), pig);
        // Its aim is a little off on purpose; here it is the hit that is tested, so this one flies straight.
        ball.setup(boss, false, pig.getBoundingBox().getCenter().subtract(ball.position()).normalize().scale(1.6));
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(ball.isRemoved() && 5000 - pig.getHealth() >= 35, "35 damage on impact, then it explodes; lost " + (5000 - pig.getHealth()));
            helper.assertTrue(boss.getHealth() == 3200, "Its own fireballs never hurt it");
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "saurophaganax_magma")
    public static void magmaRainCrushesAndLeavesMagmaAndFire(GameTestHelper helper) {
        floor(helper);
        for (int x = 20; x <= 44; x++) for (int z = 20; z <= 44; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        var boss = sauro(helper, new BlockPos(10, 2, 10));
        var pig = pig(helper, new BlockPos(32, 2, 32), 5000);
        var ball = boss.dropMagma(helper.getLevel(), pig.position());
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(ball.isRemoved() && 5000 - pig.getHealth() >= 400, "400 damage where it lands; lost " + (5000 - pig.getHealth()));
            int left = count(helper, Blocks.MAGMA_BLOCK, new BlockPos(32, 1, 32), 7) + count(helper, Blocks.FIRE, new BlockPos(32, 2, 32), 7);
            helper.assertTrue(left >= 2, "Its debris leaves magma blocks and fire around the crater, " + left);
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "saurophaganax_sun")
    public static void scorchingSunErasesEverythingButBedrockAndFades(GameTestHelper helper) {
        floor(helper);
        for (int x = 28; x <= 36; x++) for (int y = 2; y <= 10; y++) for (int z = 28; z <= 36; z++)
            helper.setBlock(new BlockPos(x, y, z), x == 32 && z == 32 ? Blocks.BEDROCK : y % 2 == 0 ? Blocks.OBSIDIAN : Blocks.STONE);
        var boss = sauro(helper, new BlockPos(8, 2, 8));
        Vec3 center = Vec3.atCenterOf(helper.absolutePos(new BlockPos(32, 6, 32)));
        int gone = ScorchingSunEntity.erase(helper.getLevel(), center, 3.5);
        helper.assertTrue(gone > 100 && helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(31, 6, 32))).isAir()
                && helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(32, 5, 31))).isAir(), "Even obsidian is erased, " + gone + " blocks");
        for (int y = 2; y <= 10; y++) helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(32, y, 32));
        // A sun that does not move: everything in it burns, loose items are gone, and it shrinks as it fades.
        var pig = pig(helper, new BlockPos(20, 2, 20), 20000);
        var item = new ItemEntity(helper.getLevel(), pig.getX() + 1, pig.getY() + 0.5, pig.getZ(), new ItemStack(Items.DIAMOND));
        helper.getLevel().addFreshEntity(item);
        var sun = UCDM.SCORCHING_SUN.get().create(helper.getLevel());
        sun.setup(boss, 3);
        sun.moveTo(pig.getX(), pig.getY() + 1, pig.getZ());
        helper.getLevel().addFreshEntity(sun);
        sun.launch(Vec3.ZERO, 3);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(20000 - pig.getHealth() >= 150 * 20 && item.isRemoved(), "Burns what is in it every tick and erases loose things; lost " + (20000 - pig.getHealth()));
            helper.assertTrue(sun.radius() < 3 && sun.radius() > 2.5 && !sun.isHeld(), "It loses strength as it flies (15 s to burn out), radius " + sun.radius());
            sun.discard(); boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "saurophaganax_sun_hold")
    public static void scorchingFireSwellsInTheJaws(GameTestHelper helper) {
        floor(helper);
        var boss = sauro(helper, new BlockPos(32, 2, 10));
        var pig = pig(helper, new BlockPos(32, 2, 50), 5000);
        boss.setTarget(pig);
        boss.begin(SaurophaganaxEntity.SCORCHING, 900);
        helper.runAfterDelay(SaurophaganaxEntity.SCORCH_LAUNCH - 10, () -> {
            var suns = helper.getLevel().getEntitiesOfClass(ScorchingSunEntity.class, new AABB(boss.blockPosition()).inflate(20));
            helper.assertTrue(suns.size() == 1 && suns.get(0).isHeld() && suns.get(0).radius() > 10 && suns.get(0).radius() * 2 > boss.getBbHeight(),
                    "A colossal sun, bigger than itself, swells in its jaws");
            boss.endCast();
            helper.assertTrue(suns.get(0).isRemoved(), "Interrupted, it fizzles out");
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "saurophaganax_mayfly")
    public static void mayflyVanishesAndStrikesFromEverySide(GameTestHelper helper) {
        floor(helper);
        var boss = sauro(helper, new BlockPos(32, 2, 24));
        var pig = pig(helper, new BlockPos(32, 2, 32), 20000);
        boss.setTarget(pig);
        boss.begin(SaurophaganaxEntity.MAYFLY, 500);
        helper.runAfterDelay(SaurophaganaxEntity.MAYFLY_VANISH + 2, () -> {
            helper.assertTrue(boss.isVanished() && !boss.hurt(helper.getLevel().damageSources().generic(), 50), "It vanishes into the wind and cannot be hit");
            helper.runAfterDelay(SaurophaganaxEntity.MAYFLY_REAPPEAR - SaurophaganaxEntity.MAYFLY_VANISH + 2, () -> {
                float lost = 20000 - pig.getHealth();
                helper.assertTrue(!boss.isVanished() && lost >= 200 * 6, "Dash after dash from every side, 200 each, until it reappears; lost " + lost);
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }
}
