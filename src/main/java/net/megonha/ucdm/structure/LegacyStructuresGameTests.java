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
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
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
 * The structures brought back from the UCDM Legacy dungeons (Recursos/estruturas/gerar_estruturas.py): the Chupacabra
 * den on the surface of forests and plains, and the Lurker nest underground.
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
        helper.assertTrue(blocks(den, Blocks.SPAWNER).stream().allMatch(s -> spawned(s).equals("ucdm:chupacabra")) && blocks(den, Blocks.SPAWNER).size() == 2,
                "The den has two Chupacabra spawners");
        helper.assertTrue(blocks(den, Blocks.CHEST).size() == 2 && blocks(den, Blocks.CHEST).stream().allMatch(c -> c.nbt().getString("LootTable").equals("ucdm:chests/chupacabra_den")),
                "and two chests with its loot");
        List<String> lurkers = blocks(nest, Blocks.SPAWNER).stream().map(LegacyStructuresGameTests::spawned).sorted().toList();
        helper.assertTrue(lurkers.equals(List.of("ucdm:grim_lurker", "ucdm:jumpy_lurker")), "The nest has a Grim Lurker and a Jumpy Lurker spawner, got " + lurkers);
        helper.assertTrue(blocks(nest, Blocks.CHEST).size() == 4 && blocks(nest, Blocks.CHEST).stream().allMatch(c -> c.nbt().getString("LootTable").equals("ucdm:chests/lurker_nest")),
                "and four chests with its loot");
        helper.assertTrue(blocks(den, Blocks.STRUCTURE_BLOCK).isEmpty() && blocks(nest, Blocks.STRUCTURE_BLOCK).isEmpty(), "No structure block is left in them");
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
}
