package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** The Hunt: tall grass that comes up all around his prey, with something running in it (see {@link DryoskelBeastEntity}). */
public class DryoskelGrassEntity extends DryoskelSpellEntity {
    public static final int GROW = 20, WITHER = 18, LIFE = 190;
    public static final int RADIUS = 11;
    /** Client: how high the ground is under each blade, measured now and then. */
    public float[] heights; public int measured = -100;
    public DryoskelGrassEntity(EntityType<?> type, Level level) { super(type, level); }
    public float grown(float partial) { float up = Mth.clamp((tickCount + partial) / GROW, 0, 1); return (1 - (1 - up) * (1 - up)) * (1 - fading(partial, WITHER)); }
    @Override protected void act(ServerLevel server) {
        if (tickCount == 1) playSound(SoundEvents.AZALEA_LEAVES_PLACE, 4, 0.4F);
        if (tickCount < GROW && tickCount % 4 == 0) playSound(SoundEvents.GRASS_PLACE, 3, 0.6F);
        if (tickCount == GROW) cast(server, UCDM.DRYOSKEL_BEAST.get(), caster, position(), DryoskelBeastEntity.LIFE);
        if (tickCount > GROW && caster.cast() != DryoskelEntity.HUNT && life() - tickCount > WITHER) live(tickCount + WITHER);   // he was struck down: it is over
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(RADIUS, 4, RADIUS); }
}
