package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Ultravenator: the red Megaloraptor, a third bigger and far stronger, with golden stripes and crest. It does all the green one does, and more:
 * it dashes from one victim to the next, up to eight, as long as there is someone else near, and then has to get its breath back; each dash
 * leaves a streak of unstable energy on the ground that goes off a second later, from one end to the other; its roar makes every
 * Megaloraptor within 32 blocks hunt with it, and dash twice as often; and with less than 30% of its health it overloads: its stripes
 * turn gold, it attacks faster, and if it dies like that it flashes for a second and a half and blows up.
 * Alone and rare in savannas and badlands at night, sometimes in the plains at the head of two Megaloraptors; and an egg of their nests may be its.
 */
public class UltravenatorEntity extends MegaloraptorEntity {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "ultravenator_biomes"));
    public static final float SIZE = 1.3F, BURST_DAMAGE = 35, TRAIL_DAMAGE = 8, OVERLOAD = 0.3F;
    public static final int CHAIN = 8, FUSE = 20, ROAR_COOLDOWN = 600, OVERLOAD_DEATH = 30;
    static final double TRAIL_RADIUS = 1.6;
    static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1F, 0.16F, 0.1F), 1.8F), GOLD = new DustParticleOptions(new Vector3f(1F, 0.72F, 0.1F), 1.5F);

    /** A bit of the streak a dash left on the ground, and when it goes off. */
    private record Ember(Vec3 at, int due) { }
    private final List<Ember> trail = new ArrayList<>();
    private int roarCooldown;

    public UltravenatorEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 30; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ATTACK_DAMAGE, 14).add(Attributes.MOVEMENT_SPEED, 0.5)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }
    @Override public float size() { return SIZE; }
    @Override float burstDamage() { return BURST_DAMAGE; }
    @Override double burstRadius() { return BURST_RADIUS * SIZE; }
    @Override int chain() { return CHAIN; }
    @Override boolean overloads() { return true; }
    @Override DustParticleOptions energy() { return overloaded() || random.nextInt(4) == 0 ? GOLD : RED; }
    @Override float pitch() { return super.pitch() * 0.75F; }

    // --- The roar of the leader ---
    @Override boolean found(LivingEntity target) {
        if (roarCooldown > 0 || isBabyish() || !(target instanceof Player) && mates(HEARD).isEmpty()) return false;
        roarCooldown = ROAR_COOLDOWN; act(ROAR); return true;
    }
    @Override void roared(ServerLevel server) {
        playSound(UCDM.ULTRAVENATOR_ROAR.get(), 3, 0.95F + random.nextFloat() * 0.1F);
        Vec3 mouth = onWorld("boca"); Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        for (int i = 1; i < 7; i++) server.sendParticles(i % 2 == 0 ? GOLD : RED, mouth.x + ahead.x * i * 0.5, mouth.y, mouth.z + ahead.z * i * 0.5, 4 + 3 * i, 0.1 * i, 0.1 * i, 0.1 * i, 0);   // it opens as it goes
        for (MegaloraptorEntity raptor : mates(HEARD)) {
            if (raptor.chain() > 1 || raptor.distanceTo(this) > HEARD) continue;
            raptor.follow(getTarget());
            server.sendParticles(RED, raptor.getX(), raptor.getY(0.8), raptor.getZ(), 14, 0.4, 0.4, 0.4, 0);
        }
    }
    @Override void overload() {
        super.overload();
        if (overloaded() && isAlive()) playSound(UCDM.ULTRAVENATOR_OVERLOAD.get(), 2, 1);
    }

    // --- The unstable streak ---
    @Override void flown(ServerLevel server) {
        var ground = server.clip(new ClipContext(position().add(0, 0.5, 0), position().add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        if (ground.getType() != HitResult.Type.MISS) trail.add(new Ember(ground.getLocation(), tickCount + FUSE));   // laid one by one, they go off one by one
    }
    public int embers() { return trail.size(); }
    private void smoulder(ServerLevel server) {
        for (Iterator<Ember> i = trail.iterator(); i.hasNext(); ) {
            Ember ember = i.next(); Vec3 at = ember.at; int left = ember.due - tickCount;
            if (left > 0) {
                if (left % 2 == 0) server.sendParticles(left < 8 ? GOLD : RED, at.x, at.y + 0.1, at.z, 4, 0.45, 0.02, 0.45, 0);
                continue;
            }
            i.remove();
            Vec3 center = at.add(0, 0.4, 0);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(TRAIL_RADIUS), e -> e.isAlive() && !(e instanceof MegaloraptorEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                    && server.clip(new ClipContext(center, e.position().add(0, e.getBbHeight() * 0.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS))
                if (PrimordialEnergy.hurt(victim, damageSources().mobAttack(this), TRAIL_DAMAGE, Release.MEGALO)) { victim.push(0, 0.3, 0); victim.hurtMarked = true; }   // whoever stands on it is hurt once, not by every bit of it
            server.sendParticles(GOLD, at.x, at.y + 0.6, at.z, 10, 0.3, 0.5, 0.3, 0); server.sendParticles(RED, at.x, at.y + 0.4, at.z, 8, 0.5, 0.3, 0.5, 0);
            server.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
            server.playSound(null, at.x, at.y, at.z, UCDM.ULTRAVENATOR_TRAIL.get(), SoundSource.HOSTILE, 0.7F, 0.9F + random.nextFloat() * 0.3F);
        }
    }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (roarCooldown > 0) roarCooldown--;
        if (!trail.isEmpty()) smoulder(server);
    }

    /** It flashes, faster and faster, and everything it had left bursts out of it. */
    @Override void overloadDeath() {
        if (!(level() instanceof ServerLevel server)) {
            for (int i = 0; i < 1 + deathTime / 6; i++) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(1.2), getRandomY(), getRandomZ(1.2), random.nextGaussian() * 0.25, random.nextGaussian() * 0.25, random.nextGaussian() * 0.25);
            return;
        }
        if (deathTime == 1) server.playSound(null, getX(), getY(), getZ(), UCDM.ULTRAVENATOR_OVERLOAD.get(), SoundSource.HOSTILE, 2.5F, 1.2F);
        if (deathTime < OVERLOAD_DEATH || isRemoved()) return;
        blast(server); server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(0.5), getZ(), 1, 0, 0, 0, 0);
        remove(RemovalReason.KILLED);
    }

    /** In the plains it never comes alone: two Megaloraptors follow it. */
    @Nullable @Override @SuppressWarnings("deprecation")
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        if ((reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) && level.getBiome(blockPosition()).is(MegaloraptorEntity.BIOMES)) escort(level, difficulty);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
    void escort(ServerLevelAccessor level, DifficultyInstance difficulty) {
        for (int side = -1; side <= 1; side += 2) {
            MegaloraptorEntity raptor = MonsterUpdate7.MEGALORAPTOR.get().create(level.getLevel()); if (raptor == null) return;
            raptor.moveTo(getX() + side * 1.6, getY(), getZ() + 0.6, getYRot(), 0);
            if (!level.noCollision(raptor)) raptor.moveTo(getX(), getY(), getZ(), getYRot(), 0);
            raptor.finalizeSpawn(level, difficulty, MobSpawnType.MOB_SUMMONED, null); level.addFreshEntity(raptor);
        }
    }
}
