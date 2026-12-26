package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.AmphibiousNodeEvaluator;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * How big beasts close in on their prey on land. The game's pathfinder leads from block to block to where the prey was a
 * moment ago, and an amphibious beast turns so slowly (and is so fond of the water) that it ends up going round its prey
 * without ever reaching it. Near it, and with nothing in the way, it goes straight at it instead, turning as sharply as it must.
 */
public final class CloseIn {
    /** From how near it goes straight at its prey. */
    public static final double NEAR = 12;
    /** How much a swimmer turns in a tick with its feet on the ground, in degrees. */
    static final float LAND_TURN = 30;
    private CloseIn() { }

    /** Whether both are out of the water, near each other, and its whole body fits through what lies between them. */
    public static boolean straight(Mob mob, LivingEntity target) {
        if (mob.isInWater() || target.isInWater() || !mob.onGround()) return false;
        Vec3 to = target.position().subtract(mob.position()); double far = to.horizontalDistance();
        if (far > NEAR + mob.getBbWidth() / 2 || to.y > 1.8 || to.y < -1.8) return false;
        if (far < 1) return true;
        Vec3 way = new Vec3(to.x / far, 0, to.z / far), side = new Vec3(-way.z, 0, way.x).scale(mob.getBbWidth() * 0.4);
        return open(mob, mob.position(), way, far) && open(mob, mob.position().add(side), way, far) && open(mob, mob.position().subtract(side), way, far);
    }
    /** No wall higher than a step, no drop deeper than three blocks, no water and nothing that burns along the way. */
    private static boolean open(Mob mob, Vec3 from, Vec3 way, double far) {
        int y = Mth.floor(mob.getY() + 0.1), tall = Math.max(1, Mth.ceil(Math.min(mob.getBbHeight(), 4))); BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double d = 1; d < far; d++) {
            double x = from.x + way.x * d, z = from.z + way.z * d;
            if (!passes(mob, pos.set(x, y, z)) && !passes(mob, pos.set(x, ++y, z))) return false;
            for (int up = 1; up < tall; up++) if (!passes(mob, pos.set(x, y + up, z))) return false;
            for (int drop = 0; passes(mob, pos.set(x, y - 1, z)); y--) if (++drop > 3 || !mob.level().getFluidState(pos).isEmpty()) return false;
        }
        return true;
    }
    private static boolean passes(Mob mob, BlockPos pos) {
        BlockState state = mob.level().getBlockState(pos);
        return state.getCollisionShape(mob.level(), pos).isEmpty() && !state.is(BlockTags.FIRE) && !state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.POWDER_SNOW);
    }

    /** The game's own melee, straight at its prey when it can: it stays on it as it steps aside, in place of walking to where it was. */
    public static class Melee extends MeleeAttackGoal {
        private final double speed;
        public Melee(PathfinderMob mob, double speed, boolean evenUnseen) { super(mob, speed, evenUnseen); this.speed = speed; }
        private boolean near() { LivingEntity target = mob.getTarget(); return target != null && target.isAlive() && straight(mob, target); }
        @Override public boolean canContinueToUse() { return super.canContinueToUse() || near() && mob.isWithinRestriction(mob.getTarget().blockPosition()) && net.minecraft.world.entity.EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(mob.getTarget()); }
        @Override public void tick() {
            super.tick();
            if (!near() || WallBreaking.charging(mob)) return;
            LivingEntity target = mob.getTarget(); mob.getNavigation().stop();
            mob.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), mob.isWithinMeleeAttackRange(target) ? speed * 0.5 : speed);
        }
    }

    /** Swims in wide curves, as the game's smooth swimmers do; on land it turns on its feet, slowing down for it. */
    public static class Shore extends SmoothSwimmingMoveControl {
        private final float swimTurn;
        public Shore(Mob mob, int pitch, int turn, float inWater) { super(mob, pitch, turn, inWater, 1, false); swimTurn = turn; }
        protected float turn() { return mob.isInWater() ? swimTurn : LAND_TURN; }
        @Override public void tick() {
            if (mob.isInWater() || operation != Operation.MOVE_TO) { super.tick(); return; }
            operation = Operation.WAIT;
            double x = wantedX - mob.getX(), z = wantedZ - mob.getZ();
            if (x * x + z * z < 1e-4) { mob.setSpeed(0); mob.setZza(0); return; }
            float yaw = (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90;
            mob.setYRot(rotlerp(mob.getYRot(), yaw, LAND_TURN)); mob.yBodyRot = mob.getYRot(); mob.yHeadRot = mob.getYRot();
            mob.setSpeed((float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED)) * Mth.clamp(1 - (Mth.degreesDifferenceAbs(mob.getYRot(), yaw) - 15) / 75, 0.15F, 1));
        }
    }

    /** At home in the water and on land; but after prey that is on land it does not go round through the water, as the game's own would. */
    public static class ShoreNavigation extends AmphibiousPathNavigation {
        public ShoreNavigation(Mob mob, Level level) { super(mob, level); }
        @Override protected PathFinder createPathFinder(int most) {
            nodeEvaluator = new AmphibiousNodeEvaluator(false) {
                @Override public void prepare(PathNavigationRegion level, Mob mob) {
                    super.prepare(level, mob);   // land costs it six blocks of water, a shore four
                    LivingEntity target = mob.getTarget();
                    if (target == null || target.isInWater()) return;
                    mob.setPathfindingMalus(PathType.WALKABLE, 0); mob.setPathfindingMalus(PathType.WATER_BORDER, mob.isInWater() ? 0 : 4); mob.setPathfindingMalus(PathType.WATER, mob.isInWater() ? 0 : 4);
                }
                @Override public void done() { mob.setPathfindingMalus(PathType.WATER, 0); super.done(); }
            };
            nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(nodeEvaluator, most);
        }
    }
}
