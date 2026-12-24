package net.megonha.ucdm.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** The explosions of Made In Sauron's meteors and fireballs: they spare whom he spares, and leave fire only where mobs may change the world. */
final class SauronBlast {
    private SauronBlast() { }
    static void explode(ServerLevel server, Entity source, @javax.annotation.Nullable Entity caster, Vec3 at, float power) {
        if (power <= 0) return;
        server.explode(source, source.damageSources().explosion(source, caster), new ExplosionDamageCalculator() {
            @Override public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return !(entity instanceof LivingEntity living && caster instanceof MadeInSauronEntity boss) || BossTargeting.validVictim(boss, living);
            }
        }, at, power, EventHooks.canEntityGrief(server, caster), Level.ExplosionInteraction.MOB);
    }
}
