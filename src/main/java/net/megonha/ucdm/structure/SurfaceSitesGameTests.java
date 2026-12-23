package net.megonha.ucdm.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.UCDM;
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
            Map.entry("fire_lurker_nest", List.of("fire_lurker", "minecraft:blaze_powder")), Map.entry("boongalong_bridge", List.of("boongalong", "ucdm:boongalong_scale")));
    /** The one whose monster is placed with it, instead of coming from spawners. */
    private static final String WITHOUT_SPAWNERS = "giga_lurker_pit";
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
            helper.assertTrue(spawners.isEmpty() == name.equals(WITHOUT_SPAWNERS) && spawners.stream().allMatch(s -> s.nbt().getCompound("SpawnData").getCompound("entity").getString("id").equals(mob)), name + " has spawners of " + mob);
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
            for (int i = 0; i < 20000 && land < 8; i++) {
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
            helper.assertTrue(land == 8 && built >= 2, name + " finds a place often enough: " + report);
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

    /** What the webs and the venom do, and to whom they do not. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theNestBlocksHurtOnlyStrangers(GameTestHelper helper) {
        var webs = Map.of(new BlockPos(2, 2, 2), NestBlocks.FROZEN_WEB.get(), new BlockPos(6, 2, 2), NestBlocks.EMBER_WEB.get(), new BlockPos(10, 2, 2), NestBlocks.VENOM.get());
        webs.forEach((pos, block) -> { helper.setBlock(pos.below(), Blocks.STONE); helper.setBlock(pos, block); });
        var frozen = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 2, 2));
        var burnt = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(6, 2, 2));
        var poisoned = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(10, 2, 2));
        var immune = helper.spawnWithNoFreeWill(EntityType.CAVE_SPIDER, new BlockPos(10, 2, 2));
        helper.succeedWhen(() -> {
            helper.assertTrue(frozen.getTicksFrozen() > 40, "The frozen web freezes, got " + frozen.getTicksFrozen());
            helper.assertTrue(burnt.isOnFire(), "The ember web burns");
            helper.assertTrue(poisoned.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "The venom poisons");
            helper.assertTrue(!immune.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "but not those who are immune to it");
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
}
