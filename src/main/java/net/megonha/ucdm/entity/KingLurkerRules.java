package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.megonha.ucdm.network.ForceFieldPayload;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * King Lurker's rules that reach other creatures: Advanced Monster Supremacy (no monster but a boss ever targets, provokes
 * or hurts it), the orange Force Field that he, his children and his soldiers raise, the children of "My Children"
 * (three times as tough and strong, 60% faster, golden with his control, using force fields of their own) and the
 * Supernatural Sense refusing every projectile. The bond itself (shared prey, no friendly fire, fading away after he
 * dies) is the one {@link DryoskelRules} keeps for every master.
 */
public final class KingLurkerRules {
    private KingLurkerRules() { }
    static final String FIELD_UNTIL = "UcdmKingFieldUntil", FIELD_READY = "UcdmKingFieldReady";
    public static final int FIELD_COLOR = 0xFF8A1C;
    static final DustParticleOptions ORANGE = new DustParticleOptions(new Vector3f(1F, 0.55F, 0.1F), 1.8F),
            GOLD = new DustParticleOptions(new Vector3f(1F, 0.86F, 0.2F), 1.4F);
    static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "king_lurker_child_health"),
            DAMAGE = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "king_lurker_child_damage"),
            SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "king_lurker_child_speed");
    private static List<EntityType<?>> candidates;
    /** No ordinary monster has more base health than this (the Warden has 500): anything above it is treated as a boss. */
    static final double BOSS_HEALTH = 500;
    private static final Map<Class<?>, Boolean> BOSS_CLASSES = new ConcurrentHashMap<>();

    // --- Advanced Monster Supremacy ---
    /** Any monster that is not a boss bows to King Lurker. */
    public static boolean subject(Entity entity) {
        return entity instanceof Enemy && entity instanceof LivingEntity && !boss(entity) && !(entity instanceof KingLurkerEntity);
    }
    /**
     * Whether a creature is a boss, of this mod or of any other: one of this mod's bosses, one tagged {@code c:bosses},
     * one with more base health than any ordinary monster, or one built like a boss (its class or a parent class
     * keeps its own boss bar, or is named as a boss), which is how most mods make theirs.
     */
    public static boolean boss(Entity entity) {
        if (BossCategory.of(entity) != null || entity.getType().is(Tags.EntityTypes.BOSSES) || bossClass(entity.getClass())) return true;
        return entity instanceof LivingEntity living && living.getAttribute(Attributes.MAX_HEALTH) != null
                && living.getAttribute(Attributes.MAX_HEALTH).getBaseValue() > BOSS_HEALTH;
    }
    static boolean bossClass(Class<?> type) {
        return BOSS_CLASSES.computeIfAbsent(type, start -> {
            for (Class<?> c = start; c != null && c != Mob.class && c != Object.class; c = c.getSuperclass()) {
                if (c.getSimpleName().contains("Boss")) return true;
                try {
                    for (var field : c.getDeclaredFields()) if (BossEvent.class.isAssignableFrom(field.getType())) return true;
                } catch (Throwable ignored) { }   // a class whose fields cannot be inspected is simply not judged by them
            }
            return false;
        });
    }
    private static boolean supremacy() { return Config.KING_LURKER.passive("advanced_supremacy"); }
    /** No subject ever takes King Lurker as its target. */
    public static void targetChange(LivingChangeTargetEvent event) {
        if (supremacy() && event.getNewAboutToBeSetTarget() instanceof KingLurkerEntity && subject(event.getEntity())) event.setCanceled(true);
        if (event.getEntity() instanceof Mob mob && event.getNewAboutToBeSetTarget() instanceof Player player && !mob.level().isClientSide && fooled(mob, player)) event.setCanceled(true);
    }
    /** Not even through a brain's memory, nor by remembering a blow: every trace of him as a foe is wiped each tick. */
    public static void afterMobTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide || !subject(mob)) return;
        if (mob.getTarget() instanceof Player player && fooled(mob, player)) { mob.setTarget(null); mob.getNavigation().stop(); }
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT))
            mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).filter(target -> fooled(mob, target)).ifPresent(target -> mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET));
        bow(mob);
        if (!supremacy()) return;
        if (mob.getTarget() instanceof KingLurkerEntity) { mob.setTarget(null); mob.getNavigation().stop(); }
        if (mob.getLastHurtByMob() instanceof KingLurkerEntity) mob.setLastHurtByMob(null);
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT))
            mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).filter(target -> target instanceof KingLurkerEntity)
                    .ifPresent(target -> mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET));
    }

    // --- Force Field ---
    public static boolean shielded(LivingEntity entity) { return entity.getPersistentData().getLong(FIELD_UNTIL) > entity.level().getGameTime(); }
    /** An orange sphere closes around the entity: nothing hurts it for {@code ticks}. */
    public static void raiseField(LivingEntity entity, int ticks) {
        if (!(entity.level() instanceof ServerLevel server)) return;
        entity.getPersistentData().putLong(FIELD_UNTIL, server.getGameTime() + ticks);
        showField(entity, ticks);
        entity.playSound(UCDM.KING_LURKER_FIELD.get(), entity instanceof KingLurkerEntity ? 3 : 1.4F, entity instanceof KingLurkerEntity ? 0.8F : 1.2F);
        server.sendParticles(ORANGE, entity.getX(), entity.getY() + entity.getBbHeight() / 2, entity.getZ(), 30,
                entity.getBbWidth() * 0.6, entity.getBbHeight() * 0.5, entity.getBbWidth() * 0.6, 0.05);
    }
    static void showField(LivingEntity entity, int ticks) {
        if (entity.level() instanceof ServerLevel server) PacketDistributor.sendToPlayersNear(server, null, entity.getX(), entity.getY(), entity.getZ(), 128, new ForceFieldPayload(entity.getId(), ticks, FIELD_COLOR));
    }
    public static void dropField(LivingEntity entity) { entity.getPersistentData().remove(FIELD_UNTIL); }
    /** While the field is up, every hit (but /kill) is turned aside with a flash on the sphere. */
    public static void fieldBlock(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!shielded(victim) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        if (victim.level() instanceof ServerLevel server && victim.tickCount % 3 == 0) {
            Vec3 at = event.getSource().getSourcePosition() != null ? event.getSource().getSourcePosition() : victim.position().add(0, victim.getBbHeight(), 0);
            Vec3 point = victim.position().add(0, victim.getBbHeight() / 2, 0).lerp(at, 0.5);
            server.sendParticles(ORANGE, point.x, point.y, point.z, 8, 0.3, 0.3, 0.3, 0.1);
            victim.playSound(SoundEvents.SHIELD_BLOCK, 1, 0.6F);
        }
    }

    // --- My Children ---
    /**
     * Every registered monster (any mod) that may be called: a summonable MONSTER-category mob that is not a boss (see
     * {@link #boss}; each one created is checked again before it is let in), nor a water-bound guardian, nor a giant
     * (which has no mind at all). Unlike Dryoskel's call, ordinary monsters of any health may come.
     */
    static List<EntityType<?>> candidates() {
        if (candidates != null) return candidates;
        List<EntityType<?>> list = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (type.getCategory() != MobCategory.MONSTER || !type.canSummon() || type.is(Tags.EntityTypes.BOSSES)) continue;
            if (type == EntityType.WITHER || type == EntityType.ENDER_DRAGON || type == EntityType.ELDER_GUARDIAN || type == EntityType.GUARDIAN
                    || type == EntityType.GIANT || type == UCDM.KING_LURKER.get() || type == UCDM.MEGAHORN.get()) continue;
            @SuppressWarnings("unchecked") var living = (EntityType<? extends LivingEntity>) type;
            if (!DefaultAttributes.hasSupplier(living) || !DefaultAttributes.getSupplier(living).hasAttribute(Attributes.MAX_HEALTH)
                    || DefaultAttributes.getSupplier(living).getBaseValue(Attributes.MAX_HEALTH) > BOSS_HEALTH) continue;
            list.add(type);
        }
        candidates = list;
        return list;
    }
    /** Every kind that may be called, in the order this clutch will bring them. */
    static List<EntityType<?>> brood(net.minecraft.util.RandomSource random) {
        List<EntityType<?>> pool = new ArrayList<>(candidates());
        Collections.shuffle(pool, new java.util.Random(random.nextLong()));
        return pool;
    }
    /** The next of his children breaks out of its egg, golden with his control: each of a clutch is of a different kind. */
    static boolean hatch(KingLurkerEntity king, ServerLevel server, LivingEntity target, Vec3 at) {
        for (int attempt = 0; attempt < 12; attempt++) {
            if (king.brood.isEmpty()) king.brood.addAll(brood(king.getRandom()));
            if (king.brood.isEmpty() || !(king.brood.remove(king.brood.size() - 1).create(server) instanceof Mob mob)) continue;
            if (boss(mob) || !DryoskelRules.controllable(mob)) { mob.discard(); continue; }
            Vec3 spot = BossMovement.beside(server, mob, at);
            mob.moveTo(spot.x, spot.y, spot.z, king.getRandom().nextFloat() * 360, 0);
            mob.finalizeSpawn(server, server.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            adopt(mob, king, target);
            server.addFreshEntity(mob);
            server.sendParticles(GOLD, spot.x, spot.y + 1, spot.z, 20, 0.4, 0.8, 0.4, 0);
            return true;
        }
        return false;
    }
    /** Two to six Megahorns fly in from behind him in a wedge and take their posts around him: his soldiers. */
    static int summonSoldiers(KingLurkerEntity king, ServerLevel server, LivingEntity target) {
        int count = 2 + king.getRandom().nextInt(5), spawned = 0;
        for (int i = 0; i < count; i++) {
            MegahornEntity soldier = UCDM.MEGAHORN.get().create(server);
            if (soldier == null) continue;
            int rank = (i + 1) / 2;   // the leader, and one more on each side in every rank behind
            Vec3 spot = king.local((i % 2 == 0 ? 2.6 : -2.6) * rank, 13 + rank * 0.6, -22 - 2.6 * rank);
            soldier.moveTo(spot.x, spot.y, spot.z, king.yBodyRot, 0); soldier.setYBodyRot(king.yBodyRot); soldier.setYHeadRot(king.yBodyRot);
            soldier.finalizeSpawn(server, server.getCurrentDifficultyAt(soldier.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            soldier.getPersistentData().putUUID(DryoskelRules.MASTER, king.getUUID());
            soldier.setPersistenceRequired();
            if (target != null) soldier.setTarget(target);
            soldier.guard(king, i, count);
            server.addFreshEntity(soldier);
            spawned++;
        }
        return spawned;
    }

    // --- The Heir ---
    static final ResourceLocation HEIR = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "king_lurker_heir");
    static boolean crowned(Mob mob) { var health = mob.getAttribute(Attributes.MAX_HEALTH); return health != null && health.hasModifier(HEIR); }
    /** Half as big again, twice the health and half as strong again. */
    static void crown(Mob mob) {
        raise(mob, Attributes.MAX_HEALTH, 1); raise(mob, Attributes.ATTACK_DAMAGE, 0.5); raise(mob, Attributes.SCALE, 0.6);
        mob.setHealth(mob.getMaxHealth());
    }
    private static void raise(Mob mob, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, double by) {
        var attribute = mob.getAttribute(what);
        if (attribute != null) attribute.addOrReplacePermanentModifier(new AttributeModifier(HEIR, by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    // --- Royal Decree ---
    static void proclaim(ServerPlayer player, int order) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(4, 36, 10));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.king_lurker.decree." + order + ".how").withStyle(ChatFormatting.YELLOW)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.king_lurker.decree." + order).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
    }
    static void spare(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.ucdm.king_lurker.spared").withStyle(ChatFormatting.GOLD), true);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2, 0.7F);
    }

    // --- The Usurper ---
    static final String USURPING = "UcdmUsurping";
    /** How long the crown fools everyone before the king comes for it, and the two times its wearer feels watched. */
    static final int REIGN = 1200, WHISPER = 400, SHIVER = 850;
    /** Whether monsters take that creature for their king: a player with the false crown on, at night. */
    static boolean usurper(LivingEntity entity) {
        return entity instanceof Player player && player.isAlive() && player.getItemBySlot(EquipmentSlot.HEAD).is(UCDM.USURPER_CROWN.get()) && entity.level().isNight();
    }
    private static boolean fooled(Mob mob, LivingEntity usurper) { return subject(mob) && !DryoskelRules.isMinion(mob) && usurper(usurper); }
    /** The longer it is worn, the closer the real king is. He takes the crown with him. */
    public static void usurperTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        var data = player.getPersistentData();
        if (!usurper(player)) { if (player.tickCount % 20 == 0 && data.getInt(USURPING) > 0) data.putInt(USURPING, Math.max(0, data.getInt(USURPING) - 40)); return; }
        ServerLevel server = player.serverLevel();
        int worn = data.getInt(USURPING) + 1; data.putInt(USURPING, worn);
        if (worn % 6 == 0) server.sendParticles(ParticleTypes.WAX_ON, player.getX(), player.getY() + 2.3, player.getZ(), 1, 0.3, 0.1, 0.3, 0);
        if (worn == WHISPER || worn == SHIVER) {
            player.displayClientMessage(Component.translatable("message.ucdm.usurper_crown." + (worn == WHISPER ? "whisper" : "shiver")).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC), true);
            player.playNotifySound(UCDM.KING_LURKER_AMBIENT.get(), SoundSource.HOSTILE, worn == WHISPER ? 0.5F : 1.2F, 0.6F); player.playNotifySound(SoundEvents.AMBIENT_CAVE.value(), SoundSource.HOSTILE, 1.5F, 0.5F);
        }
        if (worn >= REIGN && worn % 40 == 0) dethrone(player, server);
    }
    /** Returns the king, if he came: not with another within 128 blocks, nor for who has yet to beat what comes before him. */
    @Nullable static KingLurkerEntity dethrone(ServerPlayer player, ServerLevel server) {
        if (!server.getEntitiesOfClass(KingLurkerEntity.class, player.getBoundingBox().inflate(128)).isEmpty() || !BossProgression.mayCall(player, UCDM.KING_LURKER.get())) return null;
        KingLurkerEntity king = UCDM.KING_LURKER.get().create(server); if (king == null) return null;
        Vec3 landing = null;
        for (int i = 0; i < 24 && landing == null; i++) {
            double a = i * 2.4, d = 13 + i % 4 * 2;
            landing = BossMovement.nearbyLanding(server, king, player.position().add(Math.cos(a) * d, 0, Math.sin(a) * d));
            if (landing != null && Math.abs(landing.y - player.getY()) > 12) landing = null;
        }
        if (landing == null) {
            king.discard();
            if (player.getPersistentData().getInt(USURPING) % 200 == 0) player.displayClientMessage(Component.translatable("message.ucdm.usurper_crown.cramped").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC), true);
            return null;
        }
        ItemStack crown = player.getItemBySlot(EquipmentSlot.HEAD); player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY); player.getPersistentData().remove(USURPING);
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, crown), player.getX(), player.getEyeY() + 0.4, player.getZ(), 40, 0.3, 0.2, 0.3, 0.15); player.playNotifySound(SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 2, 0.6F);
        king.moveTo(landing.x, landing.y, landing.z, 0, 0); server.addFreshEntity(king); king.beginArrival(player);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.king_lurker.subtitle").withStyle(ChatFormatting.GOLD)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.king_lurker.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.king_lurker.chat").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        return king;
    }
    /** Around the usurper they stop, lower their heads and wait. */
    private static void bow(Mob mob) {
        if (mob.getTarget() != null || mob.isNoAi() || DryoskelRules.isMinion(mob)) return;
        Player crowned = null;
        for (Player player : mob.level().players()) if (player.distanceToSqr(mob) < 12 * 12 && usurper(player) && mob.hasLineOfSight(player)) { crowned = player; break; }
        if (crowned == null) return;
        mob.getNavigation().stop(); mob.lookAt(crowned, 20, 0); mob.yBodyRot = mob.getYRot(); mob.setYHeadRot(mob.getYRot()); mob.setXRot(55);
        if (mob.tickCount % 60 == 0 && mob.level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.WAX_ON, mob.getX(), mob.getEyeY() + 0.5, mob.getZ(), 3, 0.2, 0.1, 0.2, 0);
    }

    /** Three times the health and base damage, 60% faster, golden with King Lurker's control. */
    static void adopt(Mob mob, KingLurkerEntity king, LivingEntity target) {
        mob.getPersistentData().putUUID(DryoskelRules.MASTER, king.getUUID());
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.addPermanentModifier(new AttributeModifier(HEALTH, 2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        var damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.addPermanentModifier(new AttributeModifier(DAMAGE, 2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addPermanentModifier(new AttributeModifier(SPEED, 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        var flying = mob.getAttribute(Attributes.FLYING_SPEED);
        if (flying != null) flying.addPermanentModifier(new AttributeModifier(SPEED, 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setHealth(mob.getMaxHealth());
        mob.setPersistenceRequired();
        // The golden sheen on its skin (drawn by the client) comes from this effect.
        mob.forceAddEffect(new MobEffectInstance(UCDM.KING_LURKER_CONTROL, MobEffectInstance.INFINITE_DURATION, 0, false, true), king);
        if (target != null) mob.setTarget(target);
    }
    static boolean servesKing(LivingEntity entity, ServerLevel server) {
        if (!DryoskelRules.isMinion(entity)) return false;
        return server.getEntity(DryoskelRules.master(entity)) instanceof KingLurkerEntity king && king.isAlive();
    }
    static List<Mob> childrenOf(KingLurkerEntity king, ServerLevel server) {
        return server.getEntitiesOfClass(Mob.class, king.getBoundingBox().inflate(48), mob -> mob.isAlive() && DryoskelRules.serves(mob, king) && !(mob instanceof MegahornEntity));
    }
    static int children(KingLurkerEntity king, ServerLevel server) {
        return server.getEntitiesOfClass(Mob.class, king.getBoundingBox().inflate(96), mob -> mob.isAlive() && DryoskelRules.serves(mob, king) && !(mob instanceof MegahornEntity)).size();
    }
    static int soldiers(KingLurkerEntity king, ServerLevel server) {
        return server.getEntitiesOfClass(MegahornEntity.class, king.getBoundingBox().inflate(96), mob -> mob.isAlive() && DryoskelRules.serves(mob, king)).size();
    }
    /** His children and soldiers raise force fields of their own now and then while fighting (3 s, at most every 15 s). */
    public static void minionTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel server) || mob.tickCount % 20 != 0 || !DryoskelRules.isMinion(mob)) return;
        if (mob.getTarget() == null || shielded(mob) || !servesKing(mob, server) || mob.getRandom().nextFloat() > 0.12F) return;
        tryMinionField(mob, server);
    }
    static boolean tryMinionField(LivingEntity mob, ServerLevel server) {
        var data = mob.getPersistentData();
        if (server.getGameTime() < data.getLong(FIELD_READY)) return false;
        data.putLong(FIELD_READY, server.getGameTime() + 300);
        raiseField(mob, 60);
        return true;
    }
    /** A struck child of his may answer with its field (a quarter of the time, when it is ready). */
    public static void minionHurt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level() instanceof ServerLevel server && !shielded(victim) && DryoskelRules.isMinion(victim)
                && victim.getRandom().nextFloat() < 0.25F && servesKing(victim, server)) tryMinionField(victim, server);
    }
    /** Supernatural Sense: no projectile lands on King Lurker while he has breath to dodge it (his own side's shots just pass him by). */
    public static void projectileImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !((hit.getEntity() instanceof BodyPart part ? part.getParent() : hit.getEntity()) instanceof KingLurkerEntity king) || king.level().isClientSide) return;
        Entity owner = event.getProjectile().getOwner();
        if (owner == king) return;
        if (owner instanceof LivingEntity living && DryoskelRules.serves(living, king)) { event.setCanceled(true); return; }
        if (!Config.KING_LURKER.passive("supernatural_sense") || king.tired() || shielded(king)) return;   // the field takes them, and out of breath so does he
        event.setCanceled(true);
        king.dodgeFrom(event.getProjectile().getDeltaMovement());
    }
}
