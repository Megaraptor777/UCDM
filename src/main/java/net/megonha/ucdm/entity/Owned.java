package net.megonha.ucdm.entity;

import java.util.UUID;
import javax.annotation.Nullable;

/** Something a boss leaves in the world (a pool, a vine, a spear) that knows whose it is: when a summoned demon dissolves, what it left goes with it. */
public interface Owned {
    @Nullable UUID bossId();
}
