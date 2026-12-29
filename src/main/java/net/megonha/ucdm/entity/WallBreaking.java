package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Heavyweights break through weak walls. Every UCDM mob with more than 150 maximum health that is chasing a target and
 * runs into blocks breaks the ones in front of it that are no stronger than cobblestone: base hardness at most
 * cobblestone's (2) and base blast resistance at most cobblestone's (6). That is earth, sand, gravel, wood, leaves,
 * glass, wool, stone and cobblestone, but not deepslate, bricks of stone, metal blocks or obsidian.
 * <p>
 * Never a block with contents (chests, furnaces), never the egg of a monster, never one the wither cannot break, never with mob griefing off, and
 * never by a tamed or ridden mob. With no path to its prey and the prey out of sight (walled in), a heavyweight walks
 * straight at it, into the wall. Checked every half second; the Sauronyx rams with its own headbutt instead, by the same
 * rule.
 * <p>
 * The heavyweights that are not bosses break a wider slab (a block more on each side and above, two and a half blocks
 * deep) and, when walls stand between them and their prey, sometimes <b>charge</b>: a roar, then a straight run at
 * {@link #CHARGE_SPEED} blocks a tick for up to {@link #CHARGE_TICKS} ticks, smashing the weak blocks ahead every other
 * tick. The charge ends on the prey (a blow and a shove), against a wall too strong to break, or when it runs out.
 */
public final class WallBreaking {
    public static final float MIN_HEALTH = 150;
    public static final int INTERVAL = 10, MAX_BLOCKS = 96;
    public static final int CHARGE_TICKS = 60, CHARGE_COOLDOWN = 160;
    public static final double CHARGE_SPEED = 0.5, CHARGE_CHANCE = 0.35, CHARGE_MIN = 6, CHARGE_MAX = 40;

    /** A charge under way (ticks left) and the rest after it, per mob; not saved, a charge lasts three seconds. */
    private static final class Charge { int ticks, cooldown; LivingEntity target; }
    private static final Map<Mob, Charge> CHARGES = new WeakHashMap<>();

    private WallBreaking() { }

    /** A block weak enough to break: not air, solid, no contents, and no harder or blast-proofer than cobblestone. */
    public static boolean weak(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.getCollisionShape(level, pos).isEmpty() || state.is(BlockTags.WITHER_IMMUNE) || level.getBlockEntity(pos) != null
                || state.getBlock() instanceof net.megonha.ucdm.structure.MonsterEgg) return false;
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0 && hardness <= Blocks.COBBLESTONE.defaultDestroyTime()
                && state.getBlock().getExplosionResistance() <= Blocks.COBBLESTONE.getExplosionResistance();
    }

    /** A UCDM mob above 150 maximum health, wild and riderless. */
    public static boolean heavyweight(Mob mob) {
        return UCDM.MODID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace()) && mob.getMaxHealth() > MIN_HEALTH
                && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null) && !(mob.getControllingPassenger() instanceof Player);
    }
    /** One of the mod's bosses (its hierarchy, a {@code c:bosses} tag, or a boss bar of its own). */
    public static boolean boss(Mob mob) {
        return BossCategory.of(mob) != null || mob.getType().is(Tags.EntityTypes.BOSSES) || KingLurkerRules.bossClass(mob.getClass());
    }

    /**
     * The slab of the world right in front of it: as wide and as tall as its body and a block and a half deep; for the
     * heavyweights that are not bosses, a block wider on each side, a block taller and two and a half blocks deep.
     */
    public static AABB front(Mob mob) {
        boolean wide = !boss(mob);
        Vec3 forward = Vec3.directionFromRotation(0, mob.getYRot());
        double half = mob.getBbWidth() / 2 + (wide ? 1 : 0), depth = mob instanceof ShogallaEntity s && s.charging() ? 2.5 : wide ? 1.25 : 0.75;   // the Shogalla goes through head first
        Vec3 c = mob.position().add(forward.scale(mob.getBbWidth() / 2 + depth));
        double ex = Math.abs(forward.x) * depth + Math.abs(forward.z) * half, ez = Math.abs(forward.z) * depth + Math.abs(forward.x) * half;
        return new AABB(c.x - ex, mob.getY() + 0.05, c.z - ez, c.x + ex, mob.getY() + mob.getBbHeight() + (wide ? 1 : 0), c.z + ez);
    }

    /** The weak blocks of the wall in front of it, at most {@code max}. */
    public static List<BlockPos> wallAhead(Mob mob, int max) {
        List<BlockPos> wall = new ArrayList<>();
        AABB box = front(mob);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1e-3, box.maxY - 1e-3, box.maxZ - 1e-3))) {
            if (weak(mob.level(), pos, mob.level().getBlockState(pos))) wall.add(pos.immutable());
            if (wall.size() >= max) break;
        }
        return wall;
    }

    /** Breaks the weak wall in front of it (dropping the blocks), if mob griefing allows; returns how many broke. */
    public static int breakWall(ServerLevel level, Mob mob) {
        if (!EventHooks.canEntityGrief(level, mob)) return 0;
        int broken = 0;
        for (BlockPos pos : wallAhead(mob, MAX_BLOCKS)) if (level.destroyBlock(pos, true, mob)) broken++;
        if (broken > 0 && mob instanceof ShogallaEntity shogalla) shogalla.rammed();
        if (broken > 0) level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.4F, 0.6F);
        return broken;
    }

    // --- the charge ---
    /** Whether it is charging right now. */
    public static boolean charging(Mob mob) { Charge c = CHARGES.get(mob); return c != null && c.ticks > 0; }

    /** Starts a charge at the target: a roar, and the run begins. Bosses never charge. */
    public static boolean startCharge(Mob mob, LivingEntity target) {
        if (boss(mob) || !heavyweight(mob)) return false;
        Charge c = CHARGES.computeIfAbsent(mob, m -> new Charge());
        c.ticks = CHARGE_TICKS; c.cooldown = CHARGE_COOLDOWN; c.target = target;
        mob.getNavigation().stop();
        face(mob, target);
        if (mob instanceof ShogallaEntity) mob.playSound(net.megonha.ucdm.UCDM.SHOGALLA_CHARGE.get(), 3.0F, 1.0F); else if (mob instanceof GigaLurkerEntity) mob.playSound(net.megonha.ucdm.UCDM.GIGA_LURKER_OPEN.get(), 4.0F, 1.0F); else mob.playSound(SoundEvents.RAVAGER_ROAR, 2.0F, 1.15F);
        if (mob.level() instanceof ServerLevel server)
            server.sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + 0.3, mob.getZ(), 16, mob.getBbWidth() / 2, 0.2, mob.getBbWidth() / 2, 0.05);
        return true;
    }

    private static void face(Mob mob, LivingEntity target) {
        float yaw = (float) (Math.toDegrees(Math.atan2(target.getZ() - mob.getZ(), target.getX() - mob.getX())) - 90);
        mob.setYRot(yaw); mob.yBodyRot = yaw; mob.yHeadRot = yaw;
    }

    /** One tick of a charge: straight at the prey, smashing the wall ahead every other tick. */
    static void chargeTick(ServerLevel level, Mob mob, Charge c) {
        LivingEntity target = c.target;
        if (target == null || !target.isAlive() || !mob.isAlive()) { c.ticks = 0; return; }
        c.ticks--;
        face(mob, target);
        mob.getNavigation().stop();
        Vec3 dir = new Vec3(target.getX() - mob.getX(), 0, target.getZ() - mob.getZ()).normalize();
        mob.setDeltaMovement(dir.x * CHARGE_SPEED, mob.getDeltaMovement().y, dir.z * CHARGE_SPEED);
        if (c.ticks % 2 == 0) breakWall(level, mob);
        // The dust it kicks up, and its heavy steps.
        BlockState ground = level.getBlockState(mob.blockPosition().below());
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), mob.getX(), mob.getY() + 0.1, mob.getZ(), 6,
                mob.getBbWidth() / 2, 0.05, mob.getBbWidth() / 2, 0.1);
        if (c.ticks % 6 == 0 && !(mob instanceof ShogallaEntity) && !(mob instanceof GigaLurkerEntity)) level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.5F, 0.7F);
        // It reaches its prey: a blow and a shove, and the charge is over.
        if (mob.getBoundingBox().inflate(1).intersects(target.getBoundingBox())) {
            mob.doHurtTarget(target);
            target.knockback(1.5, -dir.x, -dir.z);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.5F, 0.6F);
            c.ticks = 0;
            return;
        }
        // A wall too strong to break stops it.
        if (mob.horizontalCollision && wallAhead(mob, 1).isEmpty()) c.ticks = 0;
    }

    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        Charge c = CHARGES.get(mob);
        if (c != null) {
            if (c.ticks > 0) { chargeTick(level, mob, c); return; }
            if (c.cooldown > 0) c.cooldown--;
        }
        if ((mob.tickCount + mob.getId()) % INTERVAL != 0 || !mob.isAlive() || mob.isNoAi()) return;
        if (mob instanceof MegahornEntity || mob instanceof SauronyxEntity) return;   // they punch their own way through, and King Lurker's guards keep to their posts
        if (mob instanceof KakarekoEntity kakareko && kakareko.galloping()) return;   // a wall is what stops its charge, and stuns it
        if (mob instanceof ShogallaEntity shogalla && shogalla.action() != ShogallaEntity.NONE) return;   // it has its feet dug in
        if (mob instanceof GigaLurkerEntity giga && giga.action() != GigaLurkerEntity.NONE) return;   // biting, roaring or swallowing, it stands
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || !heavyweight(mob)) return;
        boolean sight = mob.hasLineOfSight(target), blocked = mob.horizontalCollision && !wallAhead(mob, 1).isEmpty();
        // Walls between it and its prey: now and then it charges through them.
        double distance = mob.distanceTo(target);
        if ((c == null || c.cooldown == 0) && mob.onGround() && (!sight || blocked) && distance >= CHARGE_MIN && distance <= CHARGE_MAX
                && EventHooks.canEntityGrief(level, mob) && mob.getRandom().nextDouble() < CHARGE_CHANCE && startCharge(mob, target)) return;
        // Walled-in prey: no path and out of sight, so it heads straight for it, into the wall.
        if (mob.getNavigation().isDone() && !sight && mob.distanceToSqr(target) > Math.pow(mob.getBbWidth() + 2, 2))
            mob.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.2);
        if (mob.horizontalCollision) breakWall(level, mob);
    }
}
