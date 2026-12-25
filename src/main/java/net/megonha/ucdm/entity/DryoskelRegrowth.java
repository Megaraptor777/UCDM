package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The jungle grows back: every plant Dryoskel drinks or tears out is remembered, and three minutes later it sprouts again where it
 * was, from the ground up, unless something else has been put there. Kept with the world, so leaving it does not lose the forest.
 */
public final class DryoskelRegrowth extends SavedData {
    static final int DELAY = 3600, PER_TICK = 16, TRIES = 5;
    private static final String FILE = "ucdm_dryoskel_regrowth";
    private static final int QUIETLY = 2 | 16;   // seen by the clients, without shaking the neighbours
    record Drunk(BlockPos pos, BlockState was) { }
    private static final class Entry {
        final BlockPos pos; final BlockState was; long due; int tries;
        Entry(BlockPos pos, BlockState was, long due) { this.pos = pos; this.was = was; this.due = due; }
    }
    private final List<Entry> entries = new ArrayList<>();
    private long next = Long.MAX_VALUE;

    private static DryoskelRegrowth of(ServerLevel level) { return level.getDataStorage().computeIfAbsent(new Factory<>(DryoskelRegrowth::new, DryoskelRegrowth::load), FILE); }
    /** What is left where a plant was drunk: bare earth under grass and moss, water in the water, nothing elsewhere. */
    static BlockState after(BlockState plant) {
        return plant.is(Blocks.GRASS_BLOCK) || plant.is(Blocks.MOSS_BLOCK) ? Blocks.DIRT.defaultBlockState()
                : !plant.getFluidState().isEmpty() || plant.is(Blocks.SEAGRASS) || plant.is(Blocks.TALL_SEAGRASS) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }
    static void set(ServerLevel level, BlockPos pos, BlockState state) { level.setBlock(pos, state, QUIETLY); }
    /** They grow back together, a few every tick, from the lowest to the highest. */
    static void remember(ServerLevel level, Collection<Drunk> drunk) {
        if (drunk.isEmpty()) return;
        DryoskelRegrowth data = of(level); long due = level.getGameTime() + DELAY; int i = 0;
        List<Drunk> sorted = new ArrayList<>(drunk); sorted.sort(Comparator.comparingInt(d -> d.pos.getY()));
        for (Drunk d : sorted) data.entries.add(new Entry(d.pos, d.was, due + i++ / PER_TICK));
        data.next = Math.min(data.next, due); data.setDirty();
    }
    static int waiting(ServerLevel level) { return of(level).entries.size(); }
    /** Tests: what was drunk there grows now, or never does. */
    static void hurry(ServerLevel level) { DryoskelRegrowth data = of(level); data.entries.forEach(e -> e.due = 0); data.next = 0; }
    static void forget(ServerLevel level) { of(level).entries.clear(); }

    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        DryoskelRegrowth data = of(level); long now = level.getGameTime();
        if (data.entries.isEmpty() || now < data.next) return;
        int grown = 0; BlockPos heard = null; data.next = Long.MAX_VALUE;
        for (var it = data.entries.iterator(); it.hasNext(); ) {
            Entry entry = it.next();
            if (entry.due <= now && grown < PER_TICK) {
                if (!level.isLoaded(entry.pos)) entry.due = now + 200;
                else if (level.getBlockState(entry.pos) != after(entry.was)) { it.remove(); data.setDirty(); continue; }   // someone built there
                else if (inTheWay(level, entry)) entry.due = now + 60;
                else if (!entry.was.canSurvive(level, entry.pos)) { if (++entry.tries >= TRIES) { it.remove(); data.setDirty(); continue; } entry.due = now + 30; }   // what holds it has not grown yet
                else {
                    set(level, entry.pos, entry.was); it.remove(); data.setDirty(); grown++; heard = entry.pos;
                    if (grown % 3 == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, entry.pos.getX() + 0.5, entry.pos.getY() + 0.7, entry.pos.getZ() + 0.5, 3, 0.35, 0.35, 0.35, 0);
                    continue;
                }
            }
            data.next = Math.min(data.next, Math.max(entry.due, now + 1));
        }
        if (heard != null && now % 4 == 0) level.playSound(null, heard, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 0.9F, 0.8F + level.random.nextFloat() * 0.3F);
    }
    private static boolean inTheWay(ServerLevel level, Entry entry) {
        var shape = entry.was.getCollisionShape(level, entry.pos);
        return !entry.was.is(BlockTags.DIRT) && !shape.isEmpty() && !level.getEntitiesOfClass(LivingEntity.class, new AABB(entry.pos), LivingEntity::isAlive).isEmpty();
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        List<BlockState> palette = new ArrayList<>(); ListTag states = new ListTag();
        long[] where = new long[entries.size()], due = new long[entries.size()]; int[] what = new int[entries.size()];
        var known = new java.util.HashMap<BlockState, Integer>();
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i); where[i] = entry.pos.asLong(); due[i] = entry.due;
            what[i] = known.computeIfAbsent(entry.was, state -> { palette.add(state); return palette.size() - 1; });
        }
        for (BlockState state : palette) states.add(NbtUtils.writeBlockState(state));
        tag.put("States", states); tag.putLongArray("Where", where); tag.putLongArray("Due", due); tag.putIntArray("What", what);
        return tag;
    }
    private static DryoskelRegrowth load(CompoundTag tag, HolderLookup.Provider registries) {
        DryoskelRegrowth data = new DryoskelRegrowth(); ListTag states = tag.getList("States", Tag.TAG_COMPOUND); List<BlockState> palette = new ArrayList<>();
        for (int i = 0; i < states.size(); i++) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), states.getCompound(i)));
        long[] where = tag.getLongArray("Where"), due = tag.getLongArray("Due"); int[] what = tag.getIntArray("What");
        for (int i = 0; i < where.length; i++) if (!palette.get(what[i]).isAir()) data.entries.add(new Entry(BlockPos.of(where[i]), palette.get(what[i]), due[i]));
        data.next = 0;
        return data;
    }
}
