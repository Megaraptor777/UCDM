package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.megonha.ucdm.entity.XalAvatarEntity;
import net.megonha.ucdm.entity.XalthurionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The summonings of Xal'thurion (the Forbidden Book) and Monochromatic (the Colorless Statue). */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SummonsGameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    /** A survival fake player (the gametest mock player always counts as creative, and lingers in the player list). */
    private static ServerPlayer player(GameTestHelper helper, BlockPos at, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setGameMode(GameType.SURVIVAL);
        player.removeAllEffects();
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(at));
        player.moveTo(pos.x, pos.y, pos.z);
        return player;
    }
    private static AABB area(GameTestHelper helper) { return new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(80); }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "summon_xalthurion")
    public static void theForbiddenBookCallsXalthurionAtAnEnchantingTable(GameTestHelper helper) {
        floor(helper);
        helper.setBlock(new BlockPos(32, 2, 32), Blocks.ENCHANTING_TABLE);
        ServerPlayer player = player(helper, new BlockPos(32, 2, 30), "ucdm_book_reader");
        helper.assertTrue(ForbiddenBookItem.read(player, helper.getLevel(), helper.absolutePos(new BlockPos(32, 2, 32))), "Read at the table, the book calls him");
        var men = helper.getLevel().getEntitiesOfClass(XalAvatarEntity.class, area(helper), XalAvatarEntity::isMan);
        helper.assertTrue(men.size() == 1 && player.hasEffect(MobEffects.DARKNESS) && helper.getLevel().getEntitiesOfClass(XalthurionEntity.class, area(helper)).isEmpty(), "Darkness falls, and an ordinary man stands there smiling");
        helper.assertTrue(!ForbiddenBookItem.read(player, helper.getLevel(), helper.absolutePos(new BlockPos(32, 2, 32))), "While he walks nearby, the book stays silent");
        var mansion = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("chests/woodland_mansion")));
        var city = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("chests/ancient_city")));
        helper.assertTrue(mansion.getPool(ForbiddenBookItem.POOL) != null && city.getPool(ForbiddenBookItem.POOL) != null, "The book can be found in mansion and ancient city chests");
        helper.runAfterDelay(XalAvatarEntity.SMILES + 6, () -> {
            var bosses = helper.getLevel().getEntitiesOfClass(XalthurionEntity.class, area(helper));
            helper.assertTrue(men.get(0).isRemoved() && bosses.size() == 1 && bosses.get(0).cast() == XalthurionEntity.ARRIVE, "Xal'thurion tears the man open and steps out");
            helper.assertTrue(!bosses.get(0).hurt(bosses.get(0).damageSources().magic(), 100), "Nothing hurts him meanwhile");
            bosses.forEach(XalthurionEntity::discard); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "summon_monochromatic")
    public static void sevenDyesOnTheColorlessStatueWakeMonochromatic(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        BlockPos spot = new BlockPos(32, 2, 32), statue = helper.absolutePos(spot);
        ServerPlayer player = player(helper, new BlockPos(32, 2, 26), "ucdm_statue_painter");
        helper.setBlock(spot, Summons.COLORLESS_STATUE.get());
        helper.assertTrue(level.getServer().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "colorless_statue")).isPresent(), "The statue can be crafted");
        for (int i = 6; i > 0; i--) helper.assertTrue(ColorlessStatueBlock.paint(level, statue, player, i), "Each dye paints its own crests, in any order");
        helper.assertTrue(!ColorlessStatueBlock.paint(level, statue, player, 3), "A colour it already has is not spent again");
        helper.setBlock(new BlockPos(32, 5, 32), Blocks.STONE);
        helper.assertTrue(!ColorlessStatueBlock.paint(level, statue, player, 0), "The last colour is refused where he would not fit");
        helper.setBlock(new BlockPos(32, 5, 32), Blocks.AIR);
        helper.assertTrue(ColorlessStatueBlock.paint(level, statue, player, 0) && level.getBlockState(statue).getValue(ColorlessStatueBlock.AWAKENING), "With the seventh colour the stone begins to crack");
        helper.assertTrue(level.getEntitiesOfClass(MonochromaticEntity.class, area(helper)).isEmpty(), "He is not out yet");
        helper.runAtTickTime(ColorlessStatueBlockEntity.CRACKING + 6, () -> {
            var bosses = level.getEntitiesOfClass(MonochromaticEntity.class, area(helper));
            helper.assertTrue(bosses.size() == 1 && level.getBlockState(statue).isAir(), "The stone is gone and he is in its place");
            var boss = bosses.get(0);
            helper.assertTrue(new AABB(statue).intersects(boss.getBoundingBox()) && !boss.hurt(boss.damageSources().magic(), 100), "He grows from the statue, and nothing hurts him meanwhile");
            boss.discard(); helper.succeed();
        });
    }
}
