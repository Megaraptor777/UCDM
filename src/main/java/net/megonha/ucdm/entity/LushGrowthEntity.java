package net.megonha.ucdm.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * What Lushfiend grows: the carnivorous flowers of his garden, his own plates stuck in the ground and the vines that tie
 * them into a fence, the stone spikes left by his ray, the roots that hold and drain, and the flower on the head of every
 * creature he controls. All but the spikes can be cut down in a few blows, or at once with shears; fire eats the flowers.
 */
public class LushGrowthEntity extends Entity {
    public static final int PLANT = 0, PLATE = 1, FENCE = 2, SPIKE = 3, ROOT = 4, BUD = 5;
    /** How many blows each takes, how long it stands (0: until its owner says so) and how long it takes to rise. */
    private static final int[] BLOWS = {3, 4, 2, 0, 4, 1}, LIFE = {400, 260, 240, 40, 130, 0};
    private static final EntityDimensions[] SIZE = {EntityDimensions.scalable(1.3F, 2.3F), EntityDimensions.scalable(1.5F, 2.2F), EntityDimensions.scalable(1.7F, 2.2F), EntityDimensions.scalable(1.4F, 2F),
            EntityDimensions.scalable(1.9F, 2.1F), EntityDimensions.scalable(0.8F, 0.6F)};
    /** Ticks a plate flies before it strikes the ground, ticks after opening its mouth that a flower bites, and ticks anything takes to sink back. */
    public static final int FLIGHT = 12, BITE_AT = 5, BITE_TICKS = 14, SINK = 8;
    static final double BITE_REACH = 2.7;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(LushGrowthEntity.class, EntityDataSerializers.INT), SEAT = SynchedEntityData.defineId(LushGrowthEntity.class, EntityDataSerializers.INT),
            SINKING = SynchedEntityData.defineId(LushGrowthEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> ORIGIN = SynchedEntityData.defineId(LushGrowthEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> SPAN = SynchedEntityData.defineId(LushGrowthEntity.class, EntityDataSerializers.FLOAT);

    private UUID owner;
    private int blows, lastBlow = -100, biteTicks = -1, biteCooldown = 20;
    private LushGrowthEntity from, to;
    private final Map<UUID, Integer> scratched = new HashMap<>();
    /** Client: when it last bit, and when it was last struck. */
    public int biteStarted = -100, struckAt = -100;
    /** Client: where the flower on a head is, from the feet of whoever wears it, once its model has been measured. */
    @Nullable public Vec3 worn;

    public LushGrowthEntity(EntityType<? extends LushGrowthEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    void setup(LushfiendEntity caster, int kind) { owner = caster.getUUID(); entityData.set(KIND, kind); blows = BLOWS[kind]; refreshDimensions(); }
    /** The roots around whoever they hold, and the flower on whoever wears it. */
    void sit(LivingEntity seat) { entityData.set(SEAT, seat.getId()); }
    void flyFrom(Vec3 origin) { entityData.set(ORIGIN, origin.toVector3f()); }
    void tie(LushGrowthEntity a, LushGrowthEntity b) { from = a; to = b; entityData.set(SPAN, (float) a.position().subtract(b.position()).horizontalDistance()); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(KIND, PLANT); builder.define(SEAT, -1); builder.define(SINKING, 0); builder.define(ORIGIN, new Vector3f()); builder.define(SPAN, 3F); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (KIND.equals(key)) refreshDimensions(); }
    @Override public EntityDimensions getDimensions(Pose pose) { return SIZE[kind()]; }
    public int kind() { return entityData.get(KIND); }
    @Nullable public LivingEntity seat() { return level().getEntity(entityData.get(SEAT)) instanceof LivingEntity living ? living : null; }
    public Vec3 origin() { Vector3f v = entityData.get(ORIGIN); return new Vec3(v.x, v.y, v.z); }
    public float span() { return entityData.get(SPAN); }
    /** 0 in the ground, 1 fully out. */
    public float risen(float partial) {
        float out = kind() == PLATE ? 1 : Mth.clamp((tickCount + partial) / (kind() == SPIKE ? 4F : 8F), 0, 1);
        int sinking = entityData.get(SINKING);
        return sinking == 0 ? out : Math.min(out, Mth.clamp((sinking + SINK - tickCount - partial) / SINK, 0, 1));
    }
    boolean holding() { return isAlive() && entityData.get(SINKING) == 0; }
    /** It lets go and sinks back into the ground. */
    void wither() { if (entityData.get(SINKING) == 0) entityData.set(SINKING, tickCount); }
    @Nullable private LushfiendEntity caster(ServerLevel server) { return owner != null && server.getEntity(owner) instanceof LushfiendEntity caster ? caster : null; }

    @Override public void tick() {
        super.tick();
        if (kind() == BUD && seat() != null) { LivingEntity seat = seat(); setPos(level().isClientSide && worn != null ? seat.position().add(worn) : seat.position().add(0, seat.getBbHeight(), 0)); setYRot(seat.yBodyRot); }
        if (!(level() instanceof ServerLevel server)) return;
        int sinking = entityData.get(SINKING);
        if (sinking > 0) { if (tickCount >= sinking + SINK) discard(); return; }
        LushfiendEntity caster = caster(server);
        if (LIFE[kind()] > 0 && tickCount >= LIFE[kind()] || kind() != BUD && (caster == null || !caster.isAlive())) { wither(); return; }
        if (tickCount == 1 && kind() != BUD && kind() != PLATE && kind() != FENCE) { LushfiendEntity.dust(server, position(), 22, 0.6); playSound(SoundEvents.ROOTED_DIRT_BREAK, 1.6F, 0.7F); }
        switch (kind()) {
            case PLANT -> tickPlant(server, caster);
            case PLATE -> { if (tickCount == FLIGHT) land(server, caster); }
            case FENCE -> tickFence(server, caster);
            case SPIKE -> { if (tickCount == 3) for (LivingEntity victim : near(server, caster, 1.5)) caster.strike(victim, LushfiendEntity.skill("stone_spikes"), Vec3.ZERO, 0.75); }
            case ROOT -> hold();
            default -> { if (!(seat() instanceof Mob mob) || !mob.isAlive() || !LushfiendCall.controlled(mob)) discard(); }
        }
    }
    private List<LivingEntity> near(ServerLevel server, LushfiendEntity caster, double radius) {
        return server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 0.5, radius), e -> BossTargeting.validVictim(caster, e) && Math.hypot(e.getX() - getX(), e.getZ() - getZ()) <= radius + e.getBbWidth() / 2);
    }
    private void tickPlant(ServerLevel server, LushfiendEntity caster) {
        if (tickCount % 5 == 0 && burning(server)) { burn(server); return; }
        if (biteCooldown > 0) biteCooldown--;
        if (tickCount < 10) return;
        LivingEntity prey = near(server, caster, 5).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (prey != null && (biteTicks < 0 || biteTicks < BITE_AT - 1)) setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(prey.getZ() - getZ(), prey.getX() - getX())) - 90, 14));
        if (biteTicks >= 0) {
            if (++biteTicks == BITE_AT) {
                Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
                for (LivingEntity victim : near(server, caster, BITE_REACH)) if (victim.position().subtract(position()).multiply(1, 0, 1).normalize().dot(ahead) > 0.4 || distanceTo(victim) < 1) caster.strike(victim, LushfiendEntity.skill("garden_bite"), Vec3.ZERO, 0);
                playSound(SoundEvents.EVOKER_FANGS_ATTACK, 2, 1.2F);
            }
            if (biteTicks >= BITE_TICKS) { biteTicks = -1; biteCooldown = 14; }
        } else if (prey != null && biteCooldown == 0 && Math.hypot(prey.getX() - getX(), prey.getZ() - getZ()) <= BITE_REACH + prey.getBbWidth() / 2) {
            biteTicks = 0; server.broadcastEntityEvent(this, (byte) 4);
        }
    }
    private boolean burning(ServerLevel server) {
        if (isOnFire()) return true;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(getX() - 0.6, getY(), getZ() - 0.6), BlockPos.containing(getX() + 0.6, getY() + 1, getZ() + 0.6)))
            if (server.getBlockState(pos).getBlock() instanceof BaseFireBlock || server.getFluidState(pos).is(FluidTags.LAVA)) return true;
        return false;
    }
    private void burn(ServerLevel server) {
        server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1, getZ(), 40, 0.4, 0.8, 0.4, 0.05); server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 15, 0.4, 0.8, 0.4, 0.02);
        playSound(SoundEvents.FIRECHARGE_USE, 1.5F, 1.2F); discard();
    }
    /** A plate strikes the ground, on whoever stands there. */
    private void land(ServerLevel server, LushfiendEntity caster) {
        for (LivingEntity victim : near(server, caster, 1.5)) caster.strike(victim, LushfiendEntity.skill("plates"), Vec3.ZERO, 0.3);
        LushfiendEntity.dust(server, position(), 25, 0.6); playSound(SoundEvents.DEEPSLATE_BREAK, 2.5F, 0.6F); playSound(SoundEvents.ANVIL_LAND, 0.8F, 0.6F);
    }
    /** Whoever touches the vines is scratched by their thorns and pushed back to the side they came from. */
    private void tickFence(ServerLevel server, LushfiendEntity caster) {
        if (from == null || to == null || !from.holding() || !to.holding()) { wither(); return; }
        Vec3 along = to.position().subtract(from.position()).multiply(1, 0, 1).normalize(), across = new Vec3(-along.z, 0, along.x);
        double half = span() / 2;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(half + 1, 2.4, half + 1), e -> BossTargeting.validVictim(caster, e))) {
            Vec3 off = victim.position().subtract(position());
            double side = off.dot(across);
            if (Math.abs(off.dot(along)) > half || Math.abs(side) > 0.35 + victim.getBbWidth() / 2 || off.y > 2.1) continue;
            Vec3 back = across.scale(side >= 0 ? 0.35 : -0.35);
            victim.setDeltaMovement(back.x, Math.min(0.1, victim.getDeltaMovement().y), back.z); victim.hurtMarked = true;
            if (scratched.getOrDefault(victim.getUUID(), 0) <= tickCount) { scratched.put(victim.getUUID(), tickCount + 10); caster.strike(victim, LushfiendEntity.skill("vine_fence"), Vec3.ZERO, 0); }
        }
    }
    /** The roots keep whoever they caught in their midst. */
    private void hold() {
        LivingEntity seat = seat();
        if (seat == null || !seat.isAlive() || seat instanceof ServerPlayer player && (player.isCreative() || player.isSpectator())) { wither(); return; }
        if (seat.position().distanceToSqr(position()) > 0.09) { if (seat instanceof ServerPlayer player) player.teleportTo(getX(), getY(), getZ()); else seat.setPos(position()); }
        seat.setDeltaMovement(Vec3.ZERO); seat.hurtMarked = true; seat.fallDistance = 0;
    }

    // --- Cutting it down ---
    private boolean sturdy() { return kind() != SPIKE && entityData.get(SINKING) == 0; }
    @Override public boolean isPickable() { return sturdy(); }
    @Override public boolean isAttackable() { return sturdy(); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || !sturdy() || isRemoved() || source.getEntity() instanceof LushfiendEntity || amount <= 0) return false;
        if (kind() == PLANT && source.is(DamageTypeTags.IS_FIRE)) { burn(server); return true; }
        if (tickCount - lastBlow < 4 || !(source.getEntity() instanceof LivingEntity) && !source.is(DamageTypeTags.IS_EXPLOSION)) return false;
        lastBlow = tickCount;
        if (--blows > 0) { server.broadcastEntityEvent(this, (byte) 5); chips(server, 10); playSound(kind() == PLATE ? SoundEvents.DEEPSLATE_HIT : SoundEvents.CAVE_VINES_BREAK, 1.6F, 0.8F); return true; }
        cut(server); return true;
    }
    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean fire = kind() == PLANT && (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)), shears = stack.is(Items.SHEARS) && kind() != PLATE;
        if (!sturdy() || !fire && !shears) return InteractionResult.PASS;
        if (level() instanceof ServerLevel server) {
            if (stack.isDamageableItem()) stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand)); else stack.consume(1, player);
            if (fire) burn(server); else { playSound(SoundEvents.SHEEP_SHEAR, 1.5F, 1); cut(server); }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    private void chips(ServerLevel server, int count) {
        BlockState look = switch (kind()) { case PLATE -> Blocks.DEEPSLATE.defaultBlockState(); case ROOT -> Blocks.ROOTED_DIRT.defaultBlockState(); case PLANT, BUD -> Blocks.CHERRY_LEAVES.defaultBlockState(); default -> Blocks.CAVE_VINES.defaultBlockState(); };
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, look), getX(), getY() + getBbHeight() / 2, getZ(), count, getBbWidth() * 0.35, getBbHeight() * 0.3, getBbWidth() * 0.35, 0.1);
    }
    private void cut(ServerLevel server) {
        chips(server, 40); playSound(kind() == PLATE ? SoundEvents.DEEPSLATE_BREAK : SoundEvents.CAVE_VINES_BREAK, 2, 0.6F);
        if (kind() == ROOT) { LushfiendEntity caster = caster(server); if (caster != null) caster.rootCut(); }
        if (kind() == BUD && seat() instanceof Mob mob) LushfiendCall.free(mob);
        discard();
    }
    @Override public void handleEntityEvent(byte event) { if (event == 4) biteStarted = tickCount; else if (event == 5) struckAt = tickCount; else super.handleEntityEvent(event); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
