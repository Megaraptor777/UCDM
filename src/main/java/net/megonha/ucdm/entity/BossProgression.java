package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.BossProgressPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The cosmic hierarchy in play ({@link BossLadder}): a player cannot summon nor hurt a boss of a step they have not
 * opened yet (creative players are free), and everyone who helped bring a boss down (hurt it, or stood within
 * {@link #CREDIT_RANGE} blocks when it died) is credited with the defeat. The client learns the defeats so the Crooked
 * Bestiary can open and close its pages.
 */
public final class BossProgression {
    public static final int CREDIT_RANGE = 64;
    static final String HELPERS = "UcdmBossHelpers";
    private static final Map<UUID, Long> WARNED = new HashMap<>();
    /** As with the universal rules, the GameTest server leaves the ladder open unless a test closes it. */
    public static boolean inTests;

    private BossProgression() { }

    static boolean enabled(Entity entity) {
        if (!(Config.SPEC.isLoaded() ? Config.PROGRESSION.get() : Config.PROGRESSION.getDefault())) return false;
        return inTests || !(entity.level().getServer() instanceof net.minecraft.gametest.framework.GameTestServer);
    }
    public static ResourceLocation advancement(String id) { return ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "bosses/" + id); }
    public static boolean defeated(ServerPlayer player, String id) {
        var advancement = player.server.getAdvancements().get(advancement(id));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }
    public static List<String> defeated(ServerPlayer player) {
        List<String> ids = new ArrayList<>();
        for (BossLadder.Boss boss : BossLadder.ALL) if (boss.inMod() && defeated(player, boss.id())) ids.add(boss.id());
        return ids;
    }
    public static boolean unlocked(ServerPlayer player, BossLadder.Step step) { return BossLadder.unlocked(defeated(player), step); }
    /** Whether this player may face (summon or hurt) a boss of this type. */
    public static boolean mayFace(ServerPlayer player, EntityType<?> type) {
        BossLadder.Boss boss = BossLadder.of(type);
        return boss == null || player.isCreative() || !enabled(player) || unlocked(player, boss.step());
    }

    /**
     * For every summoning: true lets the boss come; false tells the player which step they still have to climb (the
     * ritual then keeps its offering).
     */
    public static boolean mayCall(ServerPlayer player, EntityType<?> type) {
        if (mayFace(player, type)) return true;
        warn(player, BossLadder.of(type), null);
        return false;
    }
    /** Tells the player what is missing: {@code victim} is the boss they tried to hurt, or null for a summoning. */
    private static void warn(ServerPlayer player, BossLadder.Boss boss, LivingEntity victim) {
        long now = player.level().getGameTime(), gap = victim == null ? 200 : 40;
        Long last = WARNED.get(player.getUUID());
        if (last != null && now - last < gap && now >= last) return;
        WARNED.put(player.getUUID(), now);
        BossLadder.Step below = boss.step().previous();
        Component need = Component.translatable("ladder.ucdm.step." + below.key + ".one");
        Component message = victim == null ? Component.translatable("message.ucdm.ladder.cannot_call", Component.translatable("ladder.ucdm.step." + boss.step().key), need)
                : Component.translatable("message.ucdm.ladder.cannot_hurt", victim.getDisplayName(), need);
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), victim != null);
        player.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8F, 0.6F);
    }

    /** The player behind a hit: the attacker, or the owner of the pet or summon that struck. */
    public static ServerPlayer playerBehind(DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker instanceof ServerPlayer player) return player;
        if (attacker instanceof OwnableEntity owned && owned.getOwner() instanceof ServerPlayer owner) return owner;
        return null;
    }

    /** A boss above the player's step shrugs off everything the player (or their pets) throws at it. */
    public static void guard(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        BossLadder.Boss boss = BossLadder.of(victim.getType());
        if (boss == null || victim.level().isClientSide) return;
        ServerPlayer player = playerBehind(event.getSource());
        if (player == null || mayFace(player, victim.getType())) return;
        event.setCanceled(true);
        warn(player, boss, victim);
        if (victim.level() instanceof ServerLevel level)
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANTED_HIT, victim.getX(), victim.getY(0.6), victim.getZ(), 8, victim.getBbWidth() * 0.4, 0.4, victim.getBbWidth() * 0.4, 0.1);
    }
    /** Remembers who hurt the boss, for the credit when it dies. */
    public static void remember(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getNewDamage() <= 0 || BossLadder.of(victim.getType()) == null) return;
        ServerPlayer player = playerBehind(event.getSource());
        if (player == null) return;
        ListTag helpers = victim.getPersistentData().getList(HELPERS, Tag.TAG_INT_ARRAY);
        IntArrayTag id = NbtUtils.createUUID(player.getUUID());
        if (!helpers.contains(id)) helpers.add(id);
        victim.getPersistentData().put(HELPERS, helpers);
    }
    /** Everyone who helped is credited with the defeat (the boss advancement), the killer included. */
    public static void credit(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        BossLadder.Boss boss = BossLadder.of(victim.getType());
        if (boss == null || !(victim.level() instanceof ServerLevel level) || victim instanceof KakarekoEntity kakareko && (kakareko.isClone() || kakareko.isDream())) return;
        List<ServerPlayer> helpers = new ArrayList<>();
        for (Tag tag : victim.getPersistentData().getList(HELPERS, Tag.TAG_INT_ARRAY))
            if (level.getServer().getPlayerList().getPlayer(NbtUtils.loadUUID(tag)) instanceof ServerPlayer player) helpers.add(player);
        for (ServerPlayer player : level.players())
            if (!player.isSpectator() && player.distanceToSqr(victim) <= CREDIT_RANGE * CREDIT_RANGE && !helpers.contains(player)) helpers.add(player);
        if (playerBehind(event.getSource()) instanceof ServerPlayer killer && !helpers.contains(killer)) helpers.add(killer);
        var advancement = level.getServer().getAdvancements().get(advancement(boss.id()));
        if (advancement == null) return;
        for (ServerPlayer player : helpers) player.getAdvancements().award(advancement, "killed");
    }

    /** Spawn eggs of a boss above the player's step do nothing (creative players can always use them). */
    public static void eggs(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getItemStack().getItem() instanceof SpawnEggItem egg
                && !mayCall(player, egg.getType(event.getItemStack()))) event.setCanceled(true);
    }

    public static void sync(ServerPlayer player) {
        if (player.connection != null && player.connection.hasChannel(BossProgressPayload.TYPE))
            PacketDistributor.sendToPlayer(player, new BossProgressPayload(defeated(player), !enabled(player)));
    }
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer player) sync(player); }
    public static void earned(AdvancementEvent.AdvancementEarnEvent event) {
        ResourceLocation id = event.getAdvancement().id();
        if (id.getNamespace().equals(UCDM.MODID) && id.getPath().startsWith("bosses/") && event.getEntity() instanceof ServerPlayer player) sync(player);
    }
}
