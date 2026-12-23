package net.megonha.ucdm.structure;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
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
 * The Chupacabra den, half buried (its template comes from Recursos/estruturas/gerar_estruturas.py). It looks at the
 * ground of a few places near its chunk, facing each way, and takes the one where its mouth opens level with the ground
 * and the hillside covers the most of its walls. On cliffs and at the water's edge it does not generate.
 */
public final class ChupacabraDenStructure extends Structure {
    public static final MapCodec<ChupacabraDenStructure> CODEC = simpleCodec(ChupacabraDenStructure::new);
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, UCDM.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, UCDM.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<ChupacabraDenStructure>> TYPE = TYPES.register("chupacabra_den", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("chupacabra_den",
            () -> (StructurePieceType.StructureTemplateType) Den::new);
    public static void register(IEventBus bus) { TYPES.register(bus); PIECES.register(bus); }

    static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "chupacabra_den");
    /** The template's middle, its mouth, and the layer that lies level with the grass (NIVEL in gerar_estruturas.py). */
    static final BlockPos CENTER = new BlockPos(21, 0, 29), MOUTH = new BlockPos(21, 0, 9);
    static final int GROUND_LAYER = 10;
    /** Where the ground is measured, as x and z in the template: in front of the mouth, and around the tunnel and the dome. */
    static final int[][] FRONT = {{21, 3}, {18, 9}, {24, 9}};
    static final int[][] AROUND = {{14, 17}, {28, 17}, {21, 57}, {8, 51}, {34, 51}, {2, 38}, {40, 38}, {8, 25}, {34, 25}};
    private static final int[][] PLACES = {{0, 0}, {20, 0}, {-20, 0}, {0, 20}, {0, -20}};
    static final int MAX_STEP = 3, MAX_BARE = 4;
    /** Below this cost the den already looks buried, and the search ends. */
    private static final double GOOD_ENOUGH = 8;

    public ChupacabraDenStructure(StructureSettings settings) { super(settings); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos middle = context.chunkPos().getMiddleBlockPosition(0), best = null;
        // Measuring the ground is slow, so other biomes (oceans above all) are left out first.
        int surface = context.chunkGenerator().getFirstOccupiedHeight(middle.getX(), middle.getZ(), Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        if (!inBiome(context, middle.atY(surface))) return Optional.empty();
        Rotation facing = Rotation.NONE;
        double least = Double.MAX_VALUE;
        search: for (int[] place : PLACES) for (Rotation rotation : Rotation.getShuffled(context.random())) {
            BlockPos origin = middle.offset(place[0], 0, place[1]).subtract(CENTER);
            int ground = ground(context, origin, rotation, MOUTH.getX(), MOUTH.getZ());
            double cost = ground == DRY_LAND_ONLY ? Double.MAX_VALUE : cost(context, origin, rotation, ground);
            if (cost < least) { least = cost; best = origin.atY(ground - GROUND_LAYER); facing = rotation; }
            if (least <= GOOD_ENOUGH) break search;
        }
        if (best == null) return Optional.empty();
        BlockPos origin = best;
        Rotation rotation = facing;
        return Optional.of(new GenerationStub(world(origin, rotation, MOUTH.getX(), MOUTH.getZ()).above(GROUND_LAYER),
                builder -> builder.addPiece(new Den(context.structureTemplateManager(), origin, rotation))));
    }
    static boolean inBiome(GenerationContext context, BlockPos pos) {
        return context.validBiome().test(context.biomeSource().getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()), context.randomState().sampler()));
    }
    /** How badly the den fits there: steps at its mouth and bare walls; MAX_VALUE where it does not fit at all. */
    private static double cost(GenerationContext context, BlockPos origin, Rotation rotation, int level) {
        double cost = 0;
        for (int[] at : FRONT) {
            int step = Math.abs(ground(context, origin, rotation, at[0], at[1]) - level);
            if (step > MAX_STEP) return Double.MAX_VALUE;
            cost += step * 2;
        }
        for (int[] at : AROUND) {
            int ground = ground(context, origin, rotation, at[0], at[1]), bare = level - ground;
            if (ground == DRY_LAND_ONLY || bare > MAX_BARE) return Double.MAX_VALUE;
            cost += bare > 0 ? bare * 2 : -bare * 0.25;
        }
        return cost;
    }
    private static final int DRY_LAND_ONLY = -100000;
    /** The height of the ground block, or DRY_LAND_ONLY under water. */
    private static int ground(GenerationContext context, BlockPos origin, Rotation rotation, int x, int z) {
        BlockPos at = world(origin, rotation, x, z);
        int top = context.chunkGenerator().getFirstOccupiedHeight(at.getX(), at.getZ(), Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        if (top >= context.chunkGenerator().getSeaLevel()) return top;
        int solid = context.chunkGenerator().getFirstOccupiedHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
        return top == solid ? top : DRY_LAND_ONLY;
    }
    static BlockPos world(BlockPos origin, Rotation rotation, int x, int z) {
        return origin.offset(CENTER).offset(new BlockPos(x, 0, z).subtract(CENTER).rotate(rotation));
    }

    public static final class Den extends TemplateStructurePiece {
        Den(StructureTemplateManager templates, BlockPos origin, Rotation rotation) {
            super(PIECE.get(), 0, templates, TEMPLATE, TEMPLATE.toString(), settings(rotation), origin);
        }
        public Den(StructureTemplateManager templates, CompoundTag tag) {
            super(PIECE.get(), tag, templates, id -> settings(Rotation.valueOf(tag.getString("Rot"))));
        }
        /** The grass right in front of its mouth. */
        public BlockPos entrance() { return world(templatePosition, placeSettings.getRotation(), MOUTH.getX(), MOUTH.getZ()).above(GROUND_LAYER + 1); }
        private static StructurePlaceSettings settings(Rotation rotation) {
            return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setRotationPivot(CENTER).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        }
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putString("Rot", placeSettings.getRotation().name());
        }
        @Override protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) { }
    }
}
