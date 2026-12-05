package net.megonha.ucdm.client.computer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.megonha.ucdm.client.DatabaseScreen;
import net.megonha.ucdm.network.ComputerMapPayload;
import net.megonha.ucdm.tech.ComputerBlockEntity;
import net.megonha.ucdm.tech.ComputerMap;
import net.megonha.ucdm.tech.ProcessorTier;
import net.megonha.ucdm.tech.TechContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.MapColor;
import org.lwjgl.glfw.GLFW;

/**
 * The UCDM computer's desktop, drawn on its monitor: a boot screen (faster with better processors), a wallpaper with
 * shortcuts to the apps, a taskbar (start menu with the computer's name, the open app, devices, charge and clock) and
 * one app window at a time: the Foundation database, the notepad, messages, GPS, map, calculator and settings. From the
 * Nexus Processor up, Nexus Drake sits in the corner as the assistant: he greets, explains, comments on what you do
 * and does not like being poked. Shortcuts: Ctrl+B database, Ctrl+N notes, Ctrl+M messages, Ctrl+G GPS, Ctrl+L map,
 * Ctrl+K calculator, Ctrl+O settings, Ctrl+S save the open file, F1 ask Nexus for help, Esc close the window (then
 * the computer).
 */
public class DesktopScreen extends Screen {
    private static final int TASKBAR = 16, BEZEL = 8, INK = 0xFFE6EDF3, INK_DIM = 0xFF8C9BAA, WINDOW = 0xFFF2F4F7, WINDOW_TEXT = 0xFF1F2933,
            TITLE = 0xFF0E2A3B, ACCENT = 0xFF1479B8, NEXUS = 0xFFB27CFF, WINDOW_Z = 400, NEXUS_Z = 700;
    private static final int[][] WALLPAPERS = {{0xFF0E2A3B, 0xFF1479B8}, {0xFF1A0B2E, 0xFF6B2FB3}, {0xFF0B2A14, 0xFF2F8F4A}, {0xFF05060A, 0xFF1B2333}};
    private static final ResourceLocation MAP_ID = ResourceLocation.fromNamespaceAndPath("ucdm", "computer_map");
    private final BlockPos pos;
    private CompoundTag data;
    private ProcessorTier tier;
    private int age, shutdown = -1, refresh;
    private String app;
    private final List<Hit> hits = new ArrayList<>();
    // Nexus
    private NexusAssistant.Line line;
    private int lineAge, remarkIn = 900, pokes, lastMessages = -1;
    private boolean greeted, warnedLow;
    // Apps
    private int noteIndex = -1, pointIndex = -1, scroll;
    private EditBox noteTitle, chatInput, pointName, pointX, pointY, pointZ, rename;
    private MultiLineEditBox noteText;
    private String calc = "0", calcStored; private char calcOp;
    private DynamicTexture map; private int mapX, mapZ, mapScale = 2; private boolean mapPending;
    private String toast; private int toastAge;
    private double clickX, clickY;

    private record Hit(int x0, int y0, int x1, int y1, Runnable action) { boolean over(double x, double y) { return x >= x0 && x < x1 && y >= y0 && y < y1; } }

    public DesktopScreen(BlockPos pos, CompoundTag data) {
        super(Component.translatable("computer.ucdm.title"));
        this.pos = pos;
        setData(data);
    }
    public BlockPos pos() { return pos; }
    private void setData(CompoundTag tag) { data = tag; tier = ProcessorTier.byLevel(tag.getInt("Tier")); }
    private boolean assistant() { return tier != null && tier.assistant() && !data.getBoolean("Muted"); }
    private boolean booting() { return tier != null && age < tier.bootTicks; }

    /** New state from the server, after an action or a refresh (with the action's feedback, if any). */
    public void update(CompoundTag tag, String feedback) {
        int messages = tag.getList("Messages", Tag.TAG_COMPOUND).size();
        boolean newMessage = lastMessages >= 0 && messages > lastMessages;
        lastMessages = messages;
        setData(tag);
        if (!tag.getBoolean("Online")) { onClose(); return; }
        if (!feedback.isEmpty() && !feedback.equals("open")) feedback(feedback);
        else if (newMessage && !"messages".equals(app)) { feedback("new_message"); }
        if (!booting()) rebuild();
    }
    private void feedback(String key) {
        if (assistant() && NexusAssistant.LINES.containsKey(key)) say(key);
        else { toast = Component.translatable("computer.ucdm.feedback." + key).getString(); toastAge = 0; }
    }
    public void map(ComputerMapPayload payload) {
        mapPending = false; mapX = payload.x(); mapZ = payload.z(); mapScale = payload.scale();
        if (map == null) { map = new DynamicTexture(ComputerMap.SIZE, ComputerMap.SIZE, true); Minecraft.getInstance().getTextureManager().register(MAP_ID, map); }
        var image = map.getPixels();
        if (image == null) return;
        for (int z = 0; z < ComputerMap.SIZE; z++) for (int x = 0; x < ComputerMap.SIZE; x++) {
            byte packed = payload.pixels()[z * ComputerMap.SIZE + x];
            image.setPixelRGBA(x, z, packed == 0 ? 0xFF2A2420 : MapColor.getColorFromPackedId(packed));
        }
        map.upload();
    }

    // --- Layout ---
    private int sw() { return Math.min(width - 2 * BEZEL - 8, 460); }
    private int sh() { return Math.min(height - 2 * BEZEL - 8, 280); }
    private int sx() { return (width - sw()) / 2; }
    private int sy() { return (height - sh()) / 2; }
    private int taskbarY() { return sy() + sh() - TASKBAR; }
    private int ww() { return Math.min(sw() - 24, assistant() ? sw() - 110 : 360); }
    private int wh() { return Math.min(sh() - TASKBAR - 22, 200); }
    private int wx() { return sx() + (assistant() ? 10 : (sw() - ww()) / 2); }
    private int wy() { return sy() + 8; }

