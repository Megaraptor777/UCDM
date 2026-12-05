package net.megonha.ucdm.tech;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * The map app's picture: {@value #SIZE}x{@value #SIZE} pixels around a point, each one block every {@code scale}
 * blocks, coloured like a vanilla map (with the same height shading). Only chunks the server has loaded are drawn;
 * the rest stay blank (0), which the screen shows as unexplored. Pixels are vanilla packed map colours.
 */
public final class ComputerMap {
    private ComputerMap() { }
    public static final int SIZE = 128, MAX_SCALE = 32;

    public static byte[] render(ServerLevel level, int centerX, int centerZ, int scale) {
        byte[] pixels = new byte[SIZE * SIZE];
        int x0 = centerX - SIZE / 2 * scale, z0 = centerZ - SIZE / 2 * scale;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int px = 0; px < SIZE; px++) {
            int previous = Integer.MIN_VALUE;
            for (int pz = -1; pz < SIZE; pz++) {   // one row above the picture, for the shading of the first one
                int x = x0 + px * scale, z = z0 + pz * scale;
                LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) { previous = Integer.MIN_VALUE; continue; }
                int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                pos.set(x, y, z);
                var state = chunk.getBlockState(pos);
                while (y > level.getMinBuildHeight() && state.getMapColor(level, pos) == MapColor.NONE) { y--; pos.setY(y); state = chunk.getBlockState(pos); }
                if (pz >= 0) {
                    MapColor color = state.getMapColor(level, pos);
                    MapColor.Brightness brightness = previous == Integer.MIN_VALUE || y == previous ? MapColor.Brightness.NORMAL
                            : y > previous ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW;
                    if (color == MapColor.WATER) brightness = MapColor.Brightness.NORMAL;
                    pixels[pz * SIZE + px] = color == MapColor.NONE ? 0 : color.getPackedId(brightness);
                }
                previous = y;
            }
        }
        return pixels;
    }
}
