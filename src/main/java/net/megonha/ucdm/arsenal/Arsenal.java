package net.megonha.ucdm.arsenal;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3f;

/**
 * Arsenal Update: five bows of the mod's metals ({@link MetalBowItem}) and two sabers made from monster drops
 * ({@link DropWeapons}), with a new drop for the Arkarnis saber: the Arkarnis fang. This class registers them and handles the abilities that live outside the items (arrow impacts, the saber's dark bonus).
 */
public final class Arsenal {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    // --- bows ---
    public static final Map<MetalBowItem.Kind, DeferredItem<MetalBowItem>> BOWS = new EnumMap<>(MetalBowItem.Kind.class);
    static {
        for (MetalBowItem.Kind kind : MetalBowItem.Kind.values())
            BOWS.put(kind, ITEMS.register(kind.id() + "_bow", () -> new MetalBowItem(kind)));
    }
    public static DeferredItem<MetalBowItem> bow(MetalBowItem.Kind kind) { return BOWS.get(kind); }

    // --- drops and weapons ---
    public static final DeferredItem<Item> ARKARNIS_FANG = ITEMS.register("arkarnis_fang", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<DropWeapons.SauronyxSaber> SAURONYX_SABER = ITEMS.register("sauronyx_saber",
            () -> new DropWeapons.SauronyxSaber(DropWeapons.tier(2200, 18, MonsterUpdate8.SAURONYX_TOOTH)));
    public static final DeferredItem<DropWeapons.ArkarnisSaber> ARKARNIS_SABER = ITEMS.register("arkarnis_saber",
            () -> new DropWeapons.ArkarnisSaber(DropWeapons.tier(1800, 18, ARKARNIS_FANG)));

    private Arsenal() { }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        NeoForge.EVENT_BUS.addListener(Arsenal::arrowImpact);
        NeoForge.EVENT_BUS.addListener(Arsenal::tungstenImpact);
        NeoForge.EVENT_BUS.addListener(Arsenal::arkarnisInTheDark);
        NeoForge.EVENT_BUS.addListener(Arsenal::arkarnisCritical);
        NeoForge.EVENT_BUS.addListener(Arsenal::levelTick);
    }

    static String bowOf(AbstractArrow arrow) { return arrow.getPersistentData().getString(MetalBowItem.BOW); }

    // --- arrows ---

    /** Californium clouds: how long they last, their radius, and how often one shooter may leave a new one. */
    public static final int CLOUD_TICKS = 80, CLOUD_COOLDOWN = 60;
    public static final double CLOUD_RADIUS = 2.5;
    /** Niobium discharge: radius and damage (half the bow's), around the creature or the block the arrow hits. */
    public static final double DISCHARGE_RADIUS = 3;
    public static final float DISCHARGE_DAMAGE = MetalBowItem.Kind.NIOBIUM.damage / 2;
    static final String CLOUD_AT = "UcdmCaliforniumCloudAt";
    private static final DustParticleOptions RADIOACTIVE = new DustParticleOptions(new Vector3f(0.45F, 0.95F, 0.25F), 1.2F);

    private record Cloud(ResourceKey<Level> level, Vec3 center, UUID owner, long until) { }
    private static final List<Cloud> CLOUDS = new ArrayList<>();

