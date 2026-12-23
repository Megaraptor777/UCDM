package net.megonha.ucdm.structure;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.megonha.ucdm.UCDM;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Lurker nest: its chamber is a template (Recursos/estruturas/gerar_estruturas.py), and its ways in are tunnels dug
 * to the caves that are really there. Before anything is placed, the terrain noise is read around six points of the
 * chamber's wall, and the nest settles at the depth where most of them have a cave within reach; with fewer than two,
 * it does not generate at all.
 */
public final class LurkerNestStructure extends Structure {
    public static final MapCodec<LurkerNestStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(settingsCodec(instance),
            Codec.INT.fieldOf("min_height").forGetter(nest -> nest.minHeight),
            Codec.INT.fieldOf("max_height").forGetter(nest -> nest.maxHeight)).apply(instance, LurkerNestStructure::new));

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, UCDM.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, UCDM.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<LurkerNestStructure>> TYPE = TYPES.register("lurker_nest", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CHAMBER = PIECES.register("lurker_nest_chamber",
            () -> (StructurePieceType.StructureTemplateType) Chamber::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> TUNNEL = PIECES.register("lurker_nest_tunnel",
            () -> (StructurePieceType.ContextlessType) Tunnel::new);
    public static void register(IEventBus bus) { TYPES.register(bus); PIECES.register(bus); }

    static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "lurker_nest");
    /** The template's centre and inner radii (the same numbers as in gerar_estruturas.py), and its height. */
    private static final BlockPos CENTER = new BlockPos(23, 0, 29);
    private static final double RADIUS_X = 20, RADIUS_Z = 26;
    private static final int HEIGHT = 19;
    /** Where a tunnel may leave the chamber, in degrees around it: away from the chests along the wall. */
    private static final int[] GATES = {4, 57, 100, 168, 246, 312};
    private static final int[] REACH = {9, 14, 20, 27}, FAN = {0, -24, 24};
    public static final int MIN_TUNNELS = 2;
    /** With this many the search for a depth ends. */
    private static final int GOOD_TUNNELS = 4;

    private final int minHeight, maxHeight;

    public LurkerNestStructure(StructureSettings settings, int minHeight, int maxHeight) {
        super(settings);
        this.minHeight = minHeight; this.maxHeight = maxHeight;
    }
    @Override public StructureType<?> type() { return TYPE.get(); }

    /** A column of terrain a tunnel could lead to, and how far it is from its gate. The terrain is only read when needed. */
    record Target(int x, int z, int reach, Supplier<NoiseColumn> column) { }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        RandomSource random = context.random();
        BlockPos middle = context.chunkPos().getMiddleBlockPosition(0);
        Rotation rotation = Rotation.getRandom(random);
        // Reading the terrain is slow, so places without the nest's biomes at any depth (oceans above all) are left out first.
        boolean habitat = false;
        for (int y = minHeight; y <= maxHeight && !habitat; y += 8) habitat = ChupacabraDenStructure.inBiome(context, middle.atY(y));
        if (!habitat) return Optional.empty();
        ChunkGenerator generator = context.chunkGenerator();
        // The chamber stays well under the surface.
        int surface = Integer.MAX_VALUE;
        for (int[] at : new int[][] {{0, 0}, {-24, -24}, {24, -24}, {-24, 24}, {24, 24}})
            surface = Math.min(surface, generator.getFirstOccupiedHeight(middle.getX() + at[0], middle.getZ() + at[1], Heightmap.Types.OCEAN_FLOOR_WG,
                    context.heightAccessor(), context.randomState()));
        int highest = Math.min(maxHeight, surface - HEIGHT - 6);
        if (highest < minHeight) return Optional.empty();

        BlockPos[] gates = new BlockPos[GATES.length];
        List<List<Target>> targets = new ArrayList<>();
        for (int i = 0; i < GATES.length; i++) {
            double angle = Math.toRadians(GATES[i]), gx = Math.cos(angle) * (RADIUS_X - 2), gz = Math.sin(angle) * (RADIUS_Z - 2);
            gates[i] = middle.offset(new BlockPos(Mth.floor(gx + 0.5), 1, Mth.floor(gz + 0.5)).rotate(rotation));
            // Straight out of the wall (the ellipse's normal), and a little to each side.
            double out = Math.atan2(gz / (RADIUS_Z * RADIUS_Z), gx / (RADIUS_X * RADIUS_X));
            List<Target> near = new ArrayList<>();
            for (int reach : REACH) for (int fan : FAN) {
                double to = out + Math.toRadians(fan);
                BlockPos at = middle.offset(new BlockPos(Mth.floor(gx + Math.cos(to) * (reach + 2) + 0.5), 0, Mth.floor(gz + Math.sin(to) * (reach + 2) + 0.5)).rotate(rotation));
                near.add(new Target(at.getX(), at.getZ(), reach, Suppliers.memoize(() -> generator.getBaseColumn(at.getX(), at.getZ(), context.heightAccessor(), context.randomState()))));
            }
            targets.add(near);
        }
        List<Integer> heights = new ArrayList<>();
        for (int y = minHeight; y <= highest; y += 3) heights.add(y);
        Util.shuffle(heights, random);
        List<BlockPos[]> best = List.of();
        int bottom = 0;
        for (int y : heights) {
            List<BlockPos[]> found = new ArrayList<>();
            for (int i = 0; i < gates.length; i++) {
                BlockPos gate = gates[i].atY(y + 1), cave = nearestCave(targets.get(i), gate.getY());
                if (cave != null) found.add(new BlockPos[] {gate, cave});
            }
            if (found.size() > best.size()) { best = found; bottom = y; }
            if (best.size() >= GOOD_TUNNELS) break;
        }
        if (best.size() < MIN_TUNNELS) return Optional.empty();

        List<BlockPos[]> tunnels = best;
        BlockPos origin = middle.atY(bottom).subtract(CENTER);
        return Optional.of(new GenerationStub(middle.atY(bottom + 1), builder -> {
            builder.addPiece(new Chamber(context.structureTemplateManager(), origin, rotation));
            for (BlockPos[] tunnel : tunnels) builder.addPiece(new Tunnel(tunnel[0], tunnel[1], Tunnel.Style.NEST));
        }));
    }

    /** The first dry cave floor with room to stand that a walkable slope reaches from the gate, closest columns first. */
    static BlockPos nearestCave(List<Target> targets, int gateY) {
        for (Target target : targets) {
            NoiseColumn column = target.column.get();
            int climb = Math.min(12, target.reach / 2);
            for (int step = 0; step <= climb * 2; step++) {
                int y = gateY + (step % 2 == 0 ? step / 2 : -(step + 1) / 2);
                if (!column.getBlock(y - 1).blocksMotion()) continue;
                boolean room = true;
                for (int up = 0; up < 4 && room; up++) room = column.getBlock(y + up).isAir();
                if (room) return new BlockPos(target.x, y, target.z);
            }
        }
        return null;
    }

    /** The nest itself: the template, with its spawners and chests. */
    public static final class Chamber extends TemplateStructurePiece {
        Chamber(StructureTemplateManager templates, BlockPos origin, Rotation rotation) {
            super(CHAMBER.get(), 0, templates, TEMPLATE, TEMPLATE.toString(), settings(rotation), origin);
        }
        public Chamber(StructureTemplateManager templates, CompoundTag tag) {
            super(CHAMBER.get(), tag, templates, id -> settings(Rotation.valueOf(tag.getString("Rot"))));
        }
        /** The middle of its floor (the rotation turns around it). */
        public BlockPos floor() { return templatePosition.offset(CENTER).above(); }
        private static StructurePlaceSettings settings(Rotation rotation) {
            return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setRotationPivot(CENTER).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        }
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putString("Rot", placeSettings.getRotation().name());
        }
        @Override protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) { }
    }

    /**
     * A winding tunnel from a gate of the chamber to the floor of a cave, wide and tall enough for a Grim Lurker. The
     * nest's stone and webs thin out along it, so its far end looks like any other cave.
     */
    public static final class Tunnel extends StructurePiece {
        /** What a tunnel is lined with, near the place it leads to. */
        enum Style implements StringRepresentable {
            NEST("nest"), EMBER("ember"), BASALT("basalt");
            static final Codec<Style> CODEC = StringRepresentable.fromEnum(Style::values);
            private final String name;
            Style(String name) { this.name = name; }
            @Override public String getSerializedName() { return name; }
            private BlockState stone(double pick) {
                return (switch (this) {
                    case NEST -> pick < 0.4 ? Blocks.MOSSY_COBBLESTONE : pick < 0.6 ? Blocks.COBBLESTONE : pick < 0.8 ? Blocks.COARSE_DIRT : Blocks.STONE;
                    case EMBER -> pick < 0.6 ? Blocks.BLACKSTONE : pick < 0.85 ? Blocks.SMOOTH_BASALT : Blocks.MAGMA_BLOCK;
                    case BASALT -> pick < 0.7 ? Blocks.BASALT : Blocks.POLISHED_BASALT;
                }).defaultBlockState();
            }
            /** What hangs in its corners, if anything does. */
            private BlockState web() { return this == NEST ? Blocks.COBWEB.defaultBlockState() : this == EMBER ? NestBlocks.EMBER_WEB.get().defaultBlockState() : null; }
        }
        private final BlockPos from, to;
        private final Style style;

        Tunnel(BlockPos from, BlockPos to, Style style) {
            super(TUNNEL.get(), 0, BoundingBox.fromCorners(from, to).inflatedBy(9));
            this.from = from; this.to = to; this.style = style;
        }
        public Tunnel(CompoundTag tag) {
            super(TUNNEL.get(), tag);
            from = NbtUtils.readBlockPos(tag, "From").orElse(BlockPos.ZERO);
            to = NbtUtils.readBlockPos(tag, "To").orElse(BlockPos.ZERO);
            style = tag.contains("Style") ? Style.valueOf(tag.getString("Style")) : Style.NEST;      // before 0.44.0 only nests had tunnels
        }
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.put("From", NbtUtils.writeBlockPos(from)); tag.put("To", NbtUtils.writeBlockPos(to)); tag.putString("Style", style.name());
        }
        public BlockPos from() { return from; }
        public BlockPos to() { return to; }

        /** Every block of air of the tunnel, with how far along it is (0 at the nest, 1 at the cave). */
        Map<BlockPos, Double> hollow() {
            double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ(), length = Math.max(1, Math.sqrt(dx * dx + dz * dz));
            double sideX = -dz / length, sideZ = dx / length, bend = Math.min(3, length * 0.12) * (Mth.getSeed(from) % 2 == 0 ? 1 : -1);
            Map<BlockPos, Double> air = new LinkedHashMap<>();
            for (double walked = 0; walked <= length + 1.5; walked += 0.5) {
                double t = Math.min(1, walked / length), side = Math.sin(t * Math.PI * 2) * bend;
                double x = from.getX() + 0.5 + dx * walked / length + sideX * side, z = from.getZ() + 0.5 + dz * walked / length + sideZ * side;
                int floor = Mth.floor(Mth.lerp(t, from.getY(), to.getY()) + 0.5);
                double radius = 2.7 + 0.5 * Math.sin(walked * 0.7 + from.getX());
                for (int bx = Mth.floor(x - radius); bx <= Mth.floor(x + radius); bx++) for (int bz = Mth.floor(z - radius); bz <= Mth.floor(z + radius); bz++) {
                    double away = (Mth.square(bx + 0.5 - x) + Mth.square(bz + 0.5 - z)) / (radius * radius);
                    for (int up = 0; up <= 5; up++)
                        if (away + Mth.square(Math.max(0, up - 2) / 3.2) <= 1) air.putIfAbsent(new BlockPos(bx, floor + up, bz), t);
                }
            }
            return air;
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
            Map<BlockPos, Double> air = hollow();
            Map<BlockPos, Double> lining = new HashMap<>();
            for (var hole : air.entrySet()) for (Direction side : Direction.values()) {
                BlockPos wall = hole.getKey().relative(side);
                if (!air.containsKey(wall)) lining.merge(wall, hole.getValue(), Math::min);
            }
            double length = Math.sqrt(from.distSqr(to));
            for (var wall : lining.entrySet()) {
                BlockPos pos = wall.getKey();
                double along = wall.getValue();
                if (!box.isInside(pos) || along * length < 4) continue;      // the chamber's own wall and floor stay as they are
                BlockState state = level.getBlockState(pos);
                boolean floor = air.containsKey(pos.above()), leaks = !state.getFluidState().isEmpty();
                if (leaks || floor && !state.blocksMotion() || state.blocksMotion() && !state.is(Blocks.BEDROCK) && !state.hasBlockEntity() && chance(pos, 1) < 0.6 * (1 - along))
                    level.setBlock(pos, style.stone(chance(pos, 3)), Block.UPDATE_CLIENTS);
            }
            for (var hole : air.entrySet()) {
                BlockPos pos = hole.getKey();
                if (!box.isInside(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.BEDROCK) || state.hasBlockEntity() || state.is(Blocks.CHAIN)) continue;
                boolean edge = false;
                for (Direction side : Direction.values()) edge |= !air.containsKey(pos.relative(side));
                boolean web = style.web() != null && edge && chance(pos, 2) < 0.14 * (1 - hole.getValue());
                level.setBlock(pos, web ? style.web() : Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        /** The same number from 0 to 1 for a block every time, whichever chunk asks. */
        private static double chance(BlockPos pos, int salt) { return RandomSource.create(Mth.getSeed(pos) * 31 + salt).nextDouble(); }
    }
}
