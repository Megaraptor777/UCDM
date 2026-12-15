package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.KakarekoPlush;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Kakareko plush (0.33.0): the block itself and the only way left into Kakareko's nightmare. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class KakarekoPlushGameTests {
    private static final String PENDING = "UcdmNightmarePending";

    /** A player who just slept through the night at the middle of the arena; the plush (if any) 3 blocks away. */
    private static boolean dreams(GameTestHelper helper, boolean plush, boolean catcher) {
        ServerPlayer player = GroveAltarGameTests.player(helper);
        BlockPos bed = player.blockPosition();
        if (plush) helper.getLevel().setBlock(bed.offset(3, 0, 1), KakarekoPlush.BLOCK.get().defaultBlockState(), 3);
        if (catcher) player.getInventory().add(new ItemStack(UCDM.NIGHTMARE_CATCHER.get()));
        NightmareRealm.wakeUp(new PlayerWakeUpEvent(player, false, true));
        boolean pending = player.getPersistentData().getBoolean(PENDING);
        player.getPersistentData().remove(PENDING);   // the test only checks the decision, it does not travel
        player.discard();
        return pending;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "kakareko_plush_dream")
    public static void plushAndCatcherCallTheNightmare(GameTestHelper helper) {
        helper.assertTrue(dreams(helper, true, true), "Sleeping near the plush with a catcher must bring the nightmare");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "kakareko_plush_no_catcher")
    public static void noCatcherNoNightmare(GameTestHelper helper) {
        helper.assertFalse(dreams(helper, true, false), "Without a Nightmare Catcher the plush must not bring the nightmare");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "kakareko_plush_no_plush")
    public static void noPlushNoNightmare(GameTestHelper helper) {
        // The old 5% chance is gone: with no plush nearby the nightmare never comes, however many nights.
        for (int night = 0; night < 60; night++) helper.assertFalse(dreams(helper, false, true), "Kakareko must never come by chance");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "kakareko_plush_block")
    public static void plushIsASqueakyWoolBlock(GameTestHelper helper) {
        var block = KakarekoPlush.BLOCK.get();
        helper.assertTrue(block.defaultBlockState().getSoundType() == SoundType.WOOL, "The plush must sound like wool");
        // Placed facing whoever put it down; a squeeze is answered on the server and reaches its block entity.
        BlockPos pos = helper.absolutePos(new BlockPos(5, 2, 5));
        helper.getLevel().setBlock(pos, block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST), 3);
        helper.assertTrue(helper.getLevel().getBlockEntity(pos) instanceof KakarekoPlush.PlushBlockEntity, "The plush must have its block entity");
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var result = helper.getLevel().getBlockState(pos).useWithoutItem(helper.getLevel(), player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(result.consumesAction(), "Squeezing the plush must be a handled click");
        // Recipe: black wool around an Eye of Ender; it drops itself.
        var recipe = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "kakareko_plush"));
        helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(KakarekoPlush.ITEM.get()), "The plush recipe must exist");
        helper.assertTrue(recipe.get().value().getIngredients().stream().anyMatch(i -> i.test(new ItemStack(Items.ENDER_EYE)))
                && recipe.get().value().getIngredients().stream().anyMatch(i -> i.test(new ItemStack(Items.BLACK_WOOL))), "The recipe must take black wool and an Eye of Ender");
        helper.succeed();
    }
}
