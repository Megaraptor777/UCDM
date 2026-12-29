package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Bizarre Amalgam: eight chupacabras fused by Sageki Kyiozaki into one heap of red flesh, their heads still snapping
 * out of it, bones jutting through and two tentacle arms. It crawls very slowly and never strikes with its body; it
 * fights for its master by firing chupacabras like mortar shells (the blast hurts the prey, never the chupacabra), by
 * dragging animals with less than 40 health into its flesh with its tentacles to grow more of them, and by contaminating
 * the creatures around it: one that dies contaminated rises again as a chupacabra of the court.
 */
public class AmalgamEntity extends Monster {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(AmalgamEntity.class, EntityDataSerializers.INT);
    public static final int IDLE = 0, LAUNCH = 1, PULL = 2, FORMING = 3;
    public static final float SCALE = 1.5F;
    static final int FORM_TICKS = 30, LAUNCH_TICKS = 24, PULL_TICKS = 30, MAX_AMMO = 10;
    private UUID master;
    private int stateTicks, mortarCooldown = 40, pullCooldown = 60, ammo = 6, lastHurtSound = -100;
    private final List<UUID> shells = new ArrayList<>();
    private final List<Integer> shellAges = new ArrayList<>();
    /** Client: tick the current state started. */
    public int stateStarted, lastState = -1;

