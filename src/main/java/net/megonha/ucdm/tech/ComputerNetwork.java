package net.megonha.ucdm.tech;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The messages app's network: every computer with a router posts to and reads from it (the last {@value #KEEP}
 * messages, world-wide).
 */
public final class ComputerNetwork extends SavedData {
    public static final int KEEP = 60, MAX_MESSAGE = 120;
    private static final String ID = "ucdm_computer_network";
    private final List<Message> messages = new ArrayList<>();

    /** One message: the computer and player it came from, its text, and the coordinates it shares (empty if none). */
    public record Message(String computer, String player, String text, int[] coords, String dimension) {
        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Computer", computer); tag.putString("Player", player); tag.putString("Text", text);
            if (coords.length == 3) tag.putIntArray("Coords", coords);
            tag.putString("Dimension", dimension);
            return tag;
        }
        public static Message load(CompoundTag tag) {
            return new Message(tag.getString("Computer"), tag.getString("Player"), tag.getString("Text"), tag.getIntArray("Coords"), tag.getString("Dimension"));
        }
    }

    private static ComputerNetwork own(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(ComputerNetwork::new, ComputerNetwork::load), ID);
    }

    public static void post(ServerLevel level, Message message) {
        String text = message.text().length() > MAX_MESSAGE ? message.text().substring(0, MAX_MESSAGE) : message.text();
        Message clipped = new Message(message.computer(), message.player(), text, message.coords(), message.dimension());
        ComputerNetwork network = own(level);
        network.messages.add(clipped);
        while (network.messages.size() > KEEP) network.messages.remove(0);
        network.setDirty();
    }
    public static List<Message> messages(ServerLevel level) {
        return List.copyOf(own(level).messages);
    }
    public static ListTag save(ServerLevel level) {
        ListTag list = new ListTag();
        for (Message message : messages(level)) list.add(message.save());
        return list;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Message message : messages) list.add(message.save());
        tag.put("Messages", list);
        return tag;
    }
    private static ComputerNetwork load(CompoundTag tag, HolderLookup.Provider registries) {
        ComputerNetwork network = new ComputerNetwork();
        ListTag list = tag.getList("Messages", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) network.messages.add(Message.load(list.getCompound(i)));
        return network;
    }
}
