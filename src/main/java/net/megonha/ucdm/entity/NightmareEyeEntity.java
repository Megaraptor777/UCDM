package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * One of the Eyes in the Dark: six open around its prey and fire one at a time, a second apart. The one about to fire stares at
 * them and then holds its aim for a moment, which is the time to step out of it; one blow bursts any of them.
 */
public class NightmareEyeEntity extends KakarekoSpellEntity {
    private static final EntityDataAccessor<Integer> FIRES = SynchedEntityData.defineId(NightmareEyeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(NightmareEyeEntity.class, EntityDataSerializers.VECTOR3);
    public static final int COUNT = 6, FIRST = 24, EVERY = 20;
    /** Ticks before the shot when it starts to stare, and when it stops following its prey; and those it takes to close after it. */
    public static final int STARE = 14, LOCK = 6, CLOSE = 10;
    static final double RADIUS = 6, RANGE = 20;
    @javax.annotation.Nullable private LivingEntity target;
    private Vec3 locked = Vec3.ZERO;
    public NightmareEyeEntity(EntityType<?> type, Level level) { super(type, level); }

    /** Opens the six around that prey, each where it has a clear view of them. */
    static void open(KakarekoEntity kakareko, ServerLevel server, LivingEntity prey) {
        Vec3 middle = prey.getBoundingBox().getCenter(); double phase = kakareko.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < COUNT; i++) {
            // one side and then the other, so that the shots do not simply go round
            double a = phase + (i * 5 % COUNT + (i % 2) * 0.5) * Math.PI * 2 / COUNT; Vec3 at = middle.add(Math.cos(a) * RADIUS, 0.9 + (i % 3) * 0.8, Math.sin(a) * RADIUS);
            var wall = server.clip(new ClipContext(middle, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, prey));
            if (wall.getType() != HitResult.Type.MISS) at = wall.getLocation().add(middle.subtract(at).normalize().scale(0.8));
            int fires = FIRST + i * EVERY;
            NightmareEyeEntity eye = cast(UCDM.NIGHTMARE_EYE.get(), kakareko, at.subtract(0, 0.45, 0), 0, fires + CLOSE);
            eye.target = prey; eye.entityData.set(FIRES, fires); eye.look(prey);
            server.addFreshEntity(eye);
            server.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 12, 0.25, 0.25, 0.25, 0.01);
        }
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(FIRES, 1000); builder.define(AIM, new Vector3f()); }
    /** The tick of its life in which it fires. */
    public int fires() { return entityData.get(FIRES); }
    /** What it looks at. */
    public Vec3 aim() { return new Vec3(entityData.get(AIM)); }
    public Vec3 pupil() { return getBoundingBox().getCenter(); }
    private void look(LivingEntity prey) { Vec3 at = prey.getBoundingBox().getCenter(); entityData.set(AIM, at.toVector3f()); }

    @Override protected void act(ServerLevel server) {
        if (target == null || !target.isAlive() || target.level() != server) { discard(); return; }
        int left = fires() - tickCount;
        if (left > LOCK) look(target);
        if (left == STARE) server.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, getSoundSource(), 1.8F, 0.5F);
        if (left != 0) return;
        Vec3 from = pupil(), way = aim().subtract(from).normalize();
        Vec3 end = server.clip(new ClipContext(from, from.add(way.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), this::prey))
            if (victim.getBoundingBox().inflate(0.15).clip(from, end).isPresent()) EnergyBeams.hit(caster, victim, from, KakarekoEntity.skill("night_eye") * caster.power(), 0);
        entityData.set(AIM, end.toVector3f());
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, getSoundSource(), 1.6F, 1.5F);
    }
    @Override public boolean isPickable() { return isAlive(); }
    @Override public float getPickRadius() { return 0.25F; }
    /** One blow bursts it. */
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || !(source.getEntity() instanceof LivingEntity by) || by instanceof KakarekoEntity) return false;
        Vec3 at = pupil();
        server.sendParticles(new DustParticleOptions(new Vector3f(0.75F, 0.03F, 0.03F), 1.4F), at.x, at.y, at.z, 24, 0.25, 0.25, 0.25, 0);
        server.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 10, 0.15, 0.15, 0.15, 0.06);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_BLOCK_BREAK, getSoundSource(), 1.8F, 0.7F);
        discard(); return true;
    }
}