    private static void arrowImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || !(arrow.level() instanceof ServerLevel server)) return;
        String bow = bowOf(arrow);
        if (bow.isEmpty()) return;
        Vec3 at = event.getRayTraceResult().getLocation();
        LivingEntity hit = event.getRayTraceResult() instanceof EntityHitResult result && result.getEntity() instanceof LivingEntity living ? living : null;
        if (bow.equals(MetalBowItem.Kind.CALIFORNIUM.id()) && !arrow.getPersistentData().getBoolean("UcdmCloudDone")) {
            arrow.getPersistentData().putBoolean("UcdmCloudDone", true);
            if (arrow.getOwner() instanceof LivingEntity owner) {
                long now = server.getGameTime();
                long last = owner.getPersistentData().getLong(CLOUD_AT);
                if (!owner.getPersistentData().contains(CLOUD_AT) || now - last >= CLOUD_COOLDOWN || last > now) {
                    owner.getPersistentData().putLong(CLOUD_AT, now);
                    CLOUDS.add(new Cloud(server.dimension(), hit != null ? hit.position() : at, owner.getUUID(), now + CLOUD_TICKS));
                    server.playSound(null, at.x, at.y, at.z, SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.8F, 0.6F);
                }
            }
        }
        if (bow.equals(MetalBowItem.Kind.NIOBIUM.id()) && arrow.getPersistentData().getBoolean(MetalBowItem.OVERCHARGED)) {
            arrow.getPersistentData().remove(MetalBowItem.OVERCHARGED);
            discharge(server, arrow, at, hit);
        }
    }

    /** The overcharged niobium arrow's discharge: hurts every creature around the impact but its shooter and the one it hit. */
    static void discharge(ServerLevel server, AbstractArrow arrow, Vec3 at, LivingEntity hit) {
        var owner = arrow.getOwner();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(DISCHARGE_RADIUS),
                e -> e != owner && e != hit && e.isAlive() && e.distanceToSqr(at) <= DISCHARGE_RADIUS * DISCHARGE_RADIUS
                        && !(owner != null && e.isAlliedTo(owner)))) {
            victim.hurt(server.damageSources().arrow(arrow, owner), DISCHARGE_DAMAGE);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), victim.getY(0.5), victim.getZ(), 10, 0.3, 0.4, 0.3, 0.1);
        }
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2 * i / 24;
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x + Math.cos(angle) * DISCHARGE_RADIUS * 0.7, at.y + 0.3, at.z + Math.sin(angle) * DISCHARGE_RADIUS * 0.7, 2, 0.1, 0.3, 0.1, 0.05);
        }
        server.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.0F, 1.6F);
    }

    /** Tungsten: the arrow throws its target back much further and stuns it for a second (crushing slowness). */
    public static final double TUNGSTEN_PUSH = 1.6;
    public static final int TUNGSTEN_STUN = 20;
    private static void tungstenImpact(LivingDamageEvent.Post event) {
        if (!(event.getSource().getDirectEntity() instanceof AbstractArrow arrow) || !bowOf(arrow).equals(MetalBowItem.Kind.TUNGSTEN.id())) return;
        LivingEntity victim = event.getEntity();
        Vec3 direction = arrow.getDeltaMovement().multiply(1, 0, 1);
        double push = TUNGSTEN_PUSH * (1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (direction.lengthSqr() > 1.0E-4 && push > 0) {
            direction = direction.normalize().scale(push);
            victim.push(direction.x, 0.3, direction.z);
            victim.hurtMarked = true;
        }
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, TUNGSTEN_STUN, 4, false, true), arrow.getOwner());
        if (victim.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getEyeY() + 0.3, victim.getZ(), 10, 0.3, 0.1, 0.3, 0.1);
            server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.4F);
        }
    }

    /** The californium clouds: every half second, poison and weakness for whoever stands in one (but its shooter). */
    private static void levelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel server) || CLOUDS.isEmpty()) return;
        long now = server.getGameTime();
        CLOUDS.removeIf(cloud -> cloud.level().equals(server.dimension()) && now >= cloud.until());
        for (Cloud cloud : CLOUDS) {
            if (!cloud.level().equals(server.dimension())) continue;
            Vec3 c = cloud.center();
            server.sendParticles(RADIOACTIVE, c.x, c.y + 0.4, c.z, 6, CLOUD_RADIUS * 0.45, 0.3, CLOUD_RADIUS * 0.45, 0);
            if (now % 10 != 0) continue;
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(CLOUD_RADIUS, 1.5, CLOUD_RADIUS),
                    e -> !e.getUUID().equals(cloud.owner()) && e.isAlive() && e.distanceToSqr(c) <= CLOUD_RADIUS * CLOUD_RADIUS + 2.25)) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            }
        }
    }

    // --- melee ---

    /** Arkarnis saber: 30% more damage at night or in the dark. */
    private static void arkarnisInTheDark(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof Player player && event.getSource().getEntity() == player
                && player.getMainHandItem().getItem() instanceof DropWeapons.ArkarnisSaber && DropWeapons.ArkarnisSaber.dark(event.getEntity()))
            event.setAmount(event.getAmount() * DropWeapons.ArkarnisSaber.DARK_BONUS);
    }

    /** Arkarnis saber: a critical hit blinds its target for an instant. */
    private static void arkarnisCritical(CriticalHitEvent event) {
        if (event.isCriticalHit() && event.getTarget() instanceof LivingEntity target && !event.getEntity().level().isClientSide
                && event.getEntity().getMainHandItem().getItem() instanceof DropWeapons.ArkarnisSaber)
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, DropWeapons.ArkarnisSaber.BLIND_TICKS, 0), event.getEntity());
    }
}
