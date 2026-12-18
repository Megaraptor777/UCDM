package net.megonha.ucdm.ritual;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.MoltenGold;
import net.megonha.ucdm.entity.LightAreaEffects;
import net.megonha.ucdm.entity.PenasydEntity;
import net.megonha.ucdm.network.GoldChallengePromptPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Golden Forge (0.34.0), the only way to call Penasyd: in a desert, a 3x3 of gold blocks with its middle block
 * set alight by a flint and steel. After 5 seconds of burning, whoever lit it is asked "Eu pareço brilhante?". Yes
 * melts the gold into a molten pool much wider than the altar (block/MoltenGold, which cools away bit by bit) and
 * Penasyd rises out of the middle of it, rambling about how lovely all that gold looked in the sun. No (or closing
 * the screen) puts the fire out and keeps the gold. The old golden husks (1% of natural husks) are gone.
 */
public final class GoldRitual {
    /** The old golden-husk mark; husks that still carry it in old worlds lose it (and their glow). */
    public static final String SHINY = "UcdmGoldenHusk";
    private static final String PENDING = "UcdmGoldChallengeUntil", DIMENSION = "UcdmGoldChallengeDimension", ALTAR = "UcdmGoldChallengeAltar";
    /** Ticks the fire must burn on the altar before the question. */
    public static final int BURN_TICKS = 100;
    /** Radius of the molten pool, in blocks from the middle of the altar. */
    public static final double POOL_RADIUS = 4.3;
    private GoldRitual() { }

    private record Ignition(ResourceKey<Level> dimension, BlockPos center, UUID player, long startedAt) { }
    private static final List<Ignition> BURNING = new ArrayList<>();

