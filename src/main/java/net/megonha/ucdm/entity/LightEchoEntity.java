package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.LightMarkPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Leader's Grace: another Elemental Guardian made of light, called by Monochromatic for a single blow of its own on the
 * place it marked, and gone. The client draws the guardian itself ({@link #figure}), in the colours of light.
 */
public class LightEchoEntity extends Entity {
    public static final int GAIA = 0, PYROTITAN = 1, ELECTRONITE = 2, AEROCOLOSSUS = 3, KINDS = 4;
    /** From its appearance to its blow, and until it is gone. */
    public static final int STRIKE = 26, LIFE = 52;
    /** How far from the mark each one stands, how wide its blow is, and how many ticks its own animation takes to land it. */
    private static final double[] STANDOFF = {9, 7, 12, 26};
    private static final float[] RADIUS = {5, 8, 6, 5};
    private static final int[] WINDUP = {8, 15, 8, 20};
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(LightEchoEntity.class, EntityDataSerializers.INT);
    private MonochromaticEntity owner;
    private Vec3 mark = Vec3.ZERO;
    private int age;
    private LivingEntity figure;

    public LightEchoEntity(EntityType<? extends LightEchoEntity> type, Level level) { super(type, level); setNoGravity(true); noPhysics = true; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(KIND, 0); }
    public int kind() { return entityData.get(KIND); }

    /** Brings the echo of that guardian before {@code mark}, on the side of {@code angle}. */
    static LightEchoEntity call(ServerLevel server, MonochromaticEntity owner, int kind, Vec3 mark, double angle) {
        var echo = UCDM.LIGHT_ECHO.get().create(server); if (echo == null) return null;
        for (int i = 0; i < 8 && !(ticks(server, mark, kind, angle) && ticks(server, mark, kind, angle + Math.PI)); i++) angle += Math.PI / 4;   // never where the world stands still
        echo.owner = owner; echo.mark = mark; echo.entityData.set(KIND, kind);
        Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        echo.moveTo(mark.x + out.x * STANDOFF[kind], mark.y + (kind == AEROCOLOSSUS ? -1.5 : 0), mark.z + out.z * STANDOFF[kind], (float) Math.toDegrees(Math.atan2(-out.z, -out.x)) - 90, 0);
        server.addFreshEntity(echo);
        Vec3 through = mark.subtract(out.scale(STANDOFF[kind]));
        send(server, mark, kind == AEROCOLOSSUS ? new LightMarkPayload(LightMarkPayload.DASH, echo.position().add(0, 2.5, 0), through.add(0, 1, 0), RADIUS[kind], STRIKE)
                : new LightMarkPayload(LightMarkPayload.ECHO, mark, mark, RADIUS[kind], STRIKE));
        server.sendParticles(ParticleTypes.END_ROD, echo.getX(), echo.getY() + 5, echo.getZ(), 60, 2.5, 4, 2.5, 0.05);
        server.playSound(null, echo.getX(), echo.getY(), echo.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3, 1.5F);
        return echo;
    }
    private static boolean ticks(ServerLevel server, Vec3 mark, int kind, double angle) {
        return server.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(mark.add(Math.cos(angle) * STANDOFF[kind], 0, Math.sin(angle) * STANDOFF[kind])));
    }
    private static void send(ServerLevel server, Vec3 at, LightMarkPayload payload) { PacketDistributor.sendToPlayersNear(server, null, at.x, at.y, at.z, 160, payload); }

    @Override public void tick() {
        super.tick(); age++;
        if (level().isClientSide) { tickFigure(); return; }
        ServerLevel server = (ServerLevel) level();
        if (owner == null || !owner.isAlive() || age >= LIFE) { vanish(server); return; }
        int kind = kind();
        if (kind == AEROCOLOSSUS) {   // it flies right through the mark, wings first
            if (age > STRIKE - 4 && age <= STRIKE + 6) {
                Vec3 step = BodyPart.offset(getYRot(), 0, 0, STANDOFF[kind] * 2 / 10); setPos(position().add(step)); hurtMarked = true;
                for (LivingEntity victim : victims(server, new AABB(position(), position()).inflate(RADIUS[kind], 4, RADIUS[kind]))) strike(victim, Config.AEROCOLOSSUS.skill("steel_wings"), step.normalize().scale(1.4));
                server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2, getZ(), 12, 3, 1, 3, 0.05);
            }
            if (age == STRIKE - 4) playSound(UCDM.AEROCOLOSSUS_BLADES.get(), 6, 1);
        } else if (kind == ELECTRONITE) {   // seven bolts from his hands
            if (age >= STRIKE && age < STRIKE + 21 && (age - STRIKE) % 3 == 0) discharge(server, (age - STRIKE) / 3);
        } else if (age == STRIKE) {
            boolean pyro = kind == PYROTITAN;
            for (LivingEntity victim : victims(server, new AABB(mark, mark).inflate(RADIUS[kind], 4, RADIUS[kind])))
                if (victim.position().subtract(mark).horizontalDistance() <= RADIUS[kind] + victim.getBbWidth() / 2)
                    strike(victim, pyro ? Config.PYROTITAN.skill("seismic_hammer") : Config.number(Config.GAIA.baseDamage), new Vec3(0, pyro ? 0.9 : 0.2, 0));
            server.sendParticles(LightAreaEffects.GOLD, mark.x, mark.y + 0.5, mark.z, 80, RADIUS[kind] * 0.5, 0.4, RADIUS[kind] * 0.5, 0.1);
            server.sendParticles(ParticleTypes.END_ROD, mark.x, mark.y + 0.5, mark.z, 50, RADIUS[kind] * 0.4, 0.3, RADIUS[kind] * 0.4, 0.15);
            server.playSound(null, mark.x, mark.y, mark.z, pyro ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.PHANTOM_BITE, SoundSource.HOSTILE, 4, 0.6F);
        }
    }
    private Iterable<LivingEntity> victims(ServerLevel server, AABB area) { return server.getEntitiesOfClass(LivingEntity.class, area, owner::canAffect); }
    private final java.util.Set<Integer> struck = new java.util.HashSet<>();
    private void strike(LivingEntity victim, float damage, Vec3 push) {
        if (!struck.add(victim.getId())) return;
        owner.damageVictim(victim, damage, 0);
        victim.setDeltaMovement(victim.getDeltaMovement().add(push)); victim.hurtMarked = true;
    }
    private void discharge(ServerLevel server, int bolt) {
        boolean right = bolt % 2 == 0;
        Vec3 hand = position().add(BodyPart.offset(getYRot(), right ? 5 : -5, 9, 3)), end = mark.add(random.nextGaussian() * 2, 0.3, random.nextGaussian() * 2);
        for (LivingEntity victim : victims(server, new AABB(mark, mark).inflate(RADIUS[ELECTRONITE], 4, RADIUS[ELECTRONITE]))) {
            if (victim.position().subtract(mark).horizontalDistance() > RADIUS[ELECTRONITE] + 0.5) continue;
            if (!Jets.stopped(victim, hand)) owner.damageVictim(victim, Config.ELECTRONITE.skill("brutal_discharge"), 0);
            end = victim.getBoundingBox().getCenter();
        }
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new ElectroniteArcPayload(getId(), right ? ElectroniteArcPayload.LIGHTNING_YELLOW : ElectroniteArcPayload.LIGHTNING_BLUE,
                right ? ElectroniteArcPayload.RIGHT_HAND : ElectroniteArcPayload.LEFT_HAND, -1, hand, end, 5));
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 14, 0.4, 0.4, 0.4, 0.3);
        playSound(UCDM.ELECTRONITE_ZAP.get(), 3, 0.9F + random.nextFloat() * 0.2F);
    }
    private void vanish(ServerLevel server) {
        server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 5, getZ(), 50, 2, 4, 2, 0.08);
        discard();
    }

    // --- What is seen ---
    /** 0 to 1: how solid its light is. */
    public float glow(float partial) { return Mth.clamp((age + partial) / 8, 0, 1) * Mth.clamp((LIFE - age - partial) / 10, 0, 1); }
    /** The guardian it looks like: a stand-in that never enters the world, going through the motions of its blow. */
    public LivingEntity figure() { return figure; }
    private void tickFigure() {
        int kind = kind();
        if (figure == null) {
            figure = switch (kind) {
                case GAIA -> UCDM.GAIA.get().create(level()); case PYROTITAN -> UCDM.PYROTITAN.get().create(level());
                case ELECTRONITE -> UCDM.ELECTRONITE.get().create(level()); default -> UCDM.AEROCOLOSSUS.get().create(level());
            };
            if (figure == null) return;
            figure.setId(getId()); figure.noPhysics = true; figure.setNoGravity(true); figure.setSilent(true); place(); figure.setOldPosAndRot(); figure.yBodyRotO = figure.yHeadRotO = getYRot();
        }
        figure.setOldPosAndRot(); figure.tickCount++; place(); figure.tick(); place();
        if (age == STRIKE - WINDUP[kind]) switch (figure) {
            case MaterNaturaGaiaEntity gaia -> gaia.echoBite();
            case PyrotitanEntity pyrotitan -> pyrotitan.echoSlam();
            case ElectroniteEntity electronite -> electronite.echoDischarge();
            case AerocolossusEntity aerocolossus -> aerocolossus.echoWings();
            default -> { }
        }
    }
    private void place() { figure.setPos(position()); figure.setYRot(getYRot()); figure.setYBodyRot(getYRot()); figure.setYHeadRot(getYRot()); figure.setDeltaMovement(Vec3.ZERO); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
