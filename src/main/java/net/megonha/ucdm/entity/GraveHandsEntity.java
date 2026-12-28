package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Hands of the Grave: the ground goes dark under his prey for a second, then the hands of the dead burst out of it. Who
 * is still on the circle is hurt and held where they stand for a moment (they can still strike and block).
 */
public class GraveHandsEntity extends RocketSpellEntity {
    private static final ResourceLocation HELD = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "grave_hands");
    public static final double RADIUS = 1.6;
    /** Ticks of warning, and those the hands take to sink back at the end. */
    public static final int WARNING = 20, SINK = 8;
    private final List<LivingEntity> held = new ArrayList<>();
    public GraveHandsEntity(EntityType<?> type, Level level) { super(type, level); }

    int hold() { return Math.max(1, Math.round(caster.skill("grave_hands_hold") * 20)); }
    @Override protected void act(ServerLevel server) {
        if (tickCount < WARNING) {
            if (tickCount % 3 == 0) server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.1, getZ(), 2, RADIUS * 0.4, 0.02, RADIUS * 0.4, 0.005);
            if (tickCount == 8) server.playSound(null, getX(), getY(), getZ(), SoundEvents.ROOTED_DIRT_BREAK, getSoundSource(), 1.6F, 0.5F);
            return;
        }
        if (tickCount == WARNING) {
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.ROOTED_DIRT_BREAK, getSoundSource(), 2, 0.7F);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE.value(), getSoundSource(), 2, 0.6F);
            server.sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.3, getZ(), 14, RADIUS * 0.4, 0.2, RADIUS * 0.4, 0.04);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS + 0.4, 1.1, RADIUS + 0.4), this::prey))
                if (victim.position().subtract(position()).horizontalDistance() <= RADIUS + victim.getBbWidth() * 0.4 && victim.getY() - getY() < 0.6
                        && victim.hurt(damageSources().mobAttack(caster), caster.skill("grave_hands"))) hold(victim);
        }
        if (tickCount >= WARNING + hold()) letGo();
        else for (LivingEntity victim : List.copyOf(held)) if (!victim.isAlive() || victim.distanceTo(this) > RADIUS + 2) { release(victim); held.remove(victim); }   // a pearl gets them out
    }
    private static AttributeInstance[] legs(LivingEntity victim) {
        return new AttributeInstance[]{victim.getAttribute(Attributes.MOVEMENT_SPEED), victim.getAttribute(Attributes.JUMP_STRENGTH), victim.getAttribute(Attributes.FLYING_SPEED)};
    }
    private void hold(LivingEntity victim) {
        held.add(victim);
        for (AttributeInstance attribute : legs(victim)) if (attribute != null) attribute.addOrUpdateTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        victim.setDeltaMovement(0, Math.min(0, victim.getDeltaMovement().y), 0); victim.hurtMarked = true;
    }
    private static void release(LivingEntity victim) { for (AttributeInstance attribute : legs(victim)) if (attribute != null) attribute.removeModifier(HELD); }
    public static boolean holds(LivingEntity victim) { var speed = victim.getAttribute(Attributes.MOVEMENT_SPEED); return speed != null && speed.hasModifier(HELD); }
    private void letGo() { held.forEach(GraveHandsEntity::release); held.clear(); }
    @Override public void remove(RemovalReason reason) { letGo(); super.remove(reason); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1, 1.5, 1); }
}