    @Override protected void init() { rebuild(); }
    /** Re-creates the text fields of the open app, keeping what was typed in them. */
    private void rebuild() {
        String typedTitle = noteTitle == null ? null : noteTitle.getValue(), typedText = noteText == null ? null : noteText.getValue(),
                typedChat = chatInput == null ? "" : chatInput.getValue(), typedRename = rename == null ? null : rename.getValue();
        String[] typedPoint = pointName == null ? null : new String[]{pointName.getValue(), pointX.getValue(), pointY.getValue(), pointZ.getValue()};
        clearWidgets();
        noteTitle = null; noteText = null; chatInput = null; pointName = pointX = pointY = pointZ = null; rename = null;
        if (app == null || booting() || shutdown >= 0) return;
        int x = wx() + 6, y = wy() + 16, w = ww() - 12;
        switch (app) {
            case "notes" -> {
                int listW = 92;
                noteTitle = addRenderableWidget(new EditBox(font, x + listW + 4, y, w - listW - 4, 14, Component.translatable("computer.ucdm.notes.title")));
                noteTitle.setMaxLength(ComputerBlockEntity.MAX_TITLE); noteTitle.setHint(Component.translatable("computer.ucdm.notes.title"));
                noteText = addRenderableWidget(new MultiLineEditBox(font, x + listW + 4, y + 18, w - listW - 4, wh() - 60, Component.translatable("computer.ucdm.notes.placeholder"), Component.empty()));
                noteText.setCharacterLimit(ComputerBlockEntity.MAX_TEXT);
                ListTag notes = data.getList("Notes", Tag.TAG_COMPOUND);
                if (typedTitle != null) { noteTitle.setValue(typedTitle); noteText.setValue(typedText); }
                else if (noteIndex >= 0 && noteIndex < notes.size()) { noteTitle.setValue(notes.getCompound(noteIndex).getString("Title")); noteText.setValue(notes.getCompound(noteIndex).getString("Text")); }
            }
            case "messages" -> {
                if (!data.getBoolean("Router")) return;
                chatInput = addRenderableWidget(new EditBox(font, x, wy() + wh() - 20, w - 96, 14, Component.translatable("computer.ucdm.messages.input")));
                chatInput.setMaxLength(net.megonha.ucdm.tech.ComputerNetwork.MAX_MESSAGE); chatInput.setHint(Component.translatable("computer.ucdm.messages.input"));
                chatInput.setValue(typedChat);
            }
            case "gps" -> {
                if (!data.getBoolean("Tracker")) return;
                int fy = wy() + wh() - 38;
                pointName = addRenderableWidget(new EditBox(font, x, fy, 90, 14, Component.translatable("computer.ucdm.gps.name")));
                pointName.setMaxLength(ComputerBlockEntity.MAX_POINT_NAME); pointName.setHint(Component.translatable("computer.ucdm.gps.name"));
                pointX = coord(x + 94, fy, "X"); pointY = coord(x + 140, fy, "Y"); pointZ = coord(x + 186, fy, "Z");
                if (typedPoint != null) { pointName.setValue(typedPoint[0]); pointX.setValue(typedPoint[1]); pointY.setValue(typedPoint[2]); pointZ.setValue(typedPoint[3]); }
            }
            case "settings" -> {
                rename = addRenderableWidget(new EditBox(font, x + 60, y, 110, 14, Component.translatable("computer.ucdm.settings.name")));
                rename.setMaxLength(ComputerBlockEntity.MAX_NAME);
                rename.setValue(typedRename != null ? typedRename : data.getString("Name"));
            }
            default -> { }
        }
    }
    private EditBox coord(int x, int y, String hint) {
        EditBox box = addRenderableWidget(new EditBox(font, x, y, 42, 14, Component.literal(hint)));
        box.setMaxLength(8); box.setHint(Component.literal(hint)); box.setFilter(s -> s.isEmpty() || s.equals("-") || s.matches("-?\\d{1,8}"));
        return box;
    }

