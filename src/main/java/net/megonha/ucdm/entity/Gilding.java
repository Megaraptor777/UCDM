package net.megonha.ucdm.entity;

import java.util.HashMap;
import java.util.Map;
import net.megonha.ucdm.UCDM;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/** Turned to gold by Penasyd's breath: for a moment they neither walk, jump nor strike. Known on their own client too. */
public final class Gilding {
    private static final ResourceLocation GOLD = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "gilded");
    private final Map<LivingEntity, Integer> statues = new HashMap<>();

    public static boolean holds(LivingEntity victim) { var speed = victim.getAttribute(Attributes.MOVEMENT_SPEED); return speed != null && speed.hasModifier(GOLD); }
    private static AttributeInstance[] legs(LivingEntity victim) { return new AttributeInstance[]{victim.getAttribute(Attributes.MOVEMENT_SPEED), victim.getAttribute(Attributes.JUMP_STRENGTH), victim.getAttribute(Attributes.FLYING_SPEED)}; }
    void turn(ServerLevel server, LivingEntity victim, int ticks) {
        victim.stopRiding(); statues.put(victim, ticks);
        for (var attribute : legs(victim)) if (attribute != null) attribute.addOrUpdateTransientModifier(new AttributeModifier(GOLD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        victim.setDeltaMovement(0, Math.min(0, victim.getDeltaMovement().y), 0); victim.hurtMarked = true;
        server.sendParticles(PenasydSpellEntity.DUST, victim.getX(), victim.getY() + victim.getBbHeight() * 0.4, victim.getZ(), 14, 0.5, 0.4, 0.5, 0.02);
    }
    private static void free(LivingEntity victim) { for (var attribute : legs(victim)) if (attribute != null) attribute.removeModifier(GOLD); }
    void tick(ServerLevel server) {
        statues.entrySet().removeIf(entry -> {
            entry.setValue(entry.getValue() - 1); LivingEntity victim = entry.getKey();
            if (entry.getValue() > 0 && victim.isAlive() && victim.level() == server) return false;
            free(victim);
            if (victim.level() == server) {
                PenasydSpellEntity.sand(server, victim.getX(), victim.getY() + victim.getBbHeight() / 2, victim.getZ(), 20, 0.3, 0.4, 0.05);
                server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), net.minecraft.sounds.SoundEvents.DECORATED_POT_SHATTER, victim.getSoundSource(), 1.2F, 0.8F);
            }
            return true;
        });
    }
    void end() { statues.keySet().forEach(Gilding::free); statues.clear(); }
    public static void strike(AttackEntityEvent event) { if (holds(event.getEntity())) event.setCanceled(true); }
}
