package net.megonha.ucdm.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * How Scathrax fights whoever is plainly stronger than him. He learns how far each foe reaches, whether it strikes from afar and
 * how much it hurts, keeps just out of that reach where there is room to run (never into a corner, water or a cliff), circles to
 * its back, leaps away from a charge and aside from a projectile, takes cover from an archer while he has nothing to answer with,
 * and slips through a pool, into his wings or over its head when it corners him. He only closes in when it is held or busy, and
 * for good when it is dying.
 */
final class ScathraxTactics {
    /** What he has learned of one foe. */
    private static final class Foe { Vec3 last, velocity = Vec3.ZERO; double reach, pace; float dealt; int archer = -10000, seen; }
    private final ScathraxEntity me;
    private final Map<UUID, Foe> foes = new HashMap<>();
    private Vec3 goal;
    private int nextThought, turn = 1, nextJab;
    private boolean wasChased;

    ScathraxTactics(ScathraxEntity me) { this.me = me; }
    private Foe foe(LivingEntity entity) { return foes.computeIfAbsent(entity.getUUID(), id -> new Foe()); }

    // --- What he learns ---
    void watch(@Nullable LivingEntity target) {
        if (target != null) {
            Foe foe = foe(target); Vec3 at = target.position();
            if (foe.last != null && foe.seen == me.tickCount - 1) { Vec3 moved = at.subtract(foe.last); foe.velocity = moved.lengthSqr() > 9 ? Vec3.ZERO : foe.velocity.lerp(moved, 0.4); foe.pace = Math.max(foe.pace * 0.997, Math.min(1, foe.velocity.horizontalDistance())); }   // farther than that it was teleported
            foe.last = at; foe.seen = me.tickCount;
        }
        for (Foe foe : foes.values()) foe.dealt *= 0.996F;   // a wound is half forgotten in nine seconds
        if (me.tickCount % 200 == 0) foes.values().removeIf(foe -> me.tickCount - foe.seen > 2400 && foe.dealt < 1);
    }
    void suffered(LivingEntity attacker, DamageSource source, float lost) {
        if (attacker == me) return;
        Foe foe = foe(attacker); foe.dealt += lost;
        if (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() != attacker || me.distanceTo(attacker) > 12) foe.archer = me.tickCount;
        else foe.reach = Math.max(foe.reach, me.flatDistance(attacker));
    }
    float dealt(LivingEntity target) { Foe foe = foes.get(target.getUUID()); return foe == null ? 0 : foe.dealt; }
    /** How fast it is moving, in blocks a tick (what a player's own movement does not say on the server). */
    Vec3 velocity(LivingEntity target) {
        Foe foe = foes.get(target.getUUID());
        return foe != null && me.tickCount - foe.seen < 5 ? foe.velocity.multiply(1, 0, 1) : target.getDeltaMovement().multiply(1, 0, 1);
    }
    /** How far from it he is still hit: what he has felt, or what its body suggests. */
    double reach(LivingEntity target) {
        var range = target.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        double body = me.getBbWidth() / 2 + target.getBbWidth() / 2 + Math.max(2, range == null ? 0 : range.getValue());
        Foe foe = foes.get(target.getUUID());
        return Math.min(16, foe == null ? body : Math.max(body, foe.reach));
    }
    /** The nearest he lets it come. */
    double near(LivingEntity target) { return Mth.clamp(reach(target) + 6, 10, 20); }
    private boolean archer(LivingEntity target) { Foe foe = foes.get(target.getUUID()); return foe != null && me.tickCount - foe.archer < 300; }
    /** Little life left in it, and enough in him to go and take it. */
    boolean dying(LivingEntity target) { return target.getHealth() < target.getMaxHealth() * 0.2F && target.getHealth() < 170 && me.getHealth() > me.getMaxHealth() * 0.3F; }
    /** Held by one of his tentacles. */
    boolean gripped(LivingEntity target) { return !me.level().getEntitiesOfClass(BloodTentacleEntity.class, target.getBoundingBox().inflate(BloodTentacleEntity.REACH + 2), tentacle -> tentacle.grips(target)).isEmpty(); }
    /** Eating, drinking, drawing a bow or raising a shield. */
    boolean busy(LivingEntity target) { return target.isUsingItem() || target.isSleeping(); }

