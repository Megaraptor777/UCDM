package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Lushfiend's two links to the world: the Call of Monstrous Nature (creatures under its control hunt its target) and
 * its summoning, by whoever cuts the Dormant Bloom, the giant flower of the lush caves ({@link net.megonha.ucdm.block.DormantBloomBlock}).
 */
public final class LushfiendCall {
    static final String TARGET = "UcdmLushCallTarget", UNTIL = "UcdmLushCallUntil";
    private LushfiendCall() { }

    static void command(Mob mob, LushfiendEntity caller, LivingEntity target, int ticks) {
        mob.getPersistentData().putUUID(TARGET, target.getUUID());
        mob.getPersistentData().putLong(UNTIL, caller.level().getGameTime() + ticks);
        mob.setTarget(target);
    }
    public static boolean controlled(Mob mob) { return mob.getPersistentData().getLong(UNTIL) > mob.level().getGameTime(); }

    /** While they are his he neither hunts them nor strikes them, whatever they did to him before. */
    static boolean serves(LivingEntity creature, @Nullable Entity master) { return master instanceof LushfiendEntity && creature instanceof Mob mob && controlled(mob); }
    /** Nor do they take any harm that comes from him, like the shards of a rock. */
    public static void friendlyFire(LivingIncomingDamageEvent event) {
        if (serves(event.getEntity(), event.getSource().getEntity())) event.setCanceled(true);
    }

    /** The flower on its head is gone: the creature is its own again. */
    static void free(Mob mob) {
        mob.getPersistentData().remove(TARGET); mob.getPersistentData().remove(UNTIL);
        mob.setTarget(null); mob.getNavigation().stop();
        if (mob.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getEyeY() + 0.6, mob.getZ(), 4, 0.3, 0.2, 0.3, 0);
    }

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
    /**
     * The Dormant Bloom was his mane: cut it and he rises right there, the flower back around his neck. Returns whether he did
     * (not with another Lushfiend within 128 blocks, nor for a player who has yet to beat what comes before him).
     */
    public static boolean awaken(ServerPlayer player, ServerLevel level, BlockPos flower) {
        if (!level.getEntitiesOfClass(LushfiendEntity.class, new net.minecraft.world.phys.AABB(flower).inflate(128)).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.ucdm.lushfiend.already").withStyle(ChatFormatting.DARK_GREEN), true); return false;
        }
        if (!BossProgression.mayCall(player, UCDM.LUSHFIEND.get())) return false;
        var boss = UCDM.LUSHFIEND.get().create(level); if (boss == null) return false;
        Vec3 spot = Vec3.atBottomCenterOf(flower);
        level.removeBlock(flower, false);
        boss.moveTo(spot.x, spot.y, spot.z, 0, 0);
        level.addFreshEntity(boss);
        boss.beginEmergence(player);
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, spot.x, spot.y + 0.5, spot.z, 80, 1.5, 0.5, 1.5, 0.1);
        announce(player, level, spot);
        return true;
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
