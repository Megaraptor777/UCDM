package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.structure.ChupacabraDenStructure;
import net.megonha.ucdm.structure.CaveSiteStructure;
import net.megonha.ucdm.structure.LurkerNestStructure;
import net.megonha.ucdm.structure.SurfaceSiteStructure;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operator command to find the boss caves and labs: {@code /ucdm locate mothok_cave}, {@code /ucdm locate vankyu_cave}
 * {@code /ucdm locate vortex_lab}, {@code /ucdm locate maximus_lab}, {@code /ucdm locate black_fire_cave}, {@code /ucdm locate mogger_den}
 * and {@code /ucdm locate tattletoad_village} list the nearest ones with clickable coordinates. All of them are placed like vanilla structures (one candidate per
 * region, picked from the world seed), so the candidates are recomputed and filtered with the very same rules the
 * world generation uses, without loading or generating any chunk. {@code /ucdm locate chupacabra_den} and
 * {@code /ucdm locate lurker_nest}, the buildings of {@link SurfaceSiteStructure#SITES} and, in the Nether, the halls of {@link CaveSiteStructure#SITES}, are real structures, so they are looked for in the background and the answer comes a moment later.
 */
public final class CaveLocator {
    private CaveLocator() { }
    /** How far to look, in regions around the player's (about 15 000 blocks for either cave). */
    static final int MOTHOK_RADIUS = 20, ICE_RADIUS = 24, LAB_RADIUS = 12, STRUCTURE_RADIUS = 8, SHOWN = 3;
    /** How far to look for the structures of a shared set, each one rarer than its set, in blocks. */
    private static final int BUILDING_REACH = 7000;
    /** The places of {@code /ucdm locate} that are structures. */
    public static final List<String> STRUCTURES = java.util.stream.Stream.of(List.of("chupacabra_den", "lurker_nest"), SurfaceSiteStructure.SITES, CaveSiteStructure.SITES).flatMap(List::stream).toList();

    public static void register(RegisterCommandsEvent event) {
        var structures = Commands.literal("locate");
        for (String name : STRUCTURES) structures.then(Commands.literal(name).executes(context -> locate(context.getSource(), name)));
        event.getDispatcher().register(Commands.literal("ucdm").requires(source -> source.hasPermission(2)).then(structures));
        event.getDispatcher().register(Commands.literal("ucdm").requires(source -> source.hasPermission(2))
                .then(Commands.literal("locate")
                        .then(Commands.literal("mothok_cave").executes(context -> locate(context.getSource(), "mothok_cave")))
                        .then(Commands.literal("vankyu_cave").executes(context -> locate(context.getSource(), "vankyu_cave")))
                        .then(Commands.literal("vortex_lab").executes(context -> locate(context.getSource(), "vortex_lab")))
                        .then(Commands.literal("maximus_lab").executes(context -> locate(context.getSource(), "maximus_lab")))
                        .then(Commands.literal("black_fire_cave").executes(context -> locate(context.getSource(), "black_fire_cave")))
                        .then(Commands.literal("mogger_den").executes(context -> locate(context.getSource(), "mogger_den")))
                        .then(Commands.literal("tattletoad_village").executes(context -> locate(context.getSource(), "tattletoad_village")))));
    }

    private static int locate(CommandSourceStack source, String kind) {
        ServerLevel level = source.getLevel();
        boolean nether = CaveSiteStructure.SITES.contains(kind);
        if (level.dimension() != (nether ? Level.NETHER : Level.OVERWORLD)) { source.sendFailure(Component.translatable("commands.ucdm.locate." + (nether ? "nether" : "overworld"))); return 0; }
        BlockPos from = BlockPos.containing(source.getPosition());
        if (STRUCTURES.contains(kind)) {
            source.sendSuccess(() -> Component.translatable("commands.ucdm.locate.searching"), false);
            structures(level, from, kind, SHOWN).whenCompleteAsync((found, error) -> {
                if (error != null) com.mojang.logging.LogUtils.getLogger().error("Could not look for {}", kind, error);
                report(source, kind, from, error != null ? List.of() : found);
            }, source.getServer());
            return 1;
        }
        List<BlockPos> caves = places(level, from, kind, SHOWN);
        return report(source, kind, from, caves);
    }
    private static int report(CommandSourceStack source, String kind, BlockPos from, List<BlockPos> caves) {
        if (caves.isEmpty()) { source.sendFailure(Component.translatable("commands.ucdm.locate.failed")); return 0; }
        BlockPos nearest = caves.get(0);
        source.sendSuccess(() -> Component.translatable("commands.ucdm.locate." + kind + ".success", coordinates(nearest), distance(from, nearest)), false);
        if (caves.size() > 1) {
            MutableComponent others = Component.empty();
            for (int i = 1; i < caves.size(); i++) {
                if (i > 1) others.append(", ");
                others.append(coordinates(caves.get(i))).append(Component.literal(" (" + distance(from, caves.get(i)) + ")").withStyle(ChatFormatting.GRAY));
            }
            source.sendSuccess(() -> Component.translatable("commands.ucdm.locate.more", others), false);
        }
        return distance(from, nearest);
    }

    /** The nearest place of that kind, by its {@code /ucdm locate} name, looked for away from the server's thread; null if there is none in reach. */
    public static CompletableFuture<BlockPos> find(ServerLevel level, BlockPos from, String kind) {
        if (STRUCTURES.contains(kind)) return structures(level, from, kind, 1).thenApply(found -> found.isEmpty() ? null : found.get(0));
        return CompletableFuture.supplyAsync(() -> places(level, from, kind, 1), Util.backgroundExecutor()).thenApply(found -> found.isEmpty() ? null : found.get(0));
    }
    private static List<BlockPos> places(ServerLevel level, BlockPos from, String kind, int count) {
        return switch (kind) {
            case "mothok_cave" -> mothokCaves(level, from, count);
            case "vankyu_cave" -> iceCaves(level, from, count);
            case "maximus_lab" -> maximusLabs(level, from, count);
            case "black_fire_cave" -> blackFireCaves(level, from, count);
            case "mogger_den" -> nearest(RegionSites.around(level, from, RegionSites.MOGGER_DEN), from, count);
            case "tattletoad_village" -> nearest(RegionSites.around(level, from, RegionSites.TATTLETOAD_VILLAGE), from, count);
            default -> vortexLabs(level, from, count);
        };
    }

    /** Where Mothok sleeps in each of the nearest Mothok caves, nearest first. */
    public static List<BlockPos> mothokCaves(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, MothokCaveFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, MothokCaveFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -MOTHOK_RADIUS; x <= MOTHOK_RADIUS; x++) for (int z = -MOTHOK_RADIUS; z <= MOTHOK_RADIUS; z++) {
            MothokCaveFeature.Cave cave = MothokCaveFeature.Cave.of(seed, regionX + x, regionZ + z);
            if (cave.allowed(level, seed)) found.add(new BlockPos(cave.center.getX(), cave.floorY + 1, cave.center.getZ()));
        }
        return nearest(found, from, count);
    }

    /** Where Vankyu stands guard in each of the nearest ice caves (only under cold biomes), nearest first. */
    public static List<BlockPos> iceCaves(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, IceCaveFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, IceCaveFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -ICE_RADIUS; x <= ICE_RADIUS; x++) for (int z = -ICE_RADIUS; z <= ICE_RADIUS; z++) {
            IceCaveFeature.Cave cave = IceCaveFeature.Cave.of(seed, regionX + x, regionZ + z);
            if (cave.allowed(level)) found.add(new BlockPos(cave.center.getX(), cave.floorY + 1, cave.center.getZ()));
        }
        return nearest(found, from, count);
    }

    /** The sealed rock of each of the nearest Black Fire Rock Caves, nearest first. */
    public static List<BlockPos> blackFireCaves(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, BlackFireCaveFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, BlackFireCaveFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -ICE_RADIUS; x <= ICE_RADIUS; x++) for (int z = -ICE_RADIUS; z <= ICE_RADIUS; z++) {
            BlackFireCaveFeature.Cave cave = BlackFireCaveFeature.Cave.of(seed, regionX + x, regionZ + z);
            if (cave.floorY - 3 > level.getMinBuildHeight() + 2) found.add(cave.sealedRock());
        }
        return nearest(found, from, count);
    }

    /** The supercomputer of each of the nearest Vortex Labs (about 19 000 blocks around), nearest first. */
    public static List<BlockPos> vortexLabs(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, VortexLabFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, VortexLabFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -LAB_RADIUS; x <= LAB_RADIUS; x++) for (int z = -LAB_RADIUS; z <= LAB_RADIUS; z++) {
            VortexLabFeature.Lab lab = VortexLabFeature.candidate(seed, regionX + x, regionZ + z);
            if (VortexLabFeature.allowed(lab, level)) found.add(lab.supercomputer());
        }
        return nearest(found, from, count);
    }

    /** The cryogenic cage of each of the nearest Laboratórios Maximus, nearest first. */
    public static List<BlockPos> maximusLabs(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, net.megonha.ucdm.lab.MaximusLabFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, net.megonha.ucdm.lab.MaximusLabFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -LAB_RADIUS; x <= LAB_RADIUS; x++) for (int z = -LAB_RADIUS; z <= LAB_RADIUS; z++) {
            var lab = net.megonha.ucdm.lab.MaximusLabFeature.candidate(seed, regionX + x, regionZ + z);
            if (net.megonha.ucdm.lab.MaximusLabFeature.allowed(lab, level)) found.add(lab.cage());
        }
        return nearest(found, from, count);
    }

    /**
     * The way in of the nearest Chupacabra dens or buildings, or the floor of the nearest Lurker nests, nearest first.
     * Reading that much terrain takes a while, so it is done away from the server's thread.
     */
    public static CompletableFuture<List<BlockPos>> structures(ServerLevel level, BlockPos from, String name, int count) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name);
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        StructureSet set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).stream()
                .filter(candidate -> candidate.structures().stream().anyMatch(entry -> entry.structure().value() == structure)).findFirst().orElse(null);
        if (structure == null || set == null || !(set.placement() instanceof RandomSpreadStructurePlacement placement)
                || !level.getServer().getWorldData().worldGenOptions().generateStructures()) return CompletableFuture.completedFuture(List.of());
        var source = level.getChunkSource();
        int radius = set.structures().size() == 1 ? STRUCTURE_RADIUS : BUILDING_REACH / 16 / placement.spacing();
        return CompletableFuture.supplyAsync(() -> {
            List<ChunkPos> candidates = new ArrayList<>();
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                ChunkPos chunk = placement.getPotentialStructureChunk(level.getSeed(), (from.getX() >> 4) + x * placement.spacing(), (from.getZ() >> 4) + z * placement.spacing());
                if ((structure instanceof SurfaceSiteStructure || structure instanceof CaveSiteStructure) && !SurfaceSiteStructure.inBiome(chunk, source.getGenerator().getBiomeSource(), source.randomState(), structure.biomes()::contains)) continue;
                if (placement.isStructureChunk(source.getGeneratorState(), chunk.x, chunk.z)) candidates.add(chunk);
            }
            candidates.sort(Comparator.comparingInt(chunk -> distance(from, chunk.getMiddleBlockPosition(0))));
            return candidates;
        }, Util.backgroundExecutor()).thenCompose(candidates -> search(level, structure, set, candidates, List.of(), count)).thenApply(found -> nearest(found, from, count));
    }
    /** Looks at the first few candidates at once, and goes on with the others while there are not enough. */
    private static CompletableFuture<List<BlockPos>> search(ServerLevel level, Structure structure, StructureSet set, List<ChunkPos> candidates, List<BlockPos> found, int count) {
        if (found.size() >= count || candidates.isEmpty()) return CompletableFuture.completedFuture(found);
        int now = Math.min(8, candidates.size());
        var looks = candidates.subList(0, now).stream().map(chunk -> CompletableFuture.supplyAsync(() -> start(level, structure, set, chunk), Util.backgroundExecutor())).toList();
        return CompletableFuture.allOf(looks.toArray(CompletableFuture[]::new)).thenComposeAsync(done -> {
            List<BlockPos> more = new ArrayList<>(found);
            for (var look : looks) if (look.join().isValid()) more.add(entrance(look.join()));
            return search(level, structure, set, candidates.subList(now, candidates.size()), more, count);
        }, Util.backgroundExecutor());
    }
    /** What a chunk already saved holds (an older version may have made it), or what the world generation will put there. */
    private static StructureStart start(ServerLevel level, Structure structure, StructureSet set, ChunkPos chunk) {
        String id = String.valueOf(level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure));
        var saved = level.getChunkSource().chunkMap.read(chunk).join();
        if (saved.isPresent() && saved.get().contains("structures")) {
            var starts = saved.get().getCompound("structures").getCompound("starts");
            StructureStart start = starts.contains(id)
                    ? StructureStart.loadStaticStart(StructurePieceSerializationContext.fromLevel(level), starts.getCompound(id), level.getSeed()) : null;
            return start == null ? StructureStart.INVALID_START : start;
        }
        StructureStart start = generate(level, structure, chunk);
        if (!start.isValid()) return start;
        // The structures of a set take turns, in the order the world generation draws them: one before it may take the place.
        for (Structure turn : turns(set, level.getSeed(), chunk)) {
            if (turn == structure) break;
            if (generate(level, turn, chunk).isValid()) return StructureStart.INVALID_START;
        }
        return start;
    }
    private static StructureStart generate(ServerLevel level, Structure structure, ChunkPos chunk) {
        var generator = level.getChunkSource().getGenerator();
        return structure.generate(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(), level.getStructureManager(),
                level.getSeed(), chunk, 0, level, structure.biomes()::contains);
    }
    /** The order in which a chunk tries the structures of its set, as in ChunkGenerator.createStructures. */
    static List<Structure> turns(StructureSet set, long seed, ChunkPos chunk) {
        List<StructureSet.StructureSelectionEntry> left = new ArrayList<>(set.structures());
        if (left.size() == 1) return List.of(left.get(0).structure().value());
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0));
        random.setLargeFeatureSeed(seed, chunk.x, chunk.z);
        int total = left.stream().mapToInt(StructureSet.StructureSelectionEntry::weight).sum();
        List<Structure> turns = new ArrayList<>();
        while (!left.isEmpty()) {
            int draw = random.nextInt(total), at = 0;
            while ((draw -= left.get(at).weight()) >= 0) at++;
            var entry = left.remove(at);
            total -= entry.weight();
            turns.add(entry.structure().value());
        }
        return turns;
    }
    private static BlockPos entrance(StructureStart start) {
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof ChupacabraDenStructure.Den den) return den.entrance();
            if (piece instanceof LurkerNestStructure.Chamber chamber) return chamber.floor();
            if (piece instanceof SurfaceSiteStructure.Site site) return site.entrance();
            if (piece instanceof CaveSiteStructure.Hall hall) return hall.floor();
        }
        return start.getBoundingBox().getCenter();      // the smaller ones from before 0.42.0
    }

    private static List<BlockPos> nearest(List<BlockPos> found, BlockPos from, int count) {
        return found.stream().sorted(Comparator.comparingInt(pos -> distance(from, pos))).limit(count).toList();
    }
    static int distance(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        return (int) Math.round(Math.sqrt(dx * dx + dz * dz));
    }
    private static Component coordinates(BlockPos pos) {
        return ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", pos.getX(), pos.getY(), pos.getZ())).withStyle(style -> style
                .withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp @s " + pos.getX() + " " + pos.getY() + " " + pos.getZ()))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.coordinates.tooltip"))));
    }
}
