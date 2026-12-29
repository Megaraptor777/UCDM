package net.megonha.ucdm.entity;

import net.minecraft.util.RandomSource;

/**
 * What these bosses do next is drawn by lot, so that none of their fights can be learnt by heart: any skill may follow any other, with a
 * few blows thrown in, and nobody ever rests.
 */
final class Whim {
    private Whim() { }
    /** The draw that is not a skill: a few blows. After so many ticks without reaching anybody it draws again. */
    static final int BLOWS = -1, PATIENCE = 40;
    /** What comes after that. */
    static int next(RandomSource random, int last, int[] skills) { return last != BLOWS && random.nextFloat() < 0.4F ? BLOWS : other(random, last, skills); }
    /** One of those, never the same twice in a row: also what it does instead at once, if it cannot do what it drew. */
    static int other(RandomSource random, int last, int[] of) {
        int one = of[random.nextInt(of.length)];
        return one != last ? one : last == of[0] ? of[of.length - 1] : of[0];
    }
    /** How many blows it will strike this time. */
    static int blows(RandomSource random) { return 2 + random.nextInt(4); }
}
