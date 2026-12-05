package net.megonha.ucdm.client.computer;

import net.megonha.ucdm.network.ComputerActionPayload;
import net.megonha.ucdm.network.ComputerMapPayload;
import net.megonha.ucdm.network.ComputerStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client side of the UCDM computer: opens the desktop when the server says so and routes its state and map to it. */
public final class ComputerClient {
    private ComputerClient() { }

    public static void receive(ComputerStatePayload payload) {
        if (Minecraft.getInstance().screen instanceof DesktopScreen desktop && desktop.pos().equals(payload.pos())) desktop.update(payload.state(), payload.feedback());
        else if (payload.feedback().equals("open")) Minecraft.getInstance().setScreen(new DesktopScreen(payload.pos(), payload.state()));
        else if (Minecraft.getInstance().screen instanceof net.megonha.ucdm.client.DatabaseScreen database && database.parent() instanceof DesktopScreen desktop
                && desktop.pos().equals(payload.pos())) desktop.update(payload.state(), "");
    }
    public static void receive(ComputerMapPayload payload) {
        if (Minecraft.getInstance().screen instanceof DesktopScreen desktop && desktop.pos().equals(payload.pos())) desktop.map(payload);
    }
    static void send(BlockPos pos, String kind, CompoundTag args) { PacketDistributor.sendToServer(new ComputerActionPayload(pos, kind, args)); }
    static void send(BlockPos pos, String kind) { send(pos, kind, new CompoundTag()); }
}
