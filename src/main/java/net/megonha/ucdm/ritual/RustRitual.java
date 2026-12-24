package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BossMovement;
import net.megonha.ucdm.entity.BossProgression;
import net.megonha.ucdm.entity.ZasworderEntity;
import net.megonha.ucdm.network.RustedGolemPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * How Zasworder is called. An iron sword left ten seconds under water comes out rusted; in the rain, five blows of it rust an
 * Iron Golem from head to foot. The golem locks up, cracks, and Zasworder tears it open from the inside.
 */
public final class RustRitual {
    /** On the golem (both sides, see {@link RustedGolemPayload}): blows taken, 6 once it cracks. */
    public static final String RUST = "UcdmRustHits";
    private static final String WATER_TICKS = "UcdmIronWaterTicks", LOCK = "UcdmRustLock", CALLER = "UcdmRustCaller";
    /** Ticks the golem stands locked until Zasworder comes, cracking half way through, and ticks its body then still holds. */
    public static final int HITS = 5, LOCK_TICKS = 40, CRACK_TICK = 18, BURST_TICKS = 10;
    private RustRitual() { }

    public static void entityTick(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide) return;
        if (event.getEntity() instanceof ItemEntity item) tickWater(item);
        else if (event.getEntity() instanceof IronGolem golem && golem.getPersistentData().contains(LOCK)) tickLocked(golem);
    }

    public static void tickWater(ItemEntity entity) {
        if (!entity.getItem().is(Items.IRON_SWORD) || !entity.isInWater()) {
            entity.getPersistentData().remove(WATER_TICKS);
            return;
        }
        int ticks = entity.getPersistentData().getInt(WATER_TICKS) + 1;
        if (ticks >= 200) {
            entity.setItem(rustedSword(entity.getItem()));
            entity.getPersistentData().remove(WATER_TICKS);
        } else entity.getPersistentData().putInt(WATER_TICKS, ticks);
    }

    public static ItemStack rustedSword(ItemStack original) {
        ItemStack result = new ItemStack(UCDM.RUSTED_SWORD.get(), original.getCount());
        if (original.has(DataComponents.CUSTOM_NAME)) result.set(DataComponents.CUSTOM_NAME, original.get(DataComponents.CUSTOM_NAME));
        return result;
    }

    // --- The golem ---
    public static void golemStruck(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof IronGolem golem && event.getSource().getEntity() instanceof ServerPlayer player && event.getSource().getDirectEntity() == player
                && player.getMainHandItem().is(UCDM.RUSTED_SWORD.get())) strike(golem, player);
    }
    private static boolean inRain(IronGolem golem) { return golem.level().isRainingAt(BlockPos.containing(golem.getX(), golem.getBoundingBox().maxY, golem.getZ())); }

    /** One blow of the Rusted Sword. Returns whether the golem rusted a little more. */
    public static boolean strike(IronGolem golem, ServerPlayer player) {
        var data = golem.getPersistentData();
        if (golem.isRemoved() || data.contains(LOCK)) return false;
        if (!inRain(golem)) { player.displayClientMessage(Component.translatable("message.ucdm.golem_needs_rain"), true); return false; }
        if (!BossProgression.mayCall(player, UCDM.ZASWORDER.get())) return false;
        ServerLevel level = player.serverLevel();
        int hits = data.getInt(RUST) + 1;
        if (landing(level, golem) == null) { player.displayClientMessage(Component.translatable("message.ucdm.zasworder_no_space"), false); return false; }
        show(golem, hits);
        level.sendParticles(rust(), golem.getX(), golem.getY(0.6), golem.getZ(), 25, 0.5, 0.7, 0.5, 0.05);
        golem.playSound(SoundEvents.COPPER_HIT, 1.5F, 0.9F - hits * 0.1F); golem.playSound(SoundEvents.IRON_GOLEM_DAMAGE, 1, 1 - hits * 0.1F);
        if (hits < HITS) {   // its joints seize up, blow after blow
            golem.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 1200, hits - 1, false, false));
            golem.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, hits - 1, false, false));
            return true;
        }
        data.putInt(LOCK, 0); data.putUUID(CALLER, player.getUUID());
        golem.setHealth(Math.max(1, golem.getHealth()));
        golem.setNoAi(true); golem.setInvulnerable(true); golem.setTarget(null); golem.setPersistenceRequired();
        return true;
    }
    private static void show(IronGolem golem, int stage) {
        golem.getPersistentData().putInt(RUST, stage);
        PacketDistributor.sendToPlayersTrackingEntity(golem, new RustedGolemPayload(golem.getId(), stage));
    }
    public static void startTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof IronGolem golem && event.getEntity() instanceof ServerPlayer player && golem.getPersistentData().getInt(RUST) > 0)
            PacketDistributor.sendToPlayer(player, new RustedGolemPayload(golem.getId(), golem.getPersistentData().getInt(RUST)));
    }
    private static BlockParticleOption rust() { return new BlockParticleOption(ParticleTypes.BLOCK, UCDM.RUSTED_METAL.get().defaultBlockState()); }
    private static Vec3 landing(ServerLevel level, IronGolem golem) {
        ZasworderEntity boss = UCDM.ZASWORDER.get().create(level);
        return boss == null ? null : BossMovement.nearbyLanding(level, boss, golem.position());
    }

    /** Locked: it shudders and cracks; at LOCK_TICKS Zasworder begins to come out, and its body bursts soon after. */
    private static void tickLocked(IronGolem golem) {
        var data = golem.getPersistentData();
        ServerLevel level = (ServerLevel) golem.level();
        int ticks = data.getInt(LOCK) + 1;
        data.putInt(LOCK, ticks);
        golem.setDeltaMovement(0, golem.getDeltaMovement().y, 0);
        if (ticks == CRACK_TICK) show(golem, HITS + 1);
        if (ticks % 8 == 2) {
            golem.playSound(SoundEvents.IRON_GOLEM_DAMAGE, 1.5F, 0.5F); golem.playSound(UCDM.ZASWORDER_BLADE_RING.get(), 0.8F, 0.5F + ticks * 0.01F);
            level.sendParticles(rust(), golem.getX(), golem.getY(0.6), golem.getZ(), 10 + ticks, 0.5, 0.8, 0.5, 0.1);
        }
        if (ticks == LOCK_TICKS && !summon(level, golem)) {   // no room any more: the rust comes off and the golem lives
            data.remove(LOCK); show(golem, 0); golem.setNoAi(false); golem.setInvulnerable(false);
            if (level.getPlayerByUUID(data.getUUID(CALLER)) instanceof ServerPlayer player) player.displayClientMessage(Component.translatable("message.ucdm.zasworder_no_space"), false);
        }
        if (ticks < LOCK_TICKS + BURST_TICKS) return;
        golem.playSound(SoundEvents.IRON_GOLEM_DEATH, 2, 0.6F); golem.playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.5F, 0.5F);
        level.sendParticles(rust(), golem.getX(), golem.getY(0.55), golem.getZ(), 140, 0.7, 0.9, 0.7, 0.4);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), golem.getX(), golem.getY(0.55), golem.getZ(), 60, 0.6, 0.8, 0.6, 0.4);
        golem.spawnAtLocation(new ItemStack(UCDM.RUST.get(), 4));
        golem.discard();
    }
    private static boolean summon(ServerLevel level, IronGolem golem) {
        ZasworderEntity boss = UCDM.ZASWORDER.get().create(level);
        Vec3 spot = boss == null ? null : BossMovement.nearbyLanding(level, boss, golem.position());
        if (spot == null) return false;
        boss.moveTo(spot.x, spot.y, spot.z, golem.yBodyRot, 0);
        boss.yBodyRot = golem.yBodyRot; boss.setYHeadRot(golem.yBodyRot);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.TRIGGERED, null);
        if (level.getPlayerByUUID(golem.getPersistentData().getUUID(CALLER)) instanceof ServerPlayer player) boss.setTarget(player);
        boss.beginEmergence();
        return level.addFreshEntity(boss);
    }
}
