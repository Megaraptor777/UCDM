package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** On the client, how much a beast has turned its mouth to what its ray strikes, where that is, and where its mouth ended up. */
public final class RayAim {
    private float turn, turnO;
    @Nullable private Vec3 at, atO;
    /** Deep in its throat and between its lips, in the world, as the model was last drawn; null until it is. */
    @Nullable public Vec3 throat, lips;
    /** Whether the flash of the first instant has been seen. */
    public boolean flashed;

    /** Each client tick: whether it is aiming, and at what (null: the same as before). */
    void tick(boolean aiming, @Nullable Vec3 target) {
        turnO = turn; atO = at;
        turn = Mth.approach(turn, aiming ? 1 : 0, 0.1F);
        if (target != null) { at = target; if (atO == null || turnO == 0) atO = at; }
        if (turn == 0) { at = atO = null; throat = lips = null; flashed = false; }
    }
    /** 0..1, easing in and out. */
    public float turn(float partial) { float t = Mth.lerp(partial, turnO, turn); return t * t * (3 - 2 * t); }
    @Nullable public Vec3 at(float partial) { return at == null ? null : atO == null ? at : atO.lerp(at, partial); }
}
