package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What the black blood does on its own once Scathrax has let go of it: the map of veins, the tide and its columns, the bats and the thread. */
public abstract class ScathraxSpellEntity extends BossSpellEntity<ScathraxEntity> {
    protected ScathraxSpellEntity(EntityType<?> type, Level level) { super(type, level); }
    @Nullable static <T extends ScathraxSpellEntity> T cast(ServerLevel server, EntityType<T> type, ScathraxEntity scathrax, Vec3 at, int life) { return conjure(server, type, scathrax, at, life); }
    @Override protected boolean prey(LivingEntity victim) { return caster != null && BossTargeting.validVictim(caster, victim); }
}
