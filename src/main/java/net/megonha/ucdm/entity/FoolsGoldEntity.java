package net.megonha.ucdm.entity;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Fool's Gold: a heap of coins that blows up when someone steps on it, or when anything hits it: an arrow does it from afar. */
public class FoolsGoldEntity extends PenasydSpellEntity {
    /** How near sets it off, and how far it hurts. */
    static final double STEP = 1.1, BLAST = 2.2;
    /** Ticks it flies from his hands, and those it needs on the ground before it is ready. */
    public static final int FLIGHT = 12, ARMED = 24, LASTS = 260;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    public FoolsGoldEntity(EntityType<?> type, Level level) { super(type, level); }
    static void toss(ServerLevel server, PenasydEntity penasyd, Vec3 from, Vec3 to) {
        FoolsGoldEntity heap = cast(server, net.megonha.ucdm.UCDM.FOOLS_GOLD.get(), penasyd, from, LASTS); if (heap != null) { heap.from = from; heap.to = to; }
    }
    @Override protected void act(ServerLevel server) {
        if (tickCount <= FLIGHT) {
            double u = tickCount / (double) FLIGHT; Vec3 at = from.lerp(to, u).add(0, 2.2 * Math.sin(u * Math.PI), 0); setPos(at.x, at.y, at.z);
            if (tickCount == FLIGHT) { server.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_FALL, getSoundSource(), 1.4F, 1.5F); server.sendParticles(LightAreaEffects.GOLD, getX(), getY() + 0.2, getZ(), 6, 0.3, 0.1, 0.3, 0.02); }
            return;
        }
        if (tickCount % 24 == 0) server.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 0.5, getZ(), 1, 0.3, 0.1, 0.3, 0);
        if (tickCount < ARMED) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1), this::prey))
            if (victim.position().subtract(position()).horizontalDistance() <= STEP + victim.getBbWidth() / 2 - 0.3 && Math.abs(victim.getY() - getY()) < 1) { burst(server); return; }
    }
    void burst(ServerLevel server) {
        if (isRemoved()) return;
        discard();
        server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GOLD_NUGGET)), getX(), getY() + 0.3, getZ(), 30, 0.3, 0.2, 0.3, 0.25);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 1.6F, 1.3F);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST), this::prey)) {
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
            if (away.length() > BLAST + victim.getBbWidth() / 2 || !caster.wound(victim, "fools_gold")) continue;
            away = away.lengthSqr() < 0.01 ? Vec3.ZERO : away.normalize().scale(0.45); victim.push(away.x, 0.35, away.z); victim.hurtMarked = true;
        }
    }
    @Override public boolean isPickable() { return !isRemoved() && tickCount > FLIGHT; }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || tickCount <= FLIGHT || caster == null || source.getEntity() == caster) return false;
        burst(server); return true;
    }
    public float spin() { return Mth.positiveModulo(getId() * 67, 360); }
}
