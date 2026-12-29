package net.megonha.ucdm.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.megonha.ucdm.network.TerrorPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Monsters running from a Giga Lurker, or from its horn, tremble from head to foot. */
public final class TerrorShiver {
    private static final Map<Entity, Integer> UNTIL = new WeakHashMap<>();
    private TerrorShiver() { }

    public static void receive(TerrorPayload payload) {
        var level = Minecraft.getInstance().level; Entity entity = level == null ? null : level.getEntity(payload.entity());
        if (entity != null) UNTIL.put(entity, entity.tickCount + payload.ticks());
    }
    public static void shake(RenderLivingEvent.Pre<?, ?> event) {
        if (UNTIL.isEmpty()) return;
        var entity = event.getEntity(); Integer until = UNTIL.get(entity);
        if (until == null) return;
        if (entity.tickCount >= until) { UNTIL.remove(entity); return; }
        float t = entity.tickCount + event.getPartialTick() + entity.getId() * 3.7F, much = 0.035F * Math.min(1, (until - entity.tickCount) / 20F) * Math.max(0.6F, entity.getBbWidth());
        event.getPoseStack().translate(Mth.sin(t * 2.9F) * much, 0, Mth.cos(t * 3.7F) * much);   // the renderer's own stack: put back with the entity's own pop
    }
}
