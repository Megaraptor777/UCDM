package net.megonha.ucdm.tech;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tech Update II: the UCDM computer's processors, system apps and devices. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ComputerGameTests {
    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        @SuppressWarnings("removal") var player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        player.setGameMode(GameType.SURVIVAL);
        Vec3 pos = helper.absoluteVec(at);
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }
    private static ComputerBlockEntity computer(GameTestHelper helper, BlockPos pos, ProcessorItem processor) {
        helper.setBlock(pos, TechContent.COMPUTER.get());
        ComputerBlockEntity computer = helper.getBlockEntity(pos);
        computer.energy().set(ComputerBlockEntity.CAPACITY);
        if (processor != null) computer.install(new ItemStack(processor));
        return computer;
    }
    private static CompoundTag args(Object... pairs) {
        CompoundTag tag = new CompoundTag();
        for (int i = 0; i < pairs.length; i += 2) {
            if (pairs[i + 1] instanceof Integer n) tag.putInt((String) pairs[i], n);
            else if (pairs[i + 1] instanceof Boolean b) tag.putBoolean((String) pairs[i], b);
            else tag.putString((String) pairs[i], pairs[i + 1].toString());
        }
        return tag;
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "computer_processor")
    public static void computerNeedsAProcessorAndItsTierSetsTheSystem(GameTestHelper helper) {
        var computer = computer(helper, new BlockPos(4, 2, 4), null);
        helper.assertTrue(!computer.online() && computer.tier() == null, "With energy but no processor, the computer stays off");
        computer.install(new ItemStack(TechContent.BASIC_PROCESSOR.get()));
        helper.assertTrue(computer.online() && computer.upkeep() == ProcessorTier.BASIC.upkeep, "A basic processor turns it on");
        ServerPlayer player = player(helper, new Vec3(4.5, 2, 6.5));
        computer.act(player, "point_add", args("Name", "Base", "X", 10, "Y", 64, "Z", 10));
        helper.assertTrue(computer.points().isEmpty(), "The basic system has no GPS");
        ItemStack old = computer.install(new ItemStack(TechContent.ADVANCED_PROCESSOR.get()));
        helper.assertTrue(old.is(TechContent.BASIC_PROCESSOR.get()) && computer.tier() == ProcessorTier.ADVANCED, "Installing another processor hands the old one back");
        helper.assertTrue(((ProcessorItem) TechContent.NEXUS_PROCESSOR.get()).tier() == ProcessorTier.NEXUS && ((ProcessorItem) UCDM.ELECTRONITE_CPU.get()).tier() == ProcessorTier.ELECTRONITE
                && ProcessorTier.NEXUS.assistant() && !ProcessorTier.ELITE.assistant(), "Nexus's processor brings him as the assistant; Electronite's CPU is the top tier");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "computer_notes")
    public static void notepadSettingsAndNameKeepToTheProcessorsMemory(GameTestHelper helper) {
        var computer = computer(helper, new BlockPos(4, 2, 4), TechContent.BASIC_PROCESSOR.get());
        ServerPlayer player = player(helper, new Vec3(4.5, 2, 6.5));
        for (int i = 0; i < ProcessorTier.BASIC.maxNotes + 2; i++) computer.act(player, "note_save", args("Index", -1, "Title", "File " + i, "Text", "Text " + i));
        helper.assertTrue(computer.notes().size() == ProcessorTier.BASIC.maxNotes, "The basic processor keeps " + ProcessorTier.BASIC.maxNotes + " files, got " + computer.notes().size());
        computer.act(player, "note_save", args("Index", 0, "Title", "Diary", "Text", "Edited"));
        computer.act(player, "note_delete", args("Index", 1));
        helper.assertTrue(computer.notes().get(0).title().equals("Diary") && computer.notes().size() == ProcessorTier.BASIC.maxNotes - 1, "Files are edited and deleted");
        computer.act(player, "rename", args("Name", "Fundação-01"));
        computer.act(player, "toggle_app", args("App", "calculator"));
        computer.act(player, "wallpaper", args("Index", 2));
        CompoundTag state = computer.snapshot(player);
        helper.assertTrue(state.getString("DisplayName").equals("Fundação-01") && state.getInt("Wallpaper") == 2
                && state.getList("Hidden", Tag.TAG_STRING).getString(0).equals("calculator"), "Rename, wallpaper and hidden shortcuts are kept");
        CompoundTag saved = computer.saveWithoutMetadata(helper.getLevel().registryAccess());
        computer.loadAdditional(saved, helper.getLevel().registryAccess());
        helper.assertTrue(computer.notes().get(0).text().equals("Edited") && computer.name().equals("Fundação-01") && computer.tier() == ProcessorTier.BASIC, "Everything survives a save");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "computer_devices")
    public static void devicesNearbyBringTheMessagesAndTheGps(GameTestHelper helper) {
        var computer = computer(helper, new BlockPos(4, 2, 4), TechContent.ADVANCED_PROCESSOR.get());
        computer.findDevices();
        helper.assertTrue(!computer.hasRouter() && !computer.hasTracker() && computer.gpsRange() == 0, "No devices yet");
        helper.setBlock(new BlockPos(6, 2, 4), TechContent.WIFI_ROUTER.get());
        helper.setBlock(new BlockPos(4, 2, 8), TechContent.MAP_TRACKER.get());
        computer.findDevices();
        helper.assertTrue(computer.hasRouter() && computer.hasTracker() && computer.gpsRange() == 10_000, "Router and tracker within 8 blocks: messages and a 10,000-block GPS");
        computer.install(new ItemStack(UCDM.ELECTRONITE_CPU.get()));
        helper.assertTrue(computer.gpsRange() == 50_000 && computer.upkeep() < ProcessorTier.NEXUS.upkeep, "Electronite's CPU reaches 50,000 blocks and draws less than the Nexus Processor");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "computer_messages")
    public static void messagesReachEveryComputerOnTheNetwork(GameTestHelper helper) {
        var first = computer(helper, new BlockPos(4, 2, 4), TechContent.ADVANCED_PROCESSOR.get());
        var second = computer(helper, new BlockPos(40, 2, 40), TechContent.ELITE_PROCESSOR.get());
        helper.setBlock(new BlockPos(5, 2, 4), TechContent.WIFI_ROUTER.get());
        helper.setBlock(new BlockPos(41, 2, 40), TechContent.WIFI_ROUTER.get());
        first.findDevices(); second.findDevices();
        ServerPlayer player = player(helper, new Vec3(4.5, 2, 6.5));
        first.act(player, "rename", args("Name", "Base Alfa"));
        String text = "teste " + helper.getLevel().getGameTime();
        first.act(player, "message", args("Text", text, "Coords", true));
        var messages = second.snapshot(player).getList("Messages", Tag.TAG_COMPOUND);
        CompoundTag last = messages.getCompound(messages.size() - 1);
        helper.assertTrue(last.getString("Text").equals(text) && last.getString("Computer").equals("Base Alfa") && last.getIntArray("Coords").length == 3,
                "A message from one computer shows on another, with the sender's name and coordinates");
        helper.setBlock(new BlockPos(41, 2, 40), Blocks.AIR); second.findDevices();
        helper.assertTrue(!second.snapshot(player).contains("Messages"), "Without a router, no messages");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 30, batch = "computer_gps")
    public static void gpsGuidesToASavedPointAndClearsOnArrival(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        var computer = computer(helper, new BlockPos(4, 2, 4), TechContent.ELITE_PROCESSOR.get());
        helper.setBlock(new BlockPos(4, 2, 6), TechContent.MAP_TRACKER.get());
        computer.findDevices();
        ServerPlayer player = player(helper, new Vec3(4.5, 2, 8.5));
        BlockPos target = helper.absolutePos(new BlockPos(40, 2, 40));
        computer.act(player, "point_add", args("Name", "Mina", "X", target.getX(), "Y", target.getY(), "Z", target.getZ()));
        computer.act(player, "point_add", args("Name", "Longe", "X", target.getX() + 20_000, "Y", 64, "Z", target.getZ()));
        helper.assertTrue(computer.points().size() == 1, "A point beyond the tracker's reach is refused");
        computer.act(player, "follow", args("Index", 0));
        helper.assertTrue(ComputerGps.target(player) != null && ComputerGps.target(player).getString("Name").equals("Mina"), "Follow sets the GPS target");
        byte[] map = ComputerMap.render(helper.getLevel(), helper.absolutePos(new BlockPos(32, 1, 32)).getX(), helper.absolutePos(new BlockPos(32, 1, 32)).getZ(), 1);
        int drawn = 0; for (byte pixel : map) if (pixel != 0) drawn++;
        helper.assertTrue(drawn > 1000, "The map draws the loaded land around the tracker, " + drawn + " pixels");
        player.moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
        player.tickCount = 10;
        ComputerGps.tick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
        helper.assertTrue(ComputerGps.target(player) == null, "Arriving clears the target");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "computer_break")
    public static void aBrokenComputerDropsItsProcessor(GameTestHelper helper) {
        computer(helper, new BlockPos(4, 2, 4), TechContent.NEXUS_PROCESSOR.get());
        helper.setBlock(new BlockPos(4, 2, 4), Blocks.AIR);
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(4, 2, 4))).inflate(2),
                item -> item.getItem().is(TechContent.NEXUS_PROCESSOR.get()));
        helper.assertTrue(drops.size() == 1, "The processor drops when the computer is broken");
        drops.forEach(ItemEntity::discard);
        helper.succeed();
    }
}
