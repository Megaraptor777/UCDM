package net.megonha.ucdm.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** The sand that swells for a second where Penasyd is about to burst out of it. */
public class SandMoundEntity extends PenasydSpellEntity {
    public static final double RADIUS = 2.8;
    /** Ticks it swells, and those it takes to fall back once he is out. */
    public static final int SWELL = 20, FALL = 8;
    public SandMoundEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void act(ServerLevel server) {
        if (tickCount > SWELL) return;
        sand(server, getX(), getY() + 0.3, getZ(), 4 + tickCount / 2, RADIUS * 0.4, 0.15, 0.12);
        if (tickCount % 4 == 1) server.playSound(null, getX(), getY(), getZ(), SoundEvents.SAND_BREAK, getSoundSource(), 1.6F + tickCount * 0.05F, 0.4F + tickCount * 0.01F);
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1, 3, 1); }
}
