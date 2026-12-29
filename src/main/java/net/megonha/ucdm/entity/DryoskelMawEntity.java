package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

/** Mouth of the Jungle: a giant flower opens under his prey for a second and a half; whoever is still on it is swallowed, until three blows from inside (or from a friend) tear it open. */
public class DryoskelMawEntity extends DryoskelSpellEntity {
    /** The tick it closed at, or -1; and whether there is anybody in it. */
    private static final EntityDataAccessor<Integer> SHUT = SynchedEntityData.defineId(DryoskelMawEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FULL = SynchedEntityData.defineId(DryoskelMawEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int OPEN = 30, CHEW = 60, WILT = 14, CHEW_EVERY = 10;
    public static final double RADIUS = 2.1;
    private final List<LivingEntity> swallowed = new ArrayList<>();
    private int blows = 3, lastBlow = -100;
    /** Client: when it was last struck. */
    public int struckAt = -100;
    public DryoskelMawEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(SHUT, -1); builder.define(FULL, false); }
    public int shutAt() { return entityData.get(SHUT); }
    public boolean full() { return entityData.get(FULL); }

    @Override protected void act(ServerLevel server) {
        if (tickCount == 1) { playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); playSound(SoundEvents.BIG_DRIPLEAF_TILT_DOWN, 3, 0.5F); bits(server, Blocks.ROOTED_DIRT, position().add(0, 0.2, 0), 40, 1.2, 0.1); }
        if (tickCount < OPEN) {
            if (tickCount % 6 == 0) { playSound(SoundEvents.ROOTS_STEP, 2, 0.5F + tickCount * 0.015F); server.sendParticles(DryoskelEntity.VENOM, getX(), getY() + 0.3, getZ(), 6, 1, 0.1, 1, 0); }
            return;
        }
        if (shutAt() < 0) { shut(server); return; }
        int held = tickCount - shutAt();
        if (!full()) return;
        swallowed.removeIf(victim -> !prey(victim));
        if (swallowed.isEmpty() || held > CHEW) { spit(server); return; }
        for (LivingEntity victim : swallowed) {
            if (victim.getBbWidth() < 1.6F) DryoskelVineEntity.hold(victim, position().add(0, 0.25, 0));
            if (held % CHEW_EVERY == 0) { victim.invulnerableTime = 0; caster.harm(victim, caster.skill("maw")); }
        }
        if (held % CHEW_EVERY == 0) { playSound(SoundEvents.GENERIC_EAT, 2.5F, 0.4F); playSound(SoundEvents.SLIME_BLOCK_PLACE, 2, 0.5F); server.sendParticles(DryoskelEntity.VENOM, getX(), getY() + 1.2, getZ(), 12, 0.7, 0.6, 0.7, 0.02); }
    }
    private void shut(ServerLevel server) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS + 1, 2.4, RADIUS + 1), v -> prey(v) && Math.hypot(v.getX() - getX(), v.getZ() - getZ()) <= RADIUS + v.getBbWidth() / 4 && v.getY() < getY() + 1.9)) swallowed.add(victim);
        entityData.set(SHUT, tickCount); entityData.set(FULL, !swallowed.isEmpty()); live(tickCount + (swallowed.isEmpty() ? WILT + 6 : CHEW + WILT + 2));
        playSound(SoundEvents.EVOKER_FANGS_ATTACK, 3.5F, 0.45F); playSound(SoundEvents.BIG_DRIPLEAF_FALL, 3, 0.5F); bits(server, Blocks.MOSS_BLOCK, position().add(0, 0.6, 0), 50, 1.2, 0.5);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 32, new PyrotitanShakePayload(position(), 12, 0.6F, 9));
    }
    /** It lets go of everybody and withers. */
    private void spit(ServerLevel server) {
        for (LivingEntity victim : swallowed) if (victim.isAlive()) { victim.push(0, 0.35, 0); victim.hurtMarked = true; victim.fallDistance = 0; }
        swallowed.clear(); entityData.set(FULL, false); live(tickCount + WILT); playSound(SoundEvents.SLIME_BLOCK_BREAK, 2.5F, 0.6F); bits(server, Blocks.MOSS_BLOCK, position().add(0, 1, 0), 40, 0.9, 0.7);
    }
    @Override public void remove(RemovalReason reason) { swallowed.clear(); super.remove(reason); }
    @Override public boolean isPickable() { return full() && shutAt() >= 0; }
    @Override public boolean isAttackable() { return isPickable(); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || !isAttackable() || isRemoved() || amount <= 0 || tickCount - lastBlow < 4 || !foe(source.getEntity())) return false;
        lastBlow = tickCount; server.sendParticles(DryoskelEntity.SAP, getX(), getY() + 1.2, getZ(), 20, 0.8, 0.7, 0.8, 0.05); playSound(SoundEvents.CAVE_VINES_BREAK, 2.5F, 0.5F);
        if (--blows > 0) { server.broadcastEntityEvent(this, (byte) 5); return true; }
        playSound(SoundEvents.SHEEP_SHEAR, 2, 0.5F); spit(server); return true;
    }
    @Override public void handleEntityEvent(byte event) { if (event == 5) struckAt = tickCount; else super.handleEntityEvent(event); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(2.5); }
}