    // --- What he does about it, every tick he is free ---
    void fight(ServerLevel server, LivingEntity target) {
        me.getLookControl().setLookAt(target, 30, 30);
        double distance = me.flatDistance(target), near = near(target);
        if (Config.SCATHRAX.passive("evasion") && evade(server, target, distance, near)) return;
        if (distance < reach(target) + 1.5 && !gripped(target) && !busy(target) && me.ready(ScathraxEntity.PORTAL)) { me.begin(ScathraxEntity.PORTAL, 200); return; }   // upon him: gone before the blow
        if (distance <= ScathraxEntity.CLAW_REACH && (me.tickCount >= nextJab || gripped(target) || busy(target)) && me.strikeNow(target)) { nextJab = me.tickCount + 70; return; }   // it does not come upon him for free
        boolean chased = distance < near;
        if (--nextThought > 0 && goal != null && chased == wasChased && (!me.getNavigation().isDone() || me.position().distanceToSqr(goal) < 4)) return;
        nextThought = chased ? 6 : 12; wasChased = chased;
        goal = think(server, target, near);
        if ((goal == null || nearest < reach(target) + 1.5) && distance < reach(target) + 4 && escape(server, target)) return;   // wherever he runs it will have him
        if (goal != null) me.getNavigation().moveTo(goal.x, goal.y, goal.z, chased ? 1.35 : 1.05);
    }
    /** How many ticks he has before it can strike him, if it comes straight at him from now. */
    double time(LivingEntity target) { return gripped(target) ? 60 : (me.flatDistance(target) - reach(target) - 0.5) / Math.max(0.04, pace(target)); }
    /** How fast it has been seen to run. */
    private double pace(LivingEntity target) { Foe foe = foes.get(target.getUUID()); return foe == null ? 0.2 : foe.pace; }
    /** Leaps back from a charge, aside from a projectile. */
    private boolean evade(ServerLevel server, LivingEntity target, double distance, double near) {
        if (!me.canDodge()) return false;
        for (Projectile projectile : server.getEntitiesOfClass(Projectile.class, me.getBoundingBox().inflate(14), p -> p.isAlive() && p.getOwner() != me && !(p.getOwner() instanceof BloodHuskEntity husk && husk.serves(me)))) {
            Vec3 velocity = projectile.getDeltaMovement(), from = projectile.position();
            if (velocity.lengthSqr() < 0.04 || me.getBoundingBox().inflate(0.6).clip(from, from.add(velocity.scale(9))).isEmpty()) continue;
            Vec3 left = BodyPart.offset(me.yBodyRot, -1, 0, 0);
            Vec3 flat = velocity.multiply(1, 0, 1), passing = from.add(velocity.scale(flat.lengthSqr() < 1e-4 ? 0 : me.position().subtract(from).dot(flat) / flat.lengthSqr())).subtract(me.position());
            boolean leftFirst = passing.dot(left) < 0;   // away from the side it would pass on
            for (int i = 0; i < 2; i++) {
                boolean toLeft = leftFirst == (i == 0);
                if (Math.abs(left.dot(flat.normalize())) < 0.75 && me.roomTo(toLeft ? left : left.scale(-1), 4)) { me.dodge(toLeft ? ScathraxEntity.STEP_LEFT : ScathraxEntity.STEP_RIGHT); return true; }
            }
            if (me.roomTo(BodyPart.offset(me.yBodyRot, 0, 0, -1), 5)) { me.dodge(ScathraxEntity.HOP_BACK); return true; }
            return false;
        }
        Vec3 to = me.position().subtract(target.position()).multiply(1, 0, 1); to = to.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : to.normalize();
        double closing = velocity(target).dot(to);
        if (distance > reach(target) + 2.5 + closing * 6 || closing < 0.12 && distance > reach(target) || gripped(target)) return false;
        // of his three leaps, the one that takes him farthest from it; with it at his back he had better just run
        int best = 0; double farthest = 0.45;
        for (int kind = ScathraxEntity.HOP_BACK; kind <= ScathraxEntity.STEP_RIGHT; kind++) {
            Vec3 way = BodyPart.offset(me.yBodyRot, kind == ScathraxEntity.HOP_BACK ? 0 : kind == ScathraxEntity.STEP_LEFT ? -1 : 1, 0, kind == ScathraxEntity.HOP_BACK ? -1 : 0);
            if (way.dot(to) > farthest && me.roomTo(way, 5)) { farthest = way.dot(to); best = kind; }
        }
        if (best == 0) return false;
        me.dodge(best); goal = null; return true;
    }
    /** Cornered: through a pool, over its head, into his wings, or back at it with his claws. */
    boolean escape(ServerLevel server, LivingEntity target) {
        if (me.ready(ScathraxEntity.PORTAL)) { me.begin(ScathraxEntity.PORTAL, 200); return true; }
        if (me.ready(ScathraxEntity.GLIDE) && me.beside(target)) { me.begin(ScathraxEntity.GLIDE, 200); return true; }
        if (me.ready(ScathraxEntity.COCOON)) { me.begin(ScathraxEntity.COCOON, 420); return true; }
        return me.withinReach(target) && me.strikeNow(target);
    }

