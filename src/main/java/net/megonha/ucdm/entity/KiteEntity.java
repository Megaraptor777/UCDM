package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.AerocolossusEffectPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Storm Kite in the air, on its string: phantom skin with an ender eye in the middle. It flies for whoever holds it; but
 * from a high place, under a thunderstorm of the Overworld, the sky answers. Lightning runs down the string, a giant violet
 * eye opens in the clouds and looks at who is holding it, and then something bites the kite: Aerocolossus.
 */
public class KiteEntity extends Entity {
    /** How long the kite must stay up in the storm before lightning finds it; when, after that, the eye opens; when it shuts and its owner comes. */
    public static final int LURE = 100, EYE_AT = 40, BITE_AT = 170;
    static final double LINE = 15, EYE_HEIGHT = 46, EYE_AHEAD = 58;
    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(KiteEntity.class, EntityDataSerializers.INT);
    /** Struck by lightning: it glows, and there is no reeling it in any more. */
    private static final EntityDataAccessor<Boolean> STRUCK = SynchedEntityData.defineId(KiteEntity.class, EntityDataSerializers.BOOLEAN);
    private UUID flyer;
    private int lured, struckFor;
    private Vec3 eye;
    private boolean eaten;
    private AerocolossusEntity coming;

    public KiteEntity(EntityType<? extends KiteEntity> type, Level level) { super(type, level); setNoGravity(true); noPhysics = true; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(HOLDER, 0); builder.define(STRUCK, false); }
    @javax.annotation.Nullable public Player holder() { return level().getEntity(entityData.get(HOLDER)) instanceof Player player ? player : null; }
    public boolean struck() { return entityData.get(STRUCK); }
    /** The kite that player has in the air, or null. */
    @javax.annotation.Nullable public static KiteEntity of(Player player) {
        for (KiteEntity kite : player.level().getEntitiesOfClass(KiteEntity.class, player.getBoundingBox().inflate(64))) if (player.getUUID().equals(kite.flyer)) return kite;
        return null;
    }
    public static KiteEntity launch(Player player) {
        KiteEntity kite = UCDM.KITE.get().create(player.level()); if (kite == null) return null;
        kite.flyer = player.getUUID(); kite.entityData.set(HOLDER, player.getId());
        Vec3 at = player.getEyePosition().add(player.getLookAngle().multiply(1, 0, 1).scale(1.5));
        kite.moveTo(at.x, at.y, at.z, player.getYRot(), 0);
        player.level().addFreshEntity(kite);
        return kite;
    }
    /** Why the sky will not answer here, or null if it will: it must be the Overworld, a thunderstorm, the open sky and a high place. */
    @javax.annotation.Nullable public static String missing(Player player) {
        Level level = player.level();
        if (level.dimension() != Level.OVERWORLD || !level.canSeeSky(player.blockPosition().above())) return "sky";
        if (player.getY() < Config.number(Config.AEROCOLOSSUS_KITE_HEIGHT)) return "height";
        return level.isThundering() ? null : "storm";
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) { clientTick(); return; }
        ServerPlayer player = flyer == null ? null : (ServerPlayer) server.getPlayerByUUID(flyer);
        if (coming != null) { if (tickCount % 4 == 0 && !coming.isAlive() || struckFor++ > BITE_AT + 100) discard(); return; }   // still in the air, for its jaws to find
        if (player == null || !player.isAlive() || !struck() && (!holding(player) || player.distanceTo(this) > 60)) { discard(); return; }
        fly(player);
        if (!struck()) {
            if (missing(player) != null) { lured = Math.max(0, lured - 1); return; }
            if (++lured < LURE) return;
            lured = LURE - 40;   // whatever stops it now, it is looked at again two seconds from here
            if (server.getEntitiesOfClass(AerocolossusEntity.class, player.getBoundingBox().inflate(256)).isEmpty() && BossProgression.mayCall(player, UCDM.AEROCOLOSSUS.get())) strike(server);
            return;
        }
        struckFor++;
        if (struckFor == EYE_AT) open(server, player);
        if (struckFor > EYE_AT && struckFor % 24 == 0) server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3, 0.6F);
        if (struckFor >= BITE_AT) { take(player); come(server, player); }
    }
    static boolean holding(Player player) { return player.getMainHandItem().is(UCDM.STORM_KITE.get()) || player.getOffhandItem().is(UCDM.STORM_KITE.get()); }
    /** It hangs downwind of the player, higher the longer it has been up, swaying. */
    private void fly(Player player) {
        double age = tickCount, wind = 0.6 + age * 0.0011, up = Math.min(LINE, 2 + age * 0.22);
        Vec3 goal = player.position().add(Math.cos(wind) * 9 + Math.sin(age * 0.05) * 1.6, up + 2 + Math.sin(age * 0.085) * 1.1, Math.sin(wind) * 9 + Math.cos(age * 0.043) * 1.6);
        Vec3 to = goal.subtract(position()).scale(0.09); if (to.length() > 1.2) to = to.normalize().scale(1.2);
        setPos(position().add(to)); setYRot((float) Math.toDegrees(Math.atan2(player.getZ() - getZ(), player.getX() - getX())) - 90);
        hasImpulse = true;
    }
    void strikeForTest(ServerLevel server) { strike(server); }
    private void strike(ServerLevel server) {
        entityData.set(STRUCK, true); struckFor = 0;
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(server);
        if (bolt != null) { bolt.moveTo(getX(), getY(), getZ()); bolt.setVisualOnly(true); server.addFreshEntity(bolt); }
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 60, 0.8, 0.8, 0.8, 0.4);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.WEATHER, 6, 1.1F);
    }
    /** The eye opens in the clouds, high ahead of the player and beyond the kite, and does not look away from them. */
    private void open(ServerLevel server, ServerPlayer player) {
        Vec3 out = position().subtract(player.position()).multiply(1, 0, 1); out = out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize();
        eye = player.position().add(out.scale(EYE_AHEAD)).add(0, EYE_HEIGHT, 0);
        eye = new Vec3(eye.x, Math.min(eye.y, server.getMaxBuildHeight() - 12), eye.z);
        PacketDistributor.sendToPlayersNear(server, null, eye.x, eye.y, eye.z, 256, new AerocolossusEffectPayload(AerocolossusEffectPayload.CLOUD_EYE, player.getId(), eye, player.getEyePosition(), 27, BITE_AT - EYE_AT));
        server.playSound(null, player.getX(), player.getY(), player.getZ(), UCDM.AEROCOLOSSUS_SUMMON.get(), SoundSource.HOSTILE, 5, 0.7F);
        player.sendSystemMessage(Component.translatable("message.ucdm.aerocolossus.eye").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
    }
    /** The kite is gone from their hands: it is already in something's jaws. */
    private void take(ServerPlayer player) {
        if (player.isCreative()) return;
        ItemStack stack = player.getMainHandItem().is(UCDM.STORM_KITE.get()) ? player.getMainHandItem() : player.getOffhandItem().is(UCDM.STORM_KITE.get()) ? player.getOffhandItem() : ItemStack.EMPTY;
        for (int i = 0; stack.isEmpty() && i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(UCDM.STORM_KITE.get())) stack = player.getInventory().getItem(i);
        stack.shrink(1);
    }
    /** Out of the clouds where the eye was, jaws first. */
    AerocolossusEntity come(ServerLevel server, ServerPlayer player) {
        AerocolossusEntity boss = UCDM.AEROCOLOSSUS.get().create(server); if (boss == null) { discard(); return null; }
        Vec3 spot = eye != null && server.isPositionEntityTicking(BlockPos.containing(eye)) ? eye : position().add(0, 24, 0);
        spot = new Vec3(spot.x, Math.min(spot.y, server.getMaxBuildHeight() - boss.getBbHeight() - 2), spot.z);
        Vec3 way = position().subtract(spot); float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90;
        boss.moveTo(spot.x, spot.y, spot.z, yaw, 0); boss.setYBodyRot(yaw); boss.setYHeadRot(yaw);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID());
        server.addFreshEntity(boss); boss.arrive(player, position()); coming = boss;
        server.sendParticles(ParticleTypes.CLOUD, spot.x, spot.y + 3, spot.z, 200, 10, 3, 10, 0.3);
        server.playSound(null, spot.x, spot.y, spot.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 10, 0.7F);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 90, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.aerocolossus.subtitle").withStyle(ChatFormatting.LIGHT_PURPLE)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.aerocolossus.title").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.aerocolossus.chat").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        return boss;
    }
    /** Its jaws closed on it. */
    void devoured() {
        if (eaten || !(level() instanceof ServerLevel server)) return;
        eaten = true;
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(UCDM.STORM_KITE.get())), getX(), getY(), getZ(), 40, 0.8, 0.8, 0.8, 0.25);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 3, 0.7F);
        discard();
    }
    /** Sparks run down the string once lightning has found it. */
    private void clientTick() {
        if (!struck()) return;
        level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(1.5), getY() + random.nextDouble(), getRandomZ(1.5), 0, 0, 0);
        Player player = holder(); if (player == null) return;
        Vec3 on = position().lerp(player.position().add(0, 1.1, 0), random.nextDouble()); level().addParticle(ParticleTypes.ELECTRIC_SPARK, on.x, on.y, on.z, 0, -0.1, 0);
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(24); }   // its string reaches down to the player
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
