package net.megonha.ucdm.ritual;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.world.phys.Vec3;

/**
 * Monochromatic's summoning, the end of the rainbow: when the rain stops in the daytime there is a chance a rainbow
 * stands in the overworld sky for ten minutes, one end touching the ground some way off from a player. Whoever reaches
 * the spot where it touches the ground finds a {@link PrismaticPedestalBlock} rising there, which calls the Guardian of
 * Illumination. The rainbows live in the overworld's saved data, so they outlast a restart; each is shown to the
 * clients by a {@link RainbowEntity}.
 */
public final class RainbowCall extends SavedData {
    public static final int LIFE = 20 * 60 * 10, REACH = 6, MIN_DISTANCE = 96, MAX_DISTANCE = 160;
    private static final String ID = "ucdm_rainbows";
    public record Rainbow(double x, double z, float yaw, long until) { }
    private final List<Rainbow> rainbows = new ArrayList<>();
    private boolean raining;

    private RainbowCall() { }
    private static RainbowCall load(CompoundTag tag, HolderLookup.Provider registries) {
        RainbowCall data = new RainbowCall();
        data.raining = tag.getBoolean("Raining");
        for (Tag entry : tag.getList("Rainbows", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) entry;
            data.rainbows.add(new Rainbow(r.getDouble("X"), r.getDouble("Z"), r.getFloat("Yaw"), r.getLong("Until")));
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("Raining", raining);
        ListTag list = new ListTag();
        for (Rainbow r : rainbows) {
            CompoundTag entry = new CompoundTag();
            entry.putDouble("X", r.x); entry.putDouble("Z", r.z); entry.putFloat("Yaw", r.yaw); entry.putLong("Until", r.until);
            list.add(entry);
        }
        tag.put("Rainbows", list);
        return tag;
    }
    private static RainbowCall of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(RainbowCall::new, RainbowCall::load), ID);
    }
    public static List<Rainbow> active(ServerLevel level) { return List.copyOf(of(level).rainbows); }

    /** The overworld's weather: the moment rain stops in the daytime, maybe a rainbow; and old rainbows fade. */
    public static void levelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        RainbowCall data = of(level);
        boolean raining = level.isRaining();
        if (data.raining && !raining && level.isDay() && level.random.nextFloat() < Config.number(Config.RAINBOW_CHANCE)) {
            var players = level.players().stream().filter(p -> !p.isSpectator() && level.canSeeSky(p.blockPosition())).toList();
            if (!players.isEmpty()) appear(level, players.get(level.random.nextInt(players.size())));
        }
        if (data.raining != raining) { data.raining = raining; data.setDirty(); }
        if (data.rainbows.removeIf(r -> r.until <= level.getGameTime())) data.setDirty();
    }

    /** A rainbow for {@code player}: its foot 96 to 160 blocks away in a random direction, the arc standing across their view. */
    public static Rainbow appear(ServerLevel level, ServerPlayer player) {
        double angle = level.random.nextDouble() * Math.PI * 2, distance = MIN_DISTANCE + level.random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
        double x = player.getX() + Math.cos(angle) * distance, z = player.getZ() + Math.sin(angle) * distance;
        return appear(level, player.position(), x, z, (float) Math.toDegrees(angle) + 90);
    }
    /** A rainbow whose foot is at {@code x, z}, seen from {@code from} (where its picture stands, halfway to the foot). */
    public static Rainbow appear(ServerLevel level, Vec3 from, double x, double z, float yaw) {
        Rainbow rainbow = new Rainbow(x, z, yaw, level.getGameTime() + LIFE);
        RainbowCall data = of(level);
        data.rainbows.add(rainbow); data.setDirty();
        RainbowEntity picture = Summons.RAINBOW.get().create(level);
        if (picture != null) {
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            double ground = level.hasChunk(bx >> 4, bz >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) : level.getSeaLevel();
            picture.place(from.x, from.y, from.z, x, ground, z, yaw, rainbow.until, LIFE);
            level.addFreshEntity(picture);
        }
        for (ServerPlayer player : level.players())
            player.displayClientMessage(Component.translatable("message.ucdm.rainbow.appeared").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC), true);
        return rainbow;
    }

    /** Whoever reaches the foot of a rainbow finds the pedestal rising there, and the rainbow is spent. */
    public static void playerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0 && !player.isSpectator()
                && player.level() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) reach(player, level);
    }
    public static BlockPos reach(ServerPlayer player, ServerLevel level) {
        RainbowCall data = of(level);
        for (Rainbow rainbow : List.copyOf(data.rainbows)) {
            double dx = player.getX() - rainbow.x, dz = player.getZ() - rainbow.z;
            if (dx * dx + dz * dz > REACH * REACH) continue;
            data.rainbows.remove(rainbow); data.setDirty();
            for (RainbowEntity picture : level.getEntities(Summons.RAINBOW.get(), e -> e.shows(rainbow.x, rainbow.z))) picture.discard();
            int bx = (int) Math.floor(rainbow.x), bz = (int) Math.floor(rainbow.z);
            BlockPos pos = new BlockPos(bx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz), bz);
            level.setBlockAndUpdate(pos, Summons.PRISMATIC_PEDESTAL.get().defaultBlockState());
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 60, 0.6, 1.5, 0.6, 0.05);
            level.sendParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 40, 0.4, 0.8, 0.4, 0.1);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 2, 0.8F);
            level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 1.4F);
            player.displayClientMessage(Component.translatable("message.ucdm.rainbow.reached").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC), true);
            return pos;
        }
        return null;
    }

}
