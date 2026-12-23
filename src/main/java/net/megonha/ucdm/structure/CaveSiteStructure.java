package net.megonha.ucdm.structure;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.structure.LurkerNestStructure.Target;
import net.megonha.ucdm.structure.LurkerNestStructure.Tunnel;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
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
 * A closed hall of one template inside the rock of the Nether, set up by its worldgen/structure json, with the Lurker nest's
 * tunnels leading from its gates to the caverns that are really there. The templates come from
 * Recursos/estruturas/gerar_subterraneos.py. It settles at a height where the hall has ground to stand on and enough gates
 * have a cavern within reach; where there is none, it does not generate.
 */
public final class CaveSiteStructure extends Structure {
    /** A way in: where its tunnel starts, inside the hall by the wall, and where it leads, in degrees from the x axis towards the z axis. */
    public record Gate(BlockPos at, int angle) {
        static final Codec<Gate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Gate::at), Codec.INT.fieldOf("angle").forGetter(Gate::angle)).apply(instance, Gate::new));
    }
    public static final MapCodec<CaveSiteStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            ResourceLocation.CODEC.fieldOf("template").forGetter(site -> site.template),
            Vec3i.CODEC.fieldOf("size").forGetter(site -> site.size),
            BlockPos.CODEC.fieldOf("center").forGetter(site -> site.center),
            Gate.CODEC.listOf().fieldOf("gates").forGetter(site -> site.gates),
            Codec.intRange(1, 8).fieldOf("min_tunnels").forGetter(site -> site.minTunnels),
            Tunnel.Style.CODEC.fieldOf("tunnels").forGetter(site -> site.style),
            Codec.INT.fieldOf("min_height").forGetter(site -> site.minHeight),
            Codec.INT.fieldOf("max_height").forGetter(site -> site.maxHeight)
    ).apply(instance, CaveSiteStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, UCDM.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, UCDM.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<CaveSiteStructure>> TYPE = TYPES.register("cave_site", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("cave_site",
            () -> (StructurePieceType.StructureTemplateType) Hall::new);
    public static void register(IEventBus bus) { TYPES.register(bus); PIECES.register(bus); }

    /** The halls this mod has, in the order /ucdm locate offers them. All of them are in the Nether. */
    public static final List<String> SITES = List.of("fire_lurker_nest", "boongalong_bridge");

    private static final int[] REACH = {5, 9, 14, 20, 27}, FAN = {0, -24, 24};
    /** With one tunnel more than needed the search for a height ends. */
    private static final int SPARE = 1;

    private final ResourceLocation template;
    final Vec3i size;
    /** The middle of the hall's floor, in the template. */
    final BlockPos center;
    final List<Gate> gates;
    final int minTunnels, minHeight, maxHeight;
    private final Tunnel.Style style;

    public CaveSiteStructure(StructureSettings settings, ResourceLocation template, Vec3i size, BlockPos center, List<Gate> gates, int minTunnels, Tunnel.Style style, int minHeight, int maxHeight) {
        super(settings);
        this.template = template; this.size = size; this.center = center; this.gates = gates; this.minTunnels = minTunnels; this.style = style;
        this.minHeight = minHeight; this.maxHeight = maxHeight;
    }
    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!SurfaceSiteStructure.inBiome(context.chunkPos(), context.biomeSource(), context.randomState(), context.validBiome())) return Optional.empty();
        RandomSource random = context.random();
        BlockPos middle = context.chunkPos().getMiddleBlockPosition(0), pivot = new BlockPos(center.getX(), 0, center.getZ());
        Rotation rotation = Rotation.getRandom(random);
        var generator = context.chunkGenerator();
        List<BlockPos> starts = new ArrayList<>();
        List<List<Target>> targets = new ArrayList<>();
        for (Gate gate : gates) {
            starts.add(middle.offset(gate.at.subtract(pivot).rotate(rotation)));
            List<Target> near = new ArrayList<>();
            for (int reach : REACH) for (int fan : FAN) {
                double to = Math.toRadians(gate.angle + fan);
                BlockPos off = new BlockPos(Mth.floor(Math.cos(to) * (reach + 2) + 0.5), 0, Mth.floor(Math.sin(to) * (reach + 2) + 0.5));
                BlockPos at = middle.offset(gate.at.subtract(pivot).offset(off).rotate(rotation));
                near.add(new Target(at.getX(), at.getZ(), reach, Suppliers.memoize(() -> generator.getBaseColumn(at.getX(), at.getZ(), context.heightAccessor(), context.randomState()))));
            }
            targets.add(near);
        }
        List<NoiseColumn> under = new ArrayList<>();
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
            BlockPos at = middle.offset(new BlockPos(i * size.getX() / 3, 0, k * size.getZ() / 3).rotate(rotation));
            under.add(generator.getBaseColumn(at.getX(), at.getZ(), context.heightAccessor(), context.randomState()));
        }
        List<Integer> heights = new ArrayList<>();
        for (int y = minHeight; y <= maxHeight; y += 3) heights.add(y);
        Util.shuffle(heights, random);
        List<BlockPos[]> best = List.of();
        int bottom = 0;
        for (int y : heights) {
            // The hall sits on rock, at least under most of it, instead of hanging in a cavern.
            if (under.stream().filter(column -> column.getBlock(y).blocksMotion()).count() * 3 < under.size() * 2) continue;
            List<BlockPos[]> found = new ArrayList<>();
            for (int i = 0; i < gates.size(); i++) {
                BlockPos gate = starts.get(i).above(y), cave = LurkerNestStructure.nearestCave(targets.get(i), gate.getY());
                if (cave != null) found.add(new BlockPos[] {gate, cave});
            }
            if (found.size() > best.size()) { best = found; bottom = y; }
            if (best.size() >= minTunnels + SPARE) break;
        }
        if (best.size() < minTunnels) return Optional.empty();
        List<BlockPos[]> tunnels = best;
        BlockPos origin = middle.atY(bottom).subtract(pivot);
        return Optional.of(new GenerationStub(middle.atY(bottom + center.getY()), builder -> {
            builder.addPiece(new Hall(context.structureTemplateManager(), template, origin, rotation, center));
            for (BlockPos[] tunnel : tunnels) builder.addPiece(new Tunnel(tunnel[0], tunnel[1], style));
        }));
    }

    public static final class Hall extends TemplateStructurePiece {
        private final BlockPos center;
        Hall(StructureTemplateManager templates, ResourceLocation template, BlockPos origin, Rotation rotation, BlockPos center) {
            super(PIECE.get(), 0, templates, template, template.toString(), settings(rotation, center.atY(0)), origin);
            this.center = center;
        }
        public Hall(StructureTemplateManager templates, CompoundTag tag) {
            super(PIECE.get(), tag, templates, id -> settings(Rotation.valueOf(tag.getString("Rot")), new BlockPos(tag.getInt("InX"), 0, tag.getInt("InZ"))));
            center = new BlockPos(tag.getInt("InX"), tag.getInt("InY"), tag.getInt("InZ"));
        }
        private static StructurePlaceSettings settings(Rotation rotation, BlockPos pivot) {
            return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setRotationPivot(pivot).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        }
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putString("Rot", placeSettings.getRotation().name());
            tag.putInt("InX", center.getX()); tag.putInt("InY", center.getY()); tag.putInt("InZ", center.getZ());
        }
        /** The middle of its floor (the rotation turns around it). */
        public BlockPos floor() { return templatePosition.offset(center); }
        @Override protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) { }
    }
}
