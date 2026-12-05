package net.megonha.ucdm.client.computer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.network.GpsTargetPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The GPS arrow at the top of the screen while the player follows a point set on a UCDM computer: it turns toward the
 * point and shows its name and distance, or says when the point is out of the tracker's reach or in another dimension.
 */
public final class GpsHud {
    private GpsHud() { }
    private static CompoundTag target;

    public static void receive(GpsTargetPayload payload) { target = payload.target() == null || payload.target().isEmpty() ? null : payload.target(); }
    public static CompoundTag target() { return target; }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (target == null || player == null || minecraft.options.hideGui) return;
        int cx = graphics.guiWidth() / 2, y = 22;
        String name = target.getString("Name");
        Component line;
        boolean here = target.getString("Dimension").equals(player.level().dimension().location().toString());
        if (!here) line = Component.translatable("computer.ucdm.gps.other_dimension", name);
        else {
            BlockPos anchor = BlockPos.of(target.getLong("Anchor"));
            int range = target.getInt("Range");
            double ax = player.getX() - anchor.getX(), az = player.getZ() - anchor.getZ();
            if (ax * ax + az * az > (double) range * range) line = Component.translatable("computer.ucdm.gps.out_of_range");
            else {
                double dx = target.getInt("X") + 0.5 - player.getX(), dz = target.getInt("Z") + 0.5 - player.getZ();
                float bearing = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, turn = Mth.wrapDegrees(bearing - player.getViewYRot(delta.getGameTimeDeltaPartialTick(true)));
                arrow(graphics, cx, y, turn);
                line = Component.translatable("computer.ucdm.gps.hud", name, (int) Math.sqrt(dx * dx + dz * dz), target.getInt("Y") - player.getBlockY());
            }
        }
        int w = minecraft.font.width(line);
        graphics.fill(cx - w / 2 - 4, y + 11, cx + w / 2 + 4, y + 23, 0x90000000);
        graphics.drawString(minecraft.font, line, cx - w / 2, y + 13, 0xFF7FE3FF, false);
    }
    /** A violet arrow pointing {@code turn} degrees from straight ahead. */
    private static void arrow(GuiGraphics graphics, int cx, int cy, float turn) {
        PoseStack pose = graphics.pose();
        pose.pushPose(); pose.translate(cx, cy, 0); pose.mulPose(Axis.ZP.rotationDegrees(turn));
        for (int row = 0; row < 9; row++) graphics.fill(-row / 2 - 1, row - 6, row / 2 + 1, row - 5, 0xFFB27CFF);
        graphics.fill(-1, 3, 1, 6, 0xFFB27CFF);
        pose.popPose();
    }
}
