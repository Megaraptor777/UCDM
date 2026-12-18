package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Lushfiend's two links to the world: the Call of Monstrous Nature (creatures under its control hunt its target) and
 * its summoning, which follows the slaughter of ten axolotls by a player standing in a lush cave.
 */
public final class LushfiendCall {
    static final String TARGET = "UcdmLushCallTarget", UNTIL = "UcdmLushCallUntil", KILLS = "UcdmAxolotlKills";
    private LushfiendCall() { }

    static void command(Mob mob, LushfiendEntity caller, LivingEntity target, int ticks) {
        mob.getPersistentData().putUUID(TARGET, target.getUUID());
        mob.getPersistentData().putLong(UNTIL, caller.level().getGameTime() + ticks);
        mob.setTarget(target);
    }
    public static boolean controlled(Mob mob) { return mob.getPersistentData().getLong(UNTIL) > mob.level().getGameTime(); }

    /** Controlled creatures chase the target and strike it, even passive animals (with at least 4 damage). */
    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        var data = mob.getPersistentData();
        if (!data.hasUUID(TARGET)) return;
        var entity = level.getEntity(data.getUUID(TARGET));
        if (!mob.isAlive() || !(entity instanceof LivingEntity target) || !target.isAlive() || level.getGameTime() >= data.getLong(UNTIL)
                || target instanceof ServerPlayer player && (player.isCreative() || player.isSpectator())) {
            if (mob.getTarget() == entity) { mob.setTarget(null); mob.getNavigation().stop(); }
            data.remove(TARGET); data.remove(UNTIL); return;
        }
        mob.setTarget(target);
        mob.getLookControl().setLookAt(target, 30, 30);
        if (level.getGameTime() % 10 == 0) mob.getNavigation().moveTo(target, 1.3);
        if (level.getGameTime() % 40 == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getEyeY() + 0.4, mob.getZ(), 2, 0.2, 0.2, 0.2, 0);
        if (level.getGameTime() % 20 == 0 && mob.distanceToSqr(target) <= 9 && mob.hasLineOfSight(target)) {
            if (mob instanceof Monster) mob.doHurtTarget(target);
            else target.hurt(mob.damageSources().mobAttack(mob), mob.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 4 : (float) Math.max(4, mob.getAttributeValue(Attributes.ATTACK_DAMAGE)));
        }
    }

    // --- Summoning ---
    /** Every axolotl a player kills is remembered. */
    public static void axolotlKilled(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Axolotl) || !(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        var data = player.getPersistentData(); data.putInt(KILLS, data.getInt(KILLS) + 1);
        trySummon(player);
    }
    public static void playerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) trySummon(player);
    }
    /** After ten axolotl kills, the next time the player is in a lush cave, Lushfiend claws its way out of the ground. */
    static void trySummon(ServerPlayer player) {
        int needed = (int) Config.number(Config.LUSHFIEND_AXOLOTL_KILLS);
        if (player.getPersistentData().getInt(KILLS) < needed || player.isCreative() || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();
        if (!level.getBiome(player.blockPosition()).is(Biomes.LUSH_CAVES)) return;
        if (!level.getEntitiesOfClass(LushfiendEntity.class, player.getBoundingBox().inflate(128)).isEmpty()) return;
        if (!BossProgression.mayCall(player, UCDM.LUSHFIEND.get())) return;
        var boss = UCDM.LUSHFIEND.get().create(level); if (boss == null) return;
        Vec3 spot = null;
        for (int attempt = 0; attempt < 12 && spot == null; attempt++) {
            double angle = player.getRandom().nextDouble() * Math.PI * 2, distance = 7 + player.getRandom().nextDouble() * 5;
            spot = BossMovement.nearbyLanding(level, boss, player.position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
        }
        if (spot == null) return;   // no room yet; try again on a later tick
        player.getPersistentData().putInt(KILLS, 0);
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - spot.z, player.getX() - spot.x)) - 90;
        boss.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        level.addFreshEntity(boss);
        boss.beginEmergence(player);
        announce(player, level, spot);
    }
    private static void announce(ServerPlayer player, ServerLevel level, Vec3 spot) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.lushfiend.subtitle").withStyle(ChatFormatting.DARK_GREEN)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.lushfiend.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.lushfiend.chat").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.ITALIC));
        // A wrong-sounding chorus: everything pitched to the floor and layered.
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4, 0.5F);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 4, 0.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5F, 0.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.HOSTILE, 2, 0.5F);
        level.playSound(null, spot.x, spot.y, spot.z, UCDM.LUSHFIEND_AMBIENT.get(), SoundSource.HOSTILE, 5, 0.6F);
    }
}
