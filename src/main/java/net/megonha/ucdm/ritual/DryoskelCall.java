package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.DryoskelEntity;
import net.megonha.ucdm.network.DryoskelChallengePromptPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Dryoskel's summoning (0.36.0), the Poisoned Sapling. At night, in a jungle (sparse and bamboo jungles too), a
 * sapling planted on the middle of a 3x3 of moss blocks or leaves is hit by a thrown poison potion. The poison soaks
 * in for a few seconds, then the one who threw it is asked; "yes" makes the sapling suck in every plant within 6
 * blocks (trees, grass, flowers, the altar itself) and Dryoskel drags himself out of the soil where it stood, one giant hand after the other.
 */
public final class DryoskelCall {
    static final String PENDING = "UcdmDryoskelChallengeUntil", DIMENSION = "UcdmDryoskelChallengeDimension", ALTAR = "UcdmDryoskelChallengeAltar";
    public static final int SOAK_TICKS = 60, DRAIN_TICKS = 60, RADIUS = 6;
    private static final DustParticleOptions VENOM = new DustParticleOptions(new Vector3f(0.35F, 0.9F, 0.15F), 1.4F);
    private DryoskelCall() { }

    // ---------------------------------------------------------------------------------------------- the altar

    private static boolean altarBlock(BlockState state) { return state.is(Blocks.MOSS_BLOCK) || state.is(BlockTags.LEAVES); }
    /** A sapling (any kind) on the middle of a 3x3 of moss blocks and/or leaves. */
    public static boolean altar(Level level, BlockPos sapling) {
        if (!level.getBlockState(sapling).is(BlockTags.SAPLINGS)) return false;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!altarBlock(level.getBlockState(sapling.offset(dx, -1, dz)))) return false;
        return true;
    }
    public static boolean jungle(Level level, BlockPos pos) { return level.getBiome(pos).is(BiomeTags.IS_JUNGLE); }
    public static boolean night(Level level) { return !level.dimensionType().hasFixedTime() && level.getDayTime() % 24000 >= 13000 && level.getDayTime() % 24000 < 23000; }
    private static boolean poison(ThrownPotion potion) {
        PotionContents contents = potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        for (var effect : contents.getAllEffects()) if (effect.getEffect().value() == MobEffects.POISON.value()) return true;
        return false;
    }

    private record Soaking(ResourceKey<Level> dimension, BlockPos sapling, UUID player, int[] ticks) { }
    private record Draining(ResourceKey<Level> dimension, BlockPos sapling, UUID player, List<BlockPos> plants, int[] ticks) { }
    private static final List<Soaking> SOAKING = new ArrayList<>();
    private static final List<Draining> DRAINING = new ArrayList<>();

    /** A poison potion thrown by a player shatters on (or right beside) the sapling of an altar. */
    public static void potionImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion potion) || !(potion.level() instanceof ServerLevel level)
                || !(potion.getOwner() instanceof ServerPlayer player) || !poison(potion)) return;
        BlockPos hit = BlockPos.containing(event.getRayTraceResult().getLocation()), found = null;
        for (BlockPos pos : BlockPos.betweenClosed(hit.offset(-2, -2, -2), hit.offset(2, 2, 2)))
            if (altar(level, pos) && (found == null || pos.distSqr(hit) < found.distSqr(hit))) found = pos.immutable();
        if (found != null) soak(level, found, player);
    }
    /** Starts the poison soaking in (also the entry point for tests). Returns false when the place or the hour is wrong. */
    public static boolean soak(ServerLevel level, BlockPos sapling, ServerPlayer player) {
        if (!jungle(level, sapling)) { player.displayClientMessage(Component.translatable("message.ucdm.dryoskel_ritual.not_jungle").withStyle(ChatFormatting.DARK_GREEN), true); return false; }
        if (!night(level)) { player.displayClientMessage(Component.translatable("message.ucdm.dryoskel_ritual.not_night").withStyle(ChatFormatting.DARK_GREEN), true); return false; }
        if (SOAKING.stream().anyMatch(s -> s.sapling().equals(sapling) && s.dimension() == level.dimension())) return false;
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.DRYOSKEL.get())) return false;   // the sapling does not drink the poison
        SOAKING.add(new Soaking(level.dimension(), sapling, player.getUUID(), new int[1]));
        level.playSound(null, sapling, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.5F, 0.5F);
        return true;
    }

    public static void openChallenge(ServerPlayer player, BlockPos sapling) {
        var data = player.getPersistentData();
        data.putLong(PENDING, player.serverLevel().getGameTime() + 6000);
        data.putString(DIMENSION, player.level().dimension().location().toString());
        data.putLong(ALTAR, sapling.asLong());
        PacketDistributor.sendToPlayer(player, new DryoskelChallengePromptPayload());
    }

    /** Yes starts the great drinking; no lets the poison fade. Returns true when Dryoskel is coming. */
    public static boolean answer(ServerPlayer player, boolean accepted) {
        var data = player.getPersistentData();
        if (!data.contains(PENDING)) return false;
        long until = data.getLong(PENDING); String dimension = data.getString(DIMENSION); BlockPos sapling = BlockPos.of(data.getLong(ALTAR));
        data.remove(PENDING); data.remove(DIMENSION); data.remove(ALTAR);
        ServerLevel level = player.serverLevel();
        if (!accepted || level.getGameTime() > until || !level.dimension().location().toString().equals(dimension)) return false;
        if (!altar(level, sapling)) { player.displayClientMessage(Component.translatable("message.ucdm.dryoskel_ritual.broken").withStyle(ChatFormatting.DARK_GREEN), true); return false; }
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.DRYOSKEL.get())) return false;
        if (!level.getEntitiesOfClass(DryoskelEntity.class, new AABB(sapling).inflate(128)).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.ucdm.dryoskel_ritual.already").withStyle(ChatFormatting.DARK_GREEN), true); return false;
        }
        // Every plant around, nearest first; they are taken from the end, so the withering sweeps in toward the sapling and the altar goes last.
        List<BlockPos> plants = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(sapling.offset(-RADIUS, -RADIUS, -RADIUS), sapling.offset(RADIUS, RADIUS, RADIUS))) {
            if (pos.equals(sapling) || pos.distSqr(sapling) > RADIUS * RADIUS || !level.hasChunkAt(pos) || level.getBlockEntity(pos) != null) continue;
            if (DryoskelEntity.isPlant(level.getBlockState(pos))) plants.add(pos.immutable());
        }
        plants.sort(Comparator.comparingDouble(pos -> pos.distSqr(sapling)));
        DRAINING.add(new Draining(level.dimension(), sapling, player.getUUID(), plants, new int[1]));
        level.playSound(null, sapling, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 3, 0.5F);
        level.playSound(null, sapling, SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5F, 0.6F);
        return true;
    }

    // ---------------------------------------------------------------------------------------------- the ritual in motion

    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || SOAKING.isEmpty() && DRAINING.isEmpty()) return;
        SOAKING.removeIf(s -> {
            if (s.dimension() != level.dimension()) return false;
            if (!altar(level, s.sapling())) return true;
            int t = ++s.ticks()[0]; Vec3 c = Vec3.atBottomCenterOf(s.sapling());
            level.sendParticles(VENOM, c.x, c.y + 0.4, c.z, 3, 0.25, 0.3, 0.25, 0);
            level.sendParticles(ParticleTypes.ITEM_SLIME, c.x, c.y + 0.1, c.z, 1, 1.2, 0.05, 1.2, 0);
            if (t % 15 == 0) level.playSound(null, s.sapling(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 1, 0.6F);
            if (t < SOAK_TICKS) return false;
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(s.player());
            if (player != null && player.level() == level && player.distanceToSqr(c) < 48 * 48) openChallenge(player, s.sapling());
            return true;
        });
        DRAINING.removeIf(d -> {
            if (d.dimension() != level.dimension()) return false;
            int t = ++d.ticks()[0]; BlockPos sapling = d.sapling(); Vec3 heart = Vec3.atBottomCenterOf(sapling).add(0, 0.4, 0);
            // The jungle is sucked into the sapling, a share every tick.
            int share = (int) Math.ceil(d.plants().size() / (double) Math.max(1, DRAIN_TICKS - t + 1));
            for (int i = 0; i < share && !d.plants().isEmpty(); i++) {
                BlockPos pos = d.plants().removeLast();
                BlockState state = level.getBlockState(pos);
                if (!DryoskelEntity.isPlant(state)) continue;
                BlockState after = state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK) ? Blocks.DIRT.defaultBlockState()
                        : !state.getFluidState().isEmpty() || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
                level.setBlock(pos, after, 3);
                Vec3 from = Vec3.atCenterOf(pos), step = heart.subtract(from);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), from.x, from.y, from.z, 4, 0.3, 0.3, 0.3, 0.05);
                if (i % 3 == 0) for (int k = 1; k <= 5; k++) {
                    Vec3 p = from.add(step.scale(k / 6.0));
                    level.sendParticles(VENOM, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
                }
            }
            level.sendParticles(VENOM, heart.x, heart.y, heart.z, 6, 0.3, 0.3, 0.3, 0.02);
            if (t % 8 == 0) level.playSound(null, sapling, SoundEvents.GRASS_BREAK, SoundSource.HOSTILE, 2, 0.5F);
            if (t % 20 == 0) level.playSound(null, sapling, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2, 0.6F);
            if (t < DRAIN_TICKS) return false;
            rise(level, sapling, level.getServer().getPlayerList().getPlayer(d.player()));
            return true;
        });
    }

    /** The bloated sapling bursts and Dryoskel drags himself up out of the soil beneath it. */
    private static void rise(ServerLevel level, BlockPos sapling, ServerPlayer player) {
        BlockState state = level.getBlockState(sapling);
        if (state.is(BlockTags.SAPLINGS)) level.removeBlock(sapling, false);
        Vec3 c = Vec3.atBottomCenterOf(sapling);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), c.x, c.y + 0.3, c.z, 80, 1.5, 0.4, 1.5, 0.25);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), c.x, c.y + 1, c.z, 60, 1.5, 1, 1.5, 0.2);
        level.sendParticles(VENOM, c.x, c.y + 0.5, c.z, 60, 1.5, 0.5, 1.5, 0.05);
        level.playSound(null, sapling, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4, 0.7F);
        level.playSound(null, sapling, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 4, 0.5F);
        DryoskelEntity boss = UCDM.DRYOSKEL.get().create(level);
        if (boss == null) return;
        float yaw = player == null ? 0 : (float) Math.toDegrees(Math.atan2(player.getZ() - c.z, player.getX() - c.x)) - 90;
        boss.moveTo(c.x, c.y, c.z, yaw, 0);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(sapling), MobSpawnType.EVENT, null);
        ServerPlayer target = player != null && player.isAlive() && player.level() == level ? player
                : level.getNearestPlayer(c.x, c.y, c.z, 64, false) instanceof ServerPlayer near ? near : null;
        if (target != null) boss.beginEmergence(target);   // before he is in the world, so nobody sees him standing there first
        level.addFreshEntity(boss);
        for (ServerPlayer near : level.getPlayers(p -> p.distanceToSqr(c) < 64 * 64)) {
            near.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
            near.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.dryoskel.subtitle").withStyle(ChatFormatting.GREEN)));
            near.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.dryoskel.title").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD)));
            near.sendSystemMessage(Component.translatable("message.ucdm.dryoskel.chat").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.ITALIC));
        }
    }
}
