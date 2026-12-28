package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Black Tide: blood rises over the ground for ten seconds and burns whoever stands in it. Columns of it harden first, and melt one after another. */
public class BloodTideEntity extends ScathraxSpellEntity {
    public static final double RADIUS = 16;
    /** How high it is seen to come, and how high one's feet have to be to be out of it. */
    public static final double SURFACE = 0.4, DEEP = 0.75;
    /** Ticks it takes to rise, how long it stays, and how long it takes to sink away; and how often it hurts. */
    public static final int GATHER = 40, FLOWS = 200, SINK = 20, EVERY = 10;
    static final int COLUMNS = 6; private static final double RING = 4.6;
    private final List<BloodColumnEntity> columns = new ArrayList<>();
    private int ebb = GATHER + FLOWS;
    public BloodTideEntity(EntityType<?> type, Level level) { super(type, level); }

    /** How much of it there is, 0 to 1. */
    public float level(float partial) { float k = Math.min(1, (tickCount + partial) / GATHER); return k * k * (3 - 2 * k) * (1 - fading(partial, SINK)); }
    boolean flowing() { return tickCount >= GATHER && tickCount < ebb; }
    boolean drowns(LivingEntity victim) { double feet = victim.getY() - getY(); return feet < DEEP && feet > -8 && victim.position().subtract(position()).horizontalDistance() <= RADIUS; }
    List<BloodColumnEntity> columns() { return columns; }
    /** Broken off before its time, it sinks away at once. */
    void recede() { if (tickCount >= ebb) return; ebb = tickCount; live(tickCount + SINK); for (var column : columns) column.melt(); }

    @Override protected void act(ServerLevel server) {
        if (tickCount == 1) { rise(server); server.playSound(null, getX(), getY(), getZ(), UCDM.SCATHRAX_PORTAL.get(), getSoundSource(), 5, 0.4F); }
        if (tickCount % 24 == 2 && tickCount < ebb) server.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.LAVA_AMBIENT, getSoundSource(), 3, 0.5F);
        if (!flowing() || tickCount % EVERY != 0) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS, 9, RADIUS), this::prey)) if (drowns(victim)) caster.scald(victim, "black_tide");
    }
    /** Six columns in a ring, never right where somebody stands; the next one to melt is always beside the last. */
    private void rise(ServerLevel server) {
        double turn = 0, clearest = -1;
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 36 + random.nextDouble() * 0.05, room = 100;
            for (Player player : server.players()) for (int k = 0; k < COLUMNS; k++) room = Math.min(room, player.position().subtract(place(angle, k)).horizontalDistance());
            if (room > clearest) { clearest = room; turn = angle; }
        }
        for (int i = 0; i < COLUMNS; i++) {
            Vec3 at = place(turn, i), floor = KingLurkerEntity.ground(server, at); double tall = getY() + BloodColumnEntity.ABOVE - floor.y;
            if (tall < 0.4 || tall > 6 || !server.noCollision(new AABB(floor, floor).inflate(1, 0, 1).move(0, tall + 0.1, 0).expandTowards(0, 1.8, 0))) continue;   // dry ground already, or no room to stand on it
            var column = cast(server, UCDM.BLOOD_COLUMN.get(), caster, floor, 400); if (column == null) continue;
            column.setup((float) tall, GATHER + 45 + i * (FLOWS - 45) / (COLUMNS - 1)); columns.add(column);
        }
    }
    private Vec3 place(double turn, int i) { double a = turn + i * Math.PI * 2 / COLUMNS; return position().add(Math.cos(a) * RING, 0, Math.sin(a) * RING); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(RADIUS, 1, RADIUS); }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 96 * 96; }
}
