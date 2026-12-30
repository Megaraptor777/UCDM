package net.megonha.ucdm.trap;

import java.util.UUID;
import net.megonha.ucdm.trap.CageTrapBlock.Stage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What is in a cage: the creature, as it was saved, or the bait; and who set it, for the boss that treads on it. */
public class CageTrapBlockEntity extends BlockEntity {
    /** How far a bait is smelt from, and how often those who smell it make for it. */
    public static final int SMELL = 16, CALLS = 20;
    static final int RATTLE = 1, LET_OUT = 2;
    private CustomData caged = CustomData.EMPTY; private ItemStack bait = ItemStack.EMPTY; private UUID setBy;
    /** Client: how far down the doors are (1 shut), and when it last shook or let its creature out. */
    private float door = -1, doorO; public long shookAt = -100, letOutAt = -100;
    /** Client: the creature, to be drawn; the renderer makes it. */
    public Entity shown; public CustomData shownOf;

    public CageTrapBlockEntity(BlockPos pos, BlockState state) { super(CageTraps.BLOCK_ENTITY.get(), pos, state); }
    public CageTraps.Tier tier() { return ((CageTrapBlock) getBlockState().getBlock()).tier; }
    public boolean occupied() { return !caged.isEmpty(); }
    public CustomData caged() { return caged; }
    public ItemStack bait() { return bait; }
    void setBait(ItemStack stack) { bait = stack; sync(); }
    void setBy(LivingEntity who) { setBy = who.getUUID(); setChanged(); }
    private void sync() { setChanged(); if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }
    private void stage(Stage stage) { level.setBlockAndUpdate(worldPosition, getBlockState().setValue(CageTrapBlock.STAGE, stage)); }

