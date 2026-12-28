package net.megonha.ucdm.tech;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.FieldGuideDiscovery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tech Update: generators, the battery keeping its charge, the computer's database, the terminal and the field camera. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class TechUpdateGameTests {
    private static ServerPlayer player(GameTestHelper helper, Vec3 at, float yaw) {
        @SuppressWarnings("removal") var player = helper.makeMockServerPlayerInLevel();
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
        player.setGameMode(GameType.SURVIVAL);
        Vec3 pos = helper.absoluteVec(at);
        player.moveTo(pos.x, pos.y, pos.z, yaw, 0);
        player.setYHeadRot(yaw);
        return player;
    }
    private static void floor(GameTestHelper helper, int size) {
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "tech_combustion")
    public static void combustionGeneratorBurnsFuelIntoTheBattery(GameTestHelper helper) {
        BlockPos generatorPos = new BlockPos(4, 2, 4), batteryPos = new BlockPos(5, 2, 4);
        helper.setBlock(generatorPos, TechContent.COMBUSTION_GENERATOR.get());
        helper.setBlock(batteryPos, TechContent.BATTERY.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(generatorPos);
        generator.items().setStackInSlot(0, new ItemStack(Items.COAL, 2));
        helper.succeedWhen(() -> {
            BatteryBlockEntity battery = helper.getBlockEntity(batteryPos);
            helper.assertTrue(generator.items().getStackInSlot(0).getCount() == 1, "One coal is lit at a time");
            helper.assertTrue(helper.getBlockState(generatorPos).getValue(GeneratorBlock.LIT), "The generator lights up while burning");
            helper.assertTrue(battery.energy().getEnergyStored() >= GeneratorBlockEntity.COMBUSTION_RATE * 20, "The battery fills from the generator, has " + battery.energy().getEnergyStored());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "tech_geothermal")
    public static void geothermalGeneratorRunsOnTouchingLava(GameTestHelper helper) {
        BlockPos generatorPos = new BlockPos(4, 2, 4);
        helper.setBlock(generatorPos, TechContent.GEOTHERMAL_GENERATOR.get());
        helper.setBlock(new BlockPos(3, 2, 4), Blocks.LAVA);
        helper.setBlock(new BlockPos(5, 2, 4), Blocks.LAVA);
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.MAGMA_BLOCK);
        GeneratorBlockEntity generator = helper.getBlockEntity(generatorPos);
        helper.succeedWhen(() -> {
            helper.assertTrue(generator.rate() == 2 * GeneratorBlockEntity.LAVA_RATE + GeneratorBlockEntity.HEAT_RATE, "Two lava blocks and a magma block, got " + generator.rate() + " FE/t");
            helper.assertTrue(generator.energy().getEnergyStored() > 0, "It stores what it makes");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "tech_fusion")
    public static void fusionGeneratorPowersTheComputer(GameTestHelper helper) {
        BlockPos computerPos = new BlockPos(4, 2, 4);
        helper.setBlock(computerPos, TechContent.COMPUTER.get());
        ComputerBlockEntity computer = helper.getBlockEntity(computerPos);
        computer.install(new ItemStack(TechContent.BASIC_PROCESSOR.get()));   // a computer needs a processor as well as energy
        helper.runAfterDelay(5, () -> helper.assertTrue(!computer.online() && !helper.getBlockState(computerPos).getValue(ComputerBlock.POWERED), "Without energy the computer is off"));
        helper.runAfterDelay(6, () -> helper.setBlock(new BlockPos(4, 2, 5), TechContent.FUSION_GENERATOR.get()));
        helper.runAfterDelay(7, () -> helper.succeedWhen(() -> {
            helper.assertTrue(computer.online(), "The fusion generator powers the computer");
            helper.assertTrue(helper.getBlockState(computerPos).getValue(ComputerBlock.POWERED), "Its screen lights up");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "tech_battery_item")
    public static void batteryKeepsItsChargeWhenBroken(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, TechContent.BATTERY.get());
        BatteryBlockEntity battery = helper.getBlockEntity(pos);
        battery.energy().set(123_456);
        var level = helper.getLevel();
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(pos), level, helper.absolutePos(pos), battery);
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(TechContent.BATTERY_ITEM.get()), "A broken battery drops itself, got " + drops);
        ItemStack item = drops.get(0);
        helper.assertTrue(item.getOrDefault(TechContent.ENERGY.get(), 0) == 123_456, "The item keeps the charge, has " + item.get(TechContent.ENERGY.get()));
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, TechContent.BATTERY.get());
        BatteryBlockEntity placed = helper.getBlockEntity(pos);
        placed.applyComponentsFromItemStack(item);
        helper.assertTrue(placed.energy().getEnergyStored() == 123_456, "Placing it back restores the charge, has " + placed.energy().getEnergyStored());
        var storage = item.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM);
        helper.assertTrue(storage != null && storage.getEnergyStored() == 123_456, "The battery item exposes its charge as forge energy");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "tech_battery_charger")
    public static void batteryChargesTheTerminal(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, TechContent.BATTERY.get());
        BatteryBlockEntity battery = helper.getBlockEntity(pos);
        battery.energy().set(BatteryBlockEntity.CAPACITY);
        battery.items().setStackInSlot(0, new ItemStack(TechContent.TERMINAL.get()));
        helper.succeedWhen(() -> {
            ItemStack terminal = battery.items().getStackInSlot(0);
            helper.assertTrue(TerminalItem.energy(terminal) >= TerminalItem.CHARGE_RATE * 5, "The terminal charges on the battery, has " + TerminalItem.energy(terminal));
            helper.assertTrue(helper.getBlockState(pos).getValue(BatteryBlock.CHARGE) == 4, "A nearly full battery shows a full gauge");
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "tech_terminal")
    public static void terminalAnalysesWhatItLooksAtIntoTheComputer(GameTestHelper helper) {
        floor(helper, 64);
        BlockPos computerPos = new BlockPos(6, 2, 6);
        helper.setBlock(computerPos, TechContent.COMPUTER.get());
        ComputerBlockEntity computer = helper.getBlockEntity(computerPos);
        ServerPlayer player = player(helper, new Vec3(10.5, 2, 32.5), -90);   // facing +x
        var bogaras = helper.spawnWithNoFreeWill(UCDM.BOGARAS.get(), new BlockPos(50, 2, 32));
        var harker = helper.spawnWithNoFreeWill(UCDM.HARKER.get(), new BlockPos(10, 2, 50));
        ItemStack terminal = new ItemStack(TechContent.TERMINAL.get());
        terminal.set(TechContent.ENERGY.get(), TerminalItem.CAPACITY);
        terminal.set(TechContent.LINK.get(), GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(computerPos)));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, terminal);

        helper.assertTrue(TerminalItem.lookTarget(player, TerminalItem.RANGE) == bogaras, "The analysis camera reads the Bogaras 40 blocks ahead");
        helper.assertTrue(TerminalItem.lookTarget(player, 20) == null, "but not beyond the given range");
        // Offline: the analysis stays in the terminal.
        helper.assertTrue(TerminalItem.analyse(player, terminal, bogaras), "A new species is analysed");
        helper.assertTrue(!TerminalItem.analyse(player, terminal, bogaras), "and only once");
        helper.assertTrue(TerminalItem.analysed(terminal).equals(List.of("bogaras")) && computer.database().isEmpty(), "Without power, nothing reaches the computer");
        helper.assertTrue(TerminalItem.energy(terminal) == TerminalItem.CAPACITY - TerminalItem.ANALYSIS_COST, "An analysis costs energy");
        // Powered: the next sync uploads it, and the computer's own records come back.
        computer.energy().set(ComputerBlockEntity.CAPACITY);
        computer.install(new ItemStack(TechContent.BASIC_PROCESSOR.get()));
        computer.upload(List.of("harker"));
        helper.assertTrue(TerminalItem.sync(player, terminal) == TerminalItem.Upload.SENT, "The powered computer takes uploads");
        helper.assertTrue(computer.database().equals(List.of("harker", "bogaras")), "The database keeps both, got " + computer.database());
        helper.assertTrue(TerminalItem.analysed(terminal).containsAll(List.of("harker", "bogaras")), "The terminal gets the computer's records");
        // A wall hides the mob from the camera.
        for (int y = 2; y < 9; y++) for (int z = 28; z < 37; z++) helper.setBlock(new BlockPos(30, y, z), Blocks.STONE);
        helper.assertTrue(TerminalItem.lookTarget(player, TerminalItem.RANGE) == null, "Blocks hide the mob from the analysis camera");
        harker.discard(); bogaras.discard(); player.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "tech_camera")
    public static void cameraPhotographsEveryCatalogedMobInTheFrame(GameTestHelper helper) {
        floor(helper, 64);
        ServerPlayer player = player(helper, new Vec3(10.5, 2, 32.5), -90);   // facing +x
        helper.spawnWithNoFreeWill(UCDM.REPOLHISO.get(), new BlockPos(20, 2, 32));
        helper.spawnWithNoFreeWill(UCDM.REPOLHISO.get(), new BlockPos(22, 2, 34));
        helper.spawnWithNoFreeWill(UCDM.KOKO_SEKO.get(), new BlockPos(30, 2, 29));
        helper.spawnWithNoFreeWill(UCDM.HARKER.get(), new BlockPos(2, 2, 32));       // behind the camera
        helper.spawnWithNoFreeWill(UCDM.SUKITO.get(), new BlockPos(40, 2, 32));      // behind a wall
        helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(18, 2, 32));          // not catalogued
        for (int y = 2; y < 8; y++) for (int z = 30; z < 35; z++) helper.setBlock(new BlockPos(36, y, z), Blocks.STONE);

        helper.assertTrue(CameraItem.shoot(player) == null, "No paper, no photo");
        player.getInventory().add(new ItemStack(Items.PAPER, 1));
        Photo photo = CameraItem.shoot(player);
        helper.assertTrue(photo != null && photo.subjects().equals(List.of("repolhiso", "repolhiso", "koko_seko")),
                "The photo shows the two Repolhisos and the Koko Seko, nearest first, got " + (photo == null ? null : photo.subjects()));
        helper.assertTrue(photo.counts().get("repolhiso") == 2, "The analysis counts the individuals");
        helper.assertTrue(!player.getInventory().contains(new ItemStack(Items.PAPER)), "The shot used the paper");
        boolean printed = false;
        for (ItemStack stack : player.getInventory().items) if (stack.is(TechContent.PHOTOGRAPH.get()) && photo.equals(stack.get(TechContent.PHOTO.get()))) printed = true;
        helper.assertTrue(printed, "The photograph is printed into the inventory");
        helper.assertTrue(FieldGuideDiscovery.photographed(player).containsAll(List.of("repolhiso", "koko_seko")) && !FieldGuideDiscovery.photographed(player).contains("harker"),
                "Photographed creatures fill in their Field Guide numbers, got " + FieldGuideDiscovery.photographed(player));
        helper.assertTrue(FieldGuideDiscovery.discovered(player).contains("koko_seko"), "A photographed creature counts as met");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "tech_kill_stage")
    public static void slayingACreatureCompletesItsFieldGuidePage(GameTestHelper helper) {
        floor(helper, 64);
        ServerPlayer player = player(helper, new Vec3(10.5, 2, 32.5), -90);
        var repolhiso = helper.spawnWithNoFreeWill(UCDM.REPOLHISO.get(), new BlockPos(12, 2, 32));
        var harker = helper.spawnWithNoFreeWill(UCDM.HARKER.get(), new BlockPos(40, 2, 40));
        repolhiso.hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
        harker.hurt(helper.getLevel().damageSources().generic(), 1000);
        helper.assertTrue(FieldGuideDiscovery.killed(player).equals(List.of("repolhiso")), "Only the player's own kill counts, got " + FieldGuideDiscovery.killed(player));
        helper.assertTrue(FieldGuideDiscovery.discovered(player).contains("repolhiso"), "A slain creature counts as met");
        helper.assertTrue(!FieldGuideDiscovery.studied(player, "repolhiso"), "Not fully studied without a photo");
        FieldGuideDiscovery.photograph(player, "repolhiso");
        helper.assertTrue(FieldGuideDiscovery.studied(player, "repolhiso"), "Met, photographed and slain: fully studied");
        helper.assertTrue(!FieldGuideDiscovery.photograph(player, "made_in_sauron"), "Bosses are not in the Field Guide");

        var advancement = helper.getLevel().getServer().getAdvancements().get(FieldGuideDiscovery.STUDIED_ADVANCEMENT);
        helper.assertTrue(advancement != null, "The study advancement exists");
        for (var id : List.of("repolhiso", "koko_seko", "abacaxitos", "sukito", "jumpy_lurker", "chupacabra", "arvoris", "mm", "pancake", "terrashark", "harker", "flighter", "bananosaurus", "bogaras", "arkarnis", "grim_lurker",
                "applenite", "beterabix", "speedon", "killer_kazuo", "giga_lurker", "snakarrot", "pipimentox", "morangoceratops", "anker", "stonestake", "mogger", "megaloraptor", "ultravenator", "boongalong", "berinkong", "fire_lurker", "ice_lurker",
                "stegas", "sauronyx", "rusted", "shogalla", "ulliemurus", "lushzard", "gigahorn", "tattletoad", "turcrab", "terrachio")) {
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(advancement).isDone(), "Not complete before " + id);
            FieldGuideDiscovery.photograph(player, id);
            FieldGuideDiscovery.kill(player, id);
        }
        helper.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(), "Every species met, photographed and slain grants the advancement");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "tech_specimens")
    public static void theDatabaseCatalogsEveryMobOfTheMod(GameTestHelper helper) {
        helper.assertTrue(Specimens.ALL.size() == 67, "43 creatures, 21 bosses, the drone, the Megahorn and the Amalgam, got " + Specimens.ALL.size());
        for (var specimen : Specimens.ALL) {
            helper.assertTrue(Specimens.of(specimen.entityType()).orElseThrow() == specimen, "Lookup by type for " + specimen.id());
            for (String other : specimen.related()) helper.assertTrue(Specimens.byId(other).isPresent(), specimen.id() + " links to an unknown page " + other);
            helper.assertTrue(net.minecraft.world.entity.ai.attributes.DefaultAttributes.hasSupplier(specimen.type().get()), specimen.id() + " is a living mob with attributes");
        }
        helper.succeed();
    }
}
