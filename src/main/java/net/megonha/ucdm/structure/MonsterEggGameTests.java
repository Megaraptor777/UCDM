package net.megonha.ucdm.structure;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.Hatchling;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The {@link MonsterEgg}s and the {@link Hatchling}s that come out of them. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterEggGameTests {
    private static final BlockPos NEST = new BlockPos(6, 2, 6);

    private static List<Mob> all(GameTestHelper helper, EntityType<?> type) {
        return helper.getLevel().getEntitiesOfClass(Mob.class, helper.getBounds().inflate(8), mob -> mob.getType() == type);
    }
    private static Mob hatched(GameTestHelper helper, String monster) {
        MonsterEgg egg = MonsterEgg.EGGS.get(monster).get();
        helper.setBlock(NEST.below(), Blocks.STONE);
        helper.setBlock(NEST, egg);
        BlockPos pos = helper.absolutePos(NEST);
        for (int crack = 1; crack <= 2; crack++) {
            egg.develop(helper.getLevel().getBlockState(pos), helper.getLevel(), pos);
            helper.assertTrue(helper.getBlockState(NEST).is(egg) && helper.getBlockState(NEST).getValue(MonsterEgg.HATCH) == crack && all(helper, egg.monster()).isEmpty(), monster + "'s egg cracks before it hatches");
        }
        egg.develop(helper.getLevel().getBlockState(pos), helper.getLevel(), pos);
        helper.assertTrue(helper.getBlockState(NEST).isAir() && all(helper, egg.monster()).size() == 1, "One little " + monster + " and no egg any more");
        Mob mob = all(helper, egg.monster()).get(0);
        mob.setNoAi(true);
        return mob;
    }

    /** Small, weak, and still a monster: nothing that hunts animals goes after it, and it cannot be bred. */
    @GameTest(template = "large", timeoutTicks = 40, batch = "monster_eggs")
    public static void everyEggHatchesASmallMonster(GameTestHelper helper) {
        for (String monster : MonsterEgg.EGGS.keySet()) {
            if (monster.equals("arvoris")) continue;   // it has young of its own: see ArvorisGameTests
            Mob mob = hatched(helper, monster);
            var size = mob.getType().getDimensions();
            helper.assertTrue(mob instanceof Enemy && !(mob instanceof Animal) && mob.getType().getCategory() == MobCategory.MONSTER, monster + " is a monster, not an animal");
            helper.assertTrue(Math.abs(mob.getBbHeight() / size.height() - Hatchling.SIZE) < 0.02 && mob.getBbWidth() < size.width() * 0.3, monster + " is small, got " + mob.getBbWidth() + " x " + mob.getBbHeight());
            helper.assertTrue(Hatchling.is(mob) && mob.isPersistenceRequired() && mob.getHealth() == mob.getMaxHealth(), monster + " stays, and is healthy");
            float young = mob.getMaxHealth();
            Hatchling.setAge(mob, Hatchling.GROWTH / 2);
            helper.assertTrue(mob.getBbHeight() > size.height() * 0.6 && mob.getBbHeight() < size.height() * 0.7 && mob.getMaxHealth() > young * 2, monster + " is half grown, got " + mob.getBbHeight());
            Hatchling.setAge(mob, Hatchling.GROWTH);
            helper.assertTrue(!Hatchling.is(mob) && Math.abs(mob.getBbHeight() - size.height()) < 0.01 && Math.abs(mob.getMaxHealth() - young * 5) < 0.5 && mob.getHealth() == mob.getMaxHealth(), monster + " is an adult like any other, got " + mob.getBbHeight() + " and " + mob.getMaxHealth());
            mob.discard();
        }
        helper.assertTrue(Hatchling.GROWTH == 15 * 60 * 20, "It takes fifteen minutes");
        helper.succeed();
    }

    /** It ages by itself, and as much as the time that passes. */
    @GameTest(template = "large", timeoutTicks = 200, batch = "monster_egg_growth")
    public static void aHatchlingGrowsUpByItself(GameTestHelper helper) {
        Mob mob = hatched(helper, "megaloraptor");
        Hatchling.setAge(mob, Hatchling.GROWTH - 60);
        float before = mob.getBbHeight();
        helper.runAfterDelay(40, () -> helper.assertTrue(Hatchling.is(mob) && Hatchling.grown(mob) > 1 - 40.0 / Hatchling.GROWTH, "Still growing"));
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(!Hatchling.is(mob) && mob.getBbHeight() > before && Math.abs(mob.getBbHeight() - mob.getType().getHeight()) < 0.01, "Grown up");
            mob.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 40, batch = "monster_egg_saves")
    public static void aHatchlingKeepsItsAgeInTheSave(GameTestHelper helper) {
        Mob mob = hatched(helper, "sauronyx");
        Hatchling.setAge(mob, 6000);
        CompoundTag tag = new CompoundTag();
        helper.assertTrue(mob.save(tag), "Saved");
        Entity loaded = EntityType.create(tag, helper.getLevel()).orElseThrow();
        loaded.refreshDimensions();
        helper.assertTrue(Hatchling.is(loaded) && Math.abs(Hatchling.grown(loaded) - 6000.0 / Hatchling.GROWTH) < 0.001, "It keeps its age");
        helper.assertTrue(Math.abs(loaded.getBbHeight() - mob.getBbHeight()) < 0.01 && Math.abs(((Mob) loaded).getHealth() - mob.getHealth()) < 0.1, "its size and its health, got " + loaded.getBbHeight() + " and " + ((Mob) loaded).getHealth());
        mob.discard();
        helper.succeed();
    }

    /** Its bite is a fifth of an adult's, and it leaves nothing behind. */
    @GameTest(template = "large", timeoutTicks = 60, batch = "monster_egg_strength")
    public static void aHatchlingIsWeakAndDropsNothing(GameTestHelper helper) {
        Mob mob = hatched(helper, "megaloraptor");
        var cow = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(9, 2, 6));
        cow.hurt(helper.getLevel().damageSources().mobAttack(mob), 10);
        helper.assertTrue(Math.abs(cow.getMaxHealth() - cow.getHealth() - 2) < 0.1, "A fifth of the damage, got " + (cow.getMaxHealth() - cow.getHealth()));
        mob.hurt(helper.getLevel().damageSources().playerAttack(helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)), 1000);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, helper.getBounds()).isEmpty()
                    && helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, helper.getBounds()).isEmpty(), "Nothing dropped");
            cow.discard();
            helper.succeed();
        });
    }

    /** Whoever takes an egg has the parents after them, and carries the egg away whole. */
    @GameTest(template = "large", timeoutTicks = 60, batch = "monster_egg_theft")
    public static void takingAnEggAngersTheParents(GameTestHelper helper) {
        var type = MonsterEgg.EGGS.get("megaloraptor").get().monster();
        helper.setBlock(NEST.below(), Blocks.STONE);
        helper.setBlock(NEST, MonsterEgg.EGGS.get("megaloraptor").get().defaultBlockState().setValue(MonsterEgg.HATCH, 1));
        Mob parent = type.create(helper.getLevel());
        parent.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(16, 2, 16)));
        parent.setNoAi(true);
        helper.getLevel().addFreshEntity(parent);
        // The mock player of the game tests is always in creative, whom the parents leave alone.
        var thief = net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("ucdm_egg_thief".getBytes()), "ucdm_egg_thief"));
        thief.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        thief.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(8, 2, 6)));
        helper.assertTrue(thief.gameMode.destroyBlock(helper.absolutePos(NEST)), "The egg is taken");
        helper.assertTrue(parent.getTarget() == thief, "and its parent saw it");
        helper.runAfterDelay(2, () -> {
            var egg = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, helper.getBounds());
            boolean carried = egg.stream().anyMatch(item -> item.getItem().is(MonsterEgg.EGGS.get("megaloraptor").asItem())) || thief.getInventory().contains(MonsterEgg.EGGS.get("megaloraptor").toStack());
            helper.assertTrue(carried, "It can be carried away");
            parent.discard();
            helper.succeed();
        });
    }
}
