package net.megonha.ucdm.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** One wall of the Maze of Thorns: nobody but him goes through it, touching it hurts, three blows cut it and any flame burns it, and those joined to it. */
public class DryoskelThornsEntity extends DryoskelSpellEntity {
    /** Whether it runs from east to west (or from north to south), and the tick it caught fire at, or -1. */
    private static final EntityDataAccessor<Boolean> EAST = SynchedEntityData.defineId(DryoskelThornsEntity.class, EntityDataSerializers.BOOLEAN), SOLID = SynchedEntityData.defineId(DryoskelThornsEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LIT = SynchedEntityData.defineId(DryoskelThornsEntity.class, EntityDataSerializers.INT);
    public static final int LIFE = 240, RISE = 14, WITHER = 14, BURN = 18;
    /** Half its length and half its thickness, how high it stands and how deep it goes. */
    public static final double LONG = 2.5, THICK = 0.4, TALL = 3, DEEP = 1.5;
    private int blows = 3, lastBlow = -100; private boolean spreads;
    /** Client: when it was last struck. */
    public int struckAt = -100;
    public DryoskelThornsEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(EAST, true); builder.define(SOLID, false); builder.define(LIT, -1); }
    void setup(boolean east) { entityData.set(EAST, east); setBoundingBox(makeBoundingBox()); }
    public boolean east() { return entityData.get(EAST); }
    public int litAt() { return entityData.get(LIT); }
    /** How far out of the ground it is, from 0 to 1. */
    public float grown(float partial) { float up = Mth.clamp((tickCount + partial) / RISE, 0, 1); return (1 - (1 - up) * (1 - up)) * (1 - fading(partial, WITHER)); }
    @Override protected AABB makeBoundingBox() {
        double x = entityData == null || east() ? LONG : THICK, z = entityData == null || east() ? THICK : LONG; return new AABB(getX() - x, getY() - DEEP, getZ() - z, getX() + x, getY() + TALL, getZ() + z);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (EAST.equals(key)) setBoundingBox(makeBoundingBox()); }
    @Override public boolean canBeCollidedWith() { return !isRemoved() && entityData.get(SOLID) && litAt() < 0; }
    @Override protected void act(ServerLevel server) {
        if (tickCount == 1) { playSound(SoundEvents.SWEET_BERRY_BUSH_PLACE, 1.4F, 0.5F); bits(server, Blocks.ROOTED_DIRT, position().add(0, 0.2, 0), 14, east() ? 1.6 : 0.3, 0.1); }
        if (litAt() >= 0) {
            int since = tickCount - litAt(); server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.4, getZ(), 6, east() ? 1.4 : 0.3, 0.9, east() ? 0.3 : 1.4, 0.02);
            if (since == 8 && spreads) {   // (the game only looks for the middle of an entity two blocks further than asked, and theirs may be in the next chunk, further than that)
                AABB beside = getBoundingBox().inflate(0.4);
                for (DryoskelThornsEntity near : server.getEntitiesOfClass(DryoskelThornsEntity.class, beside.inflate(LONG), t -> t != this && t.caster == caster && t.getBoundingBox().intersects(beside))) near.light(false);
            }
            return;
        }
        if (tickCount < RISE) return;
        var touching = server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.12, 0, 0.12), this::prey);
        if (!entityData.get(SOLID) && server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().deflate(0.02), this::prey).isEmpty()) entityData.set(SOLID, true);   // never around somebody
        for (LivingEntity victim : touching) if (caster.pricks(victim)) { victim.invulnerableTime = 0; caster.harm(victim, caster.skill("thorns")); playSound(SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, 1, 0.8F); }
        if (tickCount % 5 == 0 && !server.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, getBoundingBox().inflate(0.2), e -> e != this && e.isOnFire() && !(e instanceof DryoskelThornsEntity)).isEmpty()) light(true);
        else if (tickCount % 10 == 0 && net.minecraft.core.BlockPos.betweenClosedStream(getBoundingBox().inflate(0.3)).anyMatch(pos -> DryoskelSwarmEntity.burns(server.getBlockState(pos)))) light(true);
    }
    void light(boolean spread) { if (litAt() >= 0 || life() - tickCount <= WITHER) return; spreads = spread; entityData.set(LIT, tickCount); live(tickCount + BURN); playSound(SoundEvents.FIRECHARGE_USE, 1.4F, 0.8F); }
    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand); boolean lighter = held.is(Items.FLINT_AND_STEEL), once = held.is(Items.FIRE_CHARGE);
        if (!lighter && !once && !held.is(Items.TORCH) && !held.is(Items.SOUL_TORCH) || litAt() >= 0) return InteractionResult.PASS;
        if (!level().isClientSide) { light(true); if (lighter) held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand)); else if (once) held.consume(1, player); }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public boolean isPickable() { return litAt() < 0 && tickCount > 2; }
    @Override public boolean isAttackable() { return isPickable(); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || !isAttackable() || isRemoved() || amount <= 0) return false;
        if (source.is(DamageTypeTags.IS_FIRE) || source.getDirectEntity() != null && source.getDirectEntity().isOnFire()) { light(true); return true; }
        if (tickCount - lastBlow < 4 || !foe(source.getEntity())) return false;
        lastBlow = tickCount; bits(server, Blocks.ROOTED_DIRT, position().add(0, 1.4, 0), 16, east() ? 1.2 : 0.3, 0.8); playSound(SoundEvents.ROOTS_BREAK, 2, 0.8F);
        if (--blows > 0) { server.broadcastEntityEvent(this, (byte) 5); return true; }
        bits(server, Blocks.JUNGLE_LEAVES, position().add(0, 1.4, 0), 40, east() ? 1.4 : 0.3, 1); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.2F, 0.7F); discard(); return true;
    }
    @Override public void handleEntityEvent(byte event) { if (event == 5) struckAt = tickCount; else super.handleEntityEvent(event); }
}
