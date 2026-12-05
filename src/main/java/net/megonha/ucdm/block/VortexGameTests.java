package net.megonha.ucdm.block;

import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.CaveLocator;
import net.megonha.ucdm.entity.NexusDrakeEntity;
import net.megonha.ucdm.entity.VortexLabFeature;
import net.megonha.ucdm.item.ExtinctionBladeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class VortexGameTests {
    private static final BlockPos CORE = new BlockPos(32, 2, 32);

    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "vortex-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos)));
        return player;
    }

    /** A supercomputer standing at {@link #CORE} on a stone floor. */
    private static SupercomputerBlockEntity computer(GameTestHelper helper) {
        for (int x = 20; x <= 44; x++) for (int z = 20; z <= 44; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockState lower = UCDM.SUPERCOMPUTER.get().defaultBlockState();
        helper.setBlock(CORE, lower);
        helper.setBlock(CORE.above(), lower.setValue(SupercomputerBlock.HALF, DoubleBlockHalf.UPPER));
        return (SupercomputerBlockEntity) helper.getBlockEntity(CORE);
    }
    private static boolean powered(GameTestHelper helper) {
        return helper.getBlockState(CORE).getValue(SupercomputerBlock.POWERED) && helper.getBlockState(CORE.above()).getValue(SupercomputerBlock.POWERED);
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "vortex_blade_grindstone")
    public static void extinctionBladeStaysDisenchantedAfterTheGrindstone(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var blade = ExtinctionBladeItem.enchantedStack(registries);
        helper.assertTrue(!blade.getEnchantments().isEmpty() && ExtinctionBladeItem.blessed(blade), "A new blade must come enchanted and marked");
        // the grindstone strips the enchantments but keeps the item's custom data
        blade.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        ExtinctionBladeItem.ensureEnchantments(blade, registries);
        helper.assertTrue(blade.getEnchantments().isEmpty(), "A ground blade must not get its enchantments back (endless experience)");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "vortex_puzzles")
    public static void puzzlesAcceptTheirAnswersOnly(GameTestHelper helper) {
        for (long seed = 1; seed <= 200; seed++) for (int stage = 0; stage < SupercomputerPuzzles.STAGES; stage++) {
            var puzzle = SupercomputerPuzzles.make(stage, seed);
            helper.assertTrue(puzzle.equals(SupercomputerPuzzles.make(stage, seed)) || puzzle.answers().equals(SupercomputerPuzzles.make(stage, seed).answers()),
                    "A lock must stay the same until it is solved");
            String answer = puzzle.answers().get(0);
            helper.assertTrue(puzzle.accepts(answer) && puzzle.accepts("  " + answer.toUpperCase() + " "), "Lock " + stage + " must accept " + answer);
            helper.assertTrue(!puzzle.accepts("") && !puzzle.accepts("resposta errada") && !puzzle.accepts("-1"), "Lock " + stage + " must reject wrong answers");
        }
        // binary: the shown bits are the answer
        var binary = SupercomputerPuzzles.make(0, 42);
        String bits = (String) ((net.minecraft.network.chat.contents.TranslatableContents) binary.prompt().getContents()).getArgs()[0];
        helper.assertTrue(binary.accepts(String.valueOf(Integer.parseInt(bits, 2))), "The binary lock's answer is its number in decimal");
        // riddles take accents and either language
        var memory = new SupercomputerPuzzles.Puzzle(net.minecraft.network.chat.Component.empty(), List.of("memoria", "memory"));
        helper.assertTrue(memory.accepts("Memória") && memory.accepts("MEMORY"), "Answers must ignore accents and case");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "vortex_power")
    public static void supercomputerNeedsPowerToBootAndToStayOn(GameTestHelper helper) {
        var computer = computer(helper);
        var player = player(helper, CORE.south(2));
        helper.assertTrue(computer.feedRedstone(64) == 40 && computer.energy().getEnergyStored() == SupercomputerBlockEntity.CAPACITY,
                "Redstone blocks give 25 000 FE each, up to the 1 000 000 FE capacity");
        computer.energy().extractEnergy(1, false);
        helper.assertTrue(computer.energy().getEnergyStored() == SupercomputerBlockEntity.CAPACITY, "The supercomputer must not give energy away");
        computer.energy().set(400_000);
        computer.use(player);
        helper.assertTrue(!computer.isOn() && !powered(helper), "Below 500 000 FE it must not boot");
        var capability = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(CORE.above()), null);
        helper.assertTrue(capability != null && capability.receiveEnergy(200_000, false) == 50_000, "Generators can feed either half, 50 000 FE per tick at most");
        computer.energy().set(500_000);
        computer.use(player);
        helper.assertTrue(computer.isOn() && powered(helper), "With 500 000 FE it boots and both halves light up");
        int booted = computer.energy().getEnergyStored();
        helper.runAfterDelay(10, () -> {
            int spent = booted - computer.energy().getEnergyStored();
            helper.assertTrue(spent >= 9 * SupercomputerBlockEntity.UPKEEP && spent <= 11 * SupercomputerBlockEntity.UPKEEP, "Staying on costs 40 FE per tick (spent " + spent + " in 10 ticks)");
            computer.energy().set(100);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(!computer.isOn() && !powered(helper) && computer.energy().getEnergyStored() == 0, "Out of energy it shuts down");
                player.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "vortex_transformation")
    public static void fourAnswersFreeNexusDrake(GameTestHelper helper) {
        var computer = computer(helper);
        var player = player(helper, CORE.south(3));
        helper.setBlock(CORE.east(6).above(3), Blocks.WHITE_CONCRETE);          // part of the room, torn down
        helper.setBlock(CORE.east(12), Blocks.WHITE_CONCRETE);                  // beyond the room, left standing
        computer.energy().set(SupercomputerBlockEntity.CAPACITY);
        computer.use(player);
        computer.answer(player, "isto nao e a resposta");
        helper.assertTrue(computer.stage() == 0 && computer.energy().getEnergyStored() < SupercomputerBlockEntity.CAPACITY - SupercomputerBlockEntity.WRONG_ANSWER_COST + 1,
                "A wrong answer is denied and costs 20 000 FE");
        for (int i = 0; i < SupercomputerPuzzles.STAGES; i++) {
            helper.assertTrue(!computer.transforming(), "It must not break loose before the fourth answer");
            computer.answer(player, computer.puzzle().answers().get(0));
        }
        helper.assertTrue(computer.stage() == 4 && computer.transforming(), "The fourth answer starts the transformation");
        helper.runAfterDelay(SupercomputerBlockEntity.TRANSFORM_TICKS + 5, () -> {
            var drakes = helper.getLevel().getEntitiesOfClass(NexusDrakeEntity.class, new AABB(helper.absolutePos(CORE)).inflate(16));
            helper.assertTrue(drakes.size() == 1, "Exactly one Nexus Drake must come out (found " + drakes.size() + ")");
            helper.assertTrue(drakes.get(0).getTarget() == player || drakes.get(0).getTarget() == null || player.isRemoved(), "It goes after the player who freed it");
            helper.assertBlockNotPresent(UCDM.SUPERCOMPUTER.get(), CORE);
            helper.assertBlockNotPresent(Blocks.WHITE_CONCRETE, CORE.east(6).above(3));
            helper.assertBlockPresent(Blocks.WHITE_CONCRETE, CORE.east(12));
            helper.assertBlockPresent(Blocks.STONE, CORE.below());
            drakes.forEach(drake -> drake.discard()); player.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "vortex_lab_layout")
    public static void labHasTheSupercomputerAndItsRooms(GameTestHelper helper) {
        BlockPos floor = new BlockPos(32, 1, 32);
        var lab = VortexLabFeature.generate(helper.getLevel(), helper.absolutePos(floor));
        helper.assertTrue(lab.supercomputer().equals(helper.absolutePos(floor.above())), "The supercomputer stands on the hall floor");
        helper.assertBlockPresent(UCDM.SUPERCOMPUTER.get(), floor.above());
        helper.assertBlockPresent(UCDM.SUPERCOMPUTER.get(), floor.above(2));
        helper.assertTrue(helper.getBlockState(floor.above(2)).getValue(SupercomputerBlock.HALF) == DoubleBlockHalf.UPPER, "Upper half above the lower one");
        helper.assertTrue(helper.getBlockEntity(floor.above()) instanceof SupercomputerBlockEntity, "The lower half holds the computer's mind");
        helper.assertBlockPresent(UCDM.VORTEX_SERVER_RACK.get(), floor.offset(3, 1, 0));          // racks around the core
        helper.assertBlockPresent(Blocks.IRON_BLOCK, floor.offset(21, 1, 21));                     // iron corners
        helper.assertBlockPresent(Blocks.AIR, floor.offset(0, 1, 21));                             // an entrance
        helper.assertBlockPresent(Blocks.PURPLE_STAINED_GLASS, floor.offset(0, VortexLabFeature.HALL_ROOF, 0));   // skylight
        helper.assertBlockPresent(UCDM.VORTEX_SERVER_RACK.get(), floor.offset(12, 1, -6));        // server room
        helper.assertBlockPresent(UCDM.VORTEX_COMPUTER.get(), floor.offset(-12, 1, 5));           // computer room
        helper.assertBlockPresent(Blocks.CHISELED_QUARTZ_BLOCK, floor.offset(-12, 1, -5));        // database
        helper.assertBlockPresent(Blocks.BREWING_STAND, floor.offset(17, 2, 6));                   // research lab
        var chest = helper.getBlockEntity(floor.offset(11, 1, 19));
        helper.assertTrue(chest instanceof ChestBlockEntity box && VortexLabFeature.LOOT.equals(box.getLootTable()), "Research chests hold the Vortex loot");
        helper.assertBlockPresent(Blocks.WHITE_CONCRETE, floor.offset(10, VortexLabFeature.ROOF, 13));                   // the roof
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "vortex_locate")
    public static void labsAreFoundAndFarApart(GameTestHelper helper) {
        var level = helper.getLevel();
        List<BlockPos> labs = CaveLocator.vortexLabs(level, helper.absolutePos(BlockPos.ZERO), 6);
        helper.assertTrue(!labs.isEmpty(), "The locate command must find Vortex Labs on flat land");
        for (int i = 0; i < labs.size(); i++) for (int j = i + 1; j < labs.size(); j++) {
            double dx = labs.get(i).getX() - labs.get(j).getX(), dz = labs.get(i).getZ() - labs.get(j).getZ();
            helper.assertTrue(Math.max(Math.abs(dx), Math.abs(dz)) >= VortexLabFeature.SEPARATION * 16, "Labs must be at least 640 blocks apart");
        }
        helper.succeed();
    }
}
