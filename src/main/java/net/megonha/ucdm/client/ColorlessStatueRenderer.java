package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.ritual.ColorlessStatueBlock;
import net.megonha.ucdm.ritual.ColorlessStatueBlockEntity;
import net.megonha.ucdm.ritual.Summons;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** The Colorless Statue: its paint is a tint of the block's model, one for each colour; this draws the light that leaves through its cracks. */
public class ColorlessStatueRenderer implements BlockEntityRenderer<ColorlessStatueBlockEntity> {
    public ColorlessStatueRenderer(BlockEntityRendererProvider.Context context) { }

    public static void blockColours(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, index) -> index < 0 || index >= ColorlessStatueBlock.PAINT.length ? -1
                : level != null && pos != null && level.getBlockEntity(pos) instanceof ColorlessStatueBlockEntity statue && (statue.painted() & 1 << index) != 0
                ? ColorlessStatueBlock.PAINT[index] : ColorlessStatueBlock.BARE, Summons.COLORLESS_STATUE.get());
    }
    public static void itemColours(RegisterColorHandlersEvent.Item event) {
        event.register((stack, index) -> index < 0 || index >= ColorlessStatueBlock.PAINT.length ? -1 : 0xFF000000 | ColorlessStatueBlock.BARE, Summons.COLORLESS_STATUE_ITEM.get());
    }

    @Override public void render(ColorlessStatueBlockEntity statue, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float broken = statue.cracking(partial); if (broken <= 0) return;
        var out = buffers.getBuffer(SlashRenderType.BLADE); var at = pose.last().pose(); RandomSource random = RandomSource.create(432);
        int rays = 3 + (int) (broken * 25); float spin = broken * 2.2F;
        for (int i = 0; i < rays; i++) {
            double yaw = random.nextDouble() * Math.PI * 2 + spin, up = random.nextDouble() * 1.5 - 0.35;
            Vec3 way = new Vec3(Math.cos(yaw) * Math.cos(up), Math.sin(up), Math.sin(yaw) * Math.cos(up)), side = way.cross(new Vec3(0, 1, 0)).normalize();
            float length = (0.7F + random.nextFloat() * 1.6F) * (0.4F + broken), wide = 0.10F + random.nextFloat() * 0.12F;
            int rgb = ColorlessStatueBlock.PAINT[i % 7]; Vec3 from = new Vec3(0.5, 0.72, 0.5), end = from.add(way.scale(length)), lift = side.cross(way);
            for (Vec3 across : new Vec3[]{side, lift}) {
                Vec3 a = end.add(across.scale(wide * length)), b = end.subtract(across.scale(wide * length));
                out.addVertex(at, (float) from.x, (float) from.y, (float) from.z).setColor(255, 255, 255, (int) (230 * Math.min(1, broken * 3)));
                out.addVertex(at, (float) from.x, (float) from.y, (float) from.z).setColor(255, 255, 255, (int) (230 * Math.min(1, broken * 3)));
                out.addVertex(at, (float) a.x, (float) a.y, (float) a.z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 0);
                out.addVertex(at, (float) b.x, (float) b.y, (float) b.z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 0);
            }
        }
    }
    @Override public AABB getRenderBoundingBox(ColorlessStatueBlockEntity statue) { return new AABB(statue.getBlockPos()).inflate(4); }
}