    /** A 3x3 of gold blocks around the given middle block. */
    public static boolean altar(Level level, BlockPos center) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (!level.getBlockState(center.offset(dx, 0, dz)).is(Blocks.GOLD_BLOCK)) return false;
        return true;
    }
    public static boolean desert(Level level, BlockPos pos) { return level.getBiome(pos).is(Tags.Biomes.IS_DESERT); }

    /** Lighting the top of the middle gold block with a flint and steel starts the 5 second burn. */
    public static void ignite(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!event.getItemStack().is(Items.FLINT_AND_STEEL) || event.getFace() != Direction.UP) return;
        BlockPos center = event.getPos();
        if (!altar(level, center) || !level.getBlockState(center.above()).isAir()) return;
        if (!desert(level, center)) {
            player.displayClientMessage(Component.translatable("message.ucdm.gold_forge.not_desert").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.PENASYD.get())) return;   // the gold does not catch
        BURNING.removeIf(burn -> burn.dimension() == level.dimension() && burn.center().equals(center));
        BURNING.add(new Ignition(level.dimension(), center.immutable(), player.getUUID(), level.getGameTime()));
        level.playSound(null, center, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1, 0.7F);
    }

    /** Keeps each altar burning (fire on gold would die out by itself) and asks the question after 5 seconds. */
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || BURNING.isEmpty()) return;
        BURNING.removeIf(burn -> {
            if (burn.dimension() != level.dimension()) return false;
            BlockPos center = burn.center(), above = center.above();
            if (!level.isLoaded(center) || !altar(level, center)) return true;
            BlockState top = level.getBlockState(above);
            if (top.isAir()) level.setBlock(above, Blocks.FIRE.defaultBlockState(), 11);
            else if (!top.is(Blocks.FIRE)) return true;                                     // smothered: the burn stops
            long burnt = level.getGameTime() - burn.startedAt();
            if (burnt % 4 == 0) {
                level.sendParticles(LightAreaEffects.GOLD, center.getX() + 0.5, center.getY() + 1.1, center.getZ() + 0.5, 6, 1.1, 0.05, 1.1, 0.01);
                level.sendParticles(ParticleTypes.FLAME, center.getX() + 0.5, center.getY() + 1.05, center.getZ() + 0.5, 3, 1.1, 0.02, 1.1, 0.005);
            }
            if (burnt % 20 == 0) level.playSound(null, center, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.2F, 0.6F + burnt / 200F);
            if (burnt < BURN_TICKS) return false;
            if (level.getPlayerByUUID(burn.player()) instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                    && player.distanceToSqr(center.getCenter()) < 48 * 48) openChallenge(player, center);
            return true;
        });
    }

    public static void openChallenge(ServerPlayer player, BlockPos center) {
        // The challenges are mutually exclusive so an old screen cannot summon the wrong boss.
        var data = player.getPersistentData();
        data.remove("UcdmRustChallengeUntil");
        data.putLong(PENDING, player.serverLevel().getGameTime() + 6000);
        data.putString(DIMENSION, player.level().dimension().location().toString());
        data.putLong(ALTAR, center.asLong());
        PacketDistributor.sendToPlayer(player, new GoldChallengePromptPayload());
    }

    /** Yes melts the altar and calls Penasyd; no puts the fire out. Returns true when Penasyd came. */
    public static boolean answer(ServerPlayer player, boolean accepted) {
        var data = player.getPersistentData();
        long expires = data.getLong(PENDING);
        String dimension = data.getString(DIMENSION);
        boolean hasAltar = data.contains(ALTAR);
        BlockPos center = BlockPos.of(data.getLong(ALTAR));
        data.remove(PENDING); data.remove(DIMENSION); data.remove(ALTAR);
        ServerLevel level = player.serverLevel();
        if (!hasAltar || expires <= level.getGameTime() || !dimension.equals(level.dimension().location().toString())) return false;
        if (!accepted || !player.isAlive()) {
            if (level.getBlockState(center.above()).is(Blocks.FIRE)) level.removeBlock(center.above(), false);
            return false;
        }
        if (!altar(level, center) || !desert(level, center)) {
            player.displayClientMessage(Component.translatable("message.ucdm.gold_forge.broken").withStyle(ChatFormatting.GOLD), false);
            return false;
        }
        if (!level.getEntitiesOfClass(PenasydEntity.class, player.getBoundingBox().inflate(128)).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.ucdm.gold_forge.already").withStyle(ChatFormatting.GOLD), false);
            return false;
        }
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.PENASYD.get())) return false;
        var boss = UCDM.PENASYD.get().create(level);
        if (boss == null) return false;
        melt(level, center);
        boss.moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, player.getYRot() + 180, 0);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(center), MobSpawnType.TRIGGERED, null);
        boss.beginRitualEmergence(player);
        if (!level.addFreshEntity(boss)) return false;
        announce(level, player, center);
        return true;
    }

    /**
     * The gold melts into a round pool much wider than the altar: 8 layers deep where the gold blocks stood, thinning
     * towards the edge. It lies on the ground around the altar, never replacing solid blocks.
     */
    public static void melt(ServerLevel level, BlockPos center) {
        level.removeBlock(center.above(), false);
        int reach = (int) Math.ceil(POOL_RADIUS);
        for (int dx = -reach; dx <= reach; dx++) for (int dz = -reach; dz <= reach; dz++) {
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance > POOL_RADIUS) continue;
            int layers = distance <= 1.5 ? 8 : (int) Math.max(1, Math.round(8 - (distance - 1.5) * 2.2));
            BlockPos at = center.offset(dx, 0, dz);
            if (level.getBlockState(at).is(Blocks.GOLD_BLOCK)) { level.setBlock(at, MoltenGold.layers(layers), 3); continue; }
            for (int dy : new int[]{0, -1, 1}) {                                             // follow the ground a block up or down
                BlockPos spot = at.above(dy);
                BlockState here = level.getBlockState(spot);
                if ((here.isAir() || here.canBeReplaced()) && here.getFluidState().isEmpty()
                        && level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)) {
                    level.setBlock(spot, MoltenGold.layers(dy == 0 ? layers : Math.max(1, layers - 2)), 3);
                    break;
                }
            }
        }
        double x = center.getX() + 0.5, y = center.getY() + 0.6, z = center.getZ() + 0.5;
        level.sendParticles(ParticleTypes.LAVA, x, y, z, 40, 2.5, 0.2, 2.5, 0.1);
        level.sendParticles(LightAreaEffects.GOLD, x, y, z, 120, 3, 0.4, 3, 0.05);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.5, z, 30, 2, 0.5, 2, 0.02);
        level.playSound(null, center, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 2, 0.5F);
        level.playSound(null, center, SoundEvents.LAVA_AMBIENT, SoundSource.BLOCKS, 2, 0.7F);
    }

    private static void announce(ServerLevel level, ServerPlayer player, BlockPos center) {
        level.playSound(null, center, SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.HOSTILE, 3, 0.5F);
        level.playSound(null, center, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3, 0.6F);
        for (ServerPlayer near : level.players()) {
            if (near.distanceToSqr(center.getCenter()) > 64 * 64) continue;
            near.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            near.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.gold_forge.subtitle").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC)));
            near.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.gold_forge.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
            near.sendSystemMessage(Component.translatable(level.isDay() ? "message.ucdm.gold_forge.chat.day" : "message.ucdm.gold_forge.chat.night")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
    }

    /** Old golden husks (from before 0.34.0) lose the mark and the glow: they no longer call anything. */
    public static void forget(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Husk husk && !husk.level().isClientSide && husk.getPersistentData().getBoolean(SHINY)) {
            husk.getPersistentData().remove(SHINY); husk.setGlowingTag(false);
        }
    }
}
