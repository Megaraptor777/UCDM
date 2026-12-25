package net.megonha.ucdm.entity;

import net.minecraft.world.entity.Mob;

/**
 * How far a walking boss comes down, measured in blocks and not in time off the ground: steps of a block or two are taken
 * in its stride, and only a real fall ends in a stamp. The server decides, and tells the clients with {@link #EVENT}.
 */
final class BossFall {
    /** The blocks it has to fall for the ground to feel it, and for it to be seen falling. */
    static final double HEAVY = 5, SEEN = 3;
    static final byte EVENT = 90;
    /** More than any fall covers in a tick: it has been moved. */
    private static final double MOVED = 5;
    private double top = Double.NaN, last;
    private int announced;
    /** Server: the times it has come down hard. */
    int landings;

    /** Every tick, on both sides. Returns the blocks it has fallen when it finds its footing, and 0 the rest of the time. */
    double track(double y, boolean footing) {
        if (Double.isNaN(top) || Math.abs(y - last) > MOVED) top = y;
        last = y; top = Math.max(top, y);
        if (!footing) return 0;
        double fallen = top - y; top = y;
        return fallen;
    }
    /** Server: whether it has just come down hard on the ground; {@code footing} is also true in water or while it does something else. */
    boolean lands(Mob boss, boolean footing) {
        if (track(boss.getY(), footing) < HEAVY || !boss.onGround()) return false;
        landings++; boss.level().broadcastEntityEvent(boss, EVENT);
        return true;
    }
    /** Client: whether it is far enough below where it left the ground to be seen falling. */
    boolean seen() { return top - last >= SEEN; }
    /** Client: the server says it has come down hard. */
    void announce() { announced = 10; }
    /** Client: whether that landing starts to be seen now, which is once its feet touch the ground here too. */
    boolean strikes(boolean standing) {
        if (announced == 0) return false;
        announced = standing ? 0 : announced - 1;
        return standing;
    }
}
