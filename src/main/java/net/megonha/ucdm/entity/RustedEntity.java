package net.megonha.ucdm.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Rusted: the Sauronyx of the deserts, just as strong, rust brown with orange neon and red eyes. Now and then one strays into the plains, and a green one into the deserts. */
public class RustedEntity extends SauronyxEntity {
    public RustedEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public boolean rusted() { return true; }
}
