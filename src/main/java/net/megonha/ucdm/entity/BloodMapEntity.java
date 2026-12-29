package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Astral Map: veins of black blood run through the ground from star to star and, a second and a half later, burst upwards. Between them there is nothing to fear. */
public class BloodMapEntity extends ScathraxSpellEntity {
    private static final EntityDataAccessor<Integer> SKY = SynchedEntityData.defineId(BloodMapEntity.class, EntityDataSerializers.INT);
    /** How far it spreads, and how far from the middle of a vein it hurts. */
    public static final double RADIUS = 8, VEIN = 0.55;
    /** Ticks the veins take to run all the way, when they burst, and how long their thorns stand. */
    public static final int DRAWN = 12, BURST = 21, STAND = 14, FADE = 8;
    /** His constellations: a chalice, a rapier and a bat. Stars first, then which of them each vein joins. Every one of them crosses the middle. */
    private static final double[][][] STARS = {
            {{-0.75, 0.85}, {0.75, 0.85}, {0.5, 0.25}, {0, -0.02}, {-0.5, 0.25}, {0, -0.65}, {-0.55, -0.95}, {0.55, -0.95}},
            {{0, 1}, {0, 0.38}, {-0.65, 0.38}, {0.65, 0.38}, {0, -1}, {-0.4, 0.8}, {0.4, 0.8}},
            {{-1, 0.35}, {-0.6, 0.8}, {-0.3, 0.3}, {0, 0.6}, {0.3, 0.3}, {0.6, 0.8}, {1, 0.35}, {0.45, -0.35}, {0, -0.9}, {-0.45, -0.35}}};
    private static final int[][][] VEINS = {{{3, 2}, {3, 4}, {3, 5}, {2, 1}, {4, 0}, {5, 6}, {5, 7}, {0, 1}}, {{1, 4}, {1, 2}, {1, 3}, {1, 0}, {2, 5}, {3, 6}, {5, 0}, {6, 0}},
            {{3, 8}, {3, 2}, {3, 4}, {8, 9}, {8, 7}, {2, 1}, {4, 5}, {9, 0}, {7, 6}, {1, 0}, {5, 6}}};
    public BloodMapEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(SKY, 0); }
    void sky(int constellation, int degrees) { entityData.set(SKY, constellation % STARS.length * 1000 + Math.floorMod(degrees, 360)); }

    /** Its veins on the ground, from its own middle: x and z of one end and of the other. They are in the order they are drawn. */
    public double[][] veins() {
        int which = entityData.get(SKY) / 1000; double turn = Math.toRadians(entityData.get(SKY) % 1000), cos = Math.cos(turn) * RADIUS, sin = Math.sin(turn) * RADIUS;
        double[][] stars = STARS[which], out = new double[VEINS[which].length][];
        for (int i = 0; i < out.length; i++) { double[] a = stars[VEINS[which][i][0]], b = stars[VEINS[which][i][1]]; out[i] = new double[]{a[0] * cos - a[1] * sin, a[0] * sin + a[1] * cos, b[0] * cos - b[1] * sin, b[0] * sin + b[1] * cos}; }
        return out;
    }
    /** How far that place is from the nearest vein. */
    double toVein(double x, double z) {
        double nearest = Double.MAX_VALUE; x -= getX(); z -= getZ();
        for (double[] v : veins()) {
            double dx = v[2] - v[0], dz = v[3] - v[1], u = Math.clamp(((x - v[0]) * dx + (z - v[1]) * dz) / (dx * dx + dz * dz), 0, 1);
            nearest = Math.min(nearest, Math.hypot(x - v[0] - dx * u, z - v[1] - dz * u));
        }
        return nearest;
    }
    @Override protected void act(ServerLevel server) {
        if (tickCount == 1) server.playSound(null, getX(), getY(), getZ(), UCDM.SCATHRAX_PORTAL.get(), getSoundSource(), 3, 1.3F);
        if (tickCount < BURST && tickCount % 8 == 0) server.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, getSoundSource(), 2, 0.9F + tickCount * 0.025F);
        if (tickCount != BURST) return;
        server.playSound(null, getX(), getY(), getZ(), UCDM.SCATHRAX_SPIKE.get(), getSoundSource(), 4, 0.8F);
        for (double[] v : veins()) for (double u = 0.08; u < 1; u += 0.14) { double x = getX() + v[0] + (v[2] - v[0]) * u, z = getZ() + v[1] + (v[3] - v[1]) * u; server.sendParticles(BloodPoolEntity.BLACK_BLOOD, x, getY() + ground(x, z) + 0.4, z, 2, 0.15, 0.4, 0.15, 0.05); }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS + 2, 4, RADIUS + 2), this::prey)) {
            double feet = victim.getY() - getY() - ground(victim.getX(), victim.getZ());
            if (feet > 1.6 || feet < -2 || toVein(victim.getX(), victim.getZ()) > VEIN + victim.getBbWidth() / 4) continue;
            victim.invulnerableTime = 0; if (caster.harm(victim, ScathraxEntity.skill("astral_map"))) { victim.push(0, 0.45, 0); victim.hurtMarked = true; }
        }
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(RADIUS, 3, RADIUS); }
}
