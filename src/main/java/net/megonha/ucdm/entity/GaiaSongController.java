package net.megonha.ucdm.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class GaiaSongController {
    private GaiaSongController() { }
    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        if (net.megonha.ucdm.Config.MONOCHROMATIC.passive("supremacy") && (mob instanceof MonochromaticEntity || mob.getPersistentData().getLong("UcdmMonoFearUntil") > level.getGameTime())) {
            mob.getPersistentData().remove("UcdmGaiaSongTarget"); mob.getPersistentData().remove("UcdmGaiaSongUntil"); return;
        }
        var data = mob.getPersistentData();
        if (!data.hasUUID("UcdmGaiaSongTarget")) return;
        var entity = level.getEntity(data.getUUID("UcdmGaiaSongTarget"));
        if (!mob.isAlive() || !(entity instanceof ServerPlayer player) || !player.isAlive() || player.isCreative() || player.isSpectator()
                || level.getGameTime() >= data.getLong("UcdmGaiaSongUntil")) {
            if (mob.getTarget() == entity) { mob.setTarget(null); mob.getNavigation().stop(); }
            data.remove("UcdmGaiaSongTarget"); data.remove("UcdmGaiaSongUntil");
            return;
        }
        mob.setTarget(player);
        if (mob instanceof MadeInSauronEntity || mob instanceof ZasworderEntity || mob instanceof MaterNaturaGaiaEntity) return;
        mob.getLookControl().setLookAt(player, 30, 30);
        mob.getNavigation().moveTo(player, 1.25);
        if (level.getGameTime() % 20 == 0 && mob.distanceToSqr(player) <= 9 && mob.hasLineOfSight(player)) {
            if (mob instanceof Monster) mob.doHurtTarget(player);
            else player.hurt(mob.damageSources().mobAttack(mob), mob.getAttribute(Attributes.ATTACK_DAMAGE) == null
                    ? net.megonha.ucdm.Config.GAIA.skill("song_contact") : (float) Math.max(net.megonha.ucdm.Config.GAIA.skill("song_contact"), mob.getAttributeValue(Attributes.ATTACK_DAMAGE)));
        }
    }
}
