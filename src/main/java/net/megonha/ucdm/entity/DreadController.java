package net.megonha.ucdm.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class DreadController {
    private DreadController() { }
    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity victim) || !(victim.level() instanceof ServerLevel level)) return;
        var data = victim.getPersistentData();
        if (!data.hasUUID("UcdmDreadBoss")) return;
        Entity boss = level.getEntity(data.getUUID("UcdmDreadBoss"));
        if (boss == null || !boss.isAlive() || level.getGameTime() >= data.getLong("UcdmDreadUntil")) {
            data.remove("UcdmDreadBoss"); data.remove("UcdmDreadUntil");
            return;
        }
        lookAt(victim, boss);
    }

    public static void lookAt(LivingEntity victim, Entity boss) {
        var delta = boss.getEyePosition().subtract(victim.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z)));
        victim.setYRot(yaw); victim.setXRot(pitch);
        victim.setYHeadRot(yaw); victim.setYBodyRot(yaw);
    }
}