    // --- Where he goes ---
    /** The best of sixteen places around the foe and around himself, or null when there is none to speak of. */
    @Nullable private Vec3 think(ServerLevel server, LivingEntity target, double near) {
        boolean hurt = me.getHealth() < me.getMaxHealth() * 0.35F, hide = archer(target) && !me.armed();
        double band = Math.min(22, near + (hurt ? 9 : 3.5) + pace(target) * 20); Vec3 best = null; double bestScore = -1000, bestNearest = 0;   // the faster it runs, the more ground he wants to have ready
        double bearing = Math.atan2(me.getZ() - target.getZ(), me.getX() - target.getX());
        for (int i = goal == null ? 0 : -1; i < 16; i++) {
            Vec3 spot;
            if (i < 0) spot = goal;   // where he was going already: he does not change his mind for little
            else {
                double angle, radius; Vec3 middle;
                if (i < 9) { middle = target.position(); angle = bearing + turn * (i - 3) * 0.3; radius = band + (i % 3 - 1) * 2.5; }   // round the foe, rather the way he was already going
                else { middle = me.position(); angle = bearing + (i - 12) * 0.5; radius = 11; }   // away from it
                spot = BossMovement.nearbyLanding(server, me, middle.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
            }
            if (spot == null || Math.abs(spot.y - me.getY()) > 7) continue;
            double score = score(server, target, spot, near, band, hide) + (i < 0 ? 2.5 : i < 9 && i > 3 ? 1 : 0);
            if (score > bestScore) { bestScore = score; best = spot; bestNearest = nearest; }
        }
        nearest = bestNearest;
        if (best == null) return null;
        double after = Math.atan2(best.z - target.getZ(), best.x - target.getX()), swing = Mth.wrapDegrees(Math.toDegrees(after - bearing));
        if (Math.abs(swing) > 8) turn = swing > 0 ? 1 : -1;
        return best;
    }
    /** How near it gets to him on the way there if it runs at him all the while, and (in {@link #ends}) how far it is when he arrives. */
    private double chase(LivingEntity target, Vec3 spot) {
        Vec3 mine = me.position().multiply(1, 0, 1), its = target.position().multiply(1, 0, 1), goal = spot.multiply(1, 0, 1); double pace = Math.max(0.1, pace(target)), least = 100;
        for (int i = 0; i < 30; i++) {
            Vec3 way = goal.subtract(mine); boolean there = way.lengthSqr() < 1.5;
            if (!there) mine = mine.add(way.normalize().scale(Math.min(way.length(), 1.1)));   // two ticks a step
            Vec3 after = mine.subtract(its); its = its.add(after.normalize().scale(Math.min(after.length(), pace * 2)));
            double distance = mine.distanceTo(its); ends = distance;
            if (i > 1 || distance < reach(target)) least = Math.min(least, distance);
            if (there) break;
        }
        return Math.min(least, ends);   // where he stops it still comes: standing in a corner is no safety
    }
    private double nearest, ends;
    private double score(ServerLevel server, LivingEntity target, Vec3 spot, double near, double band, boolean hide) {
        nearest = near == 0 ? band : chase(target, spot); if (near == 0) ends = spot.subtract(target.position()).horizontalDistance();
        double length = spot.subtract(me.position()).multiply(1, 0, 1).lengthSqr(), score = -Math.abs(ends - band) * 0.9 + Math.min(0, nearest - near) * 2.5 + Math.min(0, nearest - reach(target) - 2) * 4;
        // room to run on: a corner is a trap
        int open = 0, far = 0;
        for (int i = 0; i < 6; i++) {
            Vec3 eye = spot.add(0, 1.6, 0), out = eye.add(Math.cos(i * Math.PI / 3) * 5, 0, Math.sin(i * Math.PI / 3) * 5);
            if (clear(server, eye, out) && !server.getBlockState(BlockPos.containing(out.x, spot.y - 1.2, out.z)).isAir()) { open++; if (clear(server, eye, eye.add(out.subtract(eye).scale(2.4)))) far++; }
        }
        score += (open < 3 ? (open - 3) * 4 : open * 0.5) + (far < 4 ? (far - 4) * 2.5 : 0);   // and he sees a corner coming before he is in it
        if (!server.getFluidState(BlockPos.containing(spot)).isEmpty() || !server.getFluidState(BlockPos.containing(spot).below()).isEmpty()) score -= 8;
        boolean seen = clear(server, spot.add(0, 4.4, 0), target.getEyePosition());
        score += hide ? seen ? -5 : 5 : seen ? 3 : near == 0 ? -12 : -2;   // to strike he has to see it, and to rest from an archer he must not
        Vec3 look = target.getViewVector(1).multiply(1, 0, 1), side = spot.subtract(target.position()).multiply(1, 0, 1);
        if (look.lengthSqr() > 0.01 && side.lengthSqr() > 0.01) score -= look.normalize().dot(side.normalize()) * 1.5;   // rather at its back
        for (LivingEntity other : server.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(spot, spot).inflate(9), e -> e != target && e != me && dealt(e) > 5)) score -= 9 - Math.min(9, Math.sqrt(other.distanceToSqr(spot)));
        for (var husk : server.getEntitiesOfClass(BloodHuskEntity.class, target.getBoundingBox().inflate(14), h -> h.serves(me))) {   // his husks between him and the foe
            Vec3 screen = husk.position().subtract(target.position()).multiply(1, 0, 1);
            if (screen.lengthSqr() > 0.01 && side.lengthSqr() > 0.01 && screen.normalize().dot(side.normalize()) > 0.8) score += 1.2;
        }
        return score - Math.sqrt(length) * 0.06;
    }
    private boolean clear(ServerLevel server, Vec3 from, Vec3 to) { return server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me)).getType() == HitResult.Type.MISS; }
    /** In the same place as the fight: in sight of the foe or of the pool he sinks into, never beyond the walls of a closed room. */
    boolean within(ServerLevel server, LivingEntity target, Vec3 from, Vec3 spot) {
        Vec3 eye = spot.add(0, 1.6, 0); return clear(server, eye, target.getEyePosition()) || clear(server, eye, from.add(0, 1.6, 0));
    }
    /** Where a pool takes him to when he runs: out of its reach, with room around, in sight of it unless he is badly hurt. */
    @Nullable Vec3 refuge(ServerLevel server, LivingEntity target, Vec3 from) {
        double near = near(target), band = near + 6; Vec3 best = null; double bestScore = -1000;
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6 + me.getRandom().nextDouble() * 0.4;
            Vec3 spot = BossMovement.nearbyLanding(server, me, target.position().add(Math.cos(angle) * band, 0, Math.sin(angle) * band));
            if (spot == null || spot.distanceTo(target.position()) < near || !within(server, target, from, spot)) continue;
            double score = score(server, target, spot, 0, band, archer(target));
            if (score > bestScore) { bestScore = score; best = spot; }
        }
        return best;
    }
    /** Badly hurt, an easy meal nearby: a weak creature that belongs to nobody, whose pool will heal him. */
    @Nullable LivingEntity weakPrey(ServerLevel server, LivingEntity target) {
        if (!me.isCautious() || me.getHealth() > me.getMaxHealth() * 0.6F) return null;
        LivingEntity best = null;
        for (LivingEntity prey : server.getEntitiesOfClass(LivingEntity.class, me.getBoundingBox().inflate(22), e -> e != target && (e instanceof Animal || e instanceof AbstractVillager) && !e.hasCustomName()
                && !(e instanceof OwnableEntity pet && pet.getOwnerUUID() != null) && e.getHealth() <= ScathraxEntity.skill("blood_spear") && BossTargeting.validVictim(me, e) && BossTargeting.canSee(me, e)))
            if (best == null || me.distanceToSqr(prey) < me.distanceToSqr(best)) best = prey;
        return best;
    }
}
