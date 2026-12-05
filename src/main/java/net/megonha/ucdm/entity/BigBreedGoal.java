package net.megonha.ucdm.entity;

import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.animal.Animal;

/**
 * Breeding for big creatures. The vanilla goal only lets two animals breed with their centres within 3 blocks of each
 * other, which creatures wider than that (the Anker, at 3.8 blocks, the Stegas and the Ulliemurus) can never reach:
 * their bodies bump first, and two of them fed hay just walked into each other forever. Here the partners breed once
 * their bodies are within 2 blocks of touching, and they are given longer to get there. They also look for a partner
 * 8 blocks beyond their own bodies, not 8 blocks from their centres (which, for them, is barely past their tails).
 */
public class BigBreedGoal extends BreedGoal {
    private final double speed;
    private int loveTicks;

    public BigBreedGoal(Animal animal, double speed) { super(animal, speed); this.speed = speed; }

    /** How close the two centres must be: half of each one's width, plus 2 blocks. */
    public static double reach(Animal a, Animal b) { return (a.getBbWidth() + b.getBbWidth()) / 2 + 2; }

    @Override public boolean canUse() {
        if (!animal.isInLove()) return false;
        double range = animal.getBbWidth() + 8;
        partner = null;
        for (Animal other : animal.level().getEntitiesOfClass(animal.getClass(), animal.getBoundingBox().inflate(range),
                a -> a != animal && animal.canMate(a) && !a.isPanicking()))
            if (partner == null || animal.distanceToSqr(other) < animal.distanceToSqr(partner)) partner = other;
        return partner != null;
    }
    @Override public boolean canContinueToUse() {
        return partner != null && partner.isAlive() && partner.isInLove() && loveTicks < adjustedTickDelay(240) && !partner.isPanicking();
    }
    @Override public void stop() { super.stop(); loveTicks = 0; }
    @Override public void tick() {
        animal.getLookControl().setLookAt(partner, 10, animal.getMaxHeadXRot());
        double reach = reach(animal, partner);
        boolean close = animal.distanceToSqr(partner) < reach * reach;
        if (close) animal.getNavigation().stop(); else animal.getNavigation().moveTo(partner, speed);
        if (++loveTicks >= adjustedTickDelay(60) && close) breed();
    }
}
