package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.phys.Vec3;

public final class EnergyBeams {
    public static final ResourceKey<DamageType> TYPE = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "energy_beam"));
    public static final TagKey<DamageType> ENERGY = TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "energy_beams"));
    private static final float BEAM_VOLUME = 2.5F;
    private EnergyBeams() { }
    public static DamageSource source(LivingEntity caster) {
        return new DamageSource(caster.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(TYPE), caster);
    }
    public static boolean isBeam(DamageSource source) {
        return source.is(ENERGY) || source.is(TYPE) || source.is(DamageTypes.INDIRECT_MAGIC) && source.getEntity() instanceof Guardian;
    }
    /** Beam hum, edited to last exactly the 80-tick firing window shared by all boss beams. */
    public static void startSound(LivingEntity caster, float pitch) {
        caster.playSound(UCDM.BOSS_BEAM.get(), BEAM_VOLUME, pitch);
    }
    /** Cuts the hum short when a beam is interrupted before its full duration. */
    public static void stopSound(LivingEntity caster) {
        if (!(caster.level() instanceof ServerLevel server)) return;
        var packet = new ClientboundStopSoundPacket(UCDM.BOSS_BEAM.getId(), caster.getSoundSource());
        double range = 16 * BEAM_VOLUME;
        for (var player : server.players()) if (player.distanceToSqr(caster) <= range * range) player.connection.send(packet);
    }
    public static boolean hit(LivingEntity caster, LivingEntity victim, float damage, int fireSeconds) { return hit(caster, victim, caster.getEyePosition(), damage, fireSeconds); }
    /** A beam that comes from there: a shield turned towards it stops it (see {@link Jets}). */
    public static boolean hit(LivingEntity caster, LivingEntity victim, Vec3 from, float damage, int fireSeconds) {
        if (Jets.stopped(victim, from)) return false;
        victim.invulnerableTime = 0;
        boolean hit = victim.hurt(source(caster), damage);
        if (hit && fireSeconds > 0) victim.igniteForSeconds(fireSeconds);
        return hit;
    }
}
