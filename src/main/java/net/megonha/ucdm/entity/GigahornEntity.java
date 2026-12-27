package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Gigahorn: a purple insect-lizard of the swamps and plains, out at night in small swarms. It is neutral: it leaves
 * everyone alone until one of the swarm is hurt, and then they all turn on the attacker; its horn's jab poisons. When
 * four or five of them are threatened together, they run to each other and fuse into a Megahorn, King Lurker's
 * soldier, for half a minute, after which it splits back into the swarm (as hurt as the Megahorn was). Drops purple
 * chitin, its nasal horn and bones.
 */
public class GigahornEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "gigahorn_biomes"));
    public static final int FUSE_MIN = 4, FUSE_MAX = 5, GATHER_TICKS = 80, FUSION_TICKS = 600, FUSE_COOLDOWN = 1200, POISON_TICKS = 100;
    public static final double FUSE_RANGE = 16, GATHERED = 1.6;
    static final DustParticleOptions FUSE_DUST = new DustParticleOptions(new Vector3f(0.62F, 0.3F, 0.95F), 1.4F);
    private static final EntityDataAccessor<Boolean> FUSING = SynchedEntityData.defineId(GigahornEntity.class, EntityDataSerializers.BOOLEAN);
    /** Server: the Gigahorn the swarm gathers on while fusing (itself, for that one), and the swarm, kept by it. */
    private GigahornEntity leader;
    private final List<GigahornEntity> swarm = new ArrayList<>();
    private int gatherTicks, fuseCooldown;
    /** Client: eased weight of the gathering pose. */
    private float fuseBlend, fuseBlendO;

    public GigahornEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 6; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.MOVEMENT_SPEED, 0.4)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 24);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(FUSING, false); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new GatherGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.55));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendTheSwarmGoal());
    }

    public boolean isFusing() { return entityData.get(FUSING); }
    public int fuseCooldown() { return fuseCooldown; }
    public void setFuseCooldown(int ticks) { fuseCooldown = ticks; }

    /** Hurt, it turns on the attacker, and so does the rest of the swarm within 16 blocks. */
    class DefendTheSwarmGoal extends TargetGoal {
        private int lastHurt = Integer.MIN_VALUE;
        DefendTheSwarmGoal() { super(GigahornEntity.this, true); setFlags(EnumSet.of(Flag.TARGET)); }
        @Override public boolean canUse() {
            LivingEntity attacker = getLastHurtByMob();
            return attacker != null && getLastHurtByMobTimestamp() != lastHurt && canAttack(attacker, TargetingConditions.DEFAULT.ignoreLineOfSight());
        }
        @Override public void start() {
            LivingEntity attacker = getLastHurtByMob();
            lastHurt = getLastHurtByMobTimestamp();
            setTarget(attacker);
            for (GigahornEntity member : level().getEntitiesOfClass(GigahornEntity.class, getBoundingBox().inflate(FUSE_RANGE), g -> g != GigahornEntity.this && g.getTarget() == null))
                member.setTarget(attacker);
            super.start();
        }
    }

    /** While fusing, it runs to the leader of the swarm (who waits for them). */
    class GatherGoal extends Goal {
        GatherGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return leader != null; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            if (leader == null) return;
            if (leader == GigahornEntity.this) { getNavigation().stop(); return; }
            getLookControl().setLookAt(leader, 30, 30);
            if (distanceTo(leader) > GATHERED) getNavigation().moveTo(leader, 1.3); else getNavigation().stop();
        }
        @Override public void stop() { getNavigation().stop(); }
    }

    // --- the fusion ---
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && isAlive() && !level().isClientSide && source.getEntity() instanceof LivingEntity attacker && attacker != this && !(attacker instanceof GigahornEntity)
                && !(attacker instanceof MegahornEntity) && !(attacker instanceof Player player && (player.isCreative() || player.isSpectator())))
            tryToFuse();
        return hurt;
    }
    /** The Gigahorns around it that are free to fuse, nearest first, itself included. */
    public List<GigahornEntity> swarmAround() {
        List<GigahornEntity> around = level().getEntitiesOfClass(GigahornEntity.class, getBoundingBox().inflate(FUSE_RANGE),
                g -> g.isAlive() && g.leader == null && g.fuseCooldown == 0);
        around.sort(Comparator.comparingDouble(this::distanceToSqr));
        return around;
    }
    /** With four or five of the swarm at hand, it calls them together: it becomes the leader and the others run to it. */
    public boolean tryToFuse() {
        if (leader != null || fuseCooldown > 0) return false;
        List<GigahornEntity> around = swarmAround();
        if (around.size() < FUSE_MIN) return false;
        swarm.clear();
        swarm.addAll(around.subList(0, Math.min(FUSE_MAX, around.size())));
        gatherTicks = 0;
        for (GigahornEntity member : swarm) { member.leader = this; member.entityData.set(FUSING, true); member.getNavigation().stop(); }
        playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1, 1.6F);
        return true;
    }
    private void stopFusing(int cooldown) {
        leader = null; entityData.set(FUSING, false); fuseCooldown = Math.max(fuseCooldown, cooldown);
    }
    /** The leader waits for the swarm, then fuses as soon as they are all at hand (or after four seconds, if four are). */
    private void tickLeader(ServerLevel server) {
        swarm.removeIf(member -> !member.isAlive() || member.leader != this);
        if (swarm.size() < FUSE_MIN) { for (GigahornEntity member : swarm) member.stopFusing(200); swarm.clear(); return; }
        gatherTicks++;
        List<GigahornEntity> near = swarm.stream().filter(member -> member.distanceTo(this) <= GATHERED + 1.4).toList();
        if ((near.size() == swarm.size() && gatherTicks >= 15) || (gatherTicks >= GATHER_TICKS && near.size() >= FUSE_MIN)) fuse(server, near);
        else if (gatherTicks >= GATHER_TICKS * 2) { for (GigahornEntity member : swarm) member.stopFusing(200); swarm.clear(); }
    }
    /** The swarm melts together into a Megahorn, which goes on with the fight and splits apart again in half a minute. */
    public MegahornEntity fuse(ServerLevel server, List<GigahornEntity> members) {
        MegahornEntity megahorn = UCDM.MEGAHORN.get().create(server);
        if (megahorn == null) return null;
        Vec3 centre = Vec3.ZERO;
        for (GigahornEntity member : members) centre = centre.add(member.position());
        centre = centre.scale(1.0 / members.size());
        LivingEntity target = null;
        for (GigahornEntity member : members) if (target == null && member.getTarget() != null && member.getTarget().isAlive()) target = member.getTarget();
        megahorn.moveTo(centre.x, centre.y, centre.z, getYRot(), 0);
        megahorn.fuseFrom(members.size(), FUSION_TICKS);
        if (target != null) megahorn.setTarget(target);
        megahorn.assemble();
        for (GigahornEntity member : members) {
            server.sendParticles(FUSE_DUST, member.getX(), member.getY(0.5), member.getZ(), 12, 0.3, 0.3, 0.3, 0);
            member.swarm.clear(); member.leader = null;
            member.discard();
        }
        server.addFreshEntity(megahorn);
        server.sendParticles(ParticleTypes.EXPLOSION, centre.x, centre.y + 1.5, centre.z, 2, 0.6, 0.6, 0.6, 0);
        server.sendParticles(FUSE_DUST, centre.x, centre.y + 1.5, centre.z, 60, 1.2, 1.4, 1.2, 0);
        megahorn.playSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.5F, 0.6F);
        megahorn.playSound(UCDM.MEGAHORN_AMBIENT.get(), 1.6F, 1);
        return megahorn;
    }
    /** The Megahorn splits back into its Gigahorns, around where it stands, each as hurt as it was. */
    public static List<GigahornEntity> split(ServerLevel server, MegahornEntity megahorn, int count) {
        List<GigahornEntity> swarm = new ArrayList<>();
        float health = megahorn.getHealth() / megahorn.getMaxHealth();
        for (int i = 0; i < count; i++) {
            GigahornEntity gigahorn = MonsterUpdate11.GIGAHORN.get().create(server);
            if (gigahorn == null) continue;
            double angle = Mth.TWO_PI * i / count;
            gigahorn.moveTo(megahorn.getX() + Math.cos(angle) * 1.2, megahorn.getY(), megahorn.getZ() + Math.sin(angle) * 1.2, (float) Math.toDegrees(angle), 0);
            gigahorn.setHealth(Math.max(1, gigahorn.getMaxHealth() * health));
            gigahorn.fuseCooldown = FUSE_COOLDOWN;
            if (megahorn.getTarget() != null && megahorn.getTarget().isAlive()) gigahorn.setTarget(megahorn.getTarget());
            gigahorn.setDeltaMovement(Math.cos(angle) * 0.35, 0.3, Math.sin(angle) * 0.35);
            if (megahorn.isPersistenceRequired()) gigahorn.setPersistenceRequired();
            server.addFreshEntity(gigahorn);
            swarm.add(gigahorn);
        }
        server.sendParticles(FUSE_DUST, megahorn.getX(), megahorn.getY(0.5), megahorn.getZ(), 60, 1.2, 1.4, 1.2, 0);
        server.sendParticles(ParticleTypes.POOF, megahorn.getX(), megahorn.getY(0.5), megahorn.getZ(), 30, 1, 1, 1, 0.05);
        megahorn.playSound(SoundEvents.SLIME_SQUISH, 1.5F, 0.6F);
        return swarm;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (fuseCooldown > 0) fuseCooldown--;
        if (leader != null && (!leader.isAlive() || leader.leader != leader)) stopFusing(200);
        if (leader == this) tickLeader((ServerLevel) level());
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target instanceof Player player && (player.isCreative() || player.isSpectator()))) setTarget(null);
    }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        fuseBlendO = fuseBlend;
        fuseBlend = Mth.approach(fuseBlend, isFusing() ? 1 : 0, 0.15F);
        if (isFusing() && random.nextInt(2) == 0)
            level().addParticle(FUSE_DUST, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.05, 0);
    }
    /** For the model: how far into the gathering pose it is (0 to 1). */
    public float fusing(float partial) { return Mth.lerp(partial, fuseBlendO, fuseBlend); }

    /** The horn's jab poisons. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS), this);
        return hit;
    }

    /** Swamps and plains, at night, on the dark surface. */
    public static boolean canSpawn(EntityType<GigahornEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.isSpawner(reason)) return true;
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && level.canSeeSky(pos) && !level.getLevel().isDay();
    }
    @Override public boolean removeWhenFarAway(double distance) { return leader == null && super.removeWhenFarAway(distance); }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("UcdmFuseCooldown", fuseCooldown); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); fuseCooldown = tag.getInt("UcdmFuseCooldown"); }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SILVERFISH_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SILVERFISH_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SILVERFISH_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, 0.3F, 1.3F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.7F; }
}
