package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Stuck Feet: the ground turns to tar and, as in the dream, whoever runs on it goes nowhere. Only the ground holds them: in the
 * air they are as fast as ever, so a jump or two takes them out.
 */
public class TarPoolEntity extends KakarekoSpellEntity {
    private static final ResourceLocation STUCK = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "nightmare_tar");
    public static final double RADIUS = 3.5;
    /** Ticks it takes to spread, and to dry up at the end. */
    public static final int SPREAD = 8, SINK = 12;
    private final Set<LivingEntity> stuck = new HashSet<>();
    public TarPoolEntity(EntityType<?> type, Level level) { super(type, level); }

    /** How wide it is now. */
    public double radius(float partial) { return RADIUS * Math.min(1, (tickCount + partial) / SPREAD) * (1 - fading(partial, SINK)); }
    public static boolean holds(LivingEntity victim) { var speed = victim.getAttribute(Attributes.MOVEMENT_SPEED); return speed != null && speed.hasModifier(STUCK); }
    @Override protected void act(ServerLevel server) {
        double radius = radius(0); Set<LivingEntity> now = new HashSet<>();
        if (tickCount < life() - SINK) for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(radius, 1.6, radius), this::prey))
            if (victim.onGround() && victim.position().subtract(position()).horizontalDistance() <= radius) now.add(victim);
        stuck.removeIf(victim -> { if (now.contains(victim)) return false; free(victim); return true; });
        for (LivingEntity victim : now) {
            var speed = victim.getAttribute(Attributes.MOVEMENT_SPEED);
            if (!stuck.add(victim) || speed == null) continue;
            speed.addOrUpdateTransientModifier(new AttributeModifier(STUCK, -0.93, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.MUD_STEP, getSoundSource(), 1.4F, 0.5F);
        }
        if (tickCount % 4 == 0) server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.08, getZ(), 2, radius * 0.4, 0.01, radius * 0.4, 0.004);
        if (tickCount % 14 == 5) server.playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_POP, getSoundSource(), 1.2F, 0.4F);
    }
    private static void free(LivingEntity victim) { var speed = victim.getAttribute(Attributes.MOVEMENT_SPEED); if (speed != null) speed.removeModifier(STUCK); }
    @Override public void remove(RemovalReason reason) { stuck.forEach(TarPoolEntity::free); stuck.clear(); super.remove(reason); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1, 2, 1); }
}
