package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Living Carpet: a wave of moss and stone that rolls along the ground, tossing whoever does not jump over it and leaving moss behind. */
public class LushWaveEntity extends Entity {
    private static final EntityDataAccessor<BlockState> STONE = SynchedEntityData.defineId(LushWaveEntity.class, EntityDataSerializers.BLOCK_STATE);
    public static final int LIFE = 38, WIDTH = 7;
    static final double SPEED = 0.7, CLEARANCE = 1.05;
    private UUID owner;
    private float damage;
    private boolean sows;
    private final Set<UUID> struck = new HashSet<>();

    public LushWaveEntity(EntityType<? extends LushWaveEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    void setup(LushfiendEntity caster, float damage, boolean sows) {
        owner = caster.getUUID(); this.damage = damage; this.sows = sows;
        BlockState ground = level().getBlockState(blockPosition().below()); if (!ground.isAir() && ground.isSolidRender(level(), blockPosition().below())) entityData.set(STONE, ground);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(STONE, Blocks.STONE.defaultBlockState()); }
    public BlockState stone() { return entityData.get(STONE); }
    /** How high it stands, 0 to 1: it swells as it leaves his fists and dies down at the end. */
    public float swell(float partial) { float t = tickCount + partial; return Mth.clamp(Math.min(t / 5, (LIFE - t) / 7), 0, 1); }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= LIFE || owner == null || !(server.getEntity(owner) instanceof LushfiendEntity caster)) { discard(); return; }
        Vec3 forward = Vec3.directionFromRotation(0, getYRot()), side = new Vec3(-forward.z, 0, forward.x), next = LushfiendEntity.ground(server, position().add(forward.scale(SPEED)));
        if (next.y - getY() > 2.1) { LushfiendEntity.dust(server, position(), 60, 2); playSound(SoundEvents.DEEPSLATE_BREAK, 3, 0.5F); discard(); return; }   // it breaks against a wall
        setPos(next);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(WIDTH / 2.0 + 1, 1, WIDTH / 2.0 + 1), e -> BossTargeting.validVictim(caster, e))) {
            Vec3 off = victim.position().subtract(position());
            if (Math.abs(off.dot(forward)) > 0.8 + victim.getBbWidth() / 2 || Math.abs(off.dot(side)) > WIDTH / 2.0 + victim.getBbWidth() / 2 || off.y > CLEARANCE || off.y < -2 || !struck.add(victim.getUUID())) continue;
            caster.strike(victim, damage, forward.scale(0.5), 0.85);
        }
        for (int i = -3; i <= 3; i++) {
            Vec3 at = position().add(side.scale(i));
            if (random.nextInt(2) == 0) LushfiendEntity.dust(server, at, 3, 0.4);
            BlockPos under = BlockPos.containing(at).below();
            BlockState mossy = LushfiendEntity.mossyVersion(server.getBlockState(under));
            if (mossy != null && random.nextInt(2) == 0 && server.getBlockEntity(under) == null) server.setBlockAndUpdate(under, mossy);
        }
        if (tickCount % 4 == 0) playSound(SoundEvents.MOSS_BREAK, 2.5F, 0.6F);
        if (sows && tickCount % 12 == 11) caster.grow(server, LushGrowthEntity.PLANT, LushfiendEntity.ground(server, position().add(side.scale(random.nextInt(5) - 2)).subtract(forward.scale(1.5))), random.nextFloat() * 360);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
