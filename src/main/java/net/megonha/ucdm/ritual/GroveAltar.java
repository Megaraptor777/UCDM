package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MaterNaturaGaiaEntity;
import net.megonha.ucdm.network.GaiaChallengePromptPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;

/**
 * The Altar do Bosque, the only way to call Mater Natura Gaia: in a forest or jungle at night, a moss block with four
 * different saplings on its four sides. An enchanted golden apple thrown onto the moss asks the thrower whether they
 * dare challenge her. "No" (or closing the screen, or leaving the game) gives the apple back; "yes" withers the saplings,
 * turns the moss to dirt and Gaia descends on the altar.
 */
public final class GroveAltar {
    private static final String PENDING = "UcdmGroveAltar", GAIA = "UcdmGroveGaia", CHECKED = "UcdmGroveChecked";
    private static final int ANSWER_TICKS = 6000;
    private GroveAltar() { }

    /** A moss block with four different saplings beside it, one on each side. */
    public static boolean pattern(Level level, BlockPos moss) {
        if (!level.getBlockState(moss).is(Blocks.MOSS_BLOCK)) return false;
        Set<Block> saplings = new HashSet<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var state = level.getBlockState(moss.relative(side));
            if (!state.is(BlockTags.SAPLINGS) || !saplings.add(state.getBlock())) return false;
        }
        return true;
    }

    /** The grove answers only in the overworld's forests and jungles, at night. */
    public static boolean grove(ServerLevel level, BlockPos pos) {
        var biome = level.getBiome(pos);
        return level.dimension().equals(Level.OVERWORLD) && level.isNight() && (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_JUNGLE));
    }

    /** Watches thrown enchanted golden apples: one resting on an altar's moss makes the offer to whoever threw it. */
    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel level) || item.tickCount % 5 != 0
                || !item.onGround() || !item.getItem().is(Items.ENCHANTED_GOLDEN_APPLE) || item.getPersistentData().getBoolean(CHECKED)) return;
        BlockPos moss = BlockPos.containing(item.getX(), item.getY() - 0.2, item.getZ());
        if (!pattern(level, moss) || !(item.getOwner() instanceof ServerPlayer player) || player.isSpectator() || player.distanceToSqr(item) > 48 * 48) return;
        item.getPersistentData().putBoolean(CHECKED, true);   // one answer per landing, not a message every five ticks
        if (!grove(level, moss)) {
            player.displayClientMessage(Component.translatable("message.ucdm.grove_altar_asleep").withStyle(ChatFormatting.DARK_GREEN), true);
            return;
        }
        offer(player, level, moss, item);
    }

    /** Takes one apple off the item and asks the player. */
    public static void offer(ServerPlayer player, ServerLevel level, BlockPos moss, ItemEntity item) {
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.GAIA.get())) return;   // the altar leaves the apple alone
        returnPending(player);   // an older, unanswered offer gives its apple back first
        ItemStack stack = item.getItem().copy(); stack.shrink(1);
        if (stack.isEmpty()) item.discard(); else item.setItem(stack);
        CompoundTag pending = new CompoundTag();
        pending.put("Pos", NbtUtils.writeBlockPos(moss));
        pending.putString("Dimension", level.dimension().location().toString());
        pending.putLong("Until", level.getGameTime() + ANSWER_TICKS);
        player.getPersistentData().put(PENDING, pending);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, moss.getX() + 0.5, moss.getY() + 1.1, moss.getZ() + 0.5, 30, 1.2, 0.3, 1.2, 0);
        level.sendParticles(ParticleTypes.ENCHANT, moss.getX() + 0.5, moss.getY() + 1.6, moss.getZ() + 0.5, 60, 0.6, 0.8, 0.6, 0.4);
        level.playSound(null, moss, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, 0.6F);
        PacketDistributor.sendToPlayer(player, new GaiaChallengePromptPayload());
    }

    public static boolean pending(ServerPlayer player) { return player.getPersistentData().contains(PENDING); }

    /** Gives the offered apple back, if there is one. */
    private static void returnPending(ServerPlayer player) {
        if (!player.getPersistentData().contains(PENDING)) return;
        player.getPersistentData().remove(PENDING);
        ItemStack apple = new ItemStack(Items.ENCHANTED_GOLDEN_APPLE);
        if (!player.getInventory().add(apple)) player.drop(apple, false);
    }

    /** "Yes" calls Gaia down on the altar; anything else gives the apple back. Returns whether Gaia came. */
    public static boolean answer(ServerPlayer player, boolean accepted) {
        var data = player.getPersistentData();
        if (!data.contains(PENDING)) return false;
        CompoundTag pending = data.getCompound(PENDING);
        ServerLevel level = player.serverLevel();
        BlockPos moss = NbtUtils.readBlockPos(pending, "Pos").orElse(null);
        boolean valid = accepted && player.isAlive() && moss != null && pending.getLong("Until") > level.getGameTime()
                && pending.getString("Dimension").equals(level.dimension().location().toString()) && pattern(level, moss);
        if (!valid) {
            returnPending(player);
            if (accepted) player.displayClientMessage(Component.translatable("message.ucdm.grove_altar_broken").withStyle(ChatFormatting.DARK_GREEN), true);
            return false;
        }
        if (activeGaia(player) != null) {
            returnPending(player);
            player.displayClientMessage(Component.translatable("message.ucdm.grove_altar_busy").withStyle(ChatFormatting.DARK_GREEN), true);
            return false;
        }
        data.remove(PENDING);   // the apple is spent
        wither(level, moss);
        return descend(player, level, moss);
    }

    private static MaterNaturaGaiaEntity activeGaia(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.hasUUID(GAIA)) return null;
        for (ServerLevel dimension : player.getServer().getAllLevels())
            if (dimension.getEntity(data.getUUID(GAIA)) instanceof MaterNaturaGaiaEntity gaia && gaia.isAlive()) return gaia;
        return null;
    }

    /** The saplings wither into dead bushes and the moss dies back to dirt. */
    private static void wither(ServerLevel level, BlockPos moss) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pos = moss.relative(side);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos)), pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 20, 0.25, 0.3, 0.25, 0.05);
            level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.2, 0.3, 0.2, 0.01);
            level.setBlock(pos, Blocks.DEAD_BUSH.defaultBlockState(), 3);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState()), moss.getX() + 0.5, moss.getY() + 1, moss.getZ() + 0.5, 40, 0.4, 0.1, 0.4, 0.1);
        level.setBlock(moss, Blocks.DIRT.defaultBlockState(), 3);
        level.playSound(null, moss, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 1.5F, 0.5F);
        level.playSound(null, moss, SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 1.0F, 0.5F);
    }

    /** Gaia appears high above the altar, in a column of spores and leaves, and descends on the challenger. */
    private static boolean descend(ServerPlayer player, ServerLevel level, BlockPos moss) {
        var gaia = UCDM.GAIA.get().create(level); if (gaia == null) return false;
        for (int attempt = 0; attempt < 17; attempt++) {
            double angle = attempt * Math.PI / 8, reach = attempt == 0 ? 0 : 10;
            int x = (int) Math.floor(moss.getX() + 0.5 + Math.cos(angle) * reach), z = (int) Math.floor(moss.getZ() + 0.5 + Math.sin(angle) * reach);
            double y = Math.min(level.getMaxBuildHeight() - gaia.getBbHeight() - 1,
                    Math.max(moss.getY() + 48, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 24));
            gaia.setPos(x + 0.5, y, z + 0.5);
            if (!level.noCollision(gaia)) continue;
            gaia.beginJudgment(player);
            if (!level.addFreshEntity(gaia)) return false;
            player.getPersistentData().putUUID(GAIA, gaia.getUUID());
            for (int step = 0; step <= 24; step++) {
                double h = moss.getY() + 1 + (y - moss.getY()) * step / 24;
                level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, moss.getX() + 0.5, h, moss.getZ() + 0.5, 6, 0.6, 0.6, 0.6, 0);
                level.sendParticles(ParticleTypes.CHERRY_LEAVES, moss.getX() + 0.5, h, moss.getZ() + 0.5, 3, 1.2, 0.6, 1.2, 0);
            }
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x + 0.5, y + gaia.getBbHeight() / 2, z + 0.5, 120, 4, 4, 4, 0);
            level.playSound(null, moss, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 3.0F, 0.6F);
            level.playSound(null, moss, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0F, 0.5F);
            player.connection.send(new ClientboundSetTitlesAnimationPacket(20, 120, 40));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.gaia_judgment_subtitle").withStyle(ChatFormatting.DARK_GREEN)));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.gaia_judgment_title").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)));
            player.sendSystemMessage(Component.translatable("message.ucdm.gaia_judgment_warning").withStyle(ChatFormatting.DARK_GREEN));
            return true;
        }
        return false;
    }

    /** Someone who left the game with the question open gets the apple back when they return. */
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) returnPending(player);
    }

    /** Players who die with the question open also keep the apple (it comes back on respawn). */
    public static void clone(PlayerEvent.Clone event) {
        if (event.getOriginal().getPersistentData().contains(PENDING) && event.getEntity() instanceof ServerPlayer player) {
            player.getPersistentData().put(PENDING, event.getOriginal().getPersistentData().getCompound(PENDING));
            returnPending(player);
        }
    }

}
