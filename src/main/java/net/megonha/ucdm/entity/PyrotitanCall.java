package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.megonha.ucdm.network.PyrotitanEffectPayload;
import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Pyrotitan's summoning, the Affront to Fire: blue ice, the element of his rival Cryoloft, thrown into a lake of lava in the
 * Nether. The lava freezes into obsidian around it, the obsidian cracks in the colours of his four fires, one after another,
 * and he bursts out of it: nobody freezes his fire. Pieces of the obsidian rain down around (good to hide behind).
 */
public final class PyrotitanCall {
    /** When the lava is all frozen, and when he bursts out, in ticks since the ice fell in. */
    public static final int FROZEN = 60, BURST = 180;
    static final int RADIUS = 9;
    /** How many sources of lava, within 9 blocks of the ice and level with its surface, make a lake. */
    static final int LAKE = 90;
    private PyrotitanCall() { }

    private static final class Rite {
        final ResourceKey<Level> dimension; final BlockPos center; final UUID player; final long start; final List<BlockPos> frozen = new ArrayList<>();
        Rite(ServerLevel level, BlockPos center, UUID player) { dimension = level.dimension(); this.center = center; this.player = player; start = level.getGameTime(); }
    }
    private static final List<Rite> RITES = new ArrayList<>();

    /** Blue ice in the Nether's lava, on the tick it touches it (the next, it would have burnt). */
    public static void iceTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ItemEntity ice) || !ice.getItem().is(Items.BLUE_ICE) || !(ice.level() instanceof ServerLevel level) || level.dimension() != Level.NETHER) return;
        if (!ice.isAlive() || !level.getFluidState(ice.blockPosition()).is(FluidTags.LAVA)) return;
        ServerPlayer player = ice.getOwner() instanceof ServerPlayer owner ? owner : level.getNearestPlayer(ice, 32) instanceof ServerPlayer near ? near : null;
        if (player == null) return;
        if (affront(level, ice.blockPosition(), player)) ice.getItem().shrink(1);
        if (ice.getItem().isEmpty()) ice.discard();
        else { ice.setPos(player.position()); ice.setDeltaMovement(Vec3.ZERO); ice.clearFire(); ice.setNoPickUpDelay(); ice.hurtMarked = true; }   // the rest of the stack, or all of it if the lava did not answer, goes back to whoever threw it
    }
    /** Begins the freezing around that spot of a lake of lava; false if the lake is too small, he is about already, or this player may not face him yet. */
    static boolean affront(ServerLevel level, BlockPos in, ServerPlayer player) {
        BlockPos.MutableBlockPos top = in.mutable();
        while (level.getFluidState(top.above()).is(FluidTags.LAVA) && top.getY() < in.getY() + 24) top.move(0, 1, 0);
        BlockPos center = top.immutable();
        for (Rite rite : RITES) if (rite.dimension == level.dimension() && rite.center.closerThan(center, 128)) return false;
        if (!level.getEntitiesOfClass(PyrotitanEntity.class, new AABB(center).inflate(256)).isEmpty()) return false;
        int lake = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-RADIUS, 0, -RADIUS), center.offset(RADIUS, 0, RADIUS)))
            if (pos.distSqr(center) <= RADIUS * RADIUS && level.getFluidState(pos).is(FluidTags.LAVA) && level.getFluidState(pos).isSource()) lake++;
        if (lake < LAKE) { player.displayClientMessage(Component.translatable("message.ucdm.pyrotitan.small_lake").withStyle(ChatFormatting.GOLD), true); return false; }
        if (!BossProgression.mayCall(player, UCDM.PYROTITAN.get())) return false;
        RITES.add(new Rite(level, center, player.getUUID()));
        level.playSound(null, center, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 4, 0.5F);
        level.playSound(null, center, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 4, 0.5F);
        return true;
    }

    public static void tick(LevelTickEvent.Post event) {
        if (RITES.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        RITES.removeIf(rite -> rite.dimension == level.dimension() && step(level, rite));
    }
    /** One tick of the rite; true when it is over. */
    private static boolean step(ServerLevel level, Rite rite) {
        int t = (int) (level.getGameTime() - rite.start);
        if (t < 0 || t > BURST + 20 || !level.isLoaded(rite.center)) return true;   // of another world, or out of reach
        Vec3 middle = new Vec3(rite.center.getX() + 0.5, rite.center.getY() + 1, rite.center.getZ() + 0.5);
        if (t <= FROZEN) freeze(level, rite, RADIUS * t / (double) FROZEN, middle, t);
        if (t == FROZEN) PacketDistributor.sendToPlayersNear(level, null, middle.x, middle.y, middle.z, 160,
                new PyrotitanEffectPayload(PyrotitanEffectPayload.CRACKS, 0, 0, -1, 0, middle, middle, RADIUS, BURST - FROZEN));
        int beat = (BURST - FROZEN) / 4;
        if (t >= FROZEN && t < BURST) {
            int fire = Math.min(3, (t - FROZEN) / beat);
            if ((t - FROZEN) % beat == 0) {   // the next of his fires runs through the cracks
                level.playSound(null, rite.center, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 6, 0.5F + fire * 0.2F);
                level.playSound(null, rite.center, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 6, 0.5F);
                PacketDistributor.sendToPlayersNear(level, null, middle.x, middle.y, middle.z, 96, new PyrotitanShakePayload(middle, 48, 0.25F + fire * 0.2F, beat));
            }
            if (t % 10 == 0) level.playSound(null, rite.center, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 6, 0.5F + fire * 0.1F);
            for (int i = 0; i < 2 + 2 * fire; i++) {
                double a = level.random.nextDouble() * Math.PI * 2, far = Math.sqrt(level.random.nextDouble()) * RADIUS;
                level.sendParticles(i % 2 == 0 ? PyrotitanEntity.DUST[fire] : ParticleTypes.LARGE_SMOKE, middle.x + Math.cos(a) * far, middle.y + 0.2, middle.z + Math.sin(a) * far, 0, 0, 1, 0, 0.25);
            }
        }
        if (t < BURST) return false;
        ServerPlayer player = level.getPlayerByUUID(rite.player) instanceof ServerPlayer caller && caller.isAlive() ? caller : level.getNearestPlayer(middle.x, middle.y, middle.z, 96, false) instanceof ServerPlayer near ? near : null;
        burst(level, rite, middle, player);
        return true;
    }
    private static void freeze(ServerLevel level, Rite rite, double radius, Vec3 middle, int t) {
        int set = 0;
        for (BlockPos pos : BlockPos.betweenClosed(rite.center.offset(-RADIUS, 0, -RADIUS), rite.center.offset(RADIUS, 0, RADIUS))) {
            double far = Math.sqrt(pos.distSqr(rite.center)) + 0.7 * Math.sin(pos.getX() * 2.1 + pos.getZ() * 1.3);   // its edge is ragged
            if (far > radius || !level.getBlockState(pos).is(Blocks.LAVA)) continue;
            if (level.getFluidState(pos).isSource()) rite.frozen.add(pos.immutable());
            level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
            if (set++ % 2 == 0) { level.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.03); level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 1, 0.3, 0.1, 0.3, 0.02); }
        }
        if (set > 0 && t % 4 == 0) { level.playSound(null, rite.center, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.BLOCKS, 3, 0.6F); level.playSound(null, rite.center, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 2, 0.6F); }
    }
    /** The obsidian flies apart, the lava is lava again, and he comes up through it. Without anybody left to answer him, it only melts. */
    private static void burst(ServerLevel level, Rite rite, Vec3 middle, ServerPlayer player) {
        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        int kept = 0;
        for (BlockPos pos : rite.frozen) {
            if (!level.getBlockState(pos).is(Blocks.OBSIDIAN)) continue;
            level.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
            if (++kept % 3 == 0) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, obsidian), pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 14, 0.5, 0.5, 0.5, 0.5);
        }
        if (player == null || !level.getEntitiesOfClass(PyrotitanEntity.class, new AABB(rite.center).inflate(256)).isEmpty()) return;
        PyrotitanEntity boss = summon(level, middle, player);
        if (boss == null) return;
        for (int i = 0; i < 16; i++) {   // slabs of obsidian thrown far, most of them onto the shore
            double a = i * Math.PI / 8 + level.random.nextDouble() * 0.3, speed = 0.45 + level.random.nextDouble() * 0.55;
            BlockPos from = BlockPos.containing(middle.x + Math.cos(a) * 5, middle.y + 2, middle.z + Math.sin(a) * 5);
            if (!level.getBlockState(from).isAir()) continue;
            FallingBlockEntity slab = FallingBlockEntity.fall(level, from, obsidian);
            slab.setDeltaMovement(Math.cos(a) * speed, 0.8 + level.random.nextDouble() * 0.5, Math.sin(a) * speed); slab.hurtMarked = true;
            slab.disableDrop();
        }
    }
    /** Pyrotitan shoots up out of the lake at that point of its surface, clearing himself a way through whatever hangs over it (never bedrock). */
    static PyrotitanEntity summon(ServerLevel level, Vec3 surface, ServerPlayer player) {
        var boss = UCDM.PYROTITAN.get().create(level); if (boss == null) return null;
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - surface.z, player.getX() - surface.x)) - 90;
        boss.moveTo(surface.x, surface.y - 8, surface.z, yaw, 0); boss.setYBodyRot(yaw); boss.setYHeadRot(yaw);
        AABB room = boss.getBoundingBox().move(0, 8, 0).inflate(1, 0, 1).expandTowards(0, 8, 0);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(room.minX, room.minY, room.minZ), BlockPos.containing(room.maxX, room.maxY, room.maxZ))) {
            var state = level.getBlockState(pos);
            if (!state.isAir() && ElectroniteEntity.breakable(level, pos, state) && level.getBlockEntity(pos) == null) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID());
        level.addFreshEntity(boss); boss.setTarget(player); boss.beginEmerging();
        level.sendParticles(ParticleTypes.LAVA, surface.x, surface.y + 1, surface.z, 160, 4, 2, 4, 0.8);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, surface.x, surface.y + 2, surface.z, 4, 4, 1, 4, 0);
        for (int fire = 0; fire < 4; fire++) PacketDistributor.sendToPlayersNear(level, null, surface.x, surface.y, surface.z, 192, new EnergySpherePayload(surface, 10 + fire * 6, PyrotitanEntity.COLOR[fire], 14 + fire * 5));
        PacketDistributor.sendToPlayersNear(level, null, surface.x, surface.y, surface.z, 128, new PyrotitanShakePayload(surface, 80, 1.6F, 34));
        announce(player, level, surface);
        return boss;
    }
    private static void announce(ServerPlayer player, ServerLevel level, Vec3 spot) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 90, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.pyrotitan.subtitle").withStyle(ChatFormatting.GOLD)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.pyrotitan.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.pyrotitan.chat").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), UCDM.PYROTITAN_SUMMON.get(), SoundSource.HOSTILE, 4, 1);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8, 0.4F);
    }
}