    // --- Catching ---
    /** Something is in it, or on it: it is caught, or too big for it, or a boss. */
    void stepped(ServerLevel server, Mob mob) {
        if (CageTraps.boss(mob)) { shatter(server, mob); return; }
        if (!CageTraps.holds(mob)) return;
        if (!CageTraps.fits(tier(), mob)) { bend(server); return; }
        capture(server, mob);
    }
    private void capture(ServerLevel server, Mob mob) {
        mob.stopRiding(); mob.ejectPassengers(); if (mob.isLeashed()) mob.dropLeash(true, true);
        CompoundTag tag = new CompoundTag(); if (!mob.save(tag)) return;
        Vec3 at = mob.position(); double w = mob.getBbWidth(), h = mob.getBbHeight();
        server.sendParticles(ParticleTypes.POOF, at.x, at.y + h / 2, at.z, (int) Mth.clamp(10 + w * h * 3, 12, 90), w / 3, h / 4, w / 3, 0.04);
        mob.discard(); caged = CustomData.of(tag); eaten(server); bait = ItemStack.EMPTY; stage(Stage.SHUT); sync(); dust(server, 14);
        server.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.6F, 0.6F); server.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.6F, 0.7F);
        server.blockEvent(worldPosition, getBlockState().getBlock(), RATTLE, 0);
    }
    private void eaten(ServerLevel server) {
        if (bait.isEmpty()) return; Vec3 at = worldPosition.getCenter();
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, bait), at.x, at.y - 0.2, at.z, 12, 0.15, 0.1, 0.15, 0.06); server.playSound(null, worldPosition, SoundEvents.GENERIC_EAT, SoundSource.BLOCKS, 1, 0.9F);
    }
    private void bend(ServerLevel server) {
        eaten(server); bait = ItemStack.EMPTY; stage(Stage.BENT); sync(); dust(server, 30);
        server.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.7F, 0.6F); server.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.6F, 0.6F);
    }
    /** A boss is not to be held: the cage flies to pieces, and it turns on whoever set it. */
    private void shatter(ServerLevel server, Mob boss) {
        Vec3 at = worldPosition.getCenter(); dust(server, 90); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 40, 0.4, 0.4, 0.4, 0.6);
        server.playSound(null, worldPosition, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 2, 0.6F); server.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 2, 0.5F);
        UUID who = setBy; server.destroyBlock(worldPosition, false, boss);
        if (who != null && server.getEntity(who) instanceof LivingEntity setter && setter.isAlive() && setter.distanceToSqr(at) < 64 * 64 && !(setter instanceof Player player && (player.isCreative() || player.isSpectator()))) boss.setTarget(setter);
    }
    private void dust(ServerLevel server, int count) {
        Vec3 at = worldPosition.getCenter(); server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockState()), at.x, at.y, at.z, count, 0.35, 0.35, 0.35, 0.1);
    }

    // --- Letting out ---
    /** The creature steps out where there is room for it, ahead of the cage if it can; if there is none, it stays in. */
    public boolean release(ServerLevel server) {
        if (!occupied()) return false;
        Entity entity = EntityType.loadEntityRecursive(caged.copyTag(), server, loaded -> loaded);
        if (entity == null) return false;
        Vec3 spot = room(server, entity); if (spot == null) return false;
        if (server.getEntity(entity.getUUID()) != null) entity.setUUID(Mth.createInsecureUUID(server.random));   // copied in creative: they are two now
        Vec3 away = spot.subtract(worldPosition.getBottomCenter()); float yaw = away.horizontalDistanceSqr() < 0.1 ? getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot() : (float) Math.toDegrees(Math.atan2(-away.x, away.z));
        entity.moveTo(spot.x, spot.y, spot.z, yaw, 0); entity.setYHeadRot(yaw); entity.setYBodyRot(yaw); entity.setDeltaMovement(Vec3.ZERO); entity.fallDistance = 0;
        if (entity instanceof Mob mob) mob.setPersistenceRequired();   // whoever went to the trouble of catching it does not lose it for looking away
        if (!server.addFreshEntity(entity)) return false;
        caged = CustomData.EMPTY; sync(); server.blockEvent(worldPosition, getBlockState().getBlock(), LET_OUT, 0);
        server.sendParticles(ParticleTypes.POOF, spot.x, spot.y + entity.getBbHeight() / 2, spot.z, 24, entity.getBbWidth() / 3, entity.getBbHeight() / 4, entity.getBbWidth() / 3, 0.03);
        server.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.6F, 0.7F); if (entity instanceof Mob mob) mob.playAmbientSound();
        return true;
    }
    private Vec3 room(ServerLevel server, Entity entity) {
        Direction front = getBlockState().getValue(HorizontalDirectionalBlock.FACING); double w = entity.getBbWidth(), h = entity.getBbHeight(), far = 0.6 + w / 2; Vec3 floor = worldPosition.getBottomCenter();
        for (Direction way : new Direction[]{front, front.getOpposite(), front.getClockWise(), front.getCounterClockWise()}) for (int up : new int[]{0, 1, -1, 2, 3}) {
            Vec3 at = floor.add(way.getStepX() * far, up, way.getStepZ() * far); if (free(server, entity, at, w, h)) return at;
        }
        Vec3 above = floor.add(0, 1, 0); return free(server, entity, above, w, h) ? above : null;
    }
    private static boolean free(ServerLevel server, Entity entity, Vec3 at, double w, double h) { return server.noCollision(entity, new AABB(at.x - w / 2, at.y, at.z - w / 2, at.x + w / 2, at.y + h, at.z + w / 2).deflate(1.0E-5)); }

    // --- Each tick ---
    static void serverTick(Level level, BlockPos pos, BlockState state, CageTrapBlockEntity cage) {
        long time = level.getGameTime() + pos.asLong() % 97;
        if (cage.occupied()) { if (time % 160 == 0) { level.blockEvent(pos, state.getBlock(), RATTLE, 0); level.playSound(null, pos, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.7F, 0.7F + level.random.nextFloat() * 0.3F); } return; }
        if (time % CALLS != 0 || cage.bait.isEmpty() || state.getValue(CageTrapBlock.STAGE) != Stage.OPEN) return;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(SMELL, 6, SMELL), mob -> mob.isAlive() && !mob.isNoAi() && mob.getTarget() == null && !mob.isPassenger() && !mob.isLeashed() && !mob.isSleeping()
                && !(mob instanceof TamableAnimal pet && pet.isOrderedToSit()) && !CageTraps.boss(mob) && CageTraps.likes(mob, cage.bait))) {
            double x = pos.getX() + 0.5, y = pos.getY() + 0.125, z = pos.getZ() + 0.5;
            if (mob.distanceToSqr(x, y, z) < Mth.square(1.5 + mob.getBbWidth() / 2)) { mob.getNavigation().stop(); mob.getMoveControl().setWantedPosition(x, y, z, 1); }   // the last step, all the way in
            else mob.getNavigation().moveTo(mob.getNavigation().createPath(pos, 0), 1);
        }
    }
    static void clientTick(Level level, BlockPos pos, BlockState state, CageTrapBlockEntity cage) {
        long out = level.getGameTime() - cage.letOutAt; boolean down = state.getValue(CageTrapBlock.STAGE) == Stage.SHUT && !(out >= 0 && out < 14);
        if (cage.door < 0) cage.door = down ? 1 : 0;
        cage.doorO = cage.door; cage.door = Mth.approach(cage.door, down ? 1 : 0, down ? 0.4F : 0.17F);
        if (!cage.bait.isEmpty() && level.random.nextInt(50) == 0) level.addParticle(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.3 + level.random.nextDouble() * 0.4, pos.getY() + 0.5, pos.getZ() + 0.3 + level.random.nextDouble() * 0.4, 0, 0.02, 0);
    }
    /** How far down its doors are, from 0 (up) to 1 (shut). */
    public float door(float partial) { return door < 0 ? getBlockState().getValue(CageTrapBlock.STAGE) == Stage.SHUT ? 1 : 0 : Mth.lerp(partial, doorO, door); }
    @Override public boolean triggerEvent(int id, int param) {
        if (id != RATTLE && id != LET_OUT) return super.triggerEvent(id, param);
        if (level != null && level.isClientSide) { if (id == RATTLE) shookAt = level.getGameTime(); else letOutAt = level.getGameTime(); }
        return true;
    }

    // --- Kept ---
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries); if (occupied()) tag.put("Caged", caged.copyTag()); if (!bait.isEmpty()) tag.put("Bait", bait.save(registries)); if (setBy != null) tag.putUUID("SetBy", setBy);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries); caged = tag.contains("Caged", 10) ? CustomData.of(tag.getCompound("Caged")) : CustomData.EMPTY; bait = ItemStack.parseOptional(registries, tag.getCompound("Bait")); setBy = tag.hasUUID("SetBy") ? tag.getUUID("SetBy") : null;
    }
    @Override protected void applyImplicitComponents(DataComponentInput input) { super.applyImplicitComponents(input); caged = input.getOrDefault(CageTraps.CAGED.get(), CustomData.EMPTY); }
    @Override protected void collectImplicitComponents(DataComponentMap.Builder builder) { super.collectImplicitComponents(builder); if (occupied()) builder.set(CageTraps.CAGED.get(), caged); }
    @Override public void removeComponentsFromTag(CompoundTag tag) { tag.remove("Caged"); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { CompoundTag tag = saveWithoutMetadata(registries); tag.remove("SetBy"); tag.putBoolean("Known", true); return tag; }   // (an empty tag would not be read)
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
