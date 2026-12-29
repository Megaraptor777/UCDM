package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** What the jungle does on its own at Dryoskel's word: the mouth, the hungry roots, the noose, the hunt, the maze and the false trees. */
public abstract class DryoskelSpellEntity extends BossSpellEntity<DryoskelEntity> {
    protected DryoskelSpellEntity(EntityType<?> type, Level level) { super(type, level); }
    @Nullable static <T extends DryoskelSpellEntity> T cast(ServerLevel server, EntityType<T> type, DryoskelEntity dryoskel, Vec3 at, int life) { return conjure(server, type, dryoskel, at, life); }
    @Override protected boolean prey(LivingEntity victim) { return caster != null && BossTargeting.validVictim(caster, victim); }
    /** Whether whoever strikes it can break it: anybody but him and his own. */
    protected boolean foe(@Nullable net.minecraft.world.entity.Entity striker) { return striker instanceof LivingEntity living && living != caster && !(caster != null && DryoskelRules.serves(living, caster)); }
    static void bits(ServerLevel server, Block block, Vec3 at, int amount, double wide, double tall) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block.defaultBlockState()), at.x, at.y, at.z, amount, wide, tall, wide, 0.12);
    }
}
