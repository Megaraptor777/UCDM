package net.megonha.ucdm.entity;

import net.minecraft.util.Mth;

/**
 * The clock of a move: how many ticks of its animation have gone by. It runs faster than the game through a warning and holds its breath
 * before a heavy blow, and it runs the same on both sides, so that whatever lands does so on the very frame that shows it.
 */
public final class Tempo {
    private float at;
    public void start() { at = 0; }
    /** Drops the fraction it carries, so that a second clock started now keeps step with it. */
    public void settle() { at = ticks(); }
    /** One tick of the game at that pace; answers how many ticks of the animation it was. */
    public int tick(float pace) { int before = ticks(); at += pace; return ticks() - before; }
    public int ticks() { return Mth.floor(at + 1e-3F); }
    /** Between two ticks of the game, going on at that pace. */
    public float age(float partial, float pace) { return at + pace * partial; }
}
