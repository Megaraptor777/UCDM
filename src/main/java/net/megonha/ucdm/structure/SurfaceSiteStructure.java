package net.megonha.ucdm.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A building of one template standing on the ground, set up by its worldgen/structure json: which template, which of its
 * layers lies level with the grass, where its way in is and how uneven the ground under it may be. The templates come from
 * Recursos/estruturas/gerar_construcoes.py, gerar_subterraneos.py, gerar_ninhos.py and gerar_grandes.py. It measures the ground around its chunk, takes the flattest dry place where the
 * whole building fits, and fills in the gaps left under its floor.
 */
public final class SurfaceSiteStructure extends Structure {
    public static final MapCodec<SurfaceSiteStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            ResourceLocation.CODEC.fieldOf("template").forGetter(site -> site.template),
            Vec3i.CODEC.fieldOf("size").forGetter(site -> site.size),
            BlockPos.CODEC.fieldOf("entrance").forGetter(site -> site.entrance),
            Codec.intRange(0, 64).fieldOf("ground_layer").forGetter(site -> site.groundLayer),
            Codec.intRange(0, 16).fieldOf("max_step").forGetter(site -> site.maxStep),
            Codec.intRange(0, 20).optionalFieldOf("max_water", 0).forGetter(site -> site.maxWater)
    ).apply(instance, SurfaceSiteStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, UCDM.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, UCDM.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<SurfaceSiteStructure>> TYPE = TYPES.register("surface_site", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("surface_site",
            () -> (StructurePieceType.StructureTemplateType) Site::new);
    public static void register(IEventBus bus) { TYPES.register(bus); PIECES.register(bus); }

    /** The building is tried on places GRID blocks apart, up to REACH steps away, and at most TRIES of them are measured. */
    private static final int GRID = 10, REACH = 2, TRIES = 5;
    /** With the ground this even (mean difference in blocks) the search ends. */
    private static final double GOOD_ENOUGH = 0.8;
    /** How much more uneven than allowed the rough shape of the ground may look before a place is given up without measuring it. */
    private static final int ROUGH_MARGIN = 5;
    /** How deep the filling under the floor may go. */
    private static final int FOUNDATION = 18;
    /** Water deeper than this may only be under one side of a building: it stands on the shore, not in the sea. */
    private static final int DEEP = 8;

    private final ResourceLocation template;
    /** The template's size, known here so that measuring the ground does not have to load it. */
    final Vec3i size;
    /** Right in front of its way in, as x and z in the template. */
    final BlockPos entrance;
    final int groundLayer, maxStep;
    /** How deep the water it may be built over is, as in a swamp or on a beach: its floor is then level with the water. */
    private final int maxWater;

    public SurfaceSiteStructure(StructureSettings settings, ResourceLocation template, Vec3i size, BlockPos entrance, int groundLayer, int maxStep, int maxWater) {
        super(settings);
        this.template = template; this.size = size; this.entrance = entrance; this.groundLayer = groundLayer; this.maxStep = maxStep; this.maxWater = maxWater;
    }
    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos middle = context.chunkPos().getMiddleBlockPosition(0);
        // Asking for a biome costs almost nothing, the rough shape of the ground a little, and measuring a column of it more
        // than ten milliseconds, so they come in that order. High in the air the biome is the surface's: only underground does
        // the depth change it.
        if (!inBiome(context.chunkPos(), context.biomeSource(), context.randomState(), context.validBiome())) return Optional.empty();
        Rotation rotation = Rotation.getRandom(context.random());
        boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        int halfX = (turned ? size.getZ() : size.getX()) / 2, halfZ = (turned ? size.getX() : size.getZ()) / 2;
        record Place(BlockPos center, double spread) { }
        List<Place> places = new ArrayList<>();
        for (int i = -REACH; i <= REACH; i++) for (int k = -REACH; k <= REACH; k++) {
            BlockPos center = middle.offset(i * GRID, 0, k * GRID);
            double spread = roughSpread(context.randomState(), center, halfX, halfZ, maxWater);
            if (spread <= 2 * maxStep + ROUGH_MARGIN) places.add(new Place(center, spread));
        }
        places.sort(Comparator.comparingDouble(Place::spread));
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (Place place : places.subList(0, Math.min(TRIES, places.size()))) {
            int[] heights = heights(context, place.center, halfX, halfZ, maxStep, maxWater);
            if (heights == null) continue;
            int level = heights[heights.length / 2];
            if (level - heights[0] > maxStep || heights[heights.length - 1] - level > maxStep) continue;
            double cost = Arrays.stream(heights).map(height -> Math.abs(height - level)).average().orElse(0);
            if (cost < least) { least = cost; best = place.center.atY(level); }
            if (least <= GOOD_ENOUGH) break;
        }
        if (best == null) return Optional.empty();
        BlockPos pivot = pivot(size), origin = best.subtract(pivot).below(groundLayer);
        return Optional.of(new GenerationStub(best, builder -> builder.addPiece(new Site(context.structureTemplateManager(), template, origin, rotation, pivot, entrance, groundLayer))));
    }
    static BlockPos pivot(Vec3i size) { return new BlockPos(size.getX() / 2, 0, size.getZ() / 2); }

    private static final int HIGH = 256;
    /** Whether the biome on the surface, in the middle of the chunk, is one of these. */
    public static boolean inBiome(ChunkPos chunk, BiomeSource biomes, RandomState terrain, Predicate<Holder<Biome>> wanted) {
        return wanted.test(biomes.getNoiseBiome(QuartPos.fromBlock(chunk.getMiddleBlockX()), QuartPos.fromBlock(HIGH), QuartPos.fromBlock(chunk.getMiddleBlockZ()), terrain.sampler()));
    }
    /** How many blocks the ground goes up and down there, by the generator's own rough shape of it (its "depth"), without the noise on top. For what may stand in
     * shallow water it is the water that counts and not the bottom, unless that is far too deep. */
    private static double roughSpread(RandomState terrain, BlockPos center, int halfX, int halfZ, int maxWater) {
        double lowest = Double.MAX_VALUE, highest = -Double.MAX_VALUE;
        int deep = 0;
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) {
            // In the overworld the depth falls by 1 every 128 blocks up.
            double rough = 128 * terrain.router().depth().compute(new DensityFunction.SinglePointContext(center.getX() + i * halfX / 2, 64, center.getZ() + k * halfZ / 2));
            lowest = Math.min(lowest, rough); highest = Math.max(highest, rough);
            if (rough < -DEEP - ROUGH_MARGIN) deep++;
        }
        if (maxWater > 0) {   // as measured from 64, right over the sea
            if (lowest < -maxWater - ROUGH_MARGIN || deep > 25 / 3) return Double.MAX_VALUE;
            return Math.max(highest, -1) - Math.max(lowest, -1);
        }
        return highest - lowest;
    }
    /** The ground's height in the building's corners, sides and middle, sorted; null as soon as one is under deeper water than allowed or it is too uneven. */
    private static int[] heights(GenerationContext context, BlockPos center, int halfX, int halfZ, int maxStep, int maxWater) {
        int[] heights = new int[9];
        int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE, n = 0, deep = 0;
        // From the corners inwards, where the ground differs the most.
        for (int ring = 2; ring >= 0; ring--) for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
            if (Math.abs(i) + Math.abs(k) != ring) continue;
            int x = center.getX() + i * halfX, z = center.getZ() + k * halfZ, height = ground(context, x, z, Math.min(maxWater, DEEP));
            if (height == WATER && (maxWater <= DEEP || ++deep > 3 || (height = ground(context, x, z, maxWater)) == WATER)) return null;
            lowest = Math.min(lowest, height); highest = Math.max(highest, height);
            if (highest - lowest > 2 * maxStep) return null;
            heights[n++] = height;
        }
        Arrays.sort(heights);
        return heights;
    }
    private static final int WATER = Integer.MIN_VALUE;
    /** The height of the ground block, or of the water over it if it is shallow enough, or WATER. */
    private static int ground(GenerationContext context, int x, int z, int maxWater) {
        int top = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        if (top >= context.chunkGenerator().getSeaLevel()) return top;
        return top - context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()) <= maxWater ? top : WATER;
    }

    public static final int RED_EGG = 16;
    public static final class Site extends TemplateStructurePiece {
        private final BlockPos entrance;
        private final int groundLayer;

        Site(StructureTemplateManager templates, ResourceLocation template, BlockPos origin, Rotation rotation, BlockPos pivot, BlockPos entrance, int groundLayer) {
            super(PIECE.get(), 0, templates, template, template.toString(), settings(rotation, pivot), origin);
            this.entrance = entrance; this.groundLayer = groundLayer;
        }
        public Site(StructureTemplateManager templates, CompoundTag tag) {
            super(PIECE.get(), tag, templates, id -> settings(Rotation.valueOf(tag.getString("Rot")), new BlockPos(tag.getInt("PivotX"), 0, tag.getInt("PivotZ"))));
            entrance = new BlockPos(tag.getInt("InX"), 0, tag.getInt("InZ")); groundLayer = tag.getInt("Ground");
        }
        private static StructurePlaceSettings settings(Rotation rotation, BlockPos pivot) {
            return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setRotationPivot(pivot).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        }
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            BlockPos pivot = placeSettings.getRotationPivot();
            tag.putString("Rot", placeSettings.getRotation().name());
            tag.putInt("PivotX", pivot.getX()); tag.putInt("PivotZ", pivot.getZ());
            tag.putInt("InX", entrance.getX()); tag.putInt("InZ", entrance.getZ()); tag.putInt("Ground", groundLayer);
        }
        /** Where a place of the template is in the world. */
        public BlockPos world(int x, int y, int z) {
            BlockPos pivot = placeSettings.getRotationPivot();
            return templatePosition.offset(pivot).offset(new BlockPos(x, y, z).subtract(pivot).rotate(placeSettings.getRotation()));
        }
        public int groundLayer() { return groundLayer; }
        /** The ground in front of its way in. */
        public BlockPos entrance() { return world(entrance.getX(), groundLayer + 1, entrance.getZ()); }

        @Override public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pos) {
            super.postProcess(level, structures, generator, random, box, chunk, pos);
            redEggs(level, box);
            // Where the ground was lower than the floor, the gap below is filled: earth under earth, sweets under sweets, ice under snow, sandstone under sand, stone under the rest.
            Vec3i size = template.getSize();
            var at = new BlockPos.MutableBlockPos();
            for (int x = 0; x < size.getX(); x++) for (int z = 0; z < size.getZ(); z++) {
                at.set(world(x, groundLayer, z));
                if (!box.isInside(at)) continue;
                BlockState floor = level.getBlockState(at);
                if (!floor.blocksMotion()) continue;
                BlockState filling = (floor.is(BlockTags.DIRT) || floor.is(Blocks.DIRT_PATH) || floor.is(Blocks.FARMLAND) ? Blocks.DIRT : floor.is(CandyBlocks.ICING) || floor.is(CandyBlocks.GINGERBREAD) ? floor.getBlock() : floor.is(BlockTags.ICE) || floor.is(Blocks.SNOW_BLOCK) ? Blocks.PACKED_ICE : floor.is(BlockTags.SAND) || floor.is(BlockTags.TERRACOTTA) || floor.is(Blocks.SMOOTH_SANDSTONE) ? Blocks.SANDSTONE : Blocks.COBBLESTONE).defaultBlockState();
                for (int down = 0; down < FOUNDATION; down++) {
                    at.move(0, -1, 0);
                    if (!box.isInside(at) || level.getBlockState(at).blocksMotion()) break;
                    level.setBlock(at, filling, 2);
                }
            }
        }
        static boolean red(long seed, BlockPos pos) { return RandomSource.create(net.minecraft.util.Mth.getSeed(pos) ^ seed).nextInt(RED_EGG) == 0; }
        /** One egg in some sixteen of a nest of Megaloraptors is an Ultravenator's; the same one, whatever order the chunks come in. */
        private void redEggs(WorldGenLevel level, BoundingBox box) {
            var green = MonsterEgg.EGGS.get("megaloraptor").get();
            for (var egg : template.filterBlocks(templatePosition, placeSettings, green))
                if (box.isInside(egg.pos()) && level.getBlockState(egg.pos()).is(green) && red(level.getSeed(), egg.pos()))
                    level.setBlock(egg.pos(), MonsterEgg.EGGS.get("ultravenator").get().defaultBlockState(), 2);
        }
        @Override protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) { }
    }

    /** The buildings this mod has, in the order /ucdm locate offers them. */
    public static final List<String> SITES = List.of("flighter_mill", "hunter_cabin", "carrot_farm", "candy_house", "roadside_diner", "explorer_camp",
            "ice_lurker_glacier", "giga_lurker_pit", "terrachio_mud_cave", "arkarnis_crypt",
            "megaloraptor_nest", "sauronyx_nest", "rusted_nest", "arvoris_nest", "anker_valley", "stegas_grove", "shogalla_craters", "terrashark_pool",
            "pepper_factory", "strawberry_greenhouse", "jungle_winery", "beach_resort", "flooded_power_plant", "stone_arena", "saurian_sanctuary");
}
