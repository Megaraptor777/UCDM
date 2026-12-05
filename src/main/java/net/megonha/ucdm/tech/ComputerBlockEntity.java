package net.megonha.ucdm.tech;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.megonha.ucdm.network.ComputerMapPayload;
import net.megonha.ucdm.network.ComputerStatePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The UCDM Foundation computer. It needs both energy (from a battery or a generator) and a processor: without either it
 * stays off. The processor's tier sets what its system runs and how much it draws (see {@link ProcessorTier}). It
 * keeps the Foundation database (the species analysed by the terminals linked to it), the files of its notepad, the
 * points of its GPS, its name (what others see in the messages) and its desktop settings. Its devices are found
 * nearby (up to {@value #DEVICE_REACH} blocks away): a router for the messages and a map tracker for the GPS and the
 * map. The client gets the database and the charge through the block-entity update packet,
 * and the rest of the system state through {@link ComputerStatePayload} while the desktop is open.
 */
public class ComputerBlockEntity extends BlockEntity {
    public static final int CAPACITY = 200_000, RECEIVE = 2_000, DEVICE_REACH = 8, MAX_TITLE = 32, MAX_TEXT = 4000, MAX_NAME = 24, MAX_POINT_NAME = 24;
    /** Apps the desktop can show a shortcut for (the settings can hide any of them but the settings themselves). */
    public static final List<String> APPS = List.of("database", "notes", "messages", "gps", "map", "calculator", "settings");
    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, RECEIVE, 0, this::setChanged);
    private final Set<String> database = new LinkedHashSet<>();
    private ItemStack processor = ItemStack.EMPTY;
    private String name = "";
    private boolean met, muted;
    private int wallpaper;
    private final Set<String> hidden = new LinkedHashSet<>();
    private final List<Note> notes = new ArrayList<>();
    private final List<Point> points = new ArrayList<>();
    private BlockPos router, tracker;
    private int syncedEnergy = -1;

    public record Note(String title, String text) { }
    public record Point(String name, int x, int y, int z, String dimension) { }

    public ComputerBlockEntity(BlockPos pos, BlockState state) { super(TechContent.COMPUTER_ENTITY.get(), pos, state); }

    public EnergyBuffer energy() { return energy; }
    public ItemStack processor() { return processor; }
    /** The installed processor's tier, or null without one. */
    public ProcessorTier tier() { return processor.getItem() instanceof ProcessorItem item ? item.tier() : null; }
    public int upkeep() { ProcessorTier tier = tier(); return tier == null ? 0 : tier.upkeep; }
    /** On only with a processor and enough energy for it. */
    public boolean online() { return tier() != null && energy.getEnergyStored() >= upkeep(); }
    public List<String> database() { return List.copyOf(database); }
    public String name() { return name; }
    public String displayName() { return name.isBlank() ? Component.translatable("block.ucdm.ucdm_computer").getString() : name; }
    public List<Note> notes() { return List.copyOf(notes); }
    public List<Point> points() { return List.copyOf(points); }
    public boolean hasRouter() { return router != null; }
    public boolean hasTracker() { return tracker != null; }
    public BlockPos tracker() { return tracker; }
    /** How far the GPS reaches from the tracker: the processor's reach. */
    public int gpsRange() { ProcessorTier tier = tier(); return tier == null || !tier.network() || tracker == null ? 0 : tier.gpsRange; }
    public boolean reaches(int x, int z) {
        if (tracker == null) return false;
        double dx = x - tracker.getX(), dz = z - tracker.getZ(); return dx * dx + dz * dz <= (double) gpsRange() * gpsRange();
    }

    /** Puts a processor in (returning the one it replaces, or empty). */
    public ItemStack install(ItemStack stack) {
        ItemStack old = processor;
        processor = stack.copyWithCount(1);
        setChanged(); sync();
        if (level != null) level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 1.6F);
        return old;
    }
    public ItemStack eject() {
        ItemStack old = processor; processor = ItemStack.EMPTY; setChanged(); sync(); return old;
    }

    /** Adds the species it did not have yet and returns them; does nothing while the computer is off. */
    public List<String> upload(Collection<String> species) {
        List<String> added = new ArrayList<>();
        if (!online()) return added;
        for (String id : species) if (Specimens.byId(id).isPresent() && database.add(id)) added.add(id);
        if (!added.isEmpty()) {
            setChanged(); sync();
            if (level != null)   // new records coming in
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6F, 1.5F);
        }
        return added;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ComputerBlockEntity computer) {
        if (computer.tier() != null) computer.energy.take(computer.upkeep());
        boolean on = computer.online();
        if (state.getValue(ComputerBlock.POWERED) != on) { level.setBlock(pos, state.setValue(ComputerBlock.POWERED, on), 3); MachineSounds.power(level, pos, on); }
        if ((level.getGameTime() + pos.asLong()) % 100 == 0) computer.findDevices();
        // The open screens show the charge; a refresh every two seconds is plenty.
        if (level.getGameTime() % 40 == 0 && computer.energy.getEnergyStored() != computer.syncedEnergy) computer.sync();
    }

    // --- Devices ---
    static boolean isRouter(BlockState state) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        return id.equals("ucdm:wifi_router");
    }
    static boolean isTracker(BlockState state) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        return id.equals("ucdm:map_tracker");
    }
    /** The nearest router and map tracker within {@value #DEVICE_REACH} blocks. */
    public void findDevices() {
        if (level == null) return;
        BlockPos foundRouter = null, foundTracker = null; double routerDist = Double.MAX_VALUE, trackerDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition.offset(-DEVICE_REACH, -DEVICE_REACH, -DEVICE_REACH), worldPosition.offset(DEVICE_REACH, DEVICE_REACH, DEVICE_REACH))) {
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            double dist = pos.distSqr(worldPosition);
            if (isRouter(state) && dist < routerDist) { routerDist = dist; foundRouter = pos.immutable(); }
            else if (isTracker(state) && dist < trackerDist) { trackerDist = dist; foundTracker = pos.immutable(); }
        }
        router = foundRouter; tracker = foundTracker;
    }

    // --- The system's actions (sent by the desktop) ---
    /** Runs one action from the player's desktop; returns the feedback line key (or null), then the player gets the new state. */
    public void act(ServerPlayer player, String kind, CompoundTag args) {
        if (!(level instanceof ServerLevel server)) return;
        ProcessorTier tier = tier();
        String feedback = null;
        if (online()) switch (kind) {
            case "meet" -> { met = true; }
            case "rename" -> { name = clip(args.getString("Name"), MAX_NAME); feedback = "renamed"; }
            case "wallpaper" -> wallpaper = Mth.clamp(args.getInt("Index"), 0, 3);
            case "toggle_app" -> { String app = args.getString("App"); if (APPS.contains(app) && !app.equals("settings") && !hidden.remove(app)) hidden.add(app); }
            case "mute" -> muted = args.getBoolean("Muted");
            case "note_save" -> feedback = saveNote(args.getInt("Index"), args.getString("Title"), args.getString("Text"), tier) ? "saved" : "notes_full";
            case "note_delete" -> { int i = args.getInt("Index"); if (i >= 0 && i < notes.size()) { notes.remove(i); feedback = "deleted"; } }
            case "point_add" -> feedback = addPoint(server, args.getString("Name"), args.getInt("X"), args.getInt("Y"), args.getInt("Z"), tier);
            case "point_delete" -> { int i = args.getInt("Index"); if (i >= 0 && i < points.size()) { points.remove(i); feedback = "deleted"; } }
            case "follow" -> feedback = follow(player, args.getInt("Index"));
            case "stop" -> { ComputerGps.clear(player); feedback = "stopped"; }
            case "message" -> feedback = message(server, player, args.getString("Text"), args.getBoolean("Coords"));
            case "map" -> sendMap(player, server, args.getInt("X"), args.getInt("Z"), args.getInt("Scale"));
            default -> { }
        }
        setChanged();
        sendState(player, feedback);
    }
    private boolean saveNote(int index, String title, String text, ProcessorTier tier) {
        Note note = new Note(clip(title, MAX_TITLE), clip(text, MAX_TEXT));
        if (index >= 0 && index < notes.size()) { notes.set(index, note); return true; }
        if (notes.size() >= tier.maxNotes) return false;
        notes.add(note); return true;
    }
    private String addPoint(ServerLevel server, String pointName, int x, int y, int z, ProcessorTier tier) {
        if (!tier.network()) return "needs_network";
        if (tracker == null) return "no_tracker";
        if (points.size() >= tier.maxPoints) return "points_full";
        if (!reaches(x, z)) return "too_far";
        points.add(new Point(clip(pointName.isBlank() ? x + " " + y + " " + z : pointName, MAX_POINT_NAME), x, Mth.clamp(y, server.getMinBuildHeight(), server.getMaxBuildHeight()), z,
                server.dimension().location().toString()));
        return "saved";
    }
    private String follow(ServerPlayer player, int index) {
        if (index < 0 || index >= points.size() || tracker == null) return null;
        Point point = points.get(index);
        if (!reaches(point.x(), point.z())) return "too_far";
        ComputerGps.set(player, point.name(), point.x(), point.y(), point.z(), point.dimension(), tracker, gpsRange());
        return "following";
    }
    private String message(ServerLevel server, ServerPlayer player, String text, boolean coords) {
        if (router == null) return "no_router";
        text = text.strip();
        if (!coords && text.isEmpty()) return null;
        int[] at = coords ? new int[]{player.getBlockX(), player.getBlockY(), player.getBlockZ()} : new int[0];
        ComputerNetwork.post(server, new ComputerNetwork.Message(displayName(), player.getGameProfile().getName(), text, at, server.dimension().location().toString()));
        return "sent";
    }
    private void sendMap(ServerPlayer player, ServerLevel server, int x, int z, int scale) {
        if (tracker == null || tier() == null || !tier().network()) return;
        scale = Mth.clamp(scale, 1, ComputerMap.MAX_SCALE);
        send(player, new ComputerMapPayload(worldPosition, x, z, scale, ComputerMap.render(server, x, z, scale)));
    }
    private static String clip(String text, int max) { return text.length() > max ? text.substring(0, max) : text; }

    /** The whole system state the desktop shows, for this player. */
    public CompoundTag snapshot(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        ProcessorTier tier = tier();
        tag.putInt("Tier", tier == null ? 0 : tier.level);
        tag.putString("Name", name); tag.putString("DisplayName", displayName());
        tag.putBoolean("Online", online()); tag.putInt("Energy", energy.getEnergyStored()); tag.putInt("Capacity", CAPACITY); tag.putInt("Upkeep", upkeep());
        tag.putBoolean("Met", met); tag.putBoolean("Muted", muted); tag.putInt("Wallpaper", wallpaper);
        ListTag hiddenApps = new ListTag(); for (String app : hidden) hiddenApps.add(StringTag.valueOf(app)); tag.put("Hidden", hiddenApps);
        tag.putBoolean("Router", router != null); tag.putBoolean("Tracker", tracker != null);
        if (tracker != null) tag.putLong("TrackerPos", tracker.asLong());
        tag.putInt("Range", gpsRange());
        tag.put("Notes", saveNotes()); tag.put("Points", savePoints());
        tag.putInt("Species", database.size());
        if (router != null && level instanceof ServerLevel server) tag.put("Messages", ComputerNetwork.save(server));
        CompoundTag target = ComputerGps.target(player);
        if (target != null) tag.put("Target", target);
        return tag;
    }
    public void sendState(ServerPlayer player, String feedback) { send(player, new ComputerStatePayload(worldPosition, snapshot(player), feedback == null ? "" : feedback)); }
    /** Sends only to real players (mock players in the game tests have no network channel). */
    public static void send(ServerPlayer player, net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        if (player.connection != null && player.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(player, payload);
    }

    private void sync() {
        syncedEnergy = energy.getEnergyStored();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    private ListTag saveNotes() {
        ListTag list = new ListTag();
        for (Note note : notes) { CompoundTag n = new CompoundTag(); n.putString("Title", note.title()); n.putString("Text", note.text()); list.add(n); }
        return list;
    }
    private ListTag savePoints() {
        ListTag list = new ListTag();
        for (Point point : points) {
            CompoundTag p = new CompoundTag(); p.putString("Name", point.name()); p.putInt("X", point.x()); p.putInt("Y", point.y()); p.putInt("Z", point.z()); p.putString("Dimension", point.dimension());
            list.add(p);
        }
        return list;
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        ListTag list = new ListTag();
        for (String id : database) list.add(StringTag.valueOf(id));
        tag.put("Database", list);
        if (!processor.isEmpty()) tag.put("Processor", processor.save(registries));
        tag.putString("ComputerName", name); tag.putBoolean("Met", met); tag.putBoolean("Muted", muted); tag.putInt("Wallpaper", wallpaper);
        ListTag hiddenApps = new ListTag(); for (String app : hidden) hiddenApps.add(StringTag.valueOf(app)); tag.put("Hidden", hiddenApps);
        tag.put("Notes", saveNotes()); tag.put("Points", savePoints());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("Energy"));
        database.clear();
        ListTag list = tag.getList("Database", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) database.add(list.getString(i));
        processor = tag.contains("Processor") ? ItemStack.parseOptional(registries, tag.getCompound("Processor")) : ItemStack.EMPTY;
        name = tag.getString("ComputerName"); met = tag.getBoolean("Met"); muted = tag.getBoolean("Muted"); wallpaper = tag.getInt("Wallpaper");
        hidden.clear(); ListTag hiddenApps = tag.getList("Hidden", Tag.TAG_STRING); for (int i = 0; i < hiddenApps.size(); i++) hidden.add(hiddenApps.getString(i));
        notes.clear(); ListTag noteList = tag.getList("Notes", Tag.TAG_COMPOUND);
        for (int i = 0; i < noteList.size(); i++) { CompoundTag n = noteList.getCompound(i); notes.add(new Note(n.getString("Title"), n.getString("Text"))); }
        points.clear(); ListTag pointList = tag.getList("Points", Tag.TAG_COMPOUND);
        for (int i = 0; i < pointList.size(); i++) {
            CompoundTag p = pointList.getCompound(i); points.add(new Point(p.getString("Name"), p.getInt("X"), p.getInt("Y"), p.getInt("Z"), p.getString("Dimension")));
        }
    }
}
