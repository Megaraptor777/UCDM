package net.megonha.ucdm.structure;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MonsterUpdate3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The structures brought back, larger, from the UCDM Legacy dungeons (Recursos/estruturas/gerar_estruturas.py): the
 * half-buried Chupacabra den of forests and plains, and the Lurker nest with its tunnels to the caves around it.
 */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class LegacyStructuresGameTests {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(UCDM.MODID, path); }

    private static StructureTemplate template(GameTestHelper helper, String name) {
        var template = helper.getLevel().getStructureManager().get(id(name));
        helper.assertTrue(template.isPresent(), "The template " + name + " loads");
        return template.get();
    }
    private static List<StructureTemplate.StructureBlockInfo> blocks(StructureTemplate template, net.minecraft.world.level.block.Block block) {
        return template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), block);
    }
    private static String spawned(StructureTemplate.StructureBlockInfo spawner) {
        return spawner.nbt().getCompound("SpawnData").getCompound("entity").getString("id");
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theTemplatesHoldTheirMonstersAndChests(GameTestHelper helper) {
        StructureTemplate den = template(helper, "chupacabra_den"), nest = template(helper, "lurker_nest");
        helper.assertTrue(blocks(den, Blocks.SPAWNER).size() == 4 && blocks(den, Blocks.SPAWNER).stream().allMatch(s -> spawned(s).equals("ucdm:chupacabra")),
                "The den has four Chupacabra spawners");
        helper.assertTrue(blocks(den, Blocks.CHEST).size() == 4 && blocks(den, Blocks.CHEST).stream().allMatch(c -> c.nbt().getString("LootTable").equals("ucdm:chests/chupacabra_den")),
                "and four chests with its loot");
        List<String> lurkers = blocks(nest, Blocks.SPAWNER).stream().map(LegacyStructuresGameTests::spawned).sorted().toList();
        helper.assertTrue(lurkers.equals(List.of("ucdm:grim_lurker", "ucdm:grim_lurker", "ucdm:jumpy_lurker", "ucdm:jumpy_lurker")),
                "The nest has two Grim Lurker and two Jumpy Lurker spawners, got " + lurkers);
        helper.assertTrue(blocks(nest, Blocks.CHEST).size() == 6 && blocks(nest, Blocks.CHEST).stream().allMatch(c -> c.nbt().getString("LootTable").equals("ucdm:chests/lurker_nest")),
                "and six chests with its loot");
        var eggs = blocks(nest, MonsterEgg.EGGS.get("grim_lurker").get());
        helper.assertTrue(eggs.size() == 4 && eggs.stream().allMatch(egg -> egg.state().getValue(MonsterEgg.HATCH) == 0), "and four whole Grim Lurker eggs");
        var purple = blocks(nest, MonsterEgg.EGGS.get("jumpy_lurker").get());
        helper.assertTrue(purple.size() == 3 && purple.stream().allMatch(egg -> egg.state().getValue(MonsterEgg.HATCH) == 0), "and three whole Jumpy Lurker eggs");
        // The Legacy den was 20x9x25 and the Legacy burrow 28x10x35.
        helper.assertTrue(den.getSize().getX() * den.getSize().getZ() >= 4 * 20 * 25, "The den covers at least 4 times the ground of the old one");
        helper.assertTrue(nest.getSize().getX() * nest.getSize().getZ() >= 2.5 * 28 * 35, "and the nest at least 2.5 times");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theStructuresGenerateWhereTheyBelong(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        Structure den = registry.get(id("chupacabra_den")), nest = registry.get(id("lurker_nest"));
        helper.assertTrue(den != null && nest != null, "Both structures are registered");
        helper.assertTrue(den.step() == GenerationStep.Decoration.SURFACE_STRUCTURES && nest.step() == GenerationStep.Decoration.UNDERGROUND_STRUCTURES,
                "The den is on the surface and the nest underground");
        helper.assertTrue(den.biomes().contains(biomes.getHolderOrThrow(Biomes.FOREST)) && den.biomes().contains(biomes.getHolderOrThrow(Biomes.PLAINS))
                && !den.biomes().contains(biomes.getHolderOrThrow(Biomes.DESERT)), "The den is in forests and plains");
        helper.assertTrue(nest.biomes().contains(biomes.getHolderOrThrow(Biomes.PLAINS)) && nest.biomes().contains(biomes.getHolderOrThrow(Biomes.DRIPSTONE_CAVES))
                && !nest.biomes().contains(biomes.getHolderOrThrow(Biomes.DEEP_DARK)), "The nest is under plains and in the caves");
        var sets = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        helper.assertTrue(sets.containsKey(id("chupacabra_den")) && sets.containsKey(id("lurker_nest")), "and both have a structure set to be placed by");
        helper.succeed();
    }

    private static int count(GameTestHelper helper, String table, Item item) {
        var loot = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id(table)));
        var params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        int found = 0;
        for (int i = 0; i < 20; i++) for (ItemStack stack : loot.getRandomItems(params)) if (stack.is(item)) found += stack.getCount();
        return found;
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theirChestsHoldTheirMonstersDrops(GameTestHelper helper) {
        helper.assertTrue(count(helper, "chests/chupacabra_den", UCDM.CHUPACABRA_FANG.get()) >= 40, "Every den chest has Chupacabra fangs");
        helper.assertTrue(count(helper, "chests/lurker_nest", MonsterUpdate3.LURKER_HIDE.get()) >= 20, "Every nest chest has lurker hide");
        helper.succeed();
    }

    /** Nests in real overworld terrain: always with tunnels, and every tunnel ends on the dry floor of a cave. Reading terrain holds the server for seconds, so these have their own batch. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "structure_terrain")
    public static void nestTunnelsLeadToRealCaves(GameTestHelper helper) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var settings = access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var biomes = MultiNoiseBiomeSource.createFromPreset(access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        var generator = new NoiseBasedChunkGenerator(biomes, settings);
        var terrain = RandomState.create(access.asGetterLookup(), NoiseGeneratorSettings.OVERWORLD, 42);
        Structure nest = access.registryOrThrow(Registries.STRUCTURE).get(id("lurker_nest"));
        int nests = 0, tunnels = 0, tried = 24;
        for (int i = 0; i < tried; i++) {
            var start = nest.generate(access, generator, biomes, terrain, level.getStructureManager(), 42, new ChunkPos(i * 37, i * -23), 0, level, biome -> true);
            if (!start.isValid()) continue;
            nests++;
            int here = 0;
            for (var piece : start.getPieces()) if (piece instanceof LurkerNestStructure.Tunnel tunnel) {
                here++;
                var column = generator.getBaseColumn(tunnel.to().getX(), tunnel.to().getZ(), level, terrain);
                helper.assertTrue(column.getBlock(tunnel.to().getY() - 1).blocksMotion() && column.getBlock(tunnel.to().getY()).isAir() && column.getBlock(tunnel.to().getY() + 3).isAir(),
                        "The tunnel ends on a cave's floor at " + tunnel.to());
                var air = tunnel.hollow();
                for (int dx = -1; dx <= 1; dx++) for (int up = 0; up < 4; up++)
                    helper.assertTrue(air.containsKey(tunnel.from().offset(dx, up, 0)) && air.containsKey(tunnel.to().offset(dx, up, 0)), "and a Grim Lurker fits in both its ends");
            }
            helper.assertTrue(here >= LurkerNestStructure.MIN_TUNNELS, "A nest has at least two ways in, got " + here);
            tunnels += here;
        }
        com.mojang.logging.LogUtils.getLogger().info("Lurker nests: {} of {} places, {} tunnels", nests, tried, tunnels);
        helper.assertTrue(nests >= tried / 3, "Nests find caves often enough, got " + nests + " of " + tried);
        helper.succeed();
    }

    /** Dens in real overworld terrain: the mouth level with the ground in front, and the walls never far out of it. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "structure_terrain")
    public static void densAreHalfBuried(GameTestHelper helper) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var settings = access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var biomes = MultiNoiseBiomeSource.createFromPreset(access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        var generator = new NoiseBasedChunkGenerator(biomes, settings);
        var terrain = RandomState.create(access.asGetterLookup(), NoiseGeneratorSettings.OVERWORLD, 42);
        Structure structure = access.registryOrThrow(Registries.STRUCTURE).get(id("chupacabra_den"));
        int land = 0, dens = 0;
        for (int i = 0; i < 60; i++) {
            ChunkPos chunk = new ChunkPos(i * 37, i * -23);
            int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ(), y = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, terrain);
            if (!structure.biomes().contains(biomes.getNoiseBiome(x >> 2, y >> 2, z >> 2, terrain.sampler()))) continue;
            land++;
            var start = structure.generate(access, generator, biomes, terrain, level.getStructureManager(), 42, chunk, 0, level, biome -> true);
            if (!start.isValid()) continue;
            dens++;
            var den = (ChupacabraDenStructure.Den) start.getPieces().get(0);
            int grass = den.templatePosition().getY() + ChupacabraDenStructure.GROUND_LAYER;
            for (int[] at : ChupacabraDenStructure.FRONT) helper.assertTrue(Math.abs(ground(generator, terrain, level, den, at) - grass) <= ChupacabraDenStructure.MAX_STEP, "The den's mouth is level with the ground");
            for (int[] at : ChupacabraDenStructure.AROUND) helper.assertTrue(grass - ground(generator, terrain, level, den, at) <= ChupacabraDenStructure.MAX_BARE, "and its walls stay in the ground");
        }
        com.mojang.logging.LogUtils.getLogger().info("Chupacabra dens: {} of {} places in their biomes", dens, land);
        helper.assertTrue(land > 0 && dens * 2 >= land, "Dens find a place often enough, got " + dens + " of " + land);
        helper.succeed();
    }
    private static int ground(NoiseBasedChunkGenerator generator, RandomState terrain, net.minecraft.server.level.ServerLevel level, ChupacabraDenStructure.Den den, int[] at) {
        var pos = ChupacabraDenStructure.world(den.templatePosition(), den.getRotation(), at[0], at[1]);
        return generator.getFirstOccupiedHeight(pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, terrain);
    }

    private static net.minecraft.server.level.ServerPlayer build(GameTestHelper helper, String name, BlockPos player) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        template(helper, name).placeInWorld(helper.getLevel(), origin, origin, new StructurePlaceSettings(), helper.getLevel().random, 2);
        var visitor = helper.makeMockServerPlayerInLevel();
        visitor.moveTo(Vec3.atBottomCenterOf(origin.offset(player)));
        return visitor;
    }
    private static <T extends net.minecraft.world.entity.Entity> List<T> inside(GameTestHelper helper, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, helper.getBounds().inflate(4), mob -> !(mob instanceof net.minecraft.world.entity.player.Player));
    }

    /** The nest's own spawners, running next to a player, really make Grim and Jumpy Lurkers. */
    @GameTest(template = "large", timeoutTicks = 400, batch = "lurker_nest_spawners")
    public static void theNestSpawnersMakeLurkers(GameTestHelper helper) {
        var visitor = build(helper, "lurker_nest", new BlockPos(24, 7, 29));
        helper.succeedWhen(() -> {
            helper.assertTrue(!inside(helper, net.megonha.ucdm.entity.GrimLurkerEntity.class).isEmpty(), "A Grim Lurker spawned");
            helper.assertTrue(!inside(helper, net.megonha.ucdm.entity.JumpyLurkerEntity.class).isEmpty(), "and a Jumpy Lurker too");
            // Any monster of the mod works in a spawner, in the dark, away from its habitat.
            BlockPos dark = helper.absolutePos(new BlockPos(24, 3, 30));
            var refused = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.stream()
                    .filter(type -> net.minecraft.world.entity.EntityType.getKey(type).getNamespace().equals(UCDM.MODID) && type.getCategory() == net.minecraft.world.entity.MobCategory.MONSTER)
                    .filter(type -> !net.minecraft.world.entity.SpawnPlacements.checkSpawnRules(type, helper.getLevel(), net.minecraft.world.entity.MobSpawnType.SPAWNER, dark, helper.getLevel().random))
                    .map(type -> net.minecraft.world.entity.EntityType.getKey(type).getPath()).toList();
            helper.assertTrue(refused.isEmpty(), "Monsters refused by a spawner: " + refused);
            inside(helper, net.minecraft.world.entity.Mob.class).forEach(net.minecraft.world.entity.Entity::discard);
            visitor.discard();
        });
    }

    @GameTest(template = "large", timeoutTicks = 400, batch = "chupacabra_den_spawners")
    public static void theDenSpawnersMakeChupacabras(GameTestHelper helper) {
        var visitor = build(helper, "chupacabra_den", new BlockPos(21, 5, 38));
        helper.succeedWhen(() -> {
            helper.assertTrue(inside(helper, net.megonha.ucdm.entity.ChupacabraEntity.class).size() >= 2, "Chupacabras spawned");
            inside(helper, net.minecraft.world.entity.Mob.class).forEach(net.minecraft.world.entity.Entity::discard);
            visitor.discard();
        });
    }

    /** /ucdm locate knows both structures; the test world is made without structures, so it finds none and does not fail. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theLocateCommandKnowsBoth(GameTestHelper helper) {
        var locate = helper.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("ucdm").getChild("locate");
        for (String name : new String[] {"chupacabra_den", "lurker_nest"}) {
            helper.assertTrue(locate.getChild(name) != null, "/ucdm locate " + name + " exists");
            net.megonha.ucdm.entity.CaveLocator.structures(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), name, 1).join();
        }
        helper.succeed();
    }
}
