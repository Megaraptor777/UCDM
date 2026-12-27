package net.megonha.ucdm.entity;

import java.util.UUID;
import java.util.HashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public class GreedWebEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private UUID owner;
    private int remaining = 200;
    private float damage = 100;
    private HashSet<UUID> touching = new HashSet<>();
    public GreedWebEntity(EntityType<? extends GreedWebEntity> type, Level level) { super(type, level); setNoGravity(true); noPhysics = true; }
    public void setOwner(PenasydEntity penasyd) { owner = penasyd.getUUID(); damage = penasyd.scaledDamage(net.megonha.ucdm.Config.PENASYD.skill("greed_web")); }
    public boolean hasPenasydOwner() { return owner != null; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override public void tick() {
        super.tick(); if (!(level() instanceof ServerLevel server)) return;
        if (--remaining <= 0) { discard(); return; }
        Entity caster = owner == null ? null : server.getEntity(owner);
        var nowTouching = new HashSet<UUID>();
        for (Entity victim : server.getEntities(this, getBoundingBox().inflate(1), entity -> entity.isAlive()
                && !(entity instanceof PenasydEntity || entity instanceof GreedWebEntity || entity instanceof GoldSpearEntity || entity instanceof SandWaveEntity)
                && !entity.getPersistentData().getBoolean("UcdmPenasydMidasGold")
                && (!(entity instanceof Player p) || !p.isCreative() && !p.isSpectator()))) {
            double oldDistance = new net.minecraft.world.phys.Vec3(victim.xOld, victim.yOld, victim.zOld).distanceToSqr(victim.position());
            var previous = oldDistance <= 16 * 16 ? victim.getBoundingBox().move(victim.xOld - victim.getX(), victim.yOld - victim.getY(), victim.zOld - victim.getZ()) : victim.getBoundingBox();
            if (!GreedWebGeometry.touches(victim.getBoundingBox().minmax(previous), position())) continue;
            nowTouching.add(victim.getUUID());
            if (touching.contains(victim.getUUID())) continue;
            if (victim instanceof LivingEntity living) living.invulnerableTime = 0;
            victim.hurt(damageSources().thrown(this, caster), damage);
        }
        touching = nowTouching;
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner); tag.putInt("Remaining", remaining); tag.putFloat("Damage", damage);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); remaining = tag.getInt("Remaining"); damage = tag.getFloat("Damage");
    }
}
