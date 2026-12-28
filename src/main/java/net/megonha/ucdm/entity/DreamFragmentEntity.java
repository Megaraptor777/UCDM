package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A Dream Fragment: one of the three white lights hidden in the Enigmatic Nightmare. Whoever touches all three wakes up. */
public class DreamFragmentEntity extends KakarekoSpellEntity {
    public static final int COUNT = 3;
    @javax.annotation.Nullable UUID dreamer;
    public DreamFragmentEntity(EntityType<?> type, Level level) { super(type, level); }

    /** One in each third of the arena, away from where the two of them arrive. */
    static void scatter(KakarekoEntity kakareko, ServerLevel nightmare, BlockPos center, UUID dreamer) {
        double phase = kakareko.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < COUNT; i++) {
            double angle = phase + i * Math.PI * 2 / COUNT + (kakareko.getRandom().nextDouble() - 0.5) * 0.9, far = 15 + kakareko.getRandom().nextDouble() * 3.5;
            DreamFragmentEntity light = cast(UCDM.DREAM_FRAGMENT.get(), kakareko, Vec3.atBottomCenterOf(center).add(Math.cos(angle) * far, 0.9, Math.sin(angle) * far), 0, KakarekoEntity.NIGHTMARE_DURATION + 20);
            light.dreamer = dreamer; nightmare.addFreshEntity(light);
        }
    }
    @Override protected void act(ServerLevel server) {
        if (tickCount % 7 == 0) server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.4, getZ(), 1, 0.25, 0.3, 0.25, 0.01);
        if (tickCount % 40 == 7) server.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, getSoundSource(), 1.6F, 1.2F);
        for (ServerPlayer player : server.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(0.5), player -> player.isAlive() && player.getUUID().equals(dreamer))) {
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, getSoundSource(), 2, 1);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_LEVELUP, getSoundSource(), 0.8F, 1.4F);
            server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.4, getZ(), 30, 0.2, 0.3, 0.2, 0.12);
            discard(); caster.fragmentFound(player); return;
        }
    }
}