    // --- Apps and Nexus ---
    private boolean available(String id) {
        return switch (id) {
            case "messages", "gps", "map" -> tier != null && tier.network();
            default -> true;
        };
    }
    void open(String id) {
        if (!available(id)) { feedback("needs_network"); return; }
        if (id.equals("database")) {
            DatabaseScreen.openComputer(pos, this, tier != null && tier.assistant() && !data.getBoolean("Muted"));
            if (assistant()) say("open_database");
            return;
        }
        app = id; scroll = 0; noteIndex = -1; pointIndex = -1;
        noteTitle = null; noteText = null; pointName = null; rename = null; chatInput = null;
        if (id.equals("map") && data.getBoolean("Tracker") && map == null) requestMap(tracker().getX(), tracker().getZ(), mapScale);
        if (id.equals("messages") && !data.getBoolean("Router")) feedback("no_router");
        else if ((id.equals("gps") || id.equals("map")) && !data.getBoolean("Tracker")) feedback("no_tracker");
        else if (assistant()) say("open_" + id);
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4F));
        rebuild();
    }
    private BlockPos tracker() { return data.contains("TrackerPos") ? BlockPos.of(data.getLong("TrackerPos")) : pos; }
    private void requestMap(int x, int z, int scale) {
        CompoundTag args = new CompoundTag(); args.putInt("X", x); args.putInt("Z", z); args.putInt("Scale", scale);
        mapPending = true; ComputerClient.send(pos, "map", args);
    }
    void say(String id) { line = NexusAssistant.get(id); lineAge = 0; remarkIn = 900 + Minecraft.getInstance().level.random.nextInt(600); }
    private void choose(NexusAssistant.Option option) {
        if (option.next().startsWith("@")) { open(option.next().substring(1)); return; }
        if (option.id().equals("bye")) { say("bye"); return; }
        say(option.next());
    }
    private int typed() { return line == null ? 0 : Math.min(NexusAssistant.text(line.id()).getString().length(), lineAge * 2); }
    private boolean typing() { return line != null && typed() < NexusAssistant.text(line.id()).getString().length(); }

    @Override public void tick() {
        age++; lineAge++; toastAge++;
        if (shutdown >= 0 && ++shutdown > 24) { onClose(); return; }
        if (tier != null && age == tier.bootTicks) {   // boot done: Nexus greets, and the desktop appears
            rebuild();
            if (assistant()) {
                if (!data.getBoolean("Met")) { say("hello"); ComputerClient.send(pos, "meet"); }
                else say(tier == ProcessorTier.ELECTRONITE ? "hello_electronite" : "hello_again");
                greeted = true;
            }
        }
        if (++refresh >= 40 && !booting()) { refresh = 0; ComputerClient.send(pos, "refresh"); }
        if (assistant() && greeted && !typing() && --remarkIn <= 0 && line != null && line.options().isEmpty() && app == null)
            say("idle" + (1 + Minecraft.getInstance().level.random.nextInt(6)));
        if (assistant() && !warnedLow && data.getInt("Energy") < data.getInt("Upkeep") * 20 * 30) { warnedLow = true; say("low_energy"); }
    }

    // --- Drawing ---
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(graphics);
        // The monitor: a thick off-white bezel with the UCDM badge and a power light.
        graphics.fill(sx() - BEZEL, sy() - BEZEL, sx() + sw() + BEZEL, sy() + sh() + BEZEL + 6, 0xFFD9DEE3);
        graphics.fill(sx() - BEZEL + 2, sy() - BEZEL + 2, sx() + sw() + BEZEL - 2, sy() + sh() + BEZEL + 4, 0xFFC7CDD3);
        graphics.fill(sx() - 1, sy() - 1, sx() + sw() + 1, sy() + sh() + 1, 0xFF0A0C0F);
        graphics.drawString(font, "UCDM", sx() + sw() / 2 - font.width("UCDM") / 2, sy() + sh() + 3, 0xFF5B6B7A, false);
        graphics.fill(sx() + sw() - 4, sy() + sh() + 5, sx() + sw(), sy() + sh() + 7, data.getBoolean("Online") ? 0xFF3FE07A : 0xFF803030);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics, mouseX, mouseY, partial);
        hits.clear();
        graphics.enableScissor(sx(), sy(), sx() + sw(), sy() + sh());
        if (shutdown >= 0) drawShutdown(graphics);
        else if (booting()) drawBoot(graphics, partial);
        else {
            drawDesktop(graphics, mouseX, mouseY);
            // The shortcut icons are items, drawn well above the screen's depth (about z 150-250): the window, its
            // fields, Nexus and the notices go on layers above them, or the icons would show through the window.
            graphics.pose().pushPose(); graphics.pose().translate(0, 0, WINDOW_Z);
            if (app != null) drawWindow(graphics, mouseX, mouseY);
            graphics.pose().popPose();
            graphics.pose().pushPose(); graphics.pose().translate(0, 0, NEXUS_Z);
            if (assistant()) drawNexus(graphics, mouseX, mouseY, partial);
            drawTaskbar(graphics, mouseX, mouseY);
            if (toast != null && toastAge < 80) {
                int w = font.width(toast) + 10, x = sx() + sw() - w - 6, y = taskbarY() - 18;
                graphics.fill(x, y, x + w, y + 14, 0xE0101820); graphics.drawString(font, toast, x + 5, y + 3, INK, false);
            }
            graphics.pose().popPose();
        }
        graphics.disableScissor();
        if (app != null && !booting() && shutdown < 0) {
            graphics.pose().pushPose(); graphics.pose().translate(0, 0, WINDOW_Z + 20);
            for (var widget : renderables) widget.render(graphics, mouseX, mouseY, partial);
            graphics.pose().popPose();
        }
    }
    private void drawBoot(GuiGraphics graphics, float partial) {
        graphics.fill(sx(), sy(), sx() + sw(), sy() + sh(), 0xFF05070A);
        float progress = Mth.clamp((age + partial) / Math.max(1, tier.bootTicks), 0, 1);
        int x = sx() + 14, y = sy() + 14, green = 0xFF6BE38A;
        boolean nexus = tier.assistant();
        graphics.drawString(font, nexus ? "NEXUS//OS" : "UCDM-OS", x, y, nexus ? NEXUS : green, false);
        graphics.drawString(font, Component.translatable("computer.ucdm.boot.processor", Component.translatable("item.ucdm." + processorId())), x, y + 14, INK_DIM, false);
        graphics.drawString(font, Component.translatable("computer.ucdm.boot.memory", 64 << tier.level), x, y + 26, INK_DIM, false);
        if (progress > 0.4F) graphics.drawString(font, Component.translatable("computer.ucdm.boot.devices", yesNo("Router"), yesNo("Tracker")), x, y + 38, INK_DIM, false);
        if (progress > 0.7F) graphics.drawString(font, Component.translatable(nexus ? "computer.ucdm.boot.nexus" : "computer.ucdm.boot.starting"), x, y + 50, nexus ? NEXUS : INK_DIM, false);
        int bw = sw() - 28, by = sy() + sh() - 30;
        graphics.fill(x, by, x + bw, by + 6, 0xFF1B232C);
        graphics.fill(x, by, x + (int) (bw * progress), by + 6, nexus ? NEXUS : green);
        if (nexus && progress > 0.5F && (age / 2) % 3 != 0) NexusAssistant.Face.ROARING.draw(graphics, sx() + sw() - 84, sy() + 16, 64);   // he glitches in
    }
    private String processorId() {
        return switch (tier) { case BASIC -> "basic_processor"; case ADVANCED -> "advanced_processor"; case ELITE -> "elite_processor"; case NEXUS -> "nexus_processor"; case ELECTRONITE -> "electronite_cpu"; };
    }
    private Component yesNo(String key) { return Component.translatable(data.getBoolean(key) ? "computer.ucdm.yes" : "computer.ucdm.no"); }
    private void drawShutdown(GuiGraphics graphics) {
        graphics.fill(sx(), sy(), sx() + sw(), sy() + sh(), 0xFF000000);
        int h = (int) (sh() * Math.max(0, 1 - shutdown / 12F)) / 2;
        if (h > 0) graphics.fill(sx(), sy() + sh() / 2 - h, sx() + sw(), sy() + sh() / 2 + h, 0xFF202830);
        graphics.drawString(font, Component.translatable("computer.ucdm.shutting_down"), sx() + 10, sy() + 10, INK_DIM, false);
    }
    private void drawDesktop(GuiGraphics graphics, int mouseX, int mouseY) {
        int[] wall = WALLPAPERS[Mth.clamp(data.getInt("Wallpaper"), 0, 3)];
        graphics.fillGradient(sx(), sy(), sx() + sw(), taskbarY(), wall[0], wall[1]);
        String brand = data.getInt("Wallpaper") == 1 ? "VORTEX" : "UCDM";
        graphics.pose().pushPose(); graphics.pose().translate(sx() + sw() / 2F, sy() + sh() / 2F - 12, 0); graphics.pose().scale(3, 3, 1);
        graphics.drawString(font, brand, -font.width(brand) / 2, -4, 0x30FFFFFF, false);
        graphics.pose().popPose();
        if (data.getInt("Wallpaper") == 3) for (int i = 0; i < 40; i++) graphics.fill(sx() + (i * 97) % sw(), sy() + (i * 53) % (sh() - TASKBAR), sx() + (i * 97) % sw() + 1, sy() + (i * 53) % (sh() - TASKBAR) + 1, 0x90FFFFFF);
        // The shortcuts: two columns down the left side.
        ListTag hidden = data.getList("Hidden", Tag.TAG_STRING);
        int i = 0;
        for (String id : ComputerBlockEntity.APPS) {
            if (hidden.contains(net.minecraft.nbt.StringTag.valueOf(id))) continue;
            int x = sx() + 6 + (i / 5) * 44, y = sy() + 6 + (i % 5) * 38;
            boolean over = mouseX >= x && mouseX < x + 40 && mouseY >= y && mouseY < y + 34 && app == null;
            if (over) graphics.fill(x, y, x + 40, y + 34, 0x40FFFFFF);
            graphics.renderItem(icon(id), x + 12, y + 2);
            if (!available(id)) graphics.fill(x + 12, y + 2, x + 28, y + 18, 0xA0000000);
            Component label = Component.translatable("computer.ucdm.app." + id);
            graphics.pose().pushPose(); graphics.pose().translate(x + 20, y + 21, 0); graphics.pose().scale(0.75F, 0.75F, 1);
            graphics.drawString(font, label, -font.width(label) / 2, 0, INK, true);
            graphics.pose().popPose();
            hits.add(new Hit(x, y, x + 40, y + 34, () -> open(id)));
            i++;
        }
    }
    static ItemStack icon(String app) {
        return switch (app) {
            case "database" -> new ItemStack(TechContent.TERMINAL.get()); case "notes" -> new ItemStack(Items.WRITABLE_BOOK); case "messages" -> new ItemStack(TechContent.WIFI_ROUTER_ITEM.get());
            case "gps" -> new ItemStack(Items.COMPASS); case "map" -> new ItemStack(Items.FILLED_MAP); case "calculator" -> new ItemStack(Items.COMPARATOR);
            default -> new ItemStack(Items.REDSTONE_TORCH);
        };
    }
    private void drawTaskbar(GuiGraphics graphics, int mouseX, int mouseY) {
        int y = taskbarY();
        graphics.fill(sx(), y, sx() + sw(), sy() + sh(), 0xF0101820);
        graphics.fill(sx(), y, sx() + sw(), y + 1, 0xFF2E3B48);
        String name = data.getString("DisplayName");
        int startW = font.width(name) + 22;
        graphics.fill(sx() + 2, y + 2, sx() + startW, y + TASKBAR - 2, tier != null && tier.assistant() ? 0xFF3A1F5C : 0xFF1F3A52);
        graphics.renderFakeItem(new ItemStack(TechContent.COMPUTER_ITEM.get()), sx() + 3, y, 0);
        graphics.drawString(font, name, sx() + 19, y + 4, INK, false);
        hits.add(new Hit(sx() + 2, y + 2, sx() + startW, y + TASKBAR - 2, () -> open("settings")));
        if (app != null) {
            Component title = Component.translatable("computer.ucdm.app." + app);
            graphics.fill(sx() + startW + 4, y + 2, sx() + startW + 10 + font.width(title), y + TASKBAR - 2, 0xFF2A3A4A);
            graphics.drawString(font, title, sx() + startW + 7, y + 4, INK, false);
        }
        // Right side: Nexus (mute toggle), devices, charge, clock and the power button.
        int x = sx() + sw() - 4;
        x -= 12; graphics.fill(x, y + 3, x + 10, y + TASKBAR - 3, 0xFFB03030); graphics.drawString(font, "⏻", x + 1, y + 4, INK, false);
        hits.add(new Hit(x, y + 2, x + 10, y + TASKBAR - 2, () -> { shutdown = 0; if (assistant()) say("shutdown"); }));
        String clock = clock(); x -= font.width(clock) + 6; graphics.drawString(font, clock, x, y + 4, INK, false);
        String charge = Math.round(100F * data.getInt("Energy") / Math.max(1, data.getInt("Capacity"))) + "%"; x -= font.width(charge) + 6;
        graphics.drawString(font, charge, x, y + 4, data.getInt("Energy") < data.getInt("Upkeep") * 600 ? 0xFFFF7060 : 0xFF7FE3A0, false);
        x -= 10; graphics.drawString(font, "≋", x, y + 4, data.getBoolean("Router") ? 0xFF7FE3FF : 0xFF505A64, false);
        x -= 10; graphics.drawString(font, "⌖", x, y + 4, data.getBoolean("Tracker") ? 0xFFFFD27F : 0xFF505A64, false);
        if (tier != null && tier.assistant()) {
            x -= 16; NexusAssistant.Face.NEUTRAL.draw(graphics, x, y + 1, 14);
            if (data.getBoolean("Muted")) graphics.fill(x, y + 1, x + 14, y + 15, 0xA0000000);
            hits.add(new Hit(x, y, x + 14, y + TASKBAR, () -> { CompoundTag args = new CompoundTag(); args.putBoolean("Muted", !data.getBoolean("Muted")); ComputerClient.send(pos, "mute", args); }));
        }
    }
    private static String clock() {
        long time = (Minecraft.getInstance().level.getDayTime() + 6000) % 24000;
        return String.format(Locale.ROOT, "%02d:%02d", time / 1000, time % 1000 * 60 / 1000);
    }

    private void drawWindow(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = wx(), y = wy(), w = ww(), h = wh();
        graphics.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x60000000);
        graphics.fill(x, y, x + w, y + h, WINDOW);
        graphics.fill(x, y, x + w, y + 12, TITLE);
        graphics.renderFakeItem(icon(app), x + 1, y - 2, 0);
        graphics.pose().pushPose(); graphics.pose().translate(0, 0, 200);
        graphics.drawString(font, Component.translatable("computer.ucdm.app." + app), x + 18, y + 2, INK, false);
        graphics.fill(x + w - 12, y + 1, x + w - 1, y + 11, 0xFFC0392B); graphics.drawString(font, "×", x + w - 9, y + 2, INK, false);
        graphics.pose().popPose();
        hits.add(new Hit(x + w - 12, y, x + w, y + 12, () -> { app = null; rebuild(); }));
        int cx = x + 6, cy = y + 16, cw = w - 12;
        switch (app) {
            case "notes" -> drawNotes(graphics, cx, cy, cw, mouseX, mouseY);
            case "messages" -> drawMessages(graphics, cx, cy, cw, mouseX, mouseY);
            case "gps" -> drawGps(graphics, cx, cy, cw, mouseX, mouseY);
            case "map" -> drawMap(graphics, cx, cy, cw, mouseX, mouseY);
            case "calculator" -> drawCalculator(graphics, cx, cy, cw, mouseX, mouseY);
            case "settings" -> drawSettings(graphics, cx, cy, cw, mouseX, mouseY);
            default -> { }
        }
    }
    private void button(GuiGraphics graphics, int x, int y, int w, Component label, int mouseX, int mouseY, Runnable action) {
        boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 13;
        graphics.fill(x, y, x + w, y + 13, over ? 0xFF1F8AD0 : ACCENT);
        graphics.drawString(font, label, x + w / 2 - font.width(label) / 2, y + 3, 0xFFFFFFFF, false);
        hits.add(new Hit(x, y, x + w, y + 13, action));
    }
    private void text(GuiGraphics graphics, Component text, int x, int y, int w, int color) {
        int line = 0;
        for (FormattedCharSequence row : font.split(text, w)) graphics.drawString(font, row, x, y + line++ * 10, color, false);
    }

    private void drawNotes(GuiGraphics graphics, int x, int y, int w, int mouseX, int mouseY) {
        ListTag notes = data.getList("Notes", Tag.TAG_COMPOUND);
        button(graphics, x, y, 88, Component.translatable("computer.ucdm.notes.new"), mouseX, mouseY, () -> { noteIndex = -1; noteTitle = null; rebuild(); noteTitle.setValue(""); noteText.setValue(""); });
        for (int i = 0; i < notes.size() && i < 12; i++) {
            int ry = y + 16 + i * 11, index = i;
            if (i == noteIndex) graphics.fill(x, ry - 1, x + 88, ry + 10, 0xFFD3E6F5);
            String title = notes.getCompound(i).getString("Title");
            graphics.drawString(font, font.plainSubstrByWidth(title.isBlank() ? Component.translatable("computer.ucdm.notes.untitled").getString() : title, 86), x + 2, ry, WINDOW_TEXT, false);
            hits.add(new Hit(x, ry - 1, x + 88, ry + 10, () -> { noteIndex = index; noteTitle = null; rebuild(); }));
        }
        if (notes.isEmpty()) text(graphics, Component.translatable("computer.ucdm.notes.empty"), x, y + 18, 86, 0xFF8090A0);
        graphics.drawString(font, Component.translatable("computer.ucdm.notes.count", notes.size(), tier.maxNotes), x, wy() + wh() - 14, 0xFF8090A0, false);
        int bx = x + 96, by = wy() + wh() - 18;
        button(graphics, bx, by, 60, Component.translatable("computer.ucdm.notes.save"), mouseX, mouseY, this::saveNote);
        if (noteIndex >= 0) button(graphics, bx + 64, by, 60, Component.translatable("computer.ucdm.notes.delete"), mouseX, mouseY, () -> {
            CompoundTag args = new CompoundTag(); args.putInt("Index", noteIndex); ComputerClient.send(pos, "note_delete", args); noteIndex = -1; noteTitle = null;
        });
    }
    private void saveNote() {
        if (noteTitle == null) return;
        CompoundTag args = new CompoundTag(); args.putInt("Index", noteIndex); args.putString("Title", noteTitle.getValue()); args.putString("Text", noteText.getValue());
        ComputerClient.send(pos, "note_save", args);
        if (noteIndex < 0) noteIndex = data.getList("Notes", Tag.TAG_COMPOUND).size();
    }

    private void drawMessages(GuiGraphics graphics, int x, int y, int w, int mouseX, int mouseY) {
        if (!data.getBoolean("Router")) { text(graphics, Component.translatable("computer.ucdm.messages.no_router"), x, y, w, WINDOW_TEXT); return; }
        ListTag messages = data.getList("Messages", Tag.TAG_COMPOUND);
        int bottom = wy() + wh() - 24, rowY = bottom;
        if (messages.isEmpty()) text(graphics, Component.translatable("computer.ucdm.messages.empty"), x, y, w, 0xFF8090A0);
        for (int i = messages.size() - 1 - scroll; i >= 0 && rowY > y + 10; i--) {
            CompoundTag message = messages.getCompound(i);
            int[] coords = message.getIntArray("Coords");
            Component body = Component.literal(message.getString("Computer") + " · " + message.getString("Player") + ": ").withStyle(s -> s.withColor(0xFF1479B8))
                    .append(Component.literal(message.getString("Text")).withStyle(s -> s.withColor(WINDOW_TEXT)));
            if (coords.length == 3) body = body.copy().append(Component.literal(" (" + coords[0] + ", " + coords[1] + ", " + coords[2] + ")").withStyle(s -> s.withColor(0xFF2E7D32)));
            List<FormattedCharSequence> lines = font.split(body, w - (coords.length == 3 ? 46 : 0));
            rowY -= lines.size() * 10 + 2;
            if (rowY < y) break;
            for (int l = 0; l < lines.size(); l++) graphics.drawString(font, lines.get(l), x, rowY + l * 10, WINDOW_TEXT, false);
            if (coords.length == 3) {
                int[] c = coords; String who = message.getString("Player");
                button(graphics, x + w - 44, rowY, 44, Component.translatable("computer.ucdm.messages.save"), mouseX, mouseY, () -> {
                    open("gps"); if (pointName != null) { pointName.setValue(who); pointX.setValue("" + c[0]); pointY.setValue("" + c[1]); pointZ.setValue("" + c[2]); }
                });
            }
        }
        button(graphics, x + w - 92, bottom + 4, 44, Component.translatable("computer.ucdm.messages.send"), mouseX, mouseY, () -> sendMessage(false));
        button(graphics, x + w - 44, bottom + 4, 44, Component.translatable("computer.ucdm.messages.coords"), mouseX, mouseY, () -> sendMessage(true));
    }
    private void sendMessage(boolean coords) {
        if (chatInput == null) return;
        CompoundTag args = new CompoundTag(); args.putString("Text", chatInput.getValue()); args.putBoolean("Coords", coords);
        ComputerClient.send(pos, "message", args);
        chatInput.setValue("");
    }

    private void drawGps(GuiGraphics graphics, int x, int y, int w, int mouseX, int mouseY) {
        if (!data.getBoolean("Tracker")) { text(graphics, Component.translatable("computer.ucdm.gps.no_tracker"), x, y, w, WINDOW_TEXT); return; }
        BlockPos anchor = tracker();
        graphics.drawString(font, Component.translatable("computer.ucdm.gps.range", data.getInt("Range"), anchor.getX(), anchor.getZ()), x, y, 0xFF5B6B7A, false);
        ListTag points = data.getList("Points", Tag.TAG_COMPOUND);
        var player = Minecraft.getInstance().player;
        for (int i = 0; i < points.size() && i < 9; i++) {
            CompoundTag point = points.getCompound(i);
            int ry = y + 13 + i * 11, index = i;
            if (i == pointIndex) graphics.fill(x, ry - 1, x + w, ry + 10, 0xFFD3E6F5);
            int dist = (int) Math.sqrt(Math.pow(point.getInt("X") - player.getX(), 2) + Math.pow(point.getInt("Z") - player.getZ(), 2));
            graphics.drawString(font, font.plainSubstrByWidth(point.getString("Name"), 110), x + 2, ry, WINDOW_TEXT, false);
            graphics.drawString(font, point.getInt("X") + ", " + point.getInt("Y") + ", " + point.getInt("Z") + "   " + dist + " m", x + 116, ry, 0xFF5B6B7A, false);
            hits.add(new Hit(x, ry - 1, x + w, ry + 10, () -> pointIndex = index));
        }
        if (points.isEmpty()) text(graphics, Component.translatable("computer.ucdm.gps.empty"), x, y + 14, w, 0xFF8090A0);
        CompoundTag target = GpsHud.target();
        if (target != null) graphics.drawString(font, Component.translatable("computer.ucdm.gps.following", target.getString("Name")), x, wy() + wh() - 52, 0xFF6B2FB3, false);
        int fy = wy() + wh() - 38, by = wy() + wh() - 18;
        button(graphics, x + 232, fy, 34, Component.translatable("computer.ucdm.gps.here"), mouseX, mouseY, () -> {
            pointX.setValue("" + player.getBlockX()); pointY.setValue("" + player.getBlockY()); pointZ.setValue("" + player.getBlockZ());
        });
        button(graphics, x + 270, fy, Math.max(40, w - 270), Component.translatable("computer.ucdm.gps.add"), mouseX, mouseY, this::addPoint);
        button(graphics, x, by, 64, Component.translatable("computer.ucdm.gps.follow"), mouseX, mouseY, () -> pointAction("follow"));
        button(graphics, x + 68, by, 64, Component.translatable("computer.ucdm.gps.stop"), mouseX, mouseY, () -> ComputerClient.send(pos, "stop"));
        button(graphics, x + 136, by, 64, Component.translatable("computer.ucdm.gps.delete"), mouseX, mouseY, () -> { pointAction("point_delete"); pointIndex = -1; });
        graphics.drawString(font, Component.translatable("computer.ucdm.gps.count", points.size(), tier.maxPoints), x + 206, by + 3, 0xFF8090A0, false);
    }
    private void pointAction(String kind) {
        if (pointIndex < 0) return;
        CompoundTag args = new CompoundTag(); args.putInt("Index", pointIndex); ComputerClient.send(pos, kind, args);
    }
    private void addPoint() {
        if (pointX == null) return;
        try {
            CompoundTag args = new CompoundTag(); args.putString("Name", pointName.getValue());
            args.putInt("X", Integer.parseInt(pointX.getValue())); args.putInt("Y", pointY.getValue().isEmpty() ? 64 : Integer.parseInt(pointY.getValue()));
            args.putInt("Z", Integer.parseInt(pointZ.getValue()));
            ComputerClient.send(pos, "point_add", args);
        } catch (NumberFormatException ignored) { feedback("bad_coords"); }
    }

    private void drawMap(GuiGraphics graphics, int x, int y, int w, int mouseX, int mouseY) {
        if (!data.getBoolean("Tracker")) { text(graphics, Component.translatable("computer.ucdm.gps.no_tracker"), x, y, w, WINDOW_TEXT); return; }
        int size = Math.min(wh() - 22, w - 70), mx = x, my = y;
        graphics.fill(mx - 1, my - 1, mx + size + 1, my + size + 1, 0xFF1F2933);
        if (map != null) graphics.blit(MAP_ID, mx, my, size, size, 0, 0, ComputerMap.SIZE, ComputerMap.SIZE, ComputerMap.SIZE, ComputerMap.SIZE);
        else graphics.drawString(font, Component.translatable("computer.ucdm.map.loading"), mx + 4, my + 4, INK, false);
        float px = size / (float) (ComputerMap.SIZE * mapScale);
        // Markers: the saved points (gold), the tracker (red) and the player (white).
        ListTag points = data.getList("Points", Tag.TAG_COMPOUND);
        for (int i = 0; i < points.size(); i++) marker(graphics, mx, my, size, points.getCompound(i).getInt("X"), points.getCompound(i).getInt("Z"), px, 0xFFFFD24A);
        marker(graphics, mx, my, size, tracker().getX(), tracker().getZ(), px, 0xFFE53935);
        var player = Minecraft.getInstance().player;
        marker(graphics, mx, my, size, player.getBlockX(), player.getBlockZ(), px, 0xFFFFFFFF);
        hits.add(new Hit(mx, my, mx + size, my + size, () -> {   // a click copies that spot into the GPS form
            int bx = mapX + (int) ((clickX - mx - size / 2.0) / px), bz = mapZ + (int) ((clickY - my - size / 2.0) / px);
            open("gps"); if (pointX != null) { pointX.setValue("" + bx); pointY.setValue("64"); pointZ.setValue("" + bz); }
            if (assistant()) say("map_clicked");
        }));
        int bx = mx + size + 6, bw = w - size - 6, step = ComputerMap.SIZE / 2 * mapScale;
        graphics.drawString(font, Component.translatable("computer.ucdm.map.scale", mapScale), bx, my, WINDOW_TEXT, false);
        graphics.drawString(font, mapX + ", " + mapZ, bx, my + 10, 0xFF5B6B7A, false);
        button(graphics, bx, my + 24, bw / 2 - 1, Component.literal("+"), mouseX, mouseY, () -> requestMap(mapX, mapZ, Math.max(1, mapScale / 2)));
        button(graphics, bx + bw / 2 + 1, my + 24, bw / 2 - 1, Component.literal("−"), mouseX, mouseY, () -> requestMap(mapX, mapZ, Math.min(ComputerMap.MAX_SCALE, mapScale * 2)));
        button(graphics, bx + bw / 3, my + 42, bw / 3, Component.literal("↑"), mouseX, mouseY, () -> pan(0, -step));
        button(graphics, bx, my + 57, bw / 3, Component.literal("←"), mouseX, mouseY, () -> pan(-step, 0));
        button(graphics, bx + 2 * bw / 3, my + 57, bw / 3, Component.literal("→"), mouseX, mouseY, () -> pan(step, 0));
        button(graphics, bx + bw / 3, my + 72, bw / 3, Component.literal("↓"), mouseX, mouseY, () -> pan(0, step));
        button(graphics, bx, my + 92, bw, Component.translatable("computer.ucdm.map.center"), mouseX, mouseY, () -> requestMap(tracker().getX(), tracker().getZ(), mapScale));
        button(graphics, bx, my + 107, bw, Component.translatable("computer.ucdm.map.me"), mouseX, mouseY, () -> requestMap(player.getBlockX(), player.getBlockZ(), mapScale));
        text(graphics, Component.translatable(mapPending ? "computer.ucdm.map.loading" : "computer.ucdm.map.hint"), bx, my + 126, bw, 0xFF8090A0);
    }
    private void pan(int dx, int dz) {
        int range = data.getInt("Range"); BlockPos anchor = tracker();
        requestMap(Mth.clamp(mapX + dx, anchor.getX() - range, anchor.getX() + range), Mth.clamp(mapZ + dz, anchor.getZ() - range, anchor.getZ() + range), mapScale);
    }
    private void marker(GuiGraphics graphics, int mx, int my, int size, int bx, int bz, float px, int color) {
        int x = mx + size / 2 + Math.round((bx - mapX) * px), y = my + size / 2 + Math.round((bz - mapZ) * px);
        if (x < mx + 1 || y < my + 1 || x > mx + size - 2 || y > my + size - 2) return;
        graphics.fill(x - 2, y - 2, x + 2, y + 2, 0xFF000000); graphics.fill(x - 1, y - 1, x + 1, y + 1, color);
    }

    private void drawCalculator(GuiGraphics graphics, int x, int y, int w, int mouseX, int mouseY) {
        int cw = Math.min(w, 140);
        graphics.fill(x, y, x + cw, y + 18, 0xFF1F2933);
        String shown = calcStored != null ? calcStored + " " + calcOp + " " + calc : calc;
        graphics.drawString(font, font.plainSubstrByWidth(shown, cw - 6), x + cw - 3 - Math.min(cw - 6, font.width(shown)), y + 5, 0xFF7FE3A0, false);
        String[] keys = {"7", "8", "9", "÷", "4", "5", "6", "×", "1", "2", "3", "−", "0", ".", "=", "+", "C", "←"};
        int bw = (cw - 6) / 4;
        for (int i = 0; i < keys.length; i++) {
            String key = keys[i];
            button(graphics, x + (i % 4) * (bw + 2), y + 22 + (i / 4) * 15, bw, Component.literal(key), mouseX, mouseY, () -> press(key));
        }
    }
    private void press(String key) {
        switch (key) {
            case "C" -> { calc = "0"; calcStored = null; }
            case "←" -> calc = calc.length() <= 1 ? "0" : calc.substring(0, calc.length() - 1);
            case "+", "−", "×", "÷" -> { if (calcStored != null) equals(); calcStored = calc; calcOp = key.charAt(0); calc = "0"; }
            case "=" -> { equals(); if (assistant() && Minecraft.getInstance().level.random.nextInt(3) == 0) say("calc_used"); }
            case "." -> { if (!calc.contains(".")) calc += "."; }
            default -> calc = calc.equals("0") ? key : calc.length() < 16 ? calc + key : calc;
        }
    }
    private void equals() {
        if (calcStored == null) return;
        double a = Double.parseDouble(calcStored), b = Double.parseDouble(calc);
        double result = switch (calcOp) { case '+' -> a + b; case '−' -> a - b; case '×' -> a * b; default -> b == 0 ? Double.NaN : a / b; };
        calc = Double.isNaN(result) ? "Erro" : result == Math.rint(result) && Math.abs(result) < 1e15 ? String.valueOf((long) result) : String.format(Locale.ROOT, "%.6g", result);
        if (calc.equals("Erro")) calc = "0";
        calcStored = null;
    }

    private void drawSettings(GuiGraphics graphics, int x, int y, int w, int mouseX, int mouseY) {
        graphics.drawString(font, Component.translatable("computer.ucdm.settings.name"), x, y + 3, WINDOW_TEXT, false);
        button(graphics, x + 174, y, 60, Component.translatable("computer.ucdm.settings.rename"), mouseX, mouseY, () -> {
            if (rename == null) return; CompoundTag args = new CompoundTag(); args.putString("Name", rename.getValue()); ComputerClient.send(pos, "rename", args);
        });
        graphics.drawString(font, Component.translatable("computer.ucdm.settings.wallpaper"), x, y + 22, WINDOW_TEXT, false);
        for (int i = 0; i < WALLPAPERS.length; i++) {
            int bx = x + 70 + i * 26, index = i;
            graphics.fillGradient(bx, y + 18, bx + 22, y + 32, WALLPAPERS[i][0], WALLPAPERS[i][1]);
            if (data.getInt("Wallpaper") == i) graphics.renderOutline(bx - 1, y + 17, 24, 16, 0xFFFFD24A);
            hits.add(new Hit(bx, y + 18, bx + 22, y + 32, () -> { CompoundTag args = new CompoundTag(); args.putInt("Index", index); ComputerClient.send(pos, "wallpaper", args); }));
        }
        graphics.drawString(font, Component.translatable("computer.ucdm.settings.shortcuts"), x, y + 40, WINDOW_TEXT, false);
        ListTag hidden = data.getList("Hidden", Tag.TAG_STRING);
        int i = 0;
        for (String id : ComputerBlockEntity.APPS) {
            if (id.equals("settings")) continue;
            boolean shown = !hidden.contains(net.minecraft.nbt.StringTag.valueOf(id));
            int bx = x + (i % 3) * 92, by = y + 52 + (i / 3) * 12;
            graphics.fill(bx, by, bx + 8, by + 8, 0xFF5B6B7A); if (shown) graphics.fill(bx + 2, by + 2, bx + 6, by + 6, ACCENT);
            graphics.drawString(font, Component.translatable("computer.ucdm.app." + id), bx + 11, by, WINDOW_TEXT, false);
            hits.add(new Hit(bx, by - 1, bx + 90, by + 10, () -> { CompoundTag args = new CompoundTag(); args.putString("App", id); ComputerClient.send(pos, "toggle_app", args); }));
            i++;
        }
        int iy = y + 82;
        graphics.drawString(font, Component.translatable("computer.ucdm.settings.system", Component.translatable("item.ucdm." + processorId()), tier.level), x, iy, WINDOW_TEXT, false);
        graphics.drawString(font, Component.translatable("computer.ucdm.settings.energy", data.getInt("Energy"), data.getInt("Capacity"), data.getInt("Upkeep")), x, iy + 11, WINDOW_TEXT, false);
        graphics.drawString(font, Component.translatable("computer.ucdm.settings.devices", yesNo("Router"), yesNo("Tracker")), x, iy + 22, WINDOW_TEXT, false);
        graphics.drawString(font, Component.translatable("computer.ucdm.settings.files", data.getList("Notes", Tag.TAG_COMPOUND).size(), tier.maxNotes,
                data.getList("Points", Tag.TAG_COMPOUND).size(), tier.maxPoints, data.getInt("Species")), x, iy + 33, WINDOW_TEXT, false);
        if (tier.assistant()) {
            boolean muted = data.getBoolean("Muted");
            button(graphics, x, iy + 48, 130, Component.translatable(muted ? "computer.ucdm.settings.unmute" : "computer.ucdm.settings.mute"), mouseX, mouseY, () -> {
                CompoundTag args = new CompoundTag(); args.putBoolean("Muted", !muted); ComputerClient.send(pos, "mute", args);
            });
        }
        text(graphics, Component.translatable("computer.ucdm.settings.keys"), x, iy + 66, w, 0xFF8090A0);
    }

    /** Nexus in the bottom-right corner: his face, and a speech bubble with what he says and the answers on offer. */
    private void drawNexus(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        NexusAssistant.Face face = line == null ? NexusAssistant.Face.NEUTRAL : line.face();
        int size = 72, fx = sx() + sw() - size - 4, fy = taskbarY() - size - 2 + (int) (Mth.sin((age + partial) * 0.08F) * 1.5F);
        if (typing() && (age / 3) % 2 == 0) fy -= 1;   // he talks
        face.draw(graphics, fx, fy, size);
        hits.add(new Hit(fx, fy, fx + size, fy + size, this::poke));
        if (line == null) return;
        int bw = Math.min(170, sw() - size - 24), bx = fx - bw - 4;
        String said = NexusAssistant.text(line.id()).getString();
        List<FormattedCharSequence> rows = font.split(Component.literal(said.substring(0, typed())), bw - 8);
        List<FormattedCharSequence> full = font.split(Component.literal(said), bw - 8);
        List<NexusAssistant.Option> options = typing() ? List.of() : line.options();
        int bh = full.size() * 9 + 8 + options.size() * 11;
        int by = taskbarY() - bh - 6;
        graphics.pose().pushPose(); graphics.pose().translate(0, 0, 300);
        graphics.fill(bx, by, bx + bw, by + bh, 0xF0160B24);
        graphics.renderOutline(bx, by, bw, bh, NEXUS);
        graphics.fill(bx + bw, by + bh - 12, bx + bw + 4, by + bh - 8, NEXUS);
        for (int i = 0; i < rows.size(); i++) graphics.drawString(font, rows.get(i), bx + 4, by + 4 + i * 9, INK, false);
        int oy = by + 6 + full.size() * 9;
        for (NexusAssistant.Option option : options) {
            boolean over = mouseX >= bx + 2 && mouseX < bx + bw - 2 && mouseY >= oy && mouseY < oy + 10;
            graphics.drawString(font, Component.literal("› ").append(NexusAssistant.option(option.id())), bx + 6, oy + 1, over ? 0xFFFFD24A : 0xFFD8C2FF, false);
            hits.add(new Hit(bx + 2, oy, bx + bw - 2, oy + 10, () -> choose(option)));
            oy += 11;
        }
        if (options.isEmpty() && !typing()) hits.add(new Hit(bx, by, bx + bw, by + bh, () -> say("menu")));
        graphics.pose().popPose();
    }
    private void poke() {
        if (typing()) { lineAge = 999; return; }   // a click finishes what he is saying
        pokes++;
        say(pokes % 5 == 0 ? "menu" : "poke" + (1 + (pokes - 1) % 4));
    }

    // --- Input ---
    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (booting() || shutdown >= 0) return true;
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        clickX = mouseX; clickY = mouseY;
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).over(mouseX, mouseY)) { hits.get(i).action().run(); return true; }
        return false;
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        if ("messages".equals(app)) { scroll = Mth.clamp(scroll + (dy > 0 ? 1 : -1), 0, Math.max(0, data.getList("Messages", Tag.TAG_COMPOUND).size() - 1)); return true; }
        return super.mouseScrolled(mouseX, mouseY, dx, dy);
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (app != null) { app = null; rebuild(); return true; }
            onClose(); return true;
        }
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        if (ctrl && !booting()) {
            String shortcut = switch (key) {
                case GLFW.GLFW_KEY_B -> "database"; case GLFW.GLFW_KEY_N -> "notes"; case GLFW.GLFW_KEY_M -> "messages"; case GLFW.GLFW_KEY_G -> "gps";
                case GLFW.GLFW_KEY_L -> "map"; case GLFW.GLFW_KEY_K -> "calculator"; case GLFW.GLFW_KEY_O -> "settings"; default -> null;
            };
            if (shortcut != null) { open(shortcut); return true; }
            if (key == GLFW.GLFW_KEY_S && "notes".equals(app)) { saveNote(); return true; }
        }
        if (key == GLFW.GLFW_KEY_F1 && assistant()) { say("help"); return true; }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && chatInput != null && chatInput.isFocused()) { sendMessage(false); return true; }
        if ("calculator".equals(app) && getFocused() == null) {
            if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9 && (modifiers & GLFW.GLFW_MOD_SHIFT) == 0) { press(String.valueOf((char) ('0' + key - GLFW.GLFW_KEY_0))); return true; }
            if (key == GLFW.GLFW_KEY_BACKSPACE) { press("←"); return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { press("="); return true; }
        }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() {
        if (map != null) { Minecraft.getInstance().getTextureManager().release(MAP_ID); map = null; }
        super.removed();
    }
}
