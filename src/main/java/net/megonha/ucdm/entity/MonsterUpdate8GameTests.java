package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Monster Update VIII (Mesozoic): the four creatures' numbers and sizes, their attacks, the venom, and big breeders. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterUpdate8GameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000); pig.setHealth(5000);
        return pig;
    }
    private static boolean stats(LivingEntity mob, double health, double damage, double armor, double speed, double step) {
        return mob.getMaxHealth() == health && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage && mob.getAttributeValue(Attributes.ARMOR) == armor
                && Math.abs(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1e-6 && mob.getAttributeValue(Attributes.STEP_HEIGHT) == step;
    }
    private static <T extends Mob> T facing(GameTestHelper helper, EntityType<T> type, BlockPos pos, float yaw) {
        T mob = helper.spawnWithNoFreeWill(type, pos);
        mob.setYRot(yaw); mob.yBodyRot = yaw; mob.yHeadRot = yaw;
        return mob;
    }
    // The models' heights and lengths, in pixels, and the scales they are drawn at.
    private static final double BANANOSSAURO = MonsterUpdate8.drawnSize(2.8, 45.5, 85.4), GIGA_LURKER = MonsterUpdate8.drawnSize(2.75, 62.4, 97),
            ANKER = MonsterUpdate8.drawnSize(MonsterUpdate6.ANKER_SCALE, 38, 84.1), SAURONYX = MonsterUpdate8.drawnSize(MonsterUpdate8.SAURONYX_SCALE, 35.4, 67.4),
            SHOGALLA = MonsterUpdate8.drawnSize(MonsterUpdate8.SHOGALLA_SCALE, 69, 75.1), STEGAS = MonsterUpdate8.drawnSize(MonsterUpdate8.STEGAS_SCALE, 41, 108.9),
            ULLIEMURUS = MonsterUpdate8.drawnSize(MonsterUpdate8.ULLIEMURUS_SCALE, 88, 68.9);
    private static boolean bigger(double big, double small, double ratio) { return Math.abs(big / small - ratio) < 0.02; }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster8_attributes")
    public static void attributesAndSizes(GameTestHelper helper) {
        floor(helper);
        var raptor = helper.spawnWithNoFreeWill(MonsterUpdate8.SAURONYX.get(), new BlockPos(8, 2, 8));
        var shogalla = helper.spawnWithNoFreeWill(MonsterUpdate8.SHOGALLA.get(), new BlockPos(30, 2, 10));
        var stegas = helper.spawnWithNoFreeWill(MonsterUpdate8.STEGAS.get(), new BlockPos(8, 2, 40));
        var giant = helper.spawnWithNoFreeWill(MonsterUpdate8.ULLIEMURUS.get(), new BlockPos(40, 2, 45));
        helper.assertTrue(stats(raptor, 200, 25, 0, 0.38, 1), "Sauronyx: 200 health, 25 damage, 0.38 speed, steps of 1");
        helper.assertTrue(stats(shogalla, 400, 35, 0, 0.28, 2), "Shogalla: 400 health, 35 damage, 0.28 speed, steps of 2");
        helper.assertTrue(stats(stegas, 150, 20, 16, 0.28, 1), "Stegas: 150 health, 20 damage, 16 armour, 0.28 speed, steps of 1");
        helper.assertTrue(stats(giant, 500, 40, 12, 0.25, 1), "Ulliemurus: 500 health, 40 damage, 12 armour, 0.25 speed, steps of 1");
        helper.assertTrue(bigger(SAURONYX, BANANOSSAURO, 1.1), "The Sauronyx is drawn 10% bigger than the Bananossauro");
        helper.assertTrue(bigger(SHOGALLA, GIGA_LURKER, 1.1), "The Shogalla is drawn 10% bigger than the Giga Lurker");
        helper.assertTrue(bigger(ULLIEMURUS, SHOGALLA, 1.1), "The Ulliemurus is drawn 10% bigger than the Shogalla");
        helper.assertTrue(bigger(STEGAS, ANKER, 1), "The Stegas is drawn as big as the Anker");
        helper.assertTrue(shogalla.fireImmune(), "Fire never harms the Shogalla");
        helper.assertTrue(!raptor.canBeAffected(new MobEffectInstance(MonsterUpdate8.THERMOJURASSIC_VENOM, 100)), "The Sauronyx is immune to its own venom");
        helper.assertTrue(!stegas.hurt(helper.getLevel().damageSources().arrow(null, null), 30) && stegas.getHealth() == 150, "Arrows glance off the Stegas");
        helper.assertTrue(!giant.causeFallDamage(30, 1, helper.getLevel().damageSources().fall()) && giant.getHealth() == 500, "The Ulliemurus takes no fall damage");
        helper.assertTrue(MonsterUpdate.hunter(raptor) && MonsterUpdate.hunter(shogalla) && !MonsterUpdate.isPrey(stegas) && !MonsterUpdate.isPrey(giant),
                "The hunters hunt in packs; the giant herbivores are nobody's prey");
        for (var mob : new Mob[]{raptor, shogalla, stegas, giant}) mob.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster8_venom")
    public static void sauronyxBiteCarriesADeadlyVenom(GameTestHelper helper) {
        floor(helper);
        var raptor = helper.spawnWithNoFreeWill(MonsterUpdate8.SAURONYX.get(), new BlockPos(10, 2, 10));
        var bitten = pig(helper, new BlockPos(14, 2, 10));
        helper.assertTrue(raptor.doHurtTarget(bitten) && bitten.hasEffect(MonsterUpdate8.THERMOJURASSIC_VENOM), "The bite poisons with thermojurassic venom");
        var effect = MonsterUpdate8.THERMOJURASSIC_VENOM.value();
        Pig plain = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(30, 2, 30));
        effect.applyEffectTick(plain, 0);
        helper.assertTrue(plain.getHealth() == plain.getMaxHealth() - 3, "Three times the poison's damage; health " + plain.getHealth());
        plain.invulnerableTime = 0; plain.setHealth(2);
        effect.applyEffectTick(plain, 0);
        helper.assertTrue(plain.isDeadOrDying(), "Unlike poison, it kills");
        helper.assertTrue(effect.shouldApplyEffectTickThisTick(25, 0) && !effect.shouldApplyEffectTickThisTick(24, 0) && effect.shouldApplyEffectTickThisTick(12, 1), "At the poison's pace");
        PotionBrewing brewing = helper.getLevel().potionBrewing();
        ItemStack brewed = brewing.mix(new ItemStack(MonsterUpdate8.SAURONYX_TOOTH.get()), PotionContents.createItemStack(net.minecraft.world.item.Items.POTION, Potions.AWKWARD));
        helper.assertTrue(brewed.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(MonsterUpdate8.VENOM_POTION), "A Sauronyx tooth brews an awkward potion into thermojurassic venom");
        for (var mob : new Mob[]{raptor, bitten}) mob.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster8_ram")
    public static void sauronyxRamsDownWeakWalls(GameTestHelper helper) {
        floor(helper);
        // Facing +x (yaw -90): a wall right in front of its head, of earth, wood and cobblestone, with deepslate and a chest in it.
        var raptor = facing(helper, MonsterUpdate8.SAURONYX.get(), new BlockPos(10, 2, 32), -90);
        for (int z = 30; z <= 34; z++) for (int y = 2; y <= 5; y++)
            helper.setBlock(new BlockPos(13, y, z), z == 32 && y == 3 ? Blocks.DEEPSLATE : z == 33 && y == 2 ? Blocks.CHEST : y == 2 ? Blocks.DIRT : y == 3 ? Blocks.OAK_PLANKS : y == 4 ? Blocks.COBBLESTONE : Blocks.OAK_LEAVES);
        helper.assertTrue(raptor.wallAhead().size() == 18, "Eighteen weak blocks in front of it, got " + raptor.wallAhead().size());
        int broken = raptor.smash(helper.getLevel());
        helper.assertTrue(broken == 18, "The headbutt breaks them all, got " + broken);
        helper.assertBlockPresent(Blocks.DEEPSLATE, new BlockPos(13, 3, 32));
        helper.assertBlockPresent(Blocks.CHEST, new BlockPos(13, 2, 33));
        helper.assertBlockNotPresent(Blocks.DIRT, new BlockPos(13, 2, 30));
        helper.assertBlockNotPresent(Blocks.COBBLESTONE, new BlockPos(13, 4, 31));
        raptor.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "monster8_shogalla")
    public static void shogallaBurnsAndSpitsFireAtEveryoneButItsKind(GameTestHelper helper) {
        floor(helper);
        var shogalla = facing(helper, MonsterUpdate8.SHOGALLA.get(), new BlockPos(8, 2, 32), -90);
        var burnt = pig(helper, new BlockPos(16, 2, 32));
        shogalla.breathe(burnt);
        helper.assertTrue(5000 - burnt.getHealth() >= ShogallaEntity.FLAME_DAMAGE - 0.01 && burnt.isOnFire(), "The flame burns: 3 damage, and fire; lost " + (5000 - burnt.getHealth()));
        float after = burnt.getHealth();
        shogalla.breathe(burnt);
        helper.assertTrue(burnt.getHealth() < after, "The very next puff hurts again (no invulnerability frames)");
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(40, 2, 10));
        var kakareko = helper.spawnWithNoFreeWill(UCDM.KAKAREKO.get(), new BlockPos(50, 2, 50));
        var kin = helper.spawnWithNoFreeWill(MonsterUpdate8.SHOGALLA.get(), new BlockPos(40, 2, 50));
        helper.assertTrue(shogalla.rival(zombie) && !shogalla.rival(kin) && !shogalla.rival(kakareko), "It hunts other monsters, never its kind nor the bosses");
        kakareko.discard(); zombie.discard();
        var target = pig(helper, new BlockPos(30, 2, 32));
        var beside = pig(helper, new BlockPos(30, 2, 34));
        var away = pig(helper, new BlockPos(30, 2, 42));
        shogalla.spit(target);
        helper.succeedWhen(() -> {
            helper.assertTrue(5000 - target.getHealth() >= ShogallaEntity.FIREBALL_DAMAGE, "The fireball explodes on it for 20; lost " + (5000 - target.getHealth()));
            helper.assertTrue(5000 - beside.getHealth() >= ShogallaEntity.FIREBALL_DAMAGE && beside.isOnFire(), "The blast burns what is within 3 blocks for 20; lost " + (5000 - beside.getHealth()));
            helper.assertTrue(away.getHealth() == 5000, "Nothing farther away");
            helper.assertTrue(kin.getHealth() == kin.getMaxHealth(), "Never another Shogalla");
            for (var mob : new Mob[]{shogalla, burnt, kin, target, beside, away}) mob.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "monster8_stegas")
    public static void stegasFlingsSpikesButSparesItsKind(GameTestHelper helper) {
        floor(helper);
        var stegas = facing(helper, MonsterUpdate8.STEGAS.get(), new BlockPos(10, 2, 32), -90);
        var kin = facing(helper, MonsterUpdate8.STEGAS.get(), new BlockPos(18, 2, 32), -90);
        var target = helper.spawnWithNoFreeWill(MonsterUpdate8.ULLIEMURUS.get(), new BlockPos(32, 2, 32));
        var spikes = stegas.fling(target);
        helper.assertTrue(spikes.size() == StegasEntity.SPIKES, "Three spikes");
        helper.succeedWhen(() -> {
            helper.assertTrue(target.getMaxHealth() - target.getHealth() >= StegasEntity.SPIKE_DAMAGE, "A spike strikes for 25; lost " + (target.getMaxHealth() - target.getHealth()));
            helper.assertTrue(kin.getHealth() == kin.getMaxHealth(), "Never another Stegas, even in the way");
            for (var mob : new Mob[]{stegas, kin, target}) mob.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster8_ulliemurus")
    public static void ulliemurusStompsAndBrowses(GameTestHelper helper) {
        floor(helper);
        var giant = facing(helper, MonsterUpdate8.ULLIEMURUS.get(), new BlockPos(20, 2, 32), -90);
        var near = pig(helper, new BlockPos(26, 2, 32));
        var far = pig(helper, new BlockPos(45, 2, 32));
        var kin = helper.spawnWithNoFreeWill(MonsterUpdate8.ULLIEMURUS.get(), new BlockPos(20, 2, 22));
        giant.stomp(helper.getLevel());
        helper.assertTrue(5000 - near.getHealth() >= UlliemurusEntity.STOMP_DAMAGE && far.getHealth() == 5000 && kin.getHealth() == kin.getMaxHealth(),
                "The stomp: 50 around it, nothing far away, never another Ulliemurus");
        kin.discard(); near.discard(); far.discard();
        for (int y = 2; y <= 8; y++) helper.setBlock(new BlockPos(24, y, 32), Blocks.OAK_LOG);
        for (int x = 23; x <= 25; x++) for (int z = 31; z <= 33; z++) helper.setBlock(new BlockPos(x, 9, z), Blocks.OAK_LEAVES);
        var leaves = giant.findLeaves();
        helper.assertTrue(leaves != null && giant.inReach(leaves), "It finds the treetop at the height of its head, within reach: " + leaves);
        giant.discard();
        helper.succeed();
    }

    /** Two of a kind fed hay, farther apart than the vanilla goal's 8 blocks between centres: within a few seconds there is a young one. */
    private static void breeds(GameTestHelper helper, EntityType<? extends Animal> type, int z, int gap) {
        Animal a = helper.spawn(type, new BlockPos(10, 2, z)), b = helper.spawn(type, new BlockPos(10 + gap, 2, z));
        a.setInLove(null); b.setInLove(null);
    }
    private static long babies(GameTestHelper helper, EntityType<?> type) {
        return helper.getLevel().getEntities(type, helper.getBounds(), e -> e instanceof Animal animal && animal.isBaby()).size();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "monster8_breeding")
    public static void bigCreaturesBreed(GameTestHelper helper) {
        floor(helper);
        breeds(helper, MonsterUpdate6.ANKER.get(), 10, 9);
        breeds(helper, MonsterUpdate8.STEGAS.get(), 30, 9);
        breeds(helper, MonsterUpdate8.ULLIEMURUS.get(), 50, 12);
        helper.succeedWhen(() -> {
            helper.assertTrue(babies(helper, MonsterUpdate6.ANKER.get()) >= 1, "Two Ankers fed hay have a young one");
            helper.assertTrue(babies(helper, MonsterUpdate8.STEGAS.get()) >= 1, "Two Stegas fed hay have a young one");
            helper.assertTrue(babies(helper, MonsterUpdate8.ULLIEMURUS.get()) >= 1, "Two Ulliemurus fed hay have a young one");
            for (var e : helper.getLevel().getEntitiesOfClass(Animal.class, helper.getBounds())) e.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster8_walls")
    public static void heavyweightsBreakWallsNoStrongerThanCobblestone(GameTestHelper helper) {
        floor(helper);
        // A Shogalla (400 health) facing +x, a wall at x 12 right in front of it: one column of each material.
        var shogalla = facing(helper, MonsterUpdate8.SHOGALLA.get(), new BlockPos(8, 2, 32), -90);
        net.minecraft.world.level.block.Block[] wall = {Blocks.STONE, Blocks.COBBLESTONE, Blocks.DEEPSLATE, Blocks.OAK_PLANKS, Blocks.IRON_BLOCK};
        for (int z = 30; z <= 34; z++) for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(12, y, z), y == 4 && z == 33 ? Blocks.GLASS : wall[z - 30]);
        var warden = helper.spawnWithNoFreeWill(EntityType.WARDEN, new BlockPos(40, 2, 10));
        helper.assertTrue(WallBreaking.heavyweight(shogalla), "A Shogalla, above 150 health, is a heavyweight");
        helper.assertTrue(!WallBreaking.heavyweight(warden), "A Warden is not one of the mod's mobs, so it breaks nothing");
        int broken = WallBreaking.breakWall(helper.getLevel(), shogalla);
        helper.assertTrue(broken == 9, "Stone, cobblestone, planks and glass break: 9 blocks, got " + broken);
        for (int y = 2; y <= 4; y++) {
            helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(12, y, 30));
            helper.assertBlockNotPresent(Blocks.COBBLESTONE, new BlockPos(12, y, 31));
            helper.assertBlockPresent(Blocks.DEEPSLATE, new BlockPos(12, y, 32));
            helper.assertBlockPresent(Blocks.IRON_BLOCK, new BlockPos(12, y, 34));
        }
        helper.assertBlockNotPresent(Blocks.GLASS, new BlockPos(12, 4, 33));
        shogalla.discard(); warden.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster8_crater")
    public static void shogallaFireballBlowsACrater(GameTestHelper helper) {
        floor(helper);
        var shogalla = facing(helper, MonsterUpdate8.SHOGALLA.get(), new BlockPos(8, 2, 10), -90);
        for (int x = 30; x <= 32; x++) for (int y = 2; y <= 4; y++) for (int z = 30; z <= 32; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.DIRT);
        helper.setBlock(new BlockPos(31, 3, 31), Blocks.AIR);
        helper.setBlock(new BlockPos(31, 4, 31), Blocks.OBSIDIAN);
        var ball = new ShogallaFireballEntity(MonsterUpdate8.SHOGALLA_FIREBALL.get(), shogalla, net.minecraft.world.phys.Vec3.ZERO, helper.getLevel());
        ball.explode(helper.absoluteVec(new net.minecraft.world.phys.Vec3(31.5, 3.5, 31.5)));
        helper.assertBlockNotPresent(Blocks.DIRT, new BlockPos(31, 3, 30));
        helper.assertBlockNotPresent(Blocks.DIRT, new BlockPos(30, 3, 31));
        helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(31, 4, 31));
        shogalla.discard(); ball.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "monster8_charge")
    public static void heavyweightsChargeThroughWalls(GameTestHelper helper) {
        floor(helper);
        // A Sauronyx (200 health, not a boss) charges a pig walled in behind cobblestone.
        var raptor = helper.spawn(MonsterUpdate8.SAURONYX.get(), new BlockPos(8, 2, 32));
        var prey = pig(helper, new BlockPos(26, 2, 32));
        for (int z = 26; z <= 38; z++) for (int y = 2; y <= 11; y++) helper.setBlock(new BlockPos(18, y, z), Blocks.COBBLESTONE);
        raptor.setTarget(prey);
        helper.assertTrue(!WallBreaking.boss(raptor) && WallBreaking.boss(helper.spawnWithNoFreeWill(UCDM.KAKAREKO.get(), new BlockPos(50, 2, 50))),
                "The Sauronyx is no boss; the Kakareko is, and never charges");
        helper.assertTrue(WallBreaking.startCharge(raptor, prey), "It charges");
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(Blocks.COBBLESTONE, new BlockPos(18, 3, 32));
            helper.assertTrue(prey.getHealth() < 5000, "The charge ends on its prey");
            for (var e : helper.getLevel().getEntitiesOfClass(Mob.class, helper.getBounds())) e.discard();
        });
    }
}
