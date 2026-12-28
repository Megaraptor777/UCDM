package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What a skill of Penasyd leaves in the world for a while: his web, the sand that sinks or swells, false gold, spears out of the sky and the storm. */
public abstract class PenasydSpellEntity extends BossSpellEntity<PenasydEntity> {
    /** Fine gold dust, for what happens right in front of somebody's eyes. */
    static final net.minecraft.core.particles.DustParticleOptions DUST = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1, 0.82F, 0.2F), 0.8F);
    protected PenasydSpellEntity(EntityType<?> type, Level level) { super(type, level); }
    @Nullable static <T extends PenasydSpellEntity> T cast(ServerLevel server, EntityType<T> type, PenasydEntity penasyd, Vec3 at, int life) { return conjure(server, type, penasyd, at, life); }
    @Override protected boolean prey(LivingEntity victim) { return caster != null && caster.prey(victim); }
    /** Grains of whatever sand he commands. */
    static void sand(ServerLevel server, double x, double y, double z, int amount, double wide, double high, double speed) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), x, y, z, amount, wide, high, wide, speed);
    }
}
