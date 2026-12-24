package net.megonha.ucdm.entity;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;

/** FOLLOW_RANGE is 128, but each navigation search only needs a local segment. */
public class BossGroundNavigation extends GroundPathNavigation {
    public BossGroundNavigation(Mob mob, Level level) { super(mob, level); }
    @Override protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUp, int accuracy, float range) {
        return super.createPath(targets, regionOffset, offsetUp, accuracy, Math.min(range, 32));
    }
}
