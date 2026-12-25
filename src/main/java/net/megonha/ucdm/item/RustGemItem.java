package net.megonha.ucdm.item;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Rust Gem, Zasworder's jewel. Used on a rusty block (rusted metal, or copper of any shape that has weathered, waxed
 * or not) it cleans that block and every rusty one connected to it, one after another, in a wave that runs from the click.
 */
public class RustGemItem extends BossTrophyItem {
    /** Rusty blocks one use can clean, and how many it cleans per tick at the least. */
    public static final int MAX_BLOCKS = 512, PER_TICK = 2, COOLDOWN = 20;
    public RustGemItem(Properties properties) { super(properties); }

    /** The same block without its rust: iron for rusted metal, fresh copper (still waxed if it was) for weathered copper. */
    public static Optional<BlockState> cleaned(BlockState state) {
        if (state.is(UCDM.RUSTED_METAL.get())) return Optional.of(Blocks.IRON_BLOCK.defaultBlockState());
        Block bare = HoneycombItem.WAX_OFF_BY_BLOCK.get().get(state.getBlock());
        Block copper = bare == null ? state.getBlock() : bare, fresh = WeatheringCopper.getFirst(copper);
        if (fresh == copper) return Optional.empty();
        Block clean = bare == null ? fresh : HoneycombItem.WAXABLES.get().get(fresh);
        return clean == null ? Optional.empty() : Optional.of(clean.withPropertiesOf(state));
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel(); BlockPos start = context.getClickedPos(); Player player = context.getPlayer();
        if (cleaned(level.getBlockState(start)).isEmpty()) return InteractionResult.PASS;
        if (player != null && (!player.mayBuild() || !level.mayInteract(player, start))) return InteractionResult.FAIL;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (player != null) player.getCooldowns().addCooldown(this, COOLDOWN);
        List<BlockPos> rusty = connected(server, start);
        WAVES.add(new Wave(server.dimension(), rusty.iterator(), Math.max(PER_TICK, rusty.size() / 60 + 1), player == null ? null : player.getUUID()));
        server.playSound(null, start, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 0.7F);
        return InteractionResult.CONSUME;
    }

    /** The rusty blocks touching one another (edges and corners count), the nearest to the click first. */
    public static List<BlockPos> connected(ServerLevel level, BlockPos start) {
        List<BlockPos> found = new ArrayList<>(); Set<BlockPos> seen = new HashSet<>(); ArrayDeque<BlockPos> open = new ArrayDeque<>();
        BlockPos first = start.immutable(); open.add(first); seen.add(first);
        while (!open.isEmpty() && found.size() < MAX_BLOCKS) {
            BlockPos pos = open.poll();
            if (!level.hasChunkAt(pos) || cleaned(level.getBlockState(pos)).isEmpty()) continue;
            found.add(pos);
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) if (!seen.contains(near)) { BlockPos kept = near.immutable(); seen.add(kept); open.add(kept); }
        }
        return found;
    }

    // --- The wave ---
    private record Wave(ResourceKey<Level> dimension, Iterator<BlockPos> blocks, int perTick, UUID player) { }
    private static final List<Wave> WAVES = new ArrayList<>();

    public static void tick(LevelTickEvent.Post event) {
        if (WAVES.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        WAVES.removeIf(wave -> {
            if (wave.dimension() != level.dimension()) return false;
            Player player = wave.player() == null ? null : level.getPlayerByUUID(wave.player());
            for (int i = 0; i < wave.perTick() && wave.blocks().hasNext(); i++) {
                BlockPos pos = wave.blocks().next();
                if (!level.hasChunkAt(pos) || player != null && !level.mayInteract(player, pos)) continue;
                cleaned(level.getBlockState(pos)).ifPresent(clean -> {
                    level.setBlock(pos, clean, Block.UPDATE_ALL_IMMEDIATE);
                    level.sendParticles(ParticleTypes.SCRAPE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.45, 0.45, 0.45, 0.5);
                    level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.45, 0.45, 0.45, 0.3);
                    if (level.random.nextInt(3) == 0) level.playSound(null, pos, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 0.6F, 0.9F + level.random.nextFloat() * 0.4F);
                });
            }
            return !wave.blocks().hasNext();
        });
    }
    public static void clear() { WAVES.clear(); }
}
