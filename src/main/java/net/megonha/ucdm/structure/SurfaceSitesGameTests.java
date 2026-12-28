package net.megonha.ucdm.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.fluid.Liquids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The buildings of {@link SurfaceSiteStructure}: their templates and data, their loot, their spawners, and where they stand. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SurfaceSitesGameTests {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(UCDM.MODID, path); }
    /** Whose home each building is, and something of its own that every one of its chests holds. */
    private static final Map<String, List<String>> HOMES = Map.ofEntries(
            Map.entry("flighter_mill", List.of("flighter", "ucdm:flighter_wing_fragment")), Map.entry("hunter_cabin", List.of("harker", "minecraft:leather")),
            Map.entry("carrot_farm", List.of("snakarrot", "minecraft:carrot")), Map.entry("candy_house", List.of("mm", "ucdm:chewing_gum")),
            Map.entry("roadside_diner", List.of("pancake", "ucdm:pancake")), Map.entry("explorer_camp", List.of("killer_kazuo", "ucdm:banana")),
            Map.entry("ice_lurker_glacier", List.of("ice_lurker", "ucdm:frozen_scale")), Map.entry("giga_lurker_pit", List.of("giga_lurker", "minecraft:string")),
            Map.entry("terrachio_mud_cave", List.of("terrachio", "minecraft:clay_ball")), Map.entry("arkarnis_crypt", List.of("arkarnis", "ucdm:arkarnis_claw")),
            Map.entry("fire_lurker_nest", List.of("fire_lurker", "minecraft:blaze_powder")), Map.entry("boongalong_bridge", List.of("boongalong", "ucdm:boongalong_scale")),
            Map.entry("megaloraptor_nest", List.of("megaloraptor", "minecraft:beef")), Map.entry("sauronyx_nest", List.of("sauronyx", "ucdm:sauronyx_scale")), Map.entry("rusted_nest", List.of("rusted", "ucdm:sauronyx_scale")),
            Map.entry("arvoris_nest", List.of("arvoris", "minecraft:chicken")), Map.entry("anker_valley", List.of("anker", "ucdm:anker_club_fragment")), Map.entry("stegas_grove", List.of("stegas", "ucdm:stegas_plate_fragment")),
            Map.entry("shogalla_craters", List.of("shogalla", "ucdm:shogalla_scale")), Map.entry("terrashark_pool", List.of("terrashark", "minecraft:cod")),
            Map.entry("pepper_factory", List.of("pipimentox", "ucdm:pepper")), Map.entry("strawberry_greenhouse", List.of("morangoceratops", "ucdm:strawberry")),
            Map.entry("jungle_winery", List.of("berinkong", "ucdm:banana")), Map.entry("beach_resort", List.of("bananosaurus", "ucdm:banana")),
            Map.entry("flooded_power_plant", List.of("bogaras", "ucdm:bogaras_scale")), Map.entry("stone_arena", List.of("stonestake", "ucdm:stonestake_horn_shard")),
            Map.entry("saurian_sanctuary", List.of("ulliemurus", "ucdm:ulliemurus_scale")));
    /** Those whose creatures are placed with them, instead of coming from spawners. */
    private static final java.util.Set<String> WITHOUT_SPAWNERS = java.util.Set.of("giga_lurker_pit", "arvoris_nest", "anker_valley", "stegas_grove", "shogalla_craters", "strawberry_greenhouse", "saurian_sanctuary");
    /** Whose nests have the eggs of their monsters, and how many. */
    private static final Map<String, Integer> EGGS = Map.ofEntries(Map.entry("flighter_mill", 3), Map.entry("megaloraptor_nest", 5), Map.entry("sauronyx_nest", 3), Map.entry("rusted_nest", 3), Map.entry("arkarnis_crypt", 4), Map.entry("arvoris_nest", 3),
            Map.entry("ice_lurker_glacier", 3), Map.entry("giga_lurker_pit", 4), Map.entry("fire_lurker_nest", 4), Map.entry("boongalong_bridge", 7));
    private static final List<String> ALL = java.util.stream.Stream.concat(SurfaceSiteStructure.SITES.stream(), CaveSiteStructure.SITES.stream()).toList();

    private static SurfaceSiteStructure site(GameTestHelper helper, String name) {
        var structure = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).get(id(name));
        helper.assertTrue(structure instanceof SurfaceSiteStructure, name + " is registered");
        return (SurfaceSiteStructure) structure;
    }
    private static CaveSiteStructure hall(GameTestHelper helper, String name) {
        var structure = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).get(id(name));
        helper.assertTrue(structure instanceof CaveSiteStructure, name + " is registered");
        return (CaveSiteStructure) structure;
    }
    private static StructureTemplate template(GameTestHelper helper, String name) {
        return helper.getLevel().getStructureManager().get(id(name)).orElseThrow(() -> new net.minecraft.gametest.framework.GameTestAssertException("No template " + name));
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void everySiteHasItsTemplateSpawnersAndLoot(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.assertTrue(HOMES.keySet().equals(new java.util.HashSet<>(ALL)), "Every building is tested here");
        for (String name : ALL) {
            var size = CaveSiteStructure.SITES.contains(name) ? hall(helper, name).size : site(helper, name).size;
            var template = template(helper, name);
            String mob = "ucdm:" + HOMES.get(name).get(0);
            helper.assertTrue(template.getSize().equals(size), name + "'s json has its template's size");
            var spawners = template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.SPAWNER);
            helper.assertTrue(spawners.isEmpty() == WITHOUT_SPAWNERS.contains(name) && spawners.stream().allMatch(s -> s.nbt().getCompound("SpawnData").getCompound("entity").getString("id").equals(mob)), name + " has spawners of " + mob);
            var chests = template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.CHEST);
            helper.assertTrue(chests.size() >= 2 && chests.stream().allMatch(c -> c.nbt().getString("LootTable").equals("ucdm:chests/" + name)), name + " has chests with its loot");
            var loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id("chests/" + name)));
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
            var own = BuiltInRegistries.ITEM.get(ResourceLocation.parse(HOMES.get(name).get(1)));
            for (int i = 0; i < 10; i++) helper.assertTrue(loot.getRandomItems(params).stream().anyMatch(stack -> stack.is(own)), "Every chest of " + name + " holds " + own);
        }
        helper.succeed();
    }

    /** They share one set, so two never stand on the same place, and /ucdm locate draws from it in the same order as the game. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theSitesShareOneSetAndTheLocateCommand(GameTestHelper helper) {
        StructureSet set = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(id("surface_sites"));
        helper.assertTrue(set != null && set.structures().size() == SurfaceSiteStructure.SITES.size(), "The set holds every building");
        var locate = helper.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("ucdm").getChild("locate");
        for (String name : SurfaceSiteStructure.SITES) {
            helper.assertTrue(set.structures().stream().anyMatch(entry -> entry.structure().value() == site(helper, name)), name + " is in the set");
            helper.assertTrue(locate.getChild(name) != null, "/ucdm locate " + name + " exists");
        }
        StructureSet nether = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(id("nether_sites"));
        helper.assertTrue(nether != null && nether.structures().size() == CaveSiteStructure.SITES.size(), "The Nether's set holds its halls");
        for (String name : CaveSiteStructure.SITES)
            helper.assertTrue(nether.structures().stream().anyMatch(entry -> entry.structure().value() == hall(helper, name)) && locate.getChild(name) != null, name + " is in the Nether's set and in the command");
        helper.assertTrue(locate.getChild("mothok_cave") != null && locate.getChild("lurker_nest") != null, "and the older places are still there");
        helper.succeed();
    }

    /** On real terrain: dry ground, uneven only as much as allowed, all over the building. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "surface_site_terrain")
    public static void theSitesStandOnEvenGround(GameTestHelper helper) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var biomes = MultiNoiseBiomeSource.createFromPreset(access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        var generator = new NoiseBasedChunkGenerator(biomes, access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD));
        var terrain = RandomState.create(access.asGetterLookup(), NoiseGeneratorSettings.OVERWORLD, 42);
        List<String> report = new ArrayList<>();
        for (String name : SurfaceSiteStructure.SITES) {
            var structure = site(helper, name);
            int land = 0, built = 0;
            for (int i = 0; i < 20000 && (land < 8 || built < 2 && land < 16); i++) {
                ChunkPos chunk = new ChunkPos(i * 37 % 4001 - 2000, i * 53 % 3989 - 1990);
                if (!structure.biomes().contains(biomes.getNoiseBiome(chunk.getMiddleBlockX() >> 2, 64, chunk.getMiddleBlockZ() >> 2, terrain.sampler()))) continue;
                land++;
                var start = structure.generate(access, generator, biomes, terrain, level.getStructureManager(), 42, chunk, 0, level, structure.biomes()::contains);
                if (!start.isValid()) continue;
                built++;
                var site = (SurfaceSiteStructure.Site) start.getPieces().get(0);
                int grass = site.world(0, structure.groundLayer, 0).getY();
                for (BlockPos at : List.of(structure.entrance, SurfaceSiteStructure.pivot(structure.size))) {
                    BlockPos pos = site.world(at.getX(), 0, at.getZ());
                    int ground = generator.getFirstOccupiedHeight(pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, terrain);
                    helper.assertTrue(Math.abs(ground - grass) <= structure.maxStep + 2, name + " is level with the ground at " + pos + ": " + ground + " and " + grass);
                }
            }
            report.add(name + " " + built + "/" + land);
            helper.assertTrue(land >= 8 && built >= 2, name + " finds a place often enough: " + report);
        }
        com.mojang.logging.LogUtils.getLogger().info("Surface sites: {}", report);
        helper.succeed();
    }

    /** Cobalt is only in the chests of the Nether, where its ore is; in the others platinum and adamantite are both more common than titanium. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theChestsHoldTheOresOfTheirDimension(GameTestHelper helper) {
        var level = helper.getLevel();
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        for (String name : ALL) {
            var loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id("chests/" + name)));
            Map<String, Integer> chests = new java.util.HashMap<>();
            for (int i = 0; i < 600; i++) loot.getRandomItems(params).stream().map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()).distinct().forEach(item -> chests.merge(item, 1, Integer::sum));
            int cobalt = chests.getOrDefault("raw_cobalt", 0), platinum = chests.getOrDefault("raw_platinum", 0), adamantite = chests.getOrDefault("raw_adamantite", 0), titanium = chests.getOrDefault("raw_titanium", 0);
            if (CaveSiteStructure.SITES.contains(name)) helper.assertTrue(cobalt > 0 && platinum + adamantite + titanium == 0, name + " has the Nether's ore, got " + chests);
            else helper.assertTrue(cobalt == 0 && titanium > 0 && platinum > titanium * 1.5 && adamantite > titanium * 1.5, name + " has more platinum and adamantite than titanium and no cobalt, got " + chests);
        }
        helper.succeed();
    }

    /** The MM's bed once stood in the place of the wall behind it. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theCandyHouseHasItsWholeBackWall(GameTestHelper helper) {
        var bricks = template(helper, "candy_house").filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), CandyBlocks.GINGERBREAD.get()).stream().map(StructureTemplate.StructureBlockInfo::pos).collect(java.util.stream.Collectors.toSet());
        for (int x = 9; x < 24; x++) for (int y = 4; y <= 8; y++) helper.assertTrue(bricks.contains(new BlockPos(x, y, 25)), "The back wall is whole at " + x + ", " + y);
        helper.succeed();
    }

    /** What the webs do. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theWebsFreezeAndBurn(GameTestHelper helper) {
        var webs = Map.of(new BlockPos(2, 2, 2), NestBlocks.FROZEN_WEB.get(), new BlockPos(6, 2, 2), NestBlocks.EMBER_WEB.get());
        webs.forEach((pos, block) -> { helper.setBlock(pos.below(), Blocks.STONE); helper.setBlock(pos, block); });
        var frozen = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 2, 2));
        var burnt = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(6, 2, 2));
        helper.succeedWhen(() -> {
            helper.assertTrue(frozen.getTicksFrozen() > 40, "The frozen web freezes, got " + frozen.getTicksFrozen());
            helper.assertTrue(burnt.isOnFire(), "The ember web burns");
        });
    }

    /** In real Nether terrain: always with enough tunnels, each of them to the dry floor of a cavern. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "nether_site_terrain")
    public static void theHallsOfTheNetherReachItsCaverns(GameTestHelper helper) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var biomes = MultiNoiseBiomeSource.createFromPreset(access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER));
        var generator = new NoiseBasedChunkGenerator(biomes, access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.NETHER));
        var terrain = RandomState.create(access.asGetterLookup(), NoiseGeneratorSettings.NETHER, 42);
        List<String> report = new ArrayList<>();
        for (String name : CaveSiteStructure.SITES) {
            var structure = hall(helper, name);
            int land = 0, built = 0, tunnels = 0;
            for (int i = 0; i < 4000 && land < 16; i++) {
                ChunkPos chunk = new ChunkPos(i * 37 % 4001 - 2000, i * 53 % 3989 - 1990);
                if (!SurfaceSiteStructure.inBiome(chunk, biomes, terrain, structure.biomes()::contains)) continue;
                land++;
                var start = structure.generate(access, generator, biomes, terrain, level.getStructureManager(), 42, chunk, 0, level, structure.biomes()::contains);
                if (!start.isValid()) continue;
                built++;
                int here = 0;
                for (var piece : start.getPieces()) if (piece instanceof LurkerNestStructure.Tunnel tunnel) {
                    here++;
                    var column = generator.getBaseColumn(tunnel.to().getX(), tunnel.to().getZ(), level, terrain);
                    helper.assertTrue(column.getBlock(tunnel.to().getY() - 1).blocksMotion() && column.getBlock(tunnel.to().getY()).isAir() && column.getBlock(tunnel.to().getY() + 3).isAir(), name + "'s tunnel ends on a cavern's floor at " + tunnel.to());
                }
                helper.assertTrue(here >= structure.minTunnels, name + " has enough ways in, got " + here);
                tunnels += here;
            }
            report.add(name + " " + built + "/" + land + " with " + tunnels + " tunnels");
            helper.assertTrue(land == 16 && built * 4 >= land, name + " finds a place often enough: " + report);
        }
        com.mojang.logging.LogUtils.getLogger().info("Nether sites: {}", report);
        helper.succeed();
    }

    private static void spawns(GameTestHelper helper, String name, BlockPos player, int minimum) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        var level = helper.getLevel();
        template(helper, name).placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.random, 2);
        var type = BuiltInRegistries.ENTITY_TYPE.get(id(HOMES.get(name).get(0)));
        // By day and under the open sky: these spawners only mind torches.
        level.setDayTime(6000);
        var visitor = helper.makeMockServerPlayerInLevel();
        visitor.moveTo(Vec3.atBottomCenterOf(origin.offset(player)));
        helper.succeedWhen(() -> {
            var mobs = level.getEntitiesOfClass(Mob.class, helper.getBounds().inflate(12), mob -> mob.getType() == type);
            helper.assertTrue(mobs.size() >= minimum, "Spawned " + mobs.size() + " of " + EntityType.getKey(type));
            level.getEntitiesOfClass(Mob.class, helper.getBounds().inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
            visitor.discard();
        });
    }
    @GameTest(template = "large", timeoutTicks = 1500, batch = "site_flighter_mill")
    public static void theMillMakesFlighters(GameTestHelper helper) { spawns(helper, "flighter_mill", new BlockPos(17, 10, 17), 1); }
    @GameTest(template = "large", timeoutTicks = 1500, batch = "site_hunter_cabin")
    public static void theCabinMakesHarkers(GameTestHelper helper) { spawns(helper, "hunter_cabin", new BlockPos(20, 7, 18), 1); }
    @GameTest(template = "large", timeoutTicks = 1500, batch = "site_carrot_farm")
    public static void theFarmMakesSnakarrots(GameTestHelper helper) { spawns(helper, "carrot_farm", new BlockPos(21, 1, 20), 1); }
    /** Two: the one that sleeps in the house from the start, and one from the spawner. */
    @GameTest(template = "large", timeoutTicks = 1500, batch = "site_candy_house")
    public static void theCandyHouseHasASleepingMmAndMakesMore(GameTestHelper helper) {
        spawns(helper, "candy_house", new BlockPos(16, 3, 20), 2);
        var sleeper = helper.getLevel().getEntitiesOfClass(net.megonha.ucdm.entity.MmEntity.class, helper.getBounds().inflate(12));
        helper.assertTrue(sleeper.size() == 1 && sleeper.get(0).sleeping() && sleeper.get(0).isPersistenceRequired(), "An MM sleeps in the house, and stays there");
    }
    @GameTest(template = "large", timeoutTicks = 1500, batch = "site_roadside_diner")
    public static void theDinerMakesPancakes(GameTestHelper helper) { spawns(helper, "roadside_diner", new BlockPos(18, 3, 17), 1); }
    @GameTest(template = "large", timeoutTicks = 1500, batch = "site_explorer_camp")
    public static void theCampMakesKazuos(GameTestHelper helper) { spawns(helper, "explorer_camp", new BlockPos(21, 4, 24), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_ice_lurker_glacier")
    public static void theGlacierMakesIceLurkers(GameTestHelper helper) { spawns(helper, "ice_lurker_glacier", new BlockPos(26, 3, 36), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_terrachio_mud_cave")
    public static void theMudCaveMakesTerrachios(GameTestHelper helper) { spawns(helper, "terrachio_mud_cave", new BlockPos(28, 6, 39), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_arkarnis_crypt")
    public static void theCryptMakesArkarnis(GameTestHelper helper) { spawns(helper, "arkarnis_crypt", new BlockPos(24, 4, 46), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_fire_lurker_nest")
    public static void theEmberNestMakesFireLurkers(GameTestHelper helper) { spawns(helper, "fire_lurker_nest", new BlockPos(24, 4, 24), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_boongalong_bridge")
    public static void theBridgeMakesBoongalongs(GameTestHelper helper) { spawns(helper, "boongalong_bridge", new BlockPos(43, 4, 23), 1); }
    /** A single one, there from the start, that never despawns. */
    @GameTest(template = "hall", timeoutTicks = 100, batch = "site_giga_lurker_pit")
    public static void aGigaLurkerGuardsTheVenomPit(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        template(helper, "giga_lurker_pit").placeInWorld(helper.getLevel(), origin, origin, new StructurePlaceSettings(), helper.getLevel().random, 2);
        helper.runAfterDelay(20, () -> {
            var guards = helper.getLevel().getEntitiesOfClass(net.megonha.ucdm.entity.GigaLurkerEntity.class, helper.getBounds().inflate(12));
            helper.assertTrue(guards.size() == 1 && guards.get(0).isPersistenceRequired() && guards.get(0).getHealth() == guards.get(0).getMaxHealth(), "One healthy Giga Lurker that stays, got " + guards);
            guards.get(0).discard();
            helper.succeed();
        });
    }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_megaloraptor_nest")
    public static void theCrystalNestMakesMegaloraptors(GameTestHelper helper) { spawns(helper, "megaloraptor_nest", new BlockPos(26, 5, 30), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_sauronyx_nest")
    public static void theNeonNestMakesSauronyx(GameTestHelper helper) { spawns(helper, "sauronyx_nest", new BlockPos(30, 6, 14), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_rusted_nest")
    public static void theDesertNestMakesRusteds(GameTestHelper helper) { spawns(helper, "rusted_nest", new BlockPos(30, 6, 14), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_terrashark_pool")
    public static void theBonePoolMakesTerrasharks(GameTestHelper helper) { spawns(helper, "terrashark_pool", new BlockPos(30, 14, 14), 1); }

    /** Those that live there from the start, healthy and for good. */
    private static void residents(GameTestHelper helper, String name, int adults, int young) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        template(helper, name).placeInWorld(helper.getLevel(), origin, origin, new StructurePlaceSettings(), helper.getLevel().random, 2);
        var type = BuiltInRegistries.ENTITY_TYPE.get(id(HOMES.get(name).get(0)));
        helper.runAfterDelay(60, () -> {
            var herd = helper.getLevel().getEntitiesOfClass(Mob.class, helper.getBounds().inflate(12), mob -> mob.getType() == type);
            helper.assertTrue(herd.size() == adults + young && herd.stream().filter(Mob::isBaby).count() == young, name + " has its residents, got " + herd);
            helper.assertTrue(herd.stream().allMatch(mob -> mob.isPersistenceRequired() && mob.getHealth() == mob.getMaxHealth() && !mob.isInWall()), "They stay, unhurt and with room to stand: " + herd);
            herd.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }
    @GameTest(template = "hall", timeoutTicks = 100, batch = "site_anker_valley")
    public static void aHerdOfAnkersLivesInTheValley(GameTestHelper helper) { residents(helper, "anker_valley", 2, 1); }
    @GameTest(template = "hall", timeoutTicks = 100, batch = "site_arvoris_nest")
    public static void aPackOfArvorisGuardsItsNest(GameTestHelper helper) { residents(helper, "arvoris_nest", 3, 1); }
    @GameTest(template = "hall", timeoutTicks = 100, batch = "site_stegas_grove")
    public static void aHerdOfStegasLivesInTheGrove(GameTestHelper helper) { residents(helper, "stegas_grove", 2, 1); }
    @GameTest(template = "hall", timeoutTicks = 100, batch = "site_shogalla_craters")
    public static void aShogallaLivesInTheCrater(GameTestHelper helper) { residents(helper, "shogalla_craters", 1, 0); }

    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_pepper_factory")
    public static void theFactoryMakesPipimentoxes(GameTestHelper helper) { spawns(helper, "pepper_factory", new BlockPos(30, 6, 24), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_jungle_winery")
    public static void theCellarMakesBerinkongs(GameTestHelper helper) { spawns(helper, "jungle_winery", new BlockPos(30, 4, 37), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_beach_resort")
    public static void theResortMakesBananosaurus(GameTestHelper helper) { spawns(helper, "beach_resort", new BlockPos(24, 7, 28), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_flooded_power_plant")
    public static void theFloodedPlantMakesBogaras(GameTestHelper helper) { spawns(helper, "flooded_power_plant", new BlockPos(30, 15, 18), 1); }
    @GameTest(template = "hall", timeoutTicks = 1500, batch = "site_stone_arena")
    public static void theArenaMakesStonestakes(GameTestHelper helper) { spawns(helper, "stone_arena", new BlockPos(31, 7, 26), 1); }
    @GameTest(template = "hall", timeoutTicks = 100, batch = "site_strawberry_greenhouse")
    public static void aFamilyOfMorangoceratopsLivesInTheGreenhouse(GameTestHelper helper) { residents(helper, "strawberry_greenhouse", 2, 1); }
    @GameTest(template = "hall", timeoutTicks = 100, batch = "site_saurian_sanctuary")
    public static void aFamilyOfUlliemurusLivesInTheSanctuary(GameTestHelper helper) { residents(helper, "saurian_sanctuary", 2, 1); }

    /** Now and then, one of the eggs of a new nest of Megaloraptors is an Ultravenator's. */
    @GameTest(template = "hall", timeoutTicks = 40, batch = "site_red_eggs")
    public static void someEggsOfTheNestAreRed(GameTestHelper helper) {
        var level = helper.getLevel(); BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 2)); int red = 0, green = 0, wanted = 0;
        for (int i = 0; i < 4000; i++) if (SurfaceSiteStructure.Site.red(level.getSeed(), origin.offset(i % 20 * 7, i / 400, i / 20 % 20 * 7))) red++;
        helper.assertTrue(red > 170 && red < 330, "One in sixteen: " + red + " of 4000");
        var site = new SurfaceSiteStructure.Site(level.getStructureManager(), id("megaloraptor_nest"), origin, net.minecraft.world.level.block.Rotation.NONE, BlockPos.ZERO, BlockPos.ZERO, 0);
        var box = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(origin, origin.offset(45, 20, 45));
        site.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random, box, new net.minecraft.world.level.ChunkPos(origin), origin);
        red = 0;
        for (BlockPos at : BlockPos.betweenClosed(origin, origin.offset(45, 20, 45))) {
            boolean isRed = level.getBlockState(at).is(MonsterEgg.EGGS.get("ultravenator").get()); if (!isRed && !level.getBlockState(at).is(MonsterEgg.EGGS.get("megaloraptor").get())) continue;
            if (isRed) red++; else green++; if (SurfaceSiteStructure.Site.red(level.getSeed(), at)) wanted++;
        }
        helper.assertTrue(red + green == 5 && red == wanted, "Five eggs, and the red ones where they should be: " + red + " + " + green + ", wanted " + wanted); helper.succeed();
    }

    /** The eggs are in the nests, whole, and nowhere else: neither in chests nor in recipes. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void theEggsAreOnlyInTheNests(GameTestHelper helper) {
        var level = helper.getLevel();
        var items = MonsterEgg.EGGS.values().stream().map(net.neoforged.neoforge.registries.DeferredBlock::asItem).toList();
        for (String name : ALL) {
            int found = 0;
            for (var entry : MonsterEgg.EGGS.entrySet()) {
                var eggs = template(helper, name).filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), entry.getValue().get());
                helper.assertTrue(eggs.isEmpty() || entry.getKey().equals(HOMES.get(name).get(0)) && eggs.stream().allMatch(egg -> egg.state().getValue(MonsterEgg.HATCH) == 0), name + " only has whole eggs of its own monster");
                found += eggs.size();
            }
            helper.assertTrue(found == EGGS.getOrDefault(name, 0), name + " has " + found + " eggs");
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
            var loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id("chests/" + name)));
            for (int i = 0; i < 100; i++) helper.assertTrue(loot.getRandomItems(params).stream().noneMatch(stack -> items.contains(stack.getItem())), "No eggs in chests");
        }
        for (var recipe : level.getRecipeManager().getRecipes()) helper.assertTrue(!items.contains(recipe.value().getResultItem(level.registryAccess()).getItem()), recipe.id() + " makes no egg");
        helper.succeed();
    }

    /** The coil shocks whoever touches it, except the Bogaras. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theCoilShocksOnlyStrangers(GameTestHelper helper) {
        for (int x : new int[]{2, 8}) for (BlockPos pos : BlockPos.betweenClosed(x - 1, 1, 1, x + 2, 1, 4)) helper.setBlock(pos, WorksBlocks.ELECTRIC_COIL.get());
        var shocked = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 2, 2));
        var fed = helper.spawnWithNoFreeWill((EntityType<? extends Mob>) BuiltInRegistries.ENTITY_TYPE.get(id("bogaras")), new BlockPos(9, 2, 2));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(shocked.getHealth() < shocked.getMaxHealth() || !shocked.isAlive(), "The coil shocks");
            helper.assertTrue(fed.getHealth() == fed.getMaxHealth(), "but not the Bogaras");
            fed.discard();
            helper.succeed();
        });
    }

    /** The liquids stay in the pools the templates give them; only the winery's fountain runs, from its pillar into its basin. */
    private static void holds(GameTestHelper helper, String name, Liquids.Liquid liquid, boolean fountain) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        var level = helper.getLevel();
        var template = template(helper, name);
        template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.random, 2);
        var block = liquid.block().get();
        var pools = template.filterBlocks(origin, new StructurePlaceSettings(), block);
        helper.assertTrue(pools.size() > 20 && pools.stream().allMatch(pool -> pool.state().getFluidState().isSource()), name + " has its liquid: " + pools.size());
        // Wake every one of them, as a neighbouring change would.
        pools.forEach(pool -> level.scheduleTick(pool.pos(), liquid.source().get(), 1));
        helper.runAfterDelay(200, () -> {
            int sources = 0, running = 0;
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-8, 0, -8), origin.offset(template.getSize()).offset(8, 0, 8))) {
                var state = level.getBlockState(pos);
                if (state.is(block)) { if (state.getFluidState().isSource()) sources++; else running++; }
            }
            helper.assertTrue(sources == pools.size() && (fountain ? running >= 12 && running <= 24 : running == 0), name + " holds its liquid: " + sources + " of " + pools.size() + ", running " + running);
            level.getEntitiesOfClass(Mob.class, helper.getBounds().inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }
    @GameTest(template = "hall", timeoutTicks = 300, batch = "liquid_giga_lurker_pit")
    public static void thePitHoldsItsVenom(GameTestHelper helper) { holds(helper, "giga_lurker_pit", Liquids.VENOM, false); }
    @GameTest(template = "hall", timeoutTicks = 300, batch = "liquid_sauronyx_nest")
    public static void theNestHoldsItsNeon(GameTestHelper helper) { holds(helper, "sauronyx_nest", Liquids.NEON, false); }
    @GameTest(template = "hall", timeoutTicks = 300, batch = "liquid_rusted_nest")
    public static void theDesertNestHoldsItsNeon(GameTestHelper helper) { holds(helper, "rusted_nest", Liquids.RUSTED_NEON, false); }
    @GameTest(template = "hall", timeoutTicks = 300, batch = "liquid_shogalla_craters")
    public static void theCraterHoldsItsGlass(GameTestHelper helper) { holds(helper, "shogalla_craters", Liquids.MOLTEN_GLASS, false); }
    @GameTest(template = "hall", timeoutTicks = 300, batch = "liquid_pepper_factory")
    public static void theFactoryHoldsItsSauce(GameTestHelper helper) { holds(helper, "pepper_factory", Liquids.PEPPER_SAUCE, false); }
    @GameTest(template = "hall", timeoutTicks = 300, batch = "liquid_jungle_winery")
    public static void theWineRunsOnlyInTheFountain(GameTestHelper helper) { holds(helper, "jungle_winery", Liquids.WINE, true); }
}
