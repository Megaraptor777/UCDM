package net.megonha.ucdm.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The ring of moss that shows where Dryoskel is about to come down from his vine. */
public class DryoskelMarkEntity extends DryoskelSpellEntity {
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(DryoskelMarkEntity.class, EntityDataSerializers.FLOAT);
    public DryoskelMarkEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(RADIUS, 3F); }
    void setup(float radius) { entityData.set(RADIUS, radius); }
    void moveOver(Vec3 at) { setPos(at); }
    public float radius() { return entityData.get(RADIUS); }
    @Override protected void act(ServerLevel server) { if (caster != null && !caster.isSwinging()) discard(); }
}
