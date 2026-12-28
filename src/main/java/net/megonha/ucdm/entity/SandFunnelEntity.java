package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Sand Funnel: the ground turns and slides towards its middle for five seconds. Who gets there is crushed once and spat out;
 * whoever runs outwards leaves it, for it pulls a little less than they run. No block of the world is touched.
 */
public class SandFunnelEntity extends PenasydSpellEntity {
    public static final double RADIUS = 6, MIDDLE = 1.2;
    /** Ticks of warning before it pulls, how long it does, and how long it takes to close. */
    public static final int WARNING = 20, PULLS = 100, CLOSE = 10;
    private final Set<LivingEntity> crushed = new HashSet<>();
    public SandFunnelEntity(EntityType<?> type, Level level) { super(type, level); }

    public boolean pulling() { return tickCount >= WARNING && tickCount < WARNING + PULLS; }
    /** What it adds to the motion of someone on the ground there in a tick: more, the nearer to the middle. */
    Vec3 pull(LivingEntity victim) {
        Vec3 to = position().subtract(victim.position()).multiply(1, 0, 1); double far = to.length();
        if (!pulling() || !victim.onGround() || far > RADIUS || far < 0.3 || Math.abs(victim.getY() - getY()) > 2.5) return Vec3.ZERO;
        return to.scale((0.06 + 0.035 * (1 - far / RADIUS)) / far);
    }
    @Override protected void act(ServerLevel server) {
        if (tickCount % 10 == 1 && tickCount < WARNING + PULLS) server.playSound(null, getX(), getY(), getZ(), tickCount < WARNING ? SoundEvents.SAND_STEP : SoundEvents.SAND_FALL, getSoundSource(), 3, 0.45F);
        if (tickCount % 3 == 0) { double a = random.nextDouble() * Math.PI * 2, r = RADIUS * (0.35 + 0.65 * random.nextDouble()), x = getX() + Math.cos(a) * r, z = getZ() + Math.sin(a) * r; sand(server, x, getY() + ground(x, z) + 0.1, z, 3, 0.4, 0.05, 0.05); }
        if (!pulling()) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS, 2.5, RADIUS), this::prey)) {
            if (!(victim instanceof Player)) victim.setDeltaMovement(victim.getDeltaMovement().add(pull(victim)));   // players are pulled on their own client: see show()
            if (victim.position().subtract(position()).horizontalDistance() > MIDDLE || !victim.onGround() || !crushed.add(victim)) continue;
            caster.wound(victim, "sand_funnel");
            Vec3 out = Vec3.directionFromRotation(0, random.nextFloat() * 360); victim.setDeltaMovement(out.x * 1.15, 0.75, out.z * 1.15); victim.hurtMarked = true;
            sand(server, getX(), getY() + 0.4, getZ(), 70, 0.6, 0.4, 0.35); server.playSound(null, getX(), getY(), getZ(), SoundEvents.MACE_SMASH_GROUND, getSoundSource(), 2, 0.6F);
        }
    }
    @Override protected void show() {
        for (Player player : level().players()) if (player.isLocalPlayer() && !player.isCreative() && !player.isSpectator()) player.setDeltaMovement(player.getDeltaMovement().add(pull(player)));
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1, 3, 1); }
}
