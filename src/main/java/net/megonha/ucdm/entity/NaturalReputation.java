package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class NaturalReputation {
    private static final String KEY = "UcdmNaturalReputation";
    private static final Map<ServerLevel, ArrayList<Change>> CHANGES = new WeakHashMap<>();
    private static final Map<ServerLevel, ArrayList<FireSite>> FIRES = new WeakHashMap<>();
    private record Change(UUID player, BlockPos pos, BlockState state, boolean placing, int points, long tick) { }
    private static final class FireSite {
        final UUID player;
        final BlockPos center;
        final long until;
        final Map<BlockPos, BlockState> exposed = new HashMap<>();
        final java.util.Set<BlockPos> frontier = new java.util.HashSet<>();
        boolean activated;
        FireSite(ServerPlayer player, BlockPos center) {
            this.player = player.getUUID(); this.center = center; until = player.level().getGameTime() + 2400;
            frontier.add(center.immutable());
            for (Direction direction : Direction.values()) frontier.add(center.relative(direction));
            for (BlockPos pos : frontier) {
                BlockState state = player.level().getBlockState(pos);
                if (vegetation(state)) exposed.put(pos, state);
            }
        }
    }
    private NaturalReputation() { }
    private static CompoundTag data(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        long day = Math.floorDiv(player.getServer().overworld().getDayTime(), 24000L);
        if (!persisted.contains(KEY) || !persisted.contains("UcdmNatureDay") || persisted.getLong("UcdmNatureDay") != day) {
            persisted.putInt(KEY, 100);
            persisted.putLong("UcdmNatureDay", day);
            persisted.putBoolean("UcdmNatureJudgmentPending", false);
        }
        return persisted;
    }
    public static int get(ServerPlayer player) { return data(player).getInt(KEY); }
    public static void change(ServerPlayer player, int points) {
        if (!eligible(player)) return;
        CompoundTag data = data(player); int previous = get(player);
        int value = Math.clamp(previous + points, 0, 100); data.putInt(KEY, value);
        if (previous > 0 && value == 0) data.putBoolean("UcdmNatureJudgmentPending", true);
        if (value > 0) data.putBoolean("UcdmNatureJudgmentPending", false);
        show(player);
    }
    private static boolean eligible(ServerPlayer player) { return player.isAlive() && !player.isCreative() && !player.isSpectator(); }
    /** The client draws it as a yellow-to-green progress bar on top of the open inventory (NatureReputationHud). */
    private static void show(ServerPlayer player) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new net.megonha.ucdm.network.NatureReputationPayload(get(player)));
    }
    public static int plantingPoints(BlockState state) {
        if (state.is(BlockTags.SAPLINGS)) return 5;
        if (state.getBlock() instanceof CropBlock || state.is(BlockTags.FLOWERS)) return 2;
        return 0;
    }
    public static int breakingPoints(BlockState state) {
        if (state.is(BlockTags.LOGS)) return -2;
        if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) return 3;
        return 0;
    }
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && eligible(player)) queue(player, event.getPos(), event.getPlacedBlock(), true, plantingPoints(event.getPlacedBlock()));
    }
    public static void broken(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && eligible(player)) {
            queue(player, event.getPos(), event.getState(), false, breakingPoints(event.getState()));
            var sites = FIRES.get(player.serverLevel());
            if (sites != null) sites.forEach(site -> site.exposed.remove(event.getPos()));
        }
    }
    private static void queue(ServerPlayer player, BlockPos pos, BlockState state, boolean placing, int points) {
        if (points != 0) CHANGES.computeIfAbsent(player.serverLevel(), level -> new ArrayList<>())
                .add(new Change(player.getUUID(), pos.immutable(), state, placing, points, player.level().getGameTime()));
    }
    public static void bred(BabyEntitySpawnEvent event) {
        if (event.getChild() != null && event.getCausedByPlayer() instanceof ServerPlayer player) change(player, 6);
    }
    public static void killed(LivingDeathEvent event) {
        if (event.getEntity() instanceof Animal && event.getSource().getEntity() instanceof ServerPlayer player) change(player, -4);
    }
    private static boolean vegetation(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.FLOWERS) || state.getBlock() instanceof CropBlock
                || state.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS)
                || state.is(net.minecraft.world.level.block.Blocks.TALL_GRASS)
                || state.is(net.minecraft.world.level.block.Blocks.FERN)
                || state.is(net.minecraft.world.level.block.Blocks.LARGE_FERN)
                || state.is(net.minecraft.world.level.block.Blocks.VINE);
    }
    public static void ignite(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)) return;
        var item = event.getItemStack();
        if (!item.is(Items.FLINT_AND_STEEL) && !item.is(Items.FIRE_CHARGE) && !item.is(Items.LAVA_BUCKET)) return;
        var sites = FIRES.computeIfAbsent(player.serverLevel(), level -> new ArrayList<>());
        sites.removeIf(site -> site.until < player.level().getGameTime());
        if (sites.stream().anyMatch(site -> site.player.equals(player.getUUID()) && site.center.distSqr(event.getPos()) < 16)) return;
        if (sites.size() >= 32) sites.remove(0);
        sites.add(new FireSite(player, event.getPos().relative(event.getFace())));
    }
    public static void tick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) tickPlayer(player);
    }
    private static void tickPlayer(ServerPlayer player) {
        if (player.isRemoved()) return;
        data(player);
        ServerLevel level = player.serverLevel(); long now = level.getGameTime();
        var changes = CHANGES.get(level);
        if (changes != null) changes.removeIf(action -> {
            if (!action.player.equals(player.getUUID()) || now <= action.tick) return false;
            if (level.hasChunkAt(action.pos)) {
                boolean same = level.getBlockState(action.pos).equals(action.state);
                if (same == action.placing) change(player, action.points);
                // Cutting vegetation is accounted as cutting, never as a fire loss.
                if (!action.placing) {
                    var sites = FIRES.get(level); if (sites != null) sites.forEach(site -> site.exposed.remove(action.pos));
                }
            }
            return true;
        });
        if (now % 10 == 0) scanFires(player);
        if (!eligible(player)) return;
        if (now % 100 == 0) show(player);
        if (get(player) == 0 && data(player).getBoolean("UcdmNatureJudgmentPending") && now % 20 == 0) summon(player);
    }
    private static void scanFires(ServerPlayer player) {
        ServerLevel level = player.serverLevel(); var sites = FIRES.get(level); if (sites == null) return;
        sites.removeIf(site -> site.until < level.getGameTime());
        var counted = new java.util.HashSet<BlockPos>();
        for (FireSite site : sites) {
            if (!site.player.equals(player.getUUID())) continue;
            if (!site.activated) {
                site.activated = site.frontier.stream().anyMatch(pos -> level.hasChunkAt(pos)
                        && (level.getBlockState(pos).getBlock() instanceof BaseFireBlock
                        || level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LAVA)));
                if (!site.activated) continue;
            }
            site.exposed.entrySet().removeIf(entry -> {
                BlockPos pos = entry.getKey(); if (!level.hasChunkAt(pos)) return false;
                BlockState current = level.getBlockState(pos);
                if (!current.equals(entry.getValue())) {
                    if ((current.isAir() || current.getBlock() instanceof BaseFireBlock) && counted.add(pos)) change(player, -1);
                    return true;
                }
                return false;
            });
            // Follow the local fire front instead of scanning a whole volume for every player.
            var next = new java.util.HashSet<BlockPos>();
            for (BlockPos pos : site.frontier) {
                if (!level.hasChunkAt(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof BaseFireBlock) && !state.is(net.minecraft.world.level.block.Blocks.LAVA)) continue;
                next.add(pos);
                for (Direction direction : Direction.values()) {
                    BlockPos neighbor = pos.relative(direction);
                    if (neighbor.distSqr(site.center) > 1024 || !level.hasChunkAt(neighbor)) continue;
                    BlockState adjacent = level.getBlockState(neighbor);
                    next.add(neighbor);
                    if (vegetation(adjacent)) site.exposed.putIfAbsent(neighbor, adjacent);
                }
            }
            site.frontier.clear(); site.frontier.addAll(next);
        }
    }
    public static boolean summon(ServerPlayer player) {
        ServerLevel level = player.serverLevel(); CompoundTag data = data(player);
        if (!eligible(player) || !level.dimension().equals(Level.OVERWORLD)) return false;
        if (data.hasUUID("UcdmNatureGaia")) {
            for (ServerLevel dimension : level.getServer().getAllLevels()) {
                if (dimension.getEntity(data.getUUID("UcdmNatureGaia")) instanceof MaterNaturaGaiaEntity gaia && gaia.isAlive()) {
                    data.putBoolean("UcdmNatureJudgmentPending", false); return false;
                }
            }
        }
        var gaia = UCDM.GAIA.get().create(level); if (gaia == null) return false;
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = attempt * Math.PI / 8;
            int x = (int) Math.floor(player.getX() + Math.cos(angle) * 16), z = (int) Math.floor(player.getZ() + Math.sin(angle) * 16);
            if (!level.hasChunkAt(new BlockPos(x, player.getBlockY(), z))) continue;
            double y = Math.min(level.getMaxBuildHeight() - gaia.getBbHeight() - 1,
                    Math.max(player.getY() + 48, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 24));
            gaia.setPos(x + 0.5, y, z + 0.5);
            if (!level.noCollision(gaia)) continue;
            gaia.beginJudgment(player);
            if (!level.addFreshEntity(gaia)) return false;
            data.putUUID("UcdmNatureGaia", gaia.getUUID()); data.putBoolean("UcdmNatureJudgmentPending", false);
            player.connection.send(new ClientboundSetTitlesAnimationPacket(20, 120, 40));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.gaia_judgment_subtitle").withStyle(ChatFormatting.RED)));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.gaia_judgment_title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
            player.sendSystemMessage(Component.translatable("message.ucdm.gaia_judgment_warning").withStyle(ChatFormatting.DARK_RED));
            player.playNotifySound(net.minecraft.sounds.SoundEvents.WITHER_SPAWN, net.minecraft.sounds.SoundSource.HOSTILE, 1, 0.6F);
            return true;
        }
        return false;
    }
}
