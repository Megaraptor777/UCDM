package net.megonha.ucdm.entity;

import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What stops the jets and beams of every creature and boss. A raised shield turned towards them stops them whole, whatever they
 * would have done: damage, fire, cold, shove or shock; it only wears a little, whatever the damage, so that it outlasts a few of
 * them. Fire Resistance does the same with jets of fire, and Cold Blood with those of ice, from every side.
 */
public final class Jets {
    /** What a shield loses to each hit of a jet or a beam (one that hits every tick for 4 seconds takes 80 of its 336). */
    static final int WEAR = 1;
    /** The least time between two sounds of the same shield, in ticks. */
    private static final int RING = 5;
    private static final Map<LivingEntity, Long> RANG = new WeakHashMap<>();
    private Jets() { }

    /** A jet or beam that comes from there: whether a shield stops it. */
    public static boolean stopped(LivingEntity victim, Vec3 from) { return shielded(victim, from, WEAR); }
    /** The same for a jet of fire, which does nothing either to whoever has Fire Resistance. */
    public static boolean fireStopped(LivingEntity victim, Vec3 from) { return victim.hasEffect(MobEffects.FIRE_RESISTANCE) || stopped(victim, from); }
    /** And for one of ice or snow, which does nothing to whoever has cold blood in their veins. */
    public static boolean iceStopped(LivingEntity victim, Vec3 from) { return victim.hasEffect(MonsterUpdate7.COLD_BLOOD) || stopped(victim, from); }

    /** Whether it is behind a raised shield, turned towards that point; if so the shield wears and rings. */
    public static boolean shielded(LivingEntity victim, @Nullable Vec3 from, int wear) {
        if (victim.level().isClientSide || !victim.isBlocking() || !facing(victim, from)) return false;
        long now = victim.level().getGameTime(); Long last = RANG.get(victim);
        if (last == null || now - last >= RING || now < last) { RANG.put(victim, now); victim.level().broadcastEntityEvent(victim, (byte) 29); }   // the sound of a shield
        ItemStack shield = victim.getUseItem(); var hand = victim.getUsedItemHand();
        shield.hurtAndBreak(wear, victim, LivingEntity.getSlotForHand(hand));
        if (shield.isEmpty()) { victim.stopUsingItem(); victim.setItemInHand(hand, ItemStack.EMPTY); victim.playSound(SoundEvents.SHIELD_BREAK, 0.8F, 0.8F + victim.getRandom().nextFloat() * 0.4F); }
        return true;
    }
    /**
     * Whether a jet or beam from there must not light that block: the flames would burn, from under their feet, someone it cannot touch (it never
     * wears the shield). With no point given, any raised shield counts.
     */
    static boolean shelters(ServerLevel level, BlockPos pos, @Nullable Vec3 from) {
        return !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(1), e -> e.hasEffect(MobEffects.FIRE_RESISTANCE) || e.isBlocking() && facing(e, from)).isEmpty();
    }
    /** As with the game's own shields, only the direction counts, not the height; right above or below, it covers too. */
    private static boolean facing(LivingEntity victim, @Nullable Vec3 from) {
        if (from == null) return true;
        Vec3 to = from.subtract(victim.position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1 || to.dot(Vec3.directionFromRotation(0, victim.getYHeadRot())) > 0;
    }
}
