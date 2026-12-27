package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.MonochromaticEntity;
import net.megonha.ucdm.entity.PyrotitanEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Still three-quarter portraits of the mod's mobs for the database, the terminal and photographs. One display copy of
 * each species is made per world and reused; a species that cannot be drawn simply leaves its frame empty.
 */
public final class SpecimenPortrait {
    private static final Map<EntityType<?>, LivingEntity> MODELS = new HashMap<>();
    private static Object world;
    private SpecimenPortrait() { }

    private static LivingEntity model(EntityType<?> type) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return null;
        if (world != minecraft.level) { MODELS.clear(); world = minecraft.level; }
        return MODELS.computeIfAbsent(type, t -> {
            try { return t.create(minecraft.level) instanceof LivingEntity living ? living : null; }
            catch (RuntimeException e) { return null; }
        });
    }

    /** How tall and wide it is drawn: its hitbox, unless that is only one piece of it. */
    static float height(LivingEntity model) { return model instanceof MonochromaticEntity ? 13.5F : model instanceof PyrotitanEntity ? 18 : model instanceof net.megonha.ucdm.entity.MegahornEntity ? 3.5F : model.getBbHeight(); }
    static float width(LivingEntity model) { return model instanceof MonochromaticEntity ? 16 : model instanceof PyrotitanEntity ? 10 : model instanceof net.megonha.ucdm.entity.MegahornEntity ? 2 : model.getBbWidth(); }

    /** Draws the mob scaled to fit the box, turned by {@code yaw} degrees and seen slightly from above. */
    public static void draw(GuiGraphics g, EntityType<?> type, int x, int y, int w, int h, float yaw) {
        LivingEntity model = model(type);
        if (model == null) return;
        float height = Math.max(0.4F, height(model)), length = Math.max(0.4F, width(model) * 1.3F);
        float scale = Math.min((h - 10) / height, (w - 8) / length);
        model.yBodyRot = yaw; model.yBodyRotO = yaw; model.setYRot(yaw); model.yRotO = yaw;
        model.yHeadRot = yaw; model.yHeadRotO = yaw; model.setXRot(0); model.xRotO = 0;
        Quaternionf pose = new Quaternionf().rotateZ(Mth.PI).mul(new Quaternionf().rotateX(-12 * Mth.DEG_TO_RAD));
        g.enableScissor(x, y, x + w, y + h);
        try {
            InventoryScreen.renderEntityInInventory(g, x + w / 2F, y + h / 2F + 2, scale, new Vector3f(0, height / 2, 0), pose, null, model);
        } catch (RuntimeException ignored) {
            // Some renderers expect a live, ticking entity; a blank frame is better than a crash.
        }
        g.disableScissor();
    }
}
