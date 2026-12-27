package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * A Tattletoad village: three or four mangrove huts on stilts over the swamp, with thatched roofs, around a square with a
 * brazier whose smoke is seen from afar and the merchant's stall, all floors three blocks over the water. A boardwalk joins
 * each hut to the square, and a flight of steps goes down from it to the water, for whoever has to come back up.
 * <p>Each hut is 11 by 11 with walls five blocks high and a doorway three by three (the toads stand 2.4 blocks tall). The
 * first three belong to the trades: the fisher's, with a kitchen and a pier with a boat; the merchant's, with a shop full of
 * shelves and a map table; and the warriors', with an armoury below and a lookout on top. The fourth is a home, with beds.
 * One to three Tattletoads live in each, one of them at least with the trade of the house.
 */
public class TattletoadHutFeature extends Feature<NoneFeatureConfiguration> {
    /** Half the width of a hut's walls (11 by 11), the height of its walls, how high the floors stand over the water. */
    public static final int HALF = 5, WALL = 5, RAISE = 3;
    /** How far each hut's centre is from the square's, half the width of the square (11 by 11), and how far the pier's end is from the fisher's. */
    public static final int SPACING = 16, PLAZA = 5, PIER = 12;
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "chests/tattletoad_village"));
    /** A hut: the middle of its floor, whose it is (an outfit), which way its door looks, and where its owner works, if anywhere. */
    public record Hut(BlockPos floor, int kind, Direction door, @Nullable BlockPos post) { }
    private static final int[] KINDS = {TattletoadEntity.FISHER, TattletoadEntity.MERCHANT, TattletoadEntity.WARRIOR, TattletoadEntity.PLAIN};
    public TattletoadHutFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        // One village per region, at the candidate chunk's middle (RegionSites), so /ucdm locate finds it.
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(context.origin());
        if (!RegionSites.here(RegionSites.TATTLETOAD_VILLAGE, level, context.chunkGenerator(), chunk)) return false;
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        BlockPos center = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z).above(RAISE - 1);
        List<Hut> huts = village(level, center, random, true);
        for (Hut hut : huts) settle(level, center, hut, random);
        return !huts.isEmpty();
    }
    /** Its one to three dwellers: the first has the trade of the house, and the warriors have company. */
    public static void settle(WorldGenLevel level, BlockPos center, Hut hut, RandomSource random) {
        int toads = Math.max(hut.kind() == TattletoadEntity.WARRIOR ? 2 : 1, 1 + random.nextInt(3));
        for (int i = 0; i < toads; i++) {
            TattletoadEntity toad = MonsterUpdate11.TATTLETOAD.get().create(level.getLevel());
            if (toad == null) continue;
            toad.moveTo(hut.floor().getX() + 0.5 + random.nextInt(3) - 1, hut.floor().getY() + 1, hut.floor().getZ() + 0.5 + random.nextInt(3) - 1, random.nextFloat() * 360, 0);
            toad.finalizeSpawn(level, level.getCurrentDifficultyAt(hut.floor()), MobSpawnType.STRUCTURE, null);
            if (i == 0 || hut.kind() == TattletoadEntity.WARRIOR && i == 1) toad.dress(hut.kind(), random, level.getCurrentDifficultyAt(hut.floor()));
            toad.setPersistenceRequired();
            toad.settle(center, i == 0 ? hut.post() : null);
            level.addFreshEntity(toad);
        }
    }

    /** Whether a floor at {@code floorY} can stand over (x, z): ground or shallow water below it, not a hill or deep lake. */
    private static boolean site(WorldGenLevel level, int x, int z, int floorY) {
        int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        if (ground > floorY - 1 || floorY - ground > 9) return false;
        BlockState base = level.getBlockState(new BlockPos(x, ground - 1, z));
        return base.is(BlockTags.DIRT) || base.is(Blocks.MUD) || base.is(Blocks.CLAY) || base.is(BlockTags.SAND) || base.is(Blocks.GRAVEL);
    }

    /**
     * The village around a square at {@code center}, and a hut with a boardwalk on three or four of its sides (where the
     * ground allows, if {@code checkSites}).
     */
    public static List<Hut> village(WorldGenLevel level, BlockPos center, RandomSource random, boolean checkSites) {
        List<Direction> sides = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        net.minecraft.Util.shuffle(sides, random);
        int wanted = 3 + random.nextInt(2);
        // the stall takes one corner of the square and the steps leave from the one across
        Direction out = Direction.Plane.HORIZONTAL.getRandomDirection(random), along = random.nextBoolean() ? out.getClockWise() : out.getCounterClockWise();
        List<Hut> huts = new ArrayList<>();
        List<Direction> built = new ArrayList<>();
        for (Direction side : sides) {
            if (huts.size() == wanted) break;
            BlockPos floor = center.relative(side, SPACING);
            if (checkSites && !site(level, floor.getX(), floor.getZ(), floor.getY())) continue;
            int kind = KINDS[huts.size()];
            // The boardwalk, three wide, from the edge of the square to the doorway, with a lantern on either hand halfway.
            for (int d = PLAZA + 1; d < SPACING - HALF; d++) for (int w = -1; w <= 1; w++)
                deck(level, center.relative(side, d).relative(side.getClockWise(), w), w != 0 && d == PLAZA + 3);
            for (int w : new int[] {-2, 2}) lamp(level, center.relative(side, PLAZA + 3).relative(side.getClockWise(), w), true);
            BlockPos post = build(level, floor, side.getOpposite(), kind, random);
            huts.add(new Hut(floor, kind, side.getOpposite(), kind == TattletoadEntity.MERCHANT ? center.relative(out, 3).relative(along, 4).above() : post));
            built.add(side);
        }
        if (huts.isEmpty()) return huts;
        // The square, its corners cut but for the stall's, on stilts.
        for (int x = -PLAZA; x <= PLAZA; x++) for (int z = -PLAZA; z <= PLAZA; z++) {
            boolean corner = Math.abs(x) == PLAZA && Math.abs(z) == PLAZA, stall = x == (out.getStepX() + along.getStepX()) * PLAZA && z == (out.getStepZ() + along.getStepZ()) * PLAZA;
            if (corner && !stall) continue;
            deck(level, center.offset(x, 0, z), stall || Math.max(Math.abs(x), Math.abs(z)) == PLAZA && Math.min(Math.abs(x), Math.abs(z)) == PLAZA - 1 || x == 0 && z == 0);
            if (Math.max(Math.abs(x), Math.abs(z)) <= 1) level.setBlock(center.offset(x, 0, z), Blocks.MUD_BRICKS.defaultBlockState(), 2);
        }
        for (Direction side : Direction.Plane.HORIZONTAL) for (int w : new int[] {-2, 2}) lamp(level, center.relative(side, PLAZA).relative(side.getClockWise(), w), false);
        // Where no boardwalk leaves, a rail.
        for (Direction side : Direction.Plane.HORIZONTAL) if (!built.contains(side)) for (int w = -1; w <= 1; w++) level.setBlock(center.relative(side, PLAZA).relative(side.getClockWise(), w).above(), fence(side.getClockWise()), 2);
        // The brazier, whose smoke rises high over the trees, and benches round it.
        level.setBlock(center.above(), Blocks.MUD_BRICK_WALL.defaultBlockState(), 2);
        level.setBlock(center.above(2), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true), 2);
        for (Direction side : new Direction[] {out.getOpposite(), along.getOpposite()}) for (int w = -1; w <= 1; w++)
            if (w != 0) level.setBlock(center.relative(side, 3).relative(side.getClockWise(), w * 2).above(), stairs(Blocks.MANGROVE_STAIRS, side, Half.BOTTOM), 2);
        stall(level, center, out, along);
        steps(level, center, out.getOpposite(), along.getOpposite());
        lilies(level, center, random);
        return huts;
    }

    // --- the square ---
    /** The merchant's stall, four by four under a striped awning: a counter towards the brazier, the way in from the side. */
    private static void stall(WorldGenLevel level, BlockPos center, Direction out, Direction along) {
        for (int a : new int[] {2, 5}) for (int b : new int[] {2, 5}) for (int y = 1; y <= 3; y++) level.setBlock(at(center, out, along, a, y, b), y == 3 ? Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState() : Blocks.MANGROVE_FENCE.defaultBlockState(), 2);
        // the counter runs along its near side
        for (int b = 3; b <= 4; b++) level.setBlock(at(center, out, along, 2, 1, b), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, out.getOpposite()), 2);
        level.setBlock(at(center, out, along, 5, 1, 3), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), 2);
        level.setBlock(at(center, out, along, 5, 1, 4), Blocks.COMPOSTER.defaultBlockState(), 2);
        level.setBlock(at(center, out, along, 5, 2, 3), Blocks.OCHRE_FROGLIGHT.defaultBlockState(), 2);
        for (int a = 3; a <= 4; a++) level.setBlock(at(center, out, along, a, 1, 5), fence(out), 2);
        // the awning, in stripes, a block out over the counter
        for (int a = 1; a <= 5; a++) for (int b = 2; b <= 5; b++) level.setBlock(at(center, out, along, a, 4, b), (b % 2 == 0 ? Blocks.LIME_WOOL : Blocks.WHITE_WOOL).defaultBlockState(), 2);
        level.setBlock(at(center, out, along, 3, 3, 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
    }
    /** Two wide, down to the water or the ground. */
    private static void steps(WorldGenLevel level, BlockPos center, Direction out, Direction along) {
        for (int i = 0; i <= RAISE + 3; i++) for (int b = 3; b <= 4; b++) {
            BlockPos pos = at(center, out, along, PLAZA + 1 + i, -i, b);
            if (i > RAISE && !open(level, pos)) continue;
            if (i > RAISE && PLAZA + 1 + i >= SPACING - HALF - 1) continue;
            for (int y = 1; y <= 4; y++) if (clearable(level, pos.above(y)) && level.getFluidState(pos.above(y)).isEmpty()) level.setBlock(pos.above(y), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos, stairs(Blocks.MANGROVE_STAIRS, out.getOpposite(), Half.BOTTOM).setValue(StairBlock.WATERLOGGED, level.getFluidState(pos).is(Fluids.WATER)), 2);
            if (i % 2 == 1) stilt(level, pos.below());
        }
    }
    /** Lily pads on the water around. */
    private static void lilies(WorldGenLevel level, BlockPos center, RandomSource random) {
        for (int i = 0; i < 90; i++) {
            BlockPos pos = center.offset(random.nextInt(43) - 21, -RAISE + 1, random.nextInt(43) - 21);
            if (level.getBlockState(pos).isAir() && level.getFluidState(pos.below()).is(Fluids.WATER) && level.getBlockState(pos.below()).is(Blocks.WATER)) level.setBlock(pos, Blocks.LILY_PAD.defaultBlockState(), 2);
        }
    }

    // --- pieces ---
    private static BlockPos at(BlockPos from, Direction out, Direction along, int a, int y, int b) { return from.relative(out, a).relative(along, b).above(y); }
    /** A fence joined to its neighbours along that axis: world generation does not join them itself. */
    private static BlockState fence(Direction along) { return join(Blocks.MANGROVE_FENCE.defaultBlockState(), along); }
    private static BlockState join(BlockState state, Direction along) { return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(along), true).setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(along.getOpposite()), true); }
    private static BlockState stairs(Block stairs, Direction rises, Half half) { return stairs.defaultBlockState().setValue(StairBlock.FACING, rises).setValue(StairBlock.HALF, half); }
    private static BlockState beam(Direction along) { return Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along.getAxis()); }
    /** A lantern on a post, on a stilt of its own if it stands beside the boardwalk. */
    private static void lamp(WorldGenLevel level, BlockPos pos, boolean own) {
        if (own) { level.setBlock(pos, Blocks.MANGROVE_LOG.defaultBlockState(), 2); stilt(level, pos.below()); }
        level.setBlock(pos.above(), Blocks.MANGROVE_FENCE.defaultBlockState(), 2);
        level.setBlock(pos.above(2), Blocks.LANTERN.defaultBlockState(), 2);
    }
    private static boolean open(WorldGenLevel level, BlockPos pos) { return level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty(); }
    private static boolean clearable(WorldGenLevel level, BlockPos pos) { return open(level, pos) || level.getBlockState(pos).is(BlockTags.LEAVES) || level.getBlockState(pos).is(BlockTags.LOGS); }
    /** One block of boardwalk: planks, room above it to walk, and a stilt under it if asked (down to the ground). */
    private static void deck(WorldGenLevel level, BlockPos pos, boolean stilt) {
        level.setBlock(pos, Blocks.MANGROVE_PLANKS.defaultBlockState(), 2);
        for (int y = 1; y <= 4; y++) if (clearable(level, pos.above(y))) level.setBlock(pos.above(y), Blocks.AIR.defaultBlockState(), 2);
        if (stilt) stilt(level, pos.below());
    }
    private static void stilt(WorldGenLevel level, BlockPos pos) {
        for (int i = 0; i < 16 && open(level, pos); i++, pos = pos.below()) level.setBlock(pos, Blocks.MANGROVE_LOG.defaultBlockState(), 2);
    }
    private static void loot(WorldGenLevel level, BlockPos pos, Direction facing, RandomSource random) {
        level.setBlock(pos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing), 2);
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, LOOT);
    }
    /** A thatched roof in the shape of a pyramid with wooden ridges, from its eaves up to a cap; vines hang from the eaves here and there if asked. */
    private static void roof(WorldGenLevel level, BlockPos eaves, int half, boolean vines, RandomSource random) {
        for (int k = 0; k < half; k++) {
            int h = half - k; BlockPos ring = eaves.above(k); boolean rim = k == 0;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Direction in = side.getOpposite(), right = in.getClockWise();
                for (int w = -h + 1; w < h; w++) level.setBlock(ring.relative(side, h).relative(right, w), stairs(rim ? Blocks.MANGROVE_STAIRS : random.nextInt(4) == 0 ? Blocks.BAMBOO_STAIRS : Blocks.BAMBOO_MOSAIC_STAIRS, in, Half.BOTTOM), 2);
                // each side brings the corner on its right as it looks in, where the next one is on its left hand
                level.setBlock(ring.relative(side, h).relative(right, h), stairs(Blocks.MANGROVE_STAIRS, in, Half.BOTTOM).setValue(StairBlock.SHAPE, StairsShape.OUTER_LEFT), 2);
                if (rim && vines) for (int w = -h; w <= h; w++) if (random.nextInt(5) == 0) {
                    BlockPos vine = ring.relative(side, h - 1).relative(right, w).below();
                    if (Math.abs(w) >= 3 && Math.abs(w) < h) for (int i = 0, long_ = 1 + random.nextInt(3); i < long_; i++) {
                        BlockPos hang = ring.relative(side, h).relative(right, w).below(1 + i);
                        if (!level.getBlockState(hang).isAir() || level.getBlockState(vine).isAir()) break;
                        level.setBlock(hang, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(in), true), 2);
                    }
                }
            }
        }
        level.setBlock(eaves.above(half), Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState(), 2);
        level.setBlock(eaves.above(half + 1), Blocks.MANGROVE_FENCE.defaultBlockState(), 2);
        level.setBlock(eaves.above(half + 2), Blocks.LANTERN.defaultBlockState(), 2);
    }

    /**
     * One hut of a kind (an outfit), its floor centred on {@code floor}, its doorway facing {@code door}; the stilts reach
     * down to solid ground. Returns where its owner works, for those that work at home.
     */
    @Nullable public static BlockPos build(WorldGenLevel level, BlockPos floor, Direction door, int kind, RandomSource random) {
        BlockState planks = Blocks.MANGROVE_PLANKS.defaultBlockState(), log = Blocks.MANGROVE_LOG.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        Direction right = door.getClockWise();
        boolean tower = kind == TattletoadEntity.WARRIOR;
        // The stilts: at the corners and the middle of each side, down to the first solid block (through water and mud).
        for (int x : new int[] {-HALF, 0, HALF}) for (int z : new int[] {-HALF, 0, HALF}) stilt(level, floor.offset(x, -1, z));
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) {
            int far = Math.max(Math.abs(x), Math.abs(z)), near = Math.min(Math.abs(x), Math.abs(z));
            boolean wall = far == HALF, post = wall && (near == HALF || near == 2);
            level.setBlock(floor.offset(x, 0, z), far == HALF - 1 ? Blocks.STRIPPED_MANGROVE_WOOD.defaultBlockState() : planks, 2);
            for (int y = 1; y <= WALL; y++) level.setBlock(floor.offset(x, y, z),
                    !wall ? air : y == WALL && near != HALF ? beam(Math.abs(x) == HALF ? Direction.NORTH : Direction.EAST) : post ? log : y == 1 ? Blocks.MUD_BRICKS.defaultBlockState() : planks, 2);
            if (far < HALF) for (int y = WALL + 1; y <= WALL + HALF - far + (tower ? 6 : 0); y++) if (!level.getBlockState(floor.offset(x, y, z)).isAir()) level.setBlock(floor.offset(x, y, z), air, 2);
        }
        // The doorway, three by three under two braces, and a window of three panes between the posts of each other side.
        for (int w = -1; w <= 1; w++) for (int y = 1; y <= 3; y++) level.setBlock(at(floor, door, right, HALF, y, w), air, 2);
        for (int w = -1; w <= 1; w++) level.setBlock(at(floor, door, right, HALF + 1, 0, w), planks, 2);
        for (int w = -1; w <= 1; w++) for (int y = 1; y <= 3; y++) if (clearable(level, at(floor, door, right, HALF + 1, y, w))) level.setBlock(at(floor, door, right, HALF + 1, y, w), air, 2);
        for (Direction side : new Direction[] {right, right.getOpposite(), door.getOpposite()}) window(level, floor, side, side.getClockWise());
        for (int w : new int[] {-3, 3}) level.setBlock(at(floor, door, right, HALF, 3, w == 3 ? 4 : -4), Blocks.GREEN_STAINED_GLASS_PANE.defaultBlockState().setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(right), true).setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(right.getOpposite()), true), 2);
        for (int w : new int[] {-2, 2}) level.setBlock(at(floor, door, right, HALF - 1, 3, w), Blocks.WALL_TORCH.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, door.getOpposite()), 2);
        BlockPos post = null;
        if (tower) lookout(level, floor, door, right, random);
        else {
            roof(level, floor.above(WALL + 1), HALF + 1, true, random);
            // a lantern on a chain down from the peak
            for (int y = WALL; y <= WALL + HALF + 1; y++) level.setBlock(floor.above(y), y == WALL ? Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : Blocks.CHAIN.defaultBlockState(), 2);
        }
        switch (kind) {
            case TattletoadEntity.FISHER -> post = fisher(level, floor, door, right, random);
            case TattletoadEntity.MERCHANT -> merchant(level, floor, door, right, random);
            case TattletoadEntity.WARRIOR -> armoury(level, floor, door, right, random);
            default -> home(level, floor, door, right, random);
        }
        return post;
    }
    private static void window(WorldGenLevel level, BlockPos floor, Direction side, Direction along) {
        BlockState pane = join(Blocks.GREEN_STAINED_GLASS_PANE.defaultBlockState(), along);
        for (int w = -1; w <= 1; w++) for (int y = 2; y <= 3; y++) level.setBlock(at(floor, side, along, HALF, y, w), pane, 2);
        // a window box outside
        for (int w = -1; w <= 1; w++) {
            BlockPos box = at(floor, side, along, HALF + 1, 1, w);
            if (clearable(level, box)) level.setBlock(box, Blocks.MANGROVE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, side).setValue(TrapDoorBlock.OPEN, true), 2);
        }
    }
    private static void rug(WorldGenLevel level, BlockPos floor, Direction door, Direction right, Block edge, Block middle) {
        for (int a = -1; a <= 1; a++) for (int b = -2; b <= 2; b++) level.setBlock(at(floor, door, right, a, 1, b), (Math.abs(b) == 2 || a != 0 ? edge : middle).defaultBlockState(), 2);
    }
    private static void put(WorldGenLevel level, BlockPos floor, Direction door, Direction right, int a, int y, int b, BlockState state) { level.setBlock(at(floor, door, right, a, y, b), state, 2); }
    private static BlockState facing(Block block, Direction facing) { return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing); }

    /** A kitchen by the back wall, and through the side a pier with a barrel, a lamp and a boat, where the fisher works. */
    private static BlockPos fisher(WorldGenLevel level, BlockPos floor, Direction door, Direction right, RandomSource random) {
        int in = HALF - 1;
        put(level, floor, door, right, -in, 1, -3, facing(Blocks.SMOKER, door)); put(level, floor, door, right, -in, 1, -2, Blocks.SMOOTH_STONE.defaultBlockState());
        put(level, floor, door, right, -in, 1, 2, Blocks.CRAFTING_TABLE.defaultBlockState()); put(level, floor, door, right, -in, 2, -2, Blocks.POTTED_FERN.defaultBlockState());
        put(level, floor, door, right, -in, 1, 3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        loot(level, at(floor, door, right, -in, 1, -in), Direction.UP, random); put(level, floor, door, right, -in, 2, -in, Blocks.DRIED_KELP_BLOCK.defaultBlockState());
        for (int a = -1; a <= 2; a++) put(level, floor, door, right, a, 1, -in, a == -1 || a == 2 ? Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, right) : Blocks.DRIED_KELP_BLOCK.defaultBlockState());
        put(level, floor, door, right, 3, 1, -in, Blocks.TUBE_CORAL_BLOCK.defaultBlockState());
        // out through the side wall
        for (int w = -1; w <= 1; w++) { for (int y = 1; y <= 3; y++) { put(level, floor, door, right, w, y, HALF, Blocks.AIR.defaultBlockState()); if (y == 1) put(level, floor, door, right, w, y, HALF + 1, Blocks.AIR.defaultBlockState()); }
            for (int d = HALF + 1; d <= PIER; d++) deck(level, at(floor, door, right, w, 0, d), w != 0 && (d == HALF + 4 || d == PIER)); }
        for (int d : new int[] {HALF + 4, PIER}) for (int w : new int[] {-2, 2}) if (d == PIER || w == -2) {
            put(level, floor, door, right, w, 0, d, Blocks.MANGROVE_LOG.defaultBlockState()); stilt(level, at(floor, door, right, w, -1, d));
            put(level, floor, door, right, w, 1, d, Blocks.MANGROVE_FENCE.defaultBlockState()); if (w == -2) put(level, floor, door, right, w, 2, d, Blocks.LANTERN.defaultBlockState());
        }
        loot(level, at(floor, door, right, -1, 1, HALF + 3), Direction.UP, random);
        BlockPos water = at(floor, door, right, 3, -RAISE, PIER - 2);
        if (level.getFluidState(water).is(Fluids.WATER) && level.getBlockState(water.above()).canBeReplaced()) {
            Boat boat = EntityType.BOAT.create(level.getLevel());
            if (boat != null) {
                boat.setVariant(Boat.Type.MANGROVE); boat.moveTo(water.getX() + 0.5, water.getY() + 0.9, water.getZ() + 0.5, right.toYRot(), 0);
                if (level.getEntitiesOfClass(Boat.class, new AABB(water).inflate(2)).isEmpty()) level.addFreshEntity(boat);
            }
        }
        return at(floor, door, right, 0, 1, PIER);
    }
    /** Shelves and chests of wares round a rug, a map table, a lectern and froglights. */
    private static void merchant(WorldGenLevel level, BlockPos floor, Direction door, Direction right, RandomSource random) {
        int in = HALF - 1;
        rug(level, floor, door, right, Blocks.PURPLE_CARPET, Blocks.YELLOW_CARPET);
        for (int b = -3; b <= 3; b++) if (Math.abs(b) >= 2) for (int y = 1; y <= 2; y++) put(level, floor, door, right, -in, y, b, y == 1 && Math.abs(b) == 2 ? facing(Blocks.CHISELED_BOOKSHELF, door) : Blocks.BOOKSHELF.defaultBlockState());
        put(level, floor, door, right, -in, 1, -1, Blocks.CARTOGRAPHY_TABLE.defaultBlockState()); put(level, floor, door, right, -in, 1, 1, facing(Blocks.LECTERN, door));
        for (int b : new int[] {-in, in}) {
            put(level, floor, door, right, -in, 1, b, Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState()); put(level, floor, door, right, -in, 2, b, (b < 0 ? Blocks.VERDANT_FROGLIGHT : Blocks.PEARLESCENT_FROGLIGHT).defaultBlockState());
            Direction inward = b < 0 ? right : right.getOpposite();
            for (int a : new int[] {-1, 1}) { put(level, floor, door, right, a, 1, b, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, inward)); }
            put(level, floor, door, right, 0, 1, b, stairs(Blocks.MANGROVE_STAIRS, inward.getOpposite(), Half.TOP)); put(level, floor, door, right, 0, 2, b, (b < 0 ? Blocks.POTTED_BLUE_ORCHID : Blocks.POTTED_MANGROVE_PROPAGULE).defaultBlockState());
        }
        loot(level, at(floor, door, right, -1, 1, -in), right, random); loot(level, at(floor, door, right, 1, 1, in), right.getOpposite(), random);
        put(level, floor, door, right, 3, 1, -in, Blocks.LOOM.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, right));
    }
    /** Where the warriors keep and mend their gear: a grindstone, a smithing table, a fletching table and targets. */
    private static void armoury(WorldGenLevel level, BlockPos floor, Direction door, Direction right, RandomSource random) {
        int in = HALF - 1;
        put(level, floor, door, right, -in, 1, -2, Blocks.SMITHING_TABLE.defaultBlockState()); put(level, floor, door, right, -in, 1, -1, Blocks.FLETCHING_TABLE.defaultBlockState());
        put(level, floor, door, right, -in, 1, 1, Blocks.GRINDSTONE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, door)); put(level, floor, door, right, -in, 1, 2, facing(Blocks.BLAST_FURNACE, door));
        for (int y = 1; y <= 2; y++) put(level, floor, door, right, 0, y, -in, Blocks.TARGET.defaultBlockState()); put(level, floor, door, right, -1, 1, -in, Blocks.HAY_BLOCK.defaultBlockState()); put(level, floor, door, right, 1, 1, -in, Blocks.HAY_BLOCK.defaultBlockState());
        loot(level, at(floor, door, right, -in, 1, -in), Direction.UP, random); put(level, floor, door, right, 0, 1, in, Blocks.ANVIL.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, door));
    }
    /** Over the armoury, a floor with rails under a roof of its own, up a ladder: from there the whole village is in sight. */
    private static void lookout(WorldGenLevel level, BlockPos floor, Direction door, Direction right, RandomSource random) {
        BlockPos deck = floor.above(WALL + 1);
        for (int x = -HALF - 1; x <= HALF + 1; x++) for (int z = -HALF - 1; z <= HALF + 1; z++) {
            int far = Math.max(Math.abs(x), Math.abs(z)), near = Math.min(Math.abs(x), Math.abs(z));
            level.setBlock(deck.offset(x, 0, z), far == HALF + 1 ? Blocks.MANGROVE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP) : Blocks.MANGROVE_PLANKS.defaultBlockState(), 2);
            if (far != HALF) continue;
            if (near == HALF) for (int y = 1; y <= 4; y++) level.setBlock(deck.offset(x, y, z), Blocks.MANGROVE_LOG.defaultBlockState(), 2);
            else { level.setBlock(deck.offset(x, 1, z), fence(Math.abs(x) == HALF ? Direction.NORTH : Direction.EAST), 2); level.setBlock(deck.offset(x, 4, z), beam(Math.abs(x) == HALF ? Direction.NORTH : Direction.EAST), 2); }
        }
        roof(level, deck.above(5), HALF + 1, false, random);
        for (int y = 4; y <= 5 + HALF; y++) level.setBlock(deck.above(y), y == 4 ? Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : Blocks.CHAIN.defaultBlockState(), 2);
        level.setBlock(floor.above(WALL), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
        // the ladder, in the back corner by the right wall
        for (int y = 1; y <= WALL + 1; y++) level.setBlock(at(floor, door, right, -HALF + 1, y, HALF - 1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, door), 2);
        level.setBlock(at(deck, door, right, HALF - 1, 1, 0), Blocks.TARGET.defaultBlockState(), 2);
        loot(level, at(deck, door, right, -HALF + 1, 1, -HALF + 1), Direction.UP, random);
        level.setBlock(at(deck, door, right, -HALF + 1, 1, 0), Blocks.BELL.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, door), 2);
    }
    /** Beds of leaves and wool, a table with stools, a crafting table and a hearth. */
    private static void home(WorldGenLevel level, BlockPos floor, Direction door, Direction right, RandomSource random) {
        int in = HALF - 1;
        for (int b : new int[] {-3, 0, 3}) {
            BlockState bed = facing(Blocks.GREEN_BED, door.getOpposite());
            put(level, floor, door, right, -in, 1, b, bed.setValue(BedBlock.PART, BedPart.HEAD)); put(level, floor, door, right, -in + 1, 1, b, bed.setValue(BedBlock.PART, BedPart.FOOT));
            if (b < 3) put(level, floor, door, right, -in, 1, b + 1, Blocks.MOSS_CARPET.defaultBlockState());
        }
        loot(level, at(floor, door, right, -in, 1, -in), Direction.UP, random); put(level, floor, door, right, -in, 1, 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP)); put(level, floor, door, right, -in, 2, 2, Blocks.POTTED_FERN.defaultBlockState());
        put(level, floor, door, right, 0, 1, -in, Blocks.CRAFTING_TABLE.defaultBlockState()); put(level, floor, door, right, 1, 1, -in, facing(Blocks.FURNACE, right)); put(level, floor, door, right, -1, 1, -in, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        // the table and its stools, by the other wall
        put(level, floor, door, right, 0, 1, in, Blocks.MANGROVE_FENCE.defaultBlockState()); put(level, floor, door, right, 0, 2, in, Blocks.MANGROVE_PRESSURE_PLATE.defaultBlockState());
        put(level, floor, door, right, 1, 1, in, stairs(Blocks.MANGROVE_STAIRS, door, Half.BOTTOM)); put(level, floor, door, right, -1, 1, in, stairs(Blocks.MANGROVE_STAIRS, door.getOpposite(), Half.BOTTOM));
    }
}
