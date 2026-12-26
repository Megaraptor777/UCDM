package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * A Mogger den: a great Mogger's head of ice and snow on the frozen surface, smiling. The mouth is the way in, the ears stand on
 * the roof and a snowflake marks each cheek; inside, over a floor of ice, a soul lantern hangs above three nests of snow, where
 * the two or three Moggers it is built with sleep by day.
 */
public class MoggerDenFeature extends Feature<NoneFeatureConfiguration> {
    /** From its centre to its walls. */
    public static final int RADIUS = 5;
    private static final int TOP = 9;
    /** The walls, row by row from the top, one letter for each block, seen from outside: Snow, Packed ice, Blue ice, blacK, _ open. */
    private static final String[] FACE = {
            "SSSSSSSSSSS",
            "SSPSSPSSPSS",
            "SPPPSPPPPPS",
            "PSSPPPPPSSP",
            "PSKPPPPPKSP",
            "PSKPPBPPKSP",
            "PPPPPPPPPPP",
            "SPKPPPPPKPS",
            "PSPK___KPSB",
            "SBPB___BPBS"}, CHEEK = {
            "SSSSSSSSSSS",
            "SSPSSSPSSPS",
            "SPPPSPPPPPP",
            "PPPSPSPSPPP",
            "PPPPSSSPPPP",
            "PBPSSBSSPBP",
            "PPPPSSSPPPP",
            "PPPSPSPSPPP",
            "SPPPPPPPPBS",
            "SSBPPPBPPSS"}, NAPE = {
            "SSSSSSSSSSS",
            "SSPSSPSSPSS",
            "PSPPSPPPSPP",
            "PPPPPPPPPPP",
            "PPPBPPPPPPP",
            "PPPPPPPBPPP",
            "PPPPBPPPPPP",
            "PBPPPPPPPBP",
            "SPPPPPBPPPS",
            "SSBPPPPPBSS"};
    private static final int[] NESTS = {-3, 0, 3};
    public MoggerDenFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        // One den per region, at the candidate chunk's middle (RegionSites), so /ucdm locate finds it.
        ChunkPos chunk = new ChunkPos(context.origin());
        if (!RegionSites.here(RegionSites.MOGGER_DEN, level, context.chunkGenerator(), chunk)) return false;
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        BlockPos origin = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z);
        // it looks out over the flattest side
        Direction door = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        int best = Integer.MAX_VALUE;
        for (Direction side : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
            BlockPos front = origin.relative(side, RADIUS + 3);
            int rise = Math.abs(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, front.getX(), front.getZ()) - origin.getY());
            if (rise < best) { best = rise; door = side; }
        }
        List<BlockPos> beds = build(level, origin, door);
        int moggers = 2 + random.nextInt(2);
        for (int i = 0; i < moggers; i++) {
            MoggerEntity mogger = MonsterUpdate7.MOGGER.get().create(level.getLevel());
            if (mogger == null) continue;
            BlockPos bed = beds.get(i);
            mogger.moveTo(bed.getX() + 0.5, bed.getY() + 0.1, bed.getZ() + 0.5, door.toYRot(), 0);
            mogger.finalizeSpawn(level, level.getCurrentDifficultyAt(origin), MobSpawnType.STRUCTURE, null);
            mogger.setPersistenceRequired();
            mogger.settle(origin, bed);
            level.addFreshEntity(mogger);
        }
        return true;
    }

    /** Whether that block is part of the den built there. */
    public static boolean holds(BlockPos den, BlockPos pos) {
        return Math.abs(pos.getX() - den.getX()) <= RADIUS && Math.abs(pos.getZ() - den.getZ()) <= RADIUS && pos.getY() >= den.getY() - 1 && pos.getY() <= den.getY() + TOP + 5;
    }

    /** Builds it with its floor just under {@code origin} and its mouth facing {@code door}; returns its beds. */
    public static List<BlockPos> build(WorldGenLevel level, BlockPos origin, Direction door) {
        Direction right = door.getCounterClockWise();   // to the right of whoever looks at the face
        RandomSource random = RandomSource.create(origin.asLong());
        BlockState snow = Blocks.SNOW_BLOCK.defaultBlockState(), packed = Blocks.PACKED_ICE.defaultBlockState(), blue = Blocks.BLUE_ICE.defaultBlockState();
        for (int r = -RADIUS; r <= RADIUS; r++) for (int f = -RADIUS; f <= RADIUS; f++) {
            BlockPos column = origin.relative(right, r).relative(door, f);
            int ar = Math.abs(r), af = Math.abs(f), edge = Math.max(ar, af);
            for (int y = -2; y >= -9; y--) {   // it stands on snow where the ground falls away
                BlockPos pos = column.above(y);
                if (level.getBlockState(pos).isSolidRender(level, pos)) break;
                set(level, pos, snow);
            }
            boolean flake = edge <= 2 && (ar == af || ar == 0 || af == 0);
            set(level, column.below(), flake ? r == 0 && f == 0 ? blue : snow : edge == 3 || random.nextInt(9) == 0 ? blue : packed);
            for (int y = 0; y <= TOP; y++) {
                BlockState block = Blocks.AIR.defaultBlockState();
                if (f == RADIUS) block = wall(FACE, y, r);
                else if (f == -RADIUS) block = wall(NAPE, y, -r);
                else if (ar == RADIUS) block = wall(CHEEK, y, r > 0 ? f : -f);
                else if (y == TOP) block = edge == RADIUS - 1 ? snow : random.nextInt(4) == 0 ? snow : packed;
                set(level, column.above(y), block);
            }
            set(level, column.above(TOP + 1), layers(edge == RADIUS ? 1 : edge == RADIUS - 1 ? 2 : 2 + random.nextInt(2)));
        }
        // the ears, leaning out and back
        for (int side = -1; side <= 1; side += 2) {
            int[][] ear = {{2, 10, 1}, {3, 10, 1}, {2, 10, 0}, {3, 10, 0}, {2, 11, 0}, {3, 11, 0}, {3, 11, -1}, {3, 12, 0}, {3, 12, -1}, {4, 12, -1}, {3, 13, -1}, {4, 13, -1}, {4, 13, -2}, {4, 14, -2}};
            for (int i = 0; i < ear.length; i++) set(level, origin.relative(right, side * ear[i][0]).above(ear[i][1]).relative(door, ear[i][2]), i < 7 ? packed : snow);
        }
        // icicles and the lantern
        for (int[] at : new int[][]{{-3, 3, 2}, {3, 2, 1}, {2, -2, 1}, {-2, -3, 1}, {4, -4, 3}, {-4, 4, 1}, {4, 4, 2}, {-4, -1, 2}})
            for (int i = 1; i <= at[2]; i++) set(level, origin.relative(right, at[0]).relative(door, at[1]).above(TOP - i), i == at[2] ? Blocks.ICE.defaultBlockState() : packed);
        set(level, origin.above(TOP - 1), Blocks.CHAIN.defaultBlockState()); set(level, origin.above(TOP - 2), Blocks.CHAIN.defaultBlockState());
        set(level, origin.above(TOP - 3), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // the nests along the back: a soft middle with snow heaped round it
        List<BlockPos> beds = new ArrayList<>();
        for (int r = -4; r <= 4; r++) for (int f = -4; f <= -2; f++) set(level, origin.relative(right, r).relative(door, f), layers(f == -4 ? 4 : f == -2 ? 1 : 3));
        for (int r : NESTS) {
            BlockPos bed = origin.relative(right, r).relative(door, -3);
            set(level, bed.below(), Blocks.WHITE_WOOL.defaultBlockState()); set(level, bed, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
            beds.add(bed.immutable());
        }
        // a heap of snow for snowballs and a block of ice at the ready, on either side of the way in
        for (int[] at : new int[][]{{4, 4, 8}, {3, 4, 5}, {4, 3, 6}, {4, 2, 2}}) set(level, origin.relative(right, at[0]).relative(door, at[1]), at[2] == 8 ? snow : layers(at[2]));
        set(level, origin.relative(right, 4).relative(door, 4).above(), layers(3));
        set(level, origin.relative(right, -4).relative(door, 4), Blocks.ICE.defaultBlockState()); set(level, origin.relative(right, -4).relative(door, 3), packed); set(level, origin.relative(right, -4).relative(door, 4).above(), blue);
        // the way out, and the snow blown against the walls
        for (int f = RADIUS + 1; f <= RADIUS + 3; f++) for (int r = -2; r <= 2; r++) {
            BlockPos pos = origin.relative(right, r).relative(door, f);
            for (int y = 0; y <= 3; y++) if (!level.getBlockState(pos.above(y)).is(BlockTags.LOGS)) set(level, pos.above(y), Blocks.AIR.defaultBlockState());
            if (f <= RADIUS + 2 && !level.getBlockState(pos.below()).isSolidRender(level, pos.below())) set(level, pos.below(), snow);
        }
        for (int r = -RADIUS - 2; r <= RADIUS + 2; r++) for (int f = -RADIUS - 2; f <= RADIUS + 1; f++) {
            int out = Math.max(Math.abs(r), Math.abs(f)) - RADIUS;
            if (out <= 0 || f > RADIUS - 1 && Math.abs(r) <= 3) continue;
            BlockPos pos = origin.relative(right, r).relative(door, f);
            pos = new BlockPos(pos.getX(), level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, pos.getX(), pos.getZ()), pos.getZ());
            if (Math.abs(pos.getY() - origin.getY()) > 5) continue;
            if (level.getBlockState(pos.below()).is(Blocks.SNOW)) pos = pos.below();
            boolean back = f < -RADIUS + 2;
            if (out == 1 && back && random.nextInt(3) > 0) { set(level, pos, snow); pos = pos.above(); }
            BlockState drift = layers(out == 1 ? 3 + random.nextInt(4) : 1 + random.nextInt(3));
            if (level.getBlockState(pos).canBeReplaced() && drift.canSurvive(level, pos)) set(level, pos, drift);
        }
        return beds;
    }
    private static BlockState wall(String[] rows, int y, int across) {
        return switch (rows[TOP - y].charAt(across + RADIUS)) {
            case 'S' -> Blocks.SNOW_BLOCK.defaultBlockState();
            case 'B' -> Blocks.BLUE_ICE.defaultBlockState();
            case 'K' -> Blocks.BLACK_CONCRETE.defaultBlockState();
            case '_' -> Blocks.AIR.defaultBlockState();
            default -> Blocks.PACKED_ICE.defaultBlockState();
        };
    }
    private static BlockState layers(int n) { return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, n); }
    private static void set(WorldGenLevel level, BlockPos pos, BlockState state) { level.setBlock(pos, state, 2); }
}
