package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.StalkEffect;
import net.minecraft.util.FastColor;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** Players with an Arkarnis's stealth are drawn translucent (see {@link net.megonha.ucdm.mixin.StalkVeilMixin}); what they wear and hold is not. */
public final class StalkVeil {
    private StalkVeil() { }
    private static final float SHOWN = 0.32F;
    private static boolean veiled;
    static void before(RenderPlayerEvent.Pre event) { veiled = !event.isCanceled() && StalkEffect.has(event.getEntity()); }
    static void after(RenderPlayerEvent.Post event) { veiled = false; }
    public static void register(net.neoforged.bus.api.IEventBus bus) { bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, StalkVeil::before); bus.addListener(StalkVeil::after); }
    /** The colour its body is drawn with. Once: what comes after it (its layers) is as solid as ever. */
    public static int body(int color) {
        if (!veiled) return color;
        veiled = false; return FastColor.ARGB32.color((int) (FastColor.ARGB32.alpha(color) * SHOWN), color);
    }
}
