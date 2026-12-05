package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BossMovement;
import net.megonha.ucdm.entity.LightAreaEffects;
import net.megonha.ucdm.network.GoldChallengePromptPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class GoldRitual {
    public static final String SHINY = "UcdmGoldenHusk";
    private static final String PENDING = "UcdmGoldChallengeUntil", DIMENSION = "UcdmGoldChallengeDimension";
    private GoldRitual() { }
    public static void spawn(FinalizeSpawnEvent event) {
        if (event.isSpawnCancelled() || !(event.getEntity() instanceof Husk husk)) return;
        if ((event.getSpawnType() == MobSpawnType.NATURAL || event.getSpawnType() == MobSpawnType.CHUNK_GENERATION)
                && husk.getRandom().nextInt(100) == 0) mark(husk);
    }
    public static void mark(Husk husk) { husk.getPersistentData().putBoolean(SHINY, true); husk.setGlowingTag(true); }
    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Husk husk) || !(husk.level() instanceof ServerLevel level)
                || !husk.isAlive() || !husk.getPersistentData().getBoolean(SHINY)) return;
        husk.setGlowingTag(true);
        if (husk.tickCount % 5 == 0) {
            level.sendParticles(LightAreaEffects.GOLD, husk.getX(), husk.getY() + 1, husk.getZ(), 6, 0.5, 0.8, 0.5, 0.02);
            level.sendParticles(ParticleTypes.END_ROD, husk.getX(), husk.getY() + 1, husk.getZ(), 2, 0.5, 0.8, 0.5, 0.01);
        }
    }
    public static void killed(LivingDeathEvent event) {
        if (event.getEntity() instanceof Husk husk && husk.getPersistentData().getBoolean(SHINY)
                && event.getSource().getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) openChallenge(player);
    }
    public static void openChallenge(ServerPlayer player) {
        // The challenges are mutually exclusive so an old screen cannot summon the wrong boss.
        player.getPersistentData().remove("UcdmRustChallengeUntil");
        player.getPersistentData().putLong(PENDING, player.serverLevel().getGameTime() + 6000);
        player.getPersistentData().putString(DIMENSION, player.level().dimension().location().toString());
        PacketDistributor.sendToPlayer(player, new GoldChallengePromptPayload());
    }
    public static boolean answer(ServerPlayer player, boolean accepted) {
        var data = player.getPersistentData(); long expires = data.getLong(PENDING);
        String dimension = data.getString(DIMENSION); data.remove(PENDING); data.remove(DIMENSION);
        ServerLevel level = player.serverLevel();
        if (!accepted || !player.isAlive() || expires <= level.getGameTime() || !dimension.equals(level.dimension().location().toString())) return false;
        var boss = UCDM.PENASYD.get().create(level); if (boss == null) return false;
        // Search outward for real sand, keeping the original terrain intact.
        for (int radius = 8; radius <= 32; radius += 4) for (int i = 0; i < 32; i++) {
            double angle = Math.toRadians(player.getYRot()) + i * Math.PI / 16;
            Vec3 around = player.position().add(Math.sin(angle) * radius, 0, Math.cos(angle) * radius);
            Vec3 spot = BossMovement.nearbyLanding(level, boss, around); if (spot == null) continue;
            var ground = level.getBlockState(BlockPos.containing(spot).below());
            if (!ground.is(Blocks.SAND) && !ground.is(Blocks.RED_SAND)) continue;
            boss.moveTo(spot.x, spot.y, spot.z, player.getYRot() + 180, 0);
            boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.TRIGGERED, null);
            boss.beginRitualEmergence(player);
            return level.addFreshEntity(boss);
        }
        player.displayClientMessage(Component.translatable("message.ucdm.penasyd_no_sand"), false);
        return false;
    }
}
