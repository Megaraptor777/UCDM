package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** One of the False Trees: just like him, but its eyes never open; struck, it bursts into spores. */
public class DryoskelDecoyEntity extends DryoskelSpellEntity {
    static final double BURST = 3.6;
    /** Client: the likeness of him it is drawn as (see DryoskelSpellRenderers). */
    public DryoskelEntity likeness;
    public DryoskelDecoyEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void act(ServerLevel server) { if (caster.cast() != DryoskelEntity.FALSE_TREES && tickCount > 2) fall(server); }
    @Override protected void show() { if (likeness == null) likeness = DryoskelEntity.likeness(level()); if (likeness != null) likeness.follow(this); }
    private void fall(ServerLevel server) { bits(server, Blocks.JUNGLE_LEAVES, position().add(0, 6, 0), 120, 1.4, 1.4); bits(server, Blocks.ROOTED_DIRT, position().add(0, 2, 0), 60, 0.6, 1.6); playSound(SoundEvents.AZALEA_LEAVES_BREAK, 3, 0.6F); discard(); }
    @Override public boolean isPickable() { return true; }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || caster == null || amount <= 0 || !foe(source.getEntity())) return false;
        server.sendParticles(DryoskelEntity.VENOM, getX(), getY() + 1.6, getZ(), 120, 1.8, 1.1, 1.8, 0.06); server.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY() + 2, getZ(), 40, 1.8, 1.4, 1.8, 0); playSound(SoundEvents.PUFFER_FISH_BLOW_UP, 3, 0.5F);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(BURST + 1, 3, BURST + 1), v -> prey(v) && Math.hypot(v.getX() - getX(), v.getZ() - getZ()) <= BURST + v.getBbWidth() / 2)) { victim.invulnerableTime = 0; caster.harm(victim, caster.skill("false_tree")); }
        fall(server); return true;
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(3); }
}
