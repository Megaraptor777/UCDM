package net.megonha.ucdm.ritual;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BossCategory;
import net.megonha.ucdm.entity.BossMovement;
import net.megonha.ucdm.entity.DryoskelEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Dryoskel's summoning, the hunted jungle: a player who kills monsters in a jungle is stealing the
 * Demon of the Deadly Jungle's prey. At the twentieth (configurable) it rises out of the ground beside them.
 */
public final class DryoskelCall {
    public static final String KILLS = "UcdmPoisonedJungleKills";   // the old name, kept so counts in progress survive
    private DryoskelCall() { }

    /** A monster (never a boss) dying in a jungle, at any hour. */
    public static boolean counts(LivingEntity victim) {
        return victim instanceof Enemy && BossCategory.of(victim) == null
                && victim.level() instanceof ServerLevel level && level.getBiome(victim.blockPosition()).is(BiomeTags.IS_JUNGLE);
    }
    public static void killed(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator() && counts(event.getEntity())) record(player);
    }
    /** One more stolen prey; at the last one Dryoskel comes (or the next time there is room around the player). */
    public static void record(ServerPlayer player) {
        var data = player.getPersistentData();
        data.putInt(KILLS, data.getInt(KILLS) + 1);
        trySummon(player);
    }
    public static void playerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) trySummon(player);
    }
    static void trySummon(ServerPlayer player) {
        if (player.getPersistentData().getInt(KILLS) < (int) Config.number(Config.DRYOSKEL_JUNGLE_KILLS) || player.isCreative() || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(DryoskelEntity.class, player.getBoundingBox().inflate(128)).isEmpty()) return;
        DryoskelEntity boss = UCDM.DRYOSKEL.get().create(level);
        if (boss == null) return;
        Vec3 spot = null;
        for (int attempt = 0; attempt < 12 && spot == null; attempt++) {
            double angle = player.getRandom().nextDouble() * Math.PI * 2, distance = 6 + player.getRandom().nextDouble() * 5;
            spot = BossMovement.nearbyLanding(level, boss, player.position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
        }
        if (spot == null) return;   // no room yet; try again on a later tick
        player.getPersistentData().putInt(KILLS, 0);
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - spot.z, player.getX() - spot.x)) - 90;
        boss.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        level.addFreshEntity(boss);
        boss.setTarget(player);
        rise(level, spot);
        announce(player, level, spot);
    }
    /** It tears out of the ground: earth, roots and leaves bursting up, a cloud of venom and a ring of vines. */
    private static void rise(ServerLevel level, Vec3 spot) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), spot.x, spot.y + 0.3, spot.z, 80, 1.5, 0.4, 1.5, 0.25);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), spot.x, spot.y + 2, spot.z, 60, 1.5, 1.5, 1.5, 0.2);
        level.sendParticles(ParticleTypes.ITEM_SLIME, spot.x, spot.y + 1, spot.z, 40, 1.2, 1, 1.2, 0.1);
        level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, spot.x, spot.y + 2, spot.z, 40, 3, 2, 3, 0);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            BlockPos ring = BlockPos.containing(spot.x + Math.cos(a) * 3, spot.y, spot.z + Math.sin(a) * 3);
            level.sendParticles(ParticleTypes.COMPOSTER, ring.getX() + 0.5, ring.getY() + 0.5, ring.getZ() + 0.5, 4, 0.2, 0.6, 0.2, 0);
        }
    }
    private static void announce(ServerPlayer player, ServerLevel level, Vec3 spot) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.dryoskel.subtitle").withStyle(ChatFormatting.GREEN)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.dryoskel.title").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.dryoskel.chat").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.ITALIC));
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4, 0.7F);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 4, 0.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5F, 0.6F);
    }
}
