package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * King Lurker's Primordial Barrier: four walls of orange energy round the fight that slowly close in. They stop everyone but him, and
 * each of them can be broken on its own to get out. The walls are parts of one entity, so they are solid however far their middle is.
 */
public class KingBarrierEntity extends Entity {
    /** How far from the middle the walls rise and stop, how long they take between the two, how long they stand, and how tall they are. */
    public static final double WIDE = 17, NARROW = 9.5, UP = 11, DOWN = 4, THICK = 0.5;
    public static final int CLOSING = 260, LIFE = 520, RISE = 10;
    private static final EntityDataAccessor<Integer> STANDING = SynchedEntityData.defineId(KingBarrierEntity.class, EntityDataSerializers.INT);
    /** -z, +z, -x, +x. */
    public static final int[][] SIDES = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    /** One of the four walls. */
    public static final class Wall extends PartEntity<KingBarrierEntity> {
        final int side;
        private AABB box;
        Wall(KingBarrierEntity barrier, int side) { super(barrier); this.side = side; noPhysics = true; }
        private void stand(AABB box) {
            this.box = box; xo = xOld = getX(); yo = yOld = getY(); zo = zOld = getZ();
            Vec3 c = box.getCenter(); setPos(c.x, box.minY, c.z);
        }
        @Override protected AABB makeBoundingBox() { return box == null ? super.makeBoundingBox() : box; }
        private boolean up() { return getParent().isAlive() && getParent().stands(side); }
        @Override public boolean isPickable() { return up(); }
        @Override public boolean isAttackable() { return up(); }
        @Override public boolean canBeCollidedWith() { return up(); }
        @Override public EntityType<?> getType() { return EntityType.MARKER; }
        @Override public boolean hurt(DamageSource source, float amount) { return up() && getParent().strike(side, source, amount); }
        @Override public boolean shouldBeSaved() { return false; }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
        @Override protected void readAdditionalSaveData(CompoundTag tag) { }
        @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    }
    private final Wall[] walls = {new Wall(this, 0), new Wall(this, 1), new Wall(this, 2), new Wall(this, 3)};
    private final float[] health = new float[4];
    private UUID owner;
    private float whole = 1;
    /** Client: when each wall was last struck. */
    public final int[] struckAt = {-100, -100, -100, -100};

    public KingBarrierEntity(EntityType<? extends KingBarrierEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); setId(ENTITY_COUNTER.getAndAdd(5) + 1); }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < walls.length; i++) walls[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return walls; }
    void setup(KingLurkerEntity king, float health) { owner = king.getUUID(); whole = health; java.util.Arrays.fill(this.health, health); arrange(); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(STANDING, 15); }
    public boolean stands(int side) { return (entityData.get(STANDING) & 1 << side) != 0; }
    /** Half the side of the square they enclose. */
    public double half(float partial) { return Mth.lerp(Mth.clamp((tickCount + partial - 20) / CLOSING, 0, 1), WIDE, NARROW); }
    private void arrange() {
        double h = half(0), t = THICK / 2;
        for (Wall wall : walls) {
            int[] n = SIDES[wall.side];
            double x = getX() + n[0] * h, z = getZ() + n[1] * h, w = n[0] == 0 ? h + t : t, d = n[0] == 0 ? t : h + t;
            wall.stand(new AABB(x - w, getY() - DOWN, z - d, x + w, getY() + UP, z + d));
        }
    }

    @Override public void tick() {
        super.tick(); arrange();
        for (Wall wall : walls) if (wall.up()) shove(wall);
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount % 40 == 1) playSound(SoundEvents.BEACON_AMBIENT, 4, 0.6F);
        if (tickCount >= LIFE || !(server.getEntity(owner) instanceof KingLurkerEntity king) || !king.isAlive()) {
            for (Wall wall : walls) if (wall.up()) crumble(server, wall);
            discard();
        }
    }
    /** As it closes in it pushes whoever it touches ahead of it, back to the side they are on. */
    private void shove(Wall wall) {
        int[] n = SIDES[wall.side];
        for (Entity e : level().getEntities(this, wall.getBoundingBox(), e -> !e.noPhysics && !(e instanceof KingLurkerEntity) && !(e instanceof PartEntity<?>) && e.isPushable() && !e.isSpectator())) {
            if (level().isClientSide ? !e.isControlledByLocalInstance() || !(e instanceof Player) : e instanceof Player) continue;   // each player moves themselves
            AABB w = wall.getBoundingBox(), b = e.getBoundingBox();
            double out = (e.getX() - getX()) * n[0] + (e.getZ() - getZ()) * n[1] - half(0);   // negative: on the inside
            double deep = n[0] != 0 ? (out < 0 == n[0] > 0 ? b.maxX - w.minX : w.maxX - b.minX) : out < 0 == n[1] > 0 ? b.maxZ - w.minZ : w.maxZ - b.minZ;
            if (deep <= 0) continue;
            double push = (deep + 0.01) * (out < 0 ? -1 : 1);
            e.move(MoverType.SHULKER_BOX, new Vec3(n[0] * push, 0, n[1] * push));
        }
    }
    private boolean strike(int side, DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || amount <= 0 || !(source.getEntity() instanceof LivingEntity striker) || striker.getUUID().equals(owner)
                || server.getEntity(owner) instanceof KingLurkerEntity king && DryoskelRules.serves(striker, king)) return false;
        health[side] -= amount;
        server.broadcastEntityEvent(this, (byte) (70 + side));
        Vec3 at = source.getSourcePosition() != null ? source.getSourcePosition().add(0, 1.2, 0) : walls[side].getBoundingBox().getCenter();
        AABB box = walls[side].getBoundingBox();
        at = new Vec3(Mth.clamp(at.x, box.minX, box.maxX), at.y, Mth.clamp(at.z, box.minZ, box.maxZ));
        server.sendParticles(KingLurkerRules.ORANGE, at.x, at.y, at.z, 12, 0.3, 0.4, 0.3, 0.1);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_HIT, net.minecraft.sounds.SoundSource.HOSTILE, 2, 0.6F + 0.8F * Mth.clamp(1 - health[side] / whole, 0, 1));
        if (health[side] <= 0) { crumble(server, walls[side]); entityData.set(STANDING, entityData.get(STANDING) & ~(1 << side)); }
        return true;
    }
    private void crumble(ServerLevel server, Wall wall) {
        AABB box = wall.getBoundingBox(); Vec3 c = box.getCenter();
        server.sendParticles(KingLurkerRules.ORANGE, c.x, getY() + 3, c.z, 160, box.getXsize() / 4, 2.5, box.getZsize() / 4, 0.05); server.sendParticles(ParticleTypes.WAX_ON, c.x, getY() + 3, c.z, 60, box.getXsize() / 4, 2.5, box.getZsize() / 4, 3);
        server.playSound(null, c.x, getY() + 2, c.z, SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 4, 0.5F);
    }
    @Override public void handleEntityEvent(byte event) { if (event >= 70 && event < 74) struckAt[event - 70] = tickCount; else super.handleEntityEvent(event); }
    @Override public boolean isPickable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