    public AmalgamEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 120; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 320).add(Attributes.ATTACK_DAMAGE, 0).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.09).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(STATE, FORMING); }
    @Override protected void registerGoals() { goalSelector.addGoal(0, new FloatGoal(this)); }
    public int state() { return entityData.get(STATE); }
    private void setState(int state) { entityData.set(STATE, state); stateTicks = 0; }
    public UUID master() { return master; }
    public void serve(SagekiEntity sageki) { master = sageki.getUUID(); setPersistenceRequired(); }
    private SagekiEntity sageki(ServerLevel server) { return master != null && server.getEntity(master) instanceof SagekiEntity s && s.isAlive() ? s : null; }
    private float mortarDamage() { return Config.SAGEKI.skill("amalgam_mortar"); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (state() != lastState) { lastState = state(); stateStarted = tickCount; }
            if (random.nextInt(3) == 0) level().addParticle(BloodPoolEntity.BLACK_BLOOD, getRandomX(0.9), getY() + random.nextDouble() * getBbHeight(), getRandomZ(0.9), 0, -0.04, 0);
            return;
        }
        ServerLevel server = (ServerLevel) level();
        stateTicks++;
        tickShells(server);
        if (!isAlive()) return;
        SagekiEntity sageki = sageki(server);
        if (state() == FORMING) { getNavigation().stop(); if (stateTicks >= FORM_TICKS) setState(IDLE); return; }
        // its prey is its master's; without a master it hunts the nearest player
        LivingEntity target = sageki != null ? sageki.getTarget() : getTarget();
        if (sageki == null && (target == null || !target.isAlive()) && tickCount % 20 == 0)
            target = server.getNearestPlayer(this, 32) instanceof Player player && !player.isCreative() && !player.isSpectator() ? player : null;
        if (target != null && (!target.isAlive() || SagekiRules.allied(this, target))) target = null;
        setTarget(target);
        if (mortarCooldown > 0) mortarCooldown--;
        if (pullCooldown > 0) pullCooldown--;
        if (tickCount % 160 == 0 && ammo < MAX_AMMO) ammo++;
        if (tickCount % 40 == 0) contaminate(server, sageki);
        if (state() == LAUNCH) { getNavigation().stop(); if (stateTicks == 12 && target != null) launch(server, sageki, target); if (stateTicks >= LAUNCH_TICKS) setState(IDLE); return; }
        if (state() == PULL) { getNavigation().stop(); if (stateTicks >= PULL_TICKS) setState(IDLE); return; }
        // the crawl: toward its prey (keeping its distance for the mortar) or after its master
        if (tickCount % 20 == 0) {
            if (target != null && distanceTo(target) > 12) getNavigation().moveTo(target, 1);
            else if (target == null && sageki != null && distanceTo(sageki) > 14) getNavigation().moveTo(sageki, 1);
            else if (target != null) getNavigation().stop();
        }
        if (target != null) getLookControl().setLookAt(target, 10, 10);
        if (pullCooldown == 0) {
            Animal prey = server.getEntitiesOfClass(Animal.class, getBoundingBox().inflate(14), a -> a.isAlive() && a.getHealth() < 40 && !SagekiRules.allied(this, a))
                    .stream().min((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this))).orElse(null);
            if (prey != null) {
                var tentacle = UCDM.ROTTEN_TENTACLE.get().create(server);
                if (tentacle != null) {
                    tentacle.setup(this, prey, RottenTentacleEntity.PULL, random.nextInt(2), 0);
                    server.addFreshEntity(tentacle);
                    setState(PULL); pullCooldown = 80;
                    playSound(UCDM.SCATHRAX_TENTACLE.get(), 2, 0.5F);
                    return;
                }
            }
        }
        if (target != null && mortarCooldown == 0 && ammo > 0) {
            double distance = distanceTo(target);
            if (distance >= 5 && distance <= 40) { setState(LAUNCH); mortarCooldown = 50; playSound(UCDM.AMALGAM_SQUELCH.get(), 2, 0.7F); }
        }
    }

    /** A chupacabra shot out of the top of its body in a high arc, to land where the prey will be. */
    private void launch(ServerLevel server, SagekiEntity sageki, LivingEntity target) {
        Vec3 from = position().add(0, getBbHeight() + 0.3, 0);
        var shell = SagekiRules.spawnServant(server, sageki, from);
        if (shell == null) return;
        if (sageki == null && master != null) shell.getPersistentData().putUUID(SagekiRules.SERVANT, master);
        shell.getPersistentData().putBoolean(SagekiRules.MORTAR, true);
        Vec3 aim = target.position().add(target.getDeltaMovement().scale(15));
        Vec3 to = aim.subtract(from);
        double time = Mth.clamp(Math.sqrt(to.x * to.x + to.z * to.z) / 1.1, 14, 40), gravity = 0.08;
        shell.setDeltaMovement(to.x / time, (to.y + 0.5 * gravity * time * time) / time, to.z / time);
        shell.hurtMarked = true;
        shells.add(shell.getUUID()); shellAges.add(0);
        ammo--;
        playSound(UCDM.AMALGAM_LAUNCH.get(), 3, 0.8F + random.nextFloat() * 0.2F);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, from.x, from.y, from.z, 30, 0.6, 0.3, 0.6, 0.2);
    }
    private void tickShells(ServerLevel server) {
        for (int i = shells.size() - 1; i >= 0; i--) {
            int age = shellAges.get(i) + 1; shellAges.set(i, age);
            Entity shell = server.getEntity(shells.get(i));
            if (!(shell instanceof Mob mob) || !mob.isAlive() || age > 120) { if (shell != null) shell.getPersistentData().remove(SagekiRules.MORTAR); shells.remove(i); shellAges.remove(i); continue; }
            mob.fallDistance = 0;
            if (age % 2 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, mob.getX(), mob.getY(0.5), mob.getZ(), 3, 0.2, 0.2, 0.2, 0);
            if (age > 4 && (mob.onGround() || mob.horizontalCollision || mob.isInWater())) {
                explode(server, mob);
                mob.getPersistentData().remove(SagekiRules.MORTAR);
                shells.remove(i); shellAges.remove(i);
            }
        }
    }
    /** The shell lands: a blast of blood and flesh that hurts everything around, except the chupacabra and the court. */
    private void explode(ServerLevel server, Mob shell) {
        Vec3 at = shell.position();
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, at.x, at.y + 0.5, at.z, 60, 1.5, 0.6, 1.5, 0.3);
        server.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.HOSTILE, 3, 0.8F);
        double radius = 3.5;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius), e -> e != shell && e != this && !SagekiRules.allied(this, e)
                && (e instanceof Player player ? !player.isCreative() && !player.isSpectator() : e instanceof Mob))) {
            double distance = victim.distanceTo(shell);
            if (distance > radius) continue;
            PrimordialEnergy.hurt(victim, damageSources().explosion(shell, this), mortarDamage() * (float) (1 - distance / radius * 0.5), Release.BLOOD);
            Vec3 away = victim.position().subtract(at);
            if (away.lengthSqr() > 1.0E-4) { away = away.normalize(); victim.setDeltaMovement(victim.getDeltaMovement().add(away.x, 0.5, away.z)); victim.hurtMarked = true; }
        }
    }
    /** Animals dragged in by its tentacles become ammunition: more chupacabras grow inside. */
    void absorb(LivingEntity prey) {
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, prey.getX(), prey.getY(0.5), prey.getZ(), 40, 0.5, 0.5, 0.5, 0.2);
        prey.playSound(UCDM.AMALGAM_SQUELCH.get(), 2, 0.6F);
        prey.discard();
        ammo = Math.min(MAX_AMMO, ammo + 2);
        heal(20);
    }
    /** Every creature (never players) around it is contaminated: it bleeds, and if it dies contaminated it rises as a chupacabra. */
    private void contaminate(ServerLevel server, SagekiEntity sageki) {
        UUID court = master != null ? master : null;
        if (court == null) return;
        for (Mob mob : server.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(6), e -> e.isAlive() && !(e instanceof ChupacabraEntity) && !(e instanceof AmalgamEntity)
                && BossCategory.of(e) == null && !SagekiRules.allied(this, e))) {
            mob.getPersistentData().putLong(SagekiRules.CONTAMINATED, server.getGameTime() + 200);
            mob.getPersistentData().putUUID(SagekiRules.CONTAMINATOR, court);
            mob.hurt(damageSources().mobAttack(this), 3);
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, mob.getX(), mob.getY(0.6), mob.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
        }
    }

    @Override public boolean doHurtTarget(Entity target) { return false; }
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.FALL) || source.is(DamageTypes.IN_WALL) || source.getEntity() != null && source.getEntity() != this && SagekiRules.allied(this, source.getEntity())
                || source.getEntity() == this && source.is(DamageTypeTags.IS_EXPLOSION)) return false;
        return super.hurt(source, damage);
    }
    @Override public boolean isPushable() { return false; }
    @Override protected SoundEvent getAmbientSound() { return UCDM.AMALGAM_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.AMALGAM_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.AMALGAM_DEATH.get(); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 15) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 0.9F + random.nextFloat() * 0.2F);
    }
    @Override protected float getSoundVolume() { return 2F; }
    @Override public int getAmbientSoundInterval() { return 160; }
    /** It falls apart into a few of the chupacabras it was made of. */
    @Override public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            SagekiEntity sageki = sageki(server);
            for (int i = 0; i < 3; i++) SagekiRules.spawnServant(server, sageki, position().add(random.nextGaussian(), 0, random.nextGaussian()));
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY(0.5), getZ(), 120, 1.2, 1.2, 1.2, 0.3);
        }
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (master != null) tag.putUUID("Master", master);
        tag.putInt("Ammo", ammo);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Master")) master = tag.getUUID("Master");
        ammo = tag.contains("Ammo") ? tag.getInt("Ammo") : ammo;
        entityData.set(STATE, IDLE);
    }
}
