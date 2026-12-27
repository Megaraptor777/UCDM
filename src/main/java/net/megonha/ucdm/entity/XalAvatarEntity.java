package net.megonha.ucdm.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The human faces of Xal'thurion: the smiling man who answers the Forbidden Book, and the villagers he hides among. Only one of
 * those is him, and its shadow has horns: strike that one and he comes out reeling. The others are smoke.
 */
public class XalAvatarEntity extends PathfinderMob {
    public static final int VILLAGER = 0, TRUE_VILLAGER = 1, MAN = 2;
    /** How long the man stands there smiling before he tears his face off, and when he turns to whoever read the book. */
    public static final int SMILES = 70;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(XalAvatarEntity.class, EntityDataSerializers.INT);
    private UUID owner, reader;
    private int age;

    public XalAvatarEntity(EntityType<? extends XalAvatarEntity> type, Level level) { super(type, level); }
    public static AttributeSupplier.Builder createAttributes() { return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1); }
    @Nullable static XalAvatarEntity spawn(ServerLevel server, XalthurionEntity xal, Vec3 at, boolean truth) {
        XalAvatarEntity avatar = create(server, at, xal.getRandom().nextFloat() * 360, truth ? TRUE_VILLAGER : VILLAGER);
        if (avatar != null) { avatar.owner = xal.getUUID(); server.addFreshEntity(avatar); }
        return avatar;
    }
    /** The man who comes when the book is read; in a while he shows who he is, and goes for the reader. */
    @Nullable public static XalAvatarEntity answer(ServerLevel server, LivingEntity reader, Vec3 at) {
        XalAvatarEntity man = create(server, at, (float) Math.toDegrees(Math.atan2(reader.getZ() - at.z, reader.getX() - at.x)) - 90, MAN);
        if (man != null) { man.reader = reader.getUUID(); server.addFreshEntity(man); }
        return man;
    }
    @Nullable private static XalAvatarEntity create(ServerLevel server, Vec3 at, float yaw, int kind) {
        XalAvatarEntity avatar = UCDM.XAL_AVATAR.get().create(server); if (avatar == null) return null;
        avatar.entityData.set(KIND, kind); avatar.moveTo(at.x, at.y, at.z, yaw, 0); avatar.yBodyRot = avatar.yHeadRot = yaw;
        server.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1, at.z, 26, 0.35, 0.8, 0.35, 0.02); server.sendParticles(XalthurionRules.BLACK, at.x, at.y + 1, at.z, 16, 0.3, 0.7, 0.3, 0.02);
        return avatar;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(KIND, VILLAGER); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RandomStrollGoal(this, 0.55, 50) { @Override public boolean canUse() { return !isMan() && super.canUse(); } });
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16)); goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }
    public int kind() { return entityData.get(KIND); }
    public boolean isMan() { return kind() == MAN; }
    /** Whether this one is him. */
    public boolean isTrue() { return kind() == TRUE_VILLAGER; }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        age++;
        if (isMan()) { reveal(server); return; }
        if (owner == null || !(server.getEntity(owner) instanceof XalthurionEntity xal) || !xal.isAlive() || xal.cast() != XalthurionEntity.HIDDEN) puff(server);
    }
    private void reveal(ServerLevel server) {
        LivingEntity prey = reader != null && server.getEntity(reader) instanceof LivingEntity living ? living : null;
        if (prey != null) getLookControl().setLookAt(prey, 30, 30);
        if (age == 24) playSound(SoundEvents.VILLAGER_YES, 1.4F, 0.6F);
        if (age > SMILES - 24) { server.sendParticles(XalthurionRules.BLACK, getX(), getY() + 1, getZ(), 3, 0.3, 0.7, 0.3, 0.02); if (age % 6 == 0) playSound(SoundEvents.WARDEN_HEARTBEAT, 2, 0.7F); }
        if (age < SMILES) return;
        XalthurionEntity xal = UCDM.XALTHURION.get().create(server);
        if (xal != null) {
            xal.moveTo(getX(), getY(), getZ(), yBodyRot, 0); xal.yBodyRot = xal.yBodyRotO = xal.yHeadRot = yBodyRot;
            server.addFreshEntity(xal); xal.begin(XalthurionEntity.ARRIVE, 0);
            if (prey != null) xal.setTarget(prey);
        }
        playSound(SoundEvents.PLAYER_ATTACK_CRIT, 3, 0.4F); puff(server);
    }
    /** Nothing but smoke. */
    void puff(ServerLevel server) {
        if (isRemoved()) return;
        server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 30, 0.3, 0.7, 0.3, 0.03); server.sendParticles(XalthurionRules.BLACK, getX(), getY() + 1, getZ(), 20, 0.3, 0.7, 0.3, 0.02);
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4F, 0.6F); discard();
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, amount);
        if (!(level() instanceof ServerLevel server) || isMan() || isRemoved() || !(source.getEntity() instanceof LivingEntity striker) || amount <= 0) return false;
        if (owner != null && server.getEntity(owner) instanceof XalthurionEntity xal) {
            if (striker == xal || DryoskelRules.serves(striker, xal)) return false;
            if (isTrue()) { xal.unmask(server, true); return true; }
        }
        striker.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0)); puff(server);
        return true;
    }
    @Override protected SoundEvent getAmbientSound() { return isMan() ? null : SoundEvents.VILLAGER_AMBIENT; }
    @Override public float getVoicePitch() { return isTrue() ? 0.72F : 0.95F + random.nextFloat() * 0.1F; }   // his voice gives him away too
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return !isMan() && super.isPushable(); }
    @Override public boolean shouldBeSaved() { return isMan() && super.shouldBeSaved(); }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("Kind", kind()); tag.putInt("Age", age); if (reader != null) tag.putUUID("Reader", reader); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); entityData.set(KIND, tag.getInt("Kind")); age = tag.getInt("Age"); if (tag.hasUUID("Reader")) reader = tag.getUUID("Reader"); }
    /** 0 to 1 while his smile lasts, on the client. */
    public float strain(float partial) { return Mth.clamp((tickCount + partial - SMILES + 24) / 24, 0, 1); }
}
