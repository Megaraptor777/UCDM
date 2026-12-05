package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Rocket Tyrant, the necromancer sealed for millennia in a rock of blackstone by four mages of enemy clans, so that his
 * power would not lay the continent waste. Touch the rock and the seal breaks. He stands outside the cosmic hierarchy
 * of UCDM (Demons, Elders, Anomalies, Guardians and Sentinels): none of its universal rules apply to him.
 * <ul>
 *   <li>Necromancy: 4 to 8 of the dead (or random kinds) rise to fight for him (see {@link RocketNecromancy}).</li>
 *   <li>Absorption Ray: a black and purple beam from his hand that drains his prey, 3 per tick through invulnerability,
 *   healing him by what it takes.</li>
 *   <li>Doppelganger: every player he kills comes back, in the next fight, as a dark copy of themselves with the armour
 *   and the items they died with (see {@link DoppelgangerEntity}).</li>
 *   <li>Shadow Portal: when his prey is far or hidden, he sinks into a portal in the ground and rises from another
 *   right behind them.</li>
 * </ul>
 * He regenerates slowly and is immune to potions, falls, cacti and his own skills.
 */
public class RocketTyrantEntity extends Monster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.ROCKET_TYRANT, deathAnimation); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(RocketTyrantEntity.class, EntityDataSerializers.INT);
    public static final int NECROMANCY = 1, RAY = 2, PORTAL = 3, ABILITY_COUNT = 4;
    public static final int NECRO_RAISE = 25, NECRO_CAST = 40;
    public static final int RAY_START = 10, RAY_END = 70, RAY_CAST = 80;
    public static final int PORTAL_JUMP = 20, PORTAL_CAST = 32;
    public static final double TRACKING = 128, RAY_RANGE = 32, FAR = 14;
    public static final int MAX_DOPPELGANGERS = 8;

    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 30, hiddenTicks, fightIdle = 100;
    private LivingEntity prey;
    /** The players he has killed, remembered with what they wore and held. */
    private final List<CompoundTag> fallen = new ArrayList<>();

    public RocketTyrantEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 400; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.ATTACK_DAMAGE, 25)
                .add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.42).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, TRACKING).add(Attributes.ENTITY_INTERACTION_RANGE, 1.5).add(Attributes.STEP_HEIGHT, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0));
    }
    public int cast() { return entityData.get(CAST); }
    public int castTicks() { return castTicks; }
    float skill(String name) { return Config.ROCKET_TYRANT.skill(name); }

    // --- Main loop ---
    @Override public void tick() {
        if (cast() != 0) { getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0); }
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) return;
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.ROCKET_TYRANT.regeneration());
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        if (tickCount % 20 == 0 && !isNoAi()) hunt(server);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || !BossTargeting.validVictim(this, target) || distanceTo(target) > TRACKING)) { setTarget(null); target = null; }
        if (target == null) { fightIdle++; if (cast() != 0) endCast(); return; }
        if (fightIdle >= 100) spawnDoppelgangers(server, target);   // a new fight: the fallen come back
        fightIdle = 0;
        hiddenTicks = hasLineOfSight(target) ? 0 : hiddenTicks + 1;
        if (cast() != 0) { castTicks++; tickCast(server, target); return; }
        if (isNoAi() || globalCooldown > 0 || tickCount % 10 != 0) return;
        double distance = distanceTo(target);
        if ((distance > FAR || hiddenTicks > 60) && ready(PORTAL)) begin(PORTAL, 160);
        else if (ready(NECROMANCY) && minions(server) < 4 && random.nextFloat() < 0.3F) begin(NECROMANCY, 600);
        else if (hasLineOfSight(target) && distance <= RAY_RANGE && distance > 3 && ready(RAY) && random.nextFloat() < 0.35F) begin(RAY, 200);
    }
    private void clientTick() {
        if (cast() != 0) castTicks++; else castTicks = 0;   // the client keeps its own count, for the poses
        if (cast() == NECROMANCY && random.nextInt(2) == 0)
            level().addParticle(ParticleTypes.SOUL, getRandomX(0.8), getY() + 2.1, getRandomZ(0.8), 0, 0.05, 0);
        if (random.nextInt(5) == 0) level().addParticle(ParticleTypes.SMOKE, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0.02, 0);
    }
    /** Players first, within 128 blocks; whoever provokes him otherwise. */
    private void hunt(ServerLevel server) {
        LivingEntity current = getTarget();
        if (current instanceof Player && current.isAlive()) return;
        Player best = null; double bestDistance = TRACKING * TRACKING;
        for (Player player : server.players()) {
            if (player.level() != server || !BossTargeting.validVictim(this, player)) continue;
            double d = distanceToSqr(player);
            if (d < bestDistance && (d < 24 * 24 || hasLineOfSight(player))) { bestDistance = d; best = player; }
        }
        if (best != null) setTarget(best);
    }
    int minions(ServerLevel server) {
        return server.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, getBoundingBox().inflate(64), mob -> mob.isAlive() && DryoskelRules.serves(mob, this)).size();
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown; prey = getTarget();
        getNavigation().stop();
        switch (ability) {
            case NECROMANCY -> playSound(SoundEvents.EVOKER_CAST_SPELL, 3, 0.5F);
            case RAY -> EnergyBeams.startSound(this, 0.6F);
            case PORTAL -> playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.4F);
            default -> { }
        }
    }
    void endCast() {
        if (cast() == RAY) EnergyBeams.stopSound(this);
        entityData.set(CAST, 0); globalCooldown = 20; prey = null;
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        switch (cast()) {
            case NECROMANCY -> {
                lookAt(target);
                if (castTicks == NECRO_RAISE) RocketNecromancy.raise(this, server, target);
                if (castTicks >= NECRO_CAST) endCast();
            }
            case RAY -> {
                lookAt(target);
                if (castTicks >= RAY_START && castTicks <= RAY_END && hasLineOfSight(target) && distanceTo(target) <= RAY_RANGE + 4) ray(server, target);
                if (castTicks >= RAY_CAST) endCast();
            }
            case PORTAL -> tickPortal(server, target);
            default -> endCast();
        }
    }
    private void lookAt(LivingEntity target) {
        Vec3 d = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
        getLookControl().setLookAt(target, 60, 60);
    }

    // --- Raio da Absorção ---
    /** Where the beam leaves his raised right hand. */
    public Vec3 hand() {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), right = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(0, 1.4, 0).add(ahead.scale(0.55)).add(right.scale(0.35));
    }
    /** One tick of the Absorption Ray: 3 damage through invulnerability, and he heals by what it took. Returns the health drained. */
    float ray(ServerLevel server, LivingEntity target) {
        Vec3 from = hand(), to = target.getBoundingBox().getCenter();
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 96,
                new ElectroniteArcPayload(getId(), ElectroniteArcPayload.ABSORB_BEAM, ElectroniteArcPayload.ROCKET_HAND, target.getId(), from, to, 3));
        float before = target.getHealth();
        target.invulnerableTime = 0;
        target.hurt(EnergyBeams.source(this), skill("absorption_ray"));
        float drained = Math.max(0, before - target.getHealth());
        if (drained > 0) heal(drained);
        if (tickCount % 2 == 0) {   // their life flowing back along the beam
            Vec3 back = from.subtract(to).normalize().scale(0.4);
            server.sendParticles(ParticleTypes.SOUL, to.x, to.y, to.z, 0, back.x, back.y, back.z, 1);
            server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, to.x, to.y, to.z, 1, 0.2, 0.2, 0.2, 0);
        }
        return drained;
    }

    // --- Portal de Sombra ---
    /** He sinks into a portal at his feet and, a second later, rises from another one right behind his prey. */
    private void tickPortal(ServerLevel server, LivingEntity target) {
        if (castTicks == 1) ShadowPortalEntity.open(server, position(), 40);
        if (castTicks < PORTAL_JUMP) {
            server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.2, getZ(), 6, 0.5, 0.1, 0.5, 0.02);
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 6, 0.3, 0.6, 0.3, 0.05);
            return;
        }
        if (castTicks == PORTAL_JUMP) {
            Vec3 behind = target.getLookAngle().multiply(1, 0, 1);
            behind = behind.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : behind.normalize();
            Vec3 spot = target.position().subtract(behind.scale(3));
            Vec3 landing = BossMovement.nearbyLanding(server, this, spot);
            if (landing == null) landing = BossMovement.nearbyLanding(server, this, target.position());
            if (landing != null) {
                ShadowPortalEntity.open(server, landing, 40);
                teleportTo(landing.x, landing.y, landing.z);
                lookAt(target);
                playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.6F);
            }
            hiddenTicks = 0;
        }
        server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.2, getZ(), 4, 0.5, 0.1, 0.5, 0.02);
        if (castTicks >= PORTAL_CAST) endCast();
    }

    // --- Doppelganger ---
    /** Remembers a player he killed: their name, their face and what they wore and held when they fell. */
    public void remember(ServerPlayer player) {
        if (!(level() instanceof ServerLevel server)) return;
        CompoundTag record = new CompoundTag();
        record.putUUID("Id", player.getUUID());
        record.putString("Name", player.getGameProfile().getName());
        ListTag items = new ListTag();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) continue;
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            CompoundTag item = new CompoundTag();
            item.putString("Slot", slot.getName());
            item.put("Item", stack.copy().save(server.registryAccess()));
            items.add(item);
        }
        record.put("Items", items);
        fallen.removeIf(tag -> tag.getUUID("Id").equals(player.getUUID()));
        fallen.add(record);
        while (fallen.size() > MAX_DOPPELGANGERS) fallen.remove(0);
        playSound(SoundEvents.SOUL_ESCAPE.value(), 2, 0.4F);
        server.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1, player.getZ(), 30, 0.4, 0.6, 0.4, 0.05);
    }
    public int remembered() { return fallen.size(); }
    /**
     * At the start of a fight, the dark copies of those he killed come back at his side: the copy of the player he is
     * fighting, and those of players who are not around (one of each, never two at once).
     */
    int spawnDoppelgangers(ServerLevel server, LivingEntity target) {
        int spawned = 0;
        for (CompoundTag record : fallen) {
            UUID id = record.getUUID("Id");
            if (!server.getEntitiesOfClass(DoppelgangerEntity.class, getBoundingBox().inflate(TRACKING), copy -> copy.isAlive() && id.equals(copy.original())).isEmpty()) continue;
            Player original = server.getPlayerByUUID(id);
            boolean theirFight = target.getUUID().equals(id), absent = original == null || original.distanceToSqr(this) > TRACKING * TRACKING;
            if (!theirFight && !absent) continue;
            var copy = BossUpdate.DOPPELGANGER.get().create(server);
            if (copy == null) continue;
            double angle = random.nextDouble() * Math.PI * 2;
            Vec3 around = position().add(Math.cos(angle) * 2.5, 0, Math.sin(angle) * 2.5);
            Vec3 spot = BossMovement.nearbyLanding(server, copy, around);
            if (spot == null) spot = position();
            copy.moveTo(spot.x, spot.y, spot.z, getYRot(), 0);
            copy.setup(record, server.registryAccess());
            copy.getPersistentData().putUUID(DryoskelRules.MASTER, getUUID());
            copy.forceAddEffect(new MobEffectInstance(BossUpdate.NECROMANCY, MobEffectInstance.INFINITE_DURATION, 0, false, false), this);
            server.addFreshEntity(copy);
            copy.setTarget(target);
            server.sendParticles(ParticleTypes.SOUL, spot.x, spot.y + 1, spot.z, 25, 0.3, 0.8, 0.3, 0.04);
            spawned++;
        }
        if (spawned > 0) playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 3, 0.4F);
        return spawned;
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        if (attacker == this || direct instanceof ShadowPortalEntity) return false;
        if (Config.ROCKET_TYRANT.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        boolean hit = super.hurt(source, damage);
        if (hit) BossTargeting.revealAggressor(this, source);
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.ROCKET_TYRANT.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.ROCKET_TYRANT.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    /** An evoker's voice, much deeper. */
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.EVOKER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.EVOKER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.EVOKER_DEATH; }
    @Override public float getVoicePitch() { return 0.55F + random.nextFloat() * 0.05F; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "rocket_tyrant"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { bossBar.removeAllPlayers(); super.remove(reason); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putIntArray("AbilityCooldowns", cooldowns);
        ListTag list = new ListTag(); list.addAll(fallen); tag.put("Fallen", list);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        fallen.clear();
        for (Tag record : tag.getList("Fallen", Tag.TAG_COMPOUND)) fallen.add((CompoundTag) record);
    }
}
