package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The temporary nightmare dimension: arena building, travel in and out, and the dream met after sleeping. */
public final class NightmareRealm {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "nightmare"));
    static final int RADIUS = 22, HEIGHT = 14, FLOOR_Y = 64;
    private static final String RETURN = "UcdmNightmareReturn", PENDING = "UcdmNightmarePending";
    private NightmareRealm() { }

    /**
     * Builds (or rebuilds) a closed, dark cave of coal, basalt and obsidian for one boss, at a column derived from
     * its UUID so simultaneous nightmares rarely share an arena. Returns the floor-level center.
     */
    public static BlockPos buildArena(ServerLevel level, UUID owner) {
        int slot = Math.floorMod(owner.hashCode(), 2048);
        BlockPos center = new BlockPos((slot % 64) * 128 - 4096, FLOOR_Y, (slot / 64) * 128 - 2048);
        RandomSource random = RandomSource.create(owner.getLeastSignificantBits());
        for (int x = -RADIUS - 1; x <= RADIUS + 1; x++) for (int z = -RADIUS - 1; z <= RADIUS + 1; z++) {
            double distance = Math.sqrt(x * x + z * z);
            if (distance > RADIUS + 1.5) continue;
            boolean wall = distance > RADIUS - 0.5;
            boolean pillar = isPillar(x, z);
            for (int y = -2; y <= HEIGHT; y++) {
                BlockPos pos = center.offset(x, y, z);
                boolean solid = y < 0 || y == HEIGHT || wall || pillar;
                BlockState state = solid ? stone(random, y == HEIGHT) : Blocks.AIR.defaultBlockState();
                if (!level.getBlockState(pos).equals(state)) level.setBlock(pos, state, 2);
            }
        }
        return center;
    }
    private static boolean isPillar(int x, int z) {
        for (int i = 0; i < 6; i++) {
            double angle = i * Math.PI / 3 + 0.4;
            int px = (int) Math.round(Math.cos(angle) * 13), pz = (int) Math.round(Math.sin(angle) * 13);
            if (x >= px && x <= px + 1 && z >= pz && z <= pz + 1) return true;
        }
        return false;
    }
    private static BlockState stone(RandomSource random, boolean ceiling) {
        float roll = random.nextFloat();
        if (ceiling) return (roll < 0.5F ? Blocks.OBSIDIAN : roll < 0.8F ? Blocks.BASALT : Blocks.COAL_BLOCK).defaultBlockState();
        return (roll < 0.45F ? Blocks.BASALT : roll < 0.75F ? Blocks.COAL_BLOCK : Blocks.OBSIDIAN).defaultBlockState();
    }

    /** Saves where an entity must come back to, so it can return even if its boss disappears. */
    static void rememberReturn(Entity entity, UUID boss) {
        CompoundTag data = new CompoundTag();
        data.putString("Level", entity.level().dimension().location().toString());
        data.putDouble("X", entity.getX()); data.putDouble("Y", entity.getY()); data.putDouble("Z", entity.getZ());
        data.putFloat("Yaw", entity.getYRot()); data.putUUID("Boss", boss);
        entity.getPersistentData().put(RETURN, data);
    }

    /** Moves an entity to another position, possibly in another dimension. Mobs are recreated by the game when changing dimension. */
    static Entity send(Entity entity, ServerLevel level, Vec3 pos, float yaw) {
        if (entity instanceof ServerPlayer player) { player.teleportTo(level, pos.x, pos.y, pos.z, yaw, 0); player.fallDistance = 0; return player; }
        if (entity.level() == level) { entity.teleportTo(pos.x, pos.y, pos.z); entity.setYRot(yaw); return entity; }
        return entity.changeDimension(new DimensionTransition(level, pos, Vec3.ZERO, yaw, 0, moved -> moved.fallDistance = 0));
    }

    static void returnFromNightmare(Entity entity) {
        if (!(entity.level() instanceof ServerLevel current)) return;
        CompoundTag data = entity.getPersistentData().getCompound(RETURN);
        entity.getPersistentData().remove(RETURN);
        ServerLevel home = data.contains("Level")
                ? current.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(data.getString("Level")))) : null;
        if (home == null) home = current.getServer().overworld();
        Vec3 pos = data.contains("X") ? new Vec3(data.getDouble("X"), data.getDouble("Y"), data.getDouble("Z")) : Vec3.atBottomCenterOf(home.getSharedSpawnPos());
        if (entity.level() == home && entity.position().distanceToSqr(pos) < 1) return;
        send(entity, home, pos, data.getFloat("Yaw"));
    }

    /**
     * Puts an item in the player's inventory; if it is full, the item waits at the spot the player returns to,
     * instead of being dropped inside the nightmare they are about to leave.
     */
    static void deliver(ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
        if (player.getInventory().add(stack) && stack.isEmpty()) return;
        CompoundTag data = player.getPersistentData().getCompound(RETURN);
        ServerLevel home = data.contains("Level") ? player.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(data.getString("Level")))) : null;
        if (home == null || !data.contains("X")) { player.drop(stack, false); return; }
        home.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(home, data.getDouble("X"), data.getDouble("Y") + 0.5, data.getDouble("Z"), stack));
    }

    /** Catching the dream Kakareko: the player wakes up and the real boss follows them into the world. */
    static void bringIntoReality(ServerPlayer player, KakarekoEntity dream) {
        returnFromNightmare(player);
        ServerLevel level = player.serverLevel();
        var boss = UCDM.KAKAREKO.get().create(level); if (boss == null) return;
        Vec3 look = player.getLookAngle().multiply(1, 0, 1); look = look.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 spot = null;
        for (double distance : new double[]{10, -10, 7, 14}) { spot = BossMovement.nearbyLanding(level, boss, player.position().add(look.scale(distance))); if (spot != null) break; }
        if (spot == null) spot = player.position().add(look.scale(6));
        boss.moveTo(spot.x, spot.y, spot.z, (float) Math.toDegrees(Math.atan2(-look.z, -look.x)) - 90, 0);
        boss.setTarget(player); boss.getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID());
        level.addFreshEntity(boss);
        level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), UCDM.KAKAREKO_LAUGH.get(), SoundSource.HOSTILE, 5, 0.8F);
        title(player, "message.ucdm.kakareko.caught.title", "message.ucdm.kakareko.caught.subtitle");
    }

    /**
     * Kakareko never comes by chance (0.33.0). Whoever sleeps through the night with a Kakareko plush near the bed and a
     * Nightmare Catcher in the inventory is taken into his nightmare (handled next tick, outside the wake-up loop). The
     * catcher is what makes it safe: without one, the plush only stares, and the sleeper is told why nothing came.
     */
    public static void wakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.wakeImmediately() || player.level().dimension() == LEVEL) return;
        if (player.isCreative() || player.isSpectator()) return;
        BlockPos bed = player.getSleepingPos().orElse(player.blockPosition());
        if (!net.megonha.ucdm.block.KakarekoPlush.near(player.level(), bed)) return;
        if (!player.getInventory().contains(stack -> stack.is(UCDM.NIGHTMARE_CATCHER.get()))) {
            player.displayClientMessage(Component.translatable("message.ucdm.kakareko_plush.no_catcher").withStyle(net.minecraft.ChatFormatting.DARK_PURPLE), true);
            return;
        }
        if (!BossProgression.mayCall(player, UCDM.KAKAREKO.get())) return;
        player.getPersistentData().putBoolean(PENDING, true);
    }

    public static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        var data = player.getPersistentData();
        if (data.getBoolean(PENDING)) { data.remove(PENDING); startDream(player); return; }
        // Safety net: nobody stays in the nightmare once the Kakareko that brought them is gone (while it is dying, they watch).
        if (level.dimension() != LEVEL || player.tickCount % 40 != 0) return;
        CompoundTag back = data.getCompound(RETURN);
        Entity boss = back.hasUUID("Boss") ? level.getEntity(back.getUUID("Boss")) : null;
        if (!(boss instanceof KakarekoEntity) || boss.isRemoved()) returnFromNightmare(player);
    }

    // --- Dying in a dream is only waking up: whoever dies in the nightmare keeps everything they had ---
    private static final String KEPT = "UcdmNightmareKept";
    static void remember(Player player) {
        CompoundTag kept = new CompoundTag();
        kept.put("Items", player.getInventory().save(new net.minecraft.nbt.ListTag())); kept.putInt("Selected", player.getInventory().selected);
        kept.putInt("Level", player.experienceLevel); kept.putFloat("Progress", player.experienceProgress); kept.putInt("Total", player.totalExperience);
        player.getPersistentData().put(KEPT, kept);
    }
    public static void diedDreaming(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        player.getPersistentData().remove(KEPT);
        if (player.level().dimension() == LEVEL) remember(player);
    }
    /** What they had falls out of them on the way out of life: it is not left in the nightmare, since they wake up with it. */
    public static void keepsDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Player player) || !player.getPersistentData().contains(KEPT)) return;
        player.getPersistentData().getCompound(KEPT).putBoolean("Sure", true); event.setCanceled(true);
    }
    public static void keepsExperience(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof Player player && player.getPersistentData().contains(KEPT)) event.setCanceled(true);
    }
    public static void wakesWithEverything(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone event) {
        CompoundTag kept = event.getOriginal().getPersistentData().getCompound(KEPT);
        if (!event.isWasDeath() || !kept.getBoolean("Sure")) return;
        Player player = event.getEntity();
        player.getInventory().load(kept.getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND)); player.getInventory().selected = kept.getInt("Selected");
        player.experienceLevel = kept.getInt("Level"); player.experienceProgress = kept.getFloat("Progress"); player.totalExperience = kept.getInt("Total");
        event.getOriginal().getPersistentData().remove(KEPT);
    }

    static void startDream(ServerPlayer player) {
        ServerLevel nightmare = player.server.getLevel(LEVEL); if (nightmare == null) return;
        var dream = UCDM.KAKAREKO.get().create(nightmare); if (dream == null) return;
        BlockPos center = buildArena(nightmare, dream.getUUID());
        rememberReturn(player, dream.getUUID());
        send(player, nightmare, Vec3.atBottomCenterOf(center.offset(0, 0, -9)), 0);
        dream.moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 9.5, 180, 0);
        dream.makeDream(player);
        nightmare.addFreshEntity(dream);
        nightmare.playSound(null, player.getX(), player.getY(), player.getZ(), UCDM.KAKAREKO_LAUGH.get(), SoundSource.HOSTILE, 3, 0.7F);
        title(player, "message.ucdm.kakareko.dream.title", "message.ucdm.kakareko.dream.subtitle");
    }

    private static void title(ServerPlayer player, String title, String subtitle) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.translatable(subtitle)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(title)));
    }
}
