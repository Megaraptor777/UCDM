package net.megonha.ucdm.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.megonha.ucdm.tech.ComputerBlockEntity;
import net.megonha.ucdm.tech.EnergyBuffer;
import net.megonha.ucdm.tech.Specimens;
import net.megonha.ucdm.tech.Specimens.Specimen;
import net.megonha.ucdm.tech.TerminalItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * The UCDM Foundation database, drawn as a web browser. On the computer it is the full browser: tabs (Ctrl+T, Ctrl+W,
 * the "+" and "×" buttons), back/forward/reload/home, an address bar that takes a page address or a search, a sidebar
 * with every specimen and pages full of links between related monsters (Ctrl+click or middle click opens a link in
 * a new tab). On the terminal it is the compact version: one tab and no sidebar. Pages only open for the species the
 * computer (or terminal) has analysed; the rest show as locked records. Without energy it shows the "no power" page.
 */
public class DatabaseScreen extends Screen {
    /** Where the browser gets its data from: the computer's block entity or the terminal in the player's hand. */
    interface Source { List<String> analysed(); boolean online(); int energy(); int capacity(); Component device(); boolean exists(); }

    static final String HOME = "home", SEARCH = "search:";
    private static final int CHROME = 0xFF1E2126, TAB_BAR = 0xFF15171B, TAB = 0xFF2A2E35, TAB_ACTIVE = 0xFF353A42, FIELD = 0xFF1B1E23,
            PAGE = 0xFFF3F5F7, CARD = 0xFFFFFFFF, CARD_EDGE = 0xFFD5DBE1, TEXT = 0xFF1F2933, MUTED = 0xFF66788A, ACCENT = 0xFF1479B8,
            LINK = 0xFF0B66C3, BRAND = 0xFF0E2A3B, CHIP = 0xFFE3EEF6;

    private static final int MAX_TABS = 6;
    private final boolean compact;
    private final Source source;
    private final List<Tab> tabs = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private int active, contentHeight, sidebarHeight;
    private double sidebarScroll;
    private EditBox address;
    private ItemStack hoveredItem = ItemStack.EMPTY;
    /** Opened from the computer's desktop: closing goes back to it. With the Nexus Processor or better, Nexus comments on every page. */
    private Screen parent;
    private boolean assistant, nexusHidden;
    private String nexusPage;
    private int nexusAge;

    /** One tab: its history of addresses and how far down the page it is scrolled. */
    private static final class Tab {
        final List<String> history = new ArrayList<>(List.of(HOME));
        int index;
        double scroll;
        String page() { return history.get(index); }
        void go(String page) {
            if (page.equals(page())) { scroll = 0; return; }
            while (history.size() > index + 1) history.remove(history.size() - 1);
            history.add(page); index++; scroll = 0;
        }
    }
    /** A clickable area drawn this frame: a link to a page, or a browser button. */
    private record Hit(int x0, int y0, int x1, int y1, String page, Runnable action) {
        boolean over(double x, double y) { return x >= x0 && x < x1 && y >= y0 && y < y1; }
    }

    DatabaseScreen(boolean compact, Source source) {
        super(Component.translatable(compact ? "database.ucdm.terminal_title" : "database.ucdm.title"));
        this.compact = compact;
        this.source = source;
        tabs.add(new Tab());
    }

    public static void openComputer(BlockPos pos) { openComputer(pos, null, false); }
    public static void openComputer(BlockPos pos, Screen parent, boolean assistant) {
        DatabaseScreen screen = new DatabaseScreen(false, new Source() {
            ComputerBlockEntity computer() { var level = Minecraft.getInstance().level; return level != null && level.getBlockEntity(pos) instanceof ComputerBlockEntity c ? c : null; }
            @Override public List<String> analysed() { var c = computer(); return c == null ? List.of() : c.database(); }
            @Override public boolean online() { var c = computer(); return c != null && c.online(); }
            @Override public int energy() { var c = computer(); return c == null ? 0 : c.energy().getEnergyStored(); }
            @Override public int capacity() { return ComputerBlockEntity.CAPACITY; }
            @Override public Component device() { return Component.translatable("block.ucdm.ucdm_computer"); }
            @Override public boolean exists() { return computer() != null; }
        });
        screen.parent = parent; screen.assistant = assistant;
        Minecraft.getInstance().setScreen(screen);
    }
    public Screen parent() { return parent; }
    @Override public void onClose() { if (parent != null) Minecraft.getInstance().setScreen(parent); else super.onClose(); }
    @Override public void tick() { super.tick(); nexusAge++; }
    /** Nexus in the corner of the browser, with his remark on the page that is open (typed out as he says it). */
    private void nexus(GuiGraphics g, int mouseX, int mouseY) {
        String page = tab().page();
        String key = page.equals(HOME) ? "home" : page.startsWith(SEARCH) ? "search" : source.analysed().contains(page) ? page : Specimens.byId(page).isPresent() ? "locked" : "home";
        if (!key.equals(nexusPage)) { nexusPage = key; nexusAge = 0; nexusHidden = false; }
        int size = 56, fx = winX() + winW() - size - 4, fy = winY() + winH() - size - 4;
        g.pose().pushPose(); g.pose().translate(0, 0, 400);
        net.megonha.ucdm.client.computer.NexusAssistant.databaseFace(key).draw(g, fx, fy, size);
        hits.add(new Hit(fx, fy, fx + size, fy + size, null, () -> nexusHidden = !nexusHidden));
        if (!nexusHidden) {
            String said = net.megonha.ucdm.client.computer.NexusAssistant.databaseLine(key).getString();
            int bw = 150, bx = fx - bw - 4;
            var rows = font.split(Component.literal(said.substring(0, Math.min(said.length(), nexusAge * 2))), bw - 8);
            int bh = font.split(Component.literal(said), bw - 8).size() * 9 + 8, by = fy + size - bh;
            g.fill(bx, by, bx + bw, by + bh, 0xF0160B24);
            g.renderOutline(bx, by, bw, bh, 0xFFB27CFF);
            for (int i = 0; i < rows.size(); i++) g.drawString(font, rows.get(i), bx + 4, by + 4 + i * 9, 0xFFE6EDF3, false);
        }
        g.pose().popPose();
    }
    public static void openTerminal(InteractionHand hand) {
        Minecraft.getInstance().setScreen(new DatabaseScreen(true, new Source() {
            ItemStack stack() { var player = Minecraft.getInstance().player; return player == null ? ItemStack.EMPTY : player.getItemInHand(hand); }
            @Override public List<String> analysed() { return TerminalItem.analysed(stack()); }
            @Override public boolean online() { return TerminalItem.energy(stack()) > 0; }
            @Override public int energy() { return TerminalItem.energy(stack()); }
            @Override public int capacity() { return TerminalItem.CAPACITY; }
            @Override public Component device() { return Component.translatable("item.ucdm.ucdm_terminal"); }
            @Override public boolean exists() { return stack().getItem() instanceof TerminalItem; }
        }));
    }

    // --- shared wording, also used by the HUD ---
    static Component classification(Specimen specimen) {
        return switch (specimen.kind()) {
            case CREATURE -> Component.translatable("database.ucdm.kind.creature").append(" · ").append(Component.translatable("field_guide.ucdm.disposition." + specimen.family()));
            case BOSS -> Component.translatable("database.ucdm.kind.boss").append(" · ").append(Component.translatable("database.ucdm.family." + specimen.family()));
            case MINION -> Component.translatable("database.ucdm.kind.minion").append(" · ").append(Component.translatable("database.ucdm.family." + specimen.family()));
        };
    }
    static String number(double value) {
        return value == Math.floor(value) ? EnergyBuffer.format((int) value) : String.format(Locale.ROOT, "%.2f", value);
    }
    static int threatColor(int level) {
        int[] colors = {0xFF4CAF50, 0xFF7CB342, 0xFFC0CA33, 0xFFFDD835, 0xFFFFB300, 0xFFFB8C00, 0xFFF4511E, 0xFFE53935, 0xFFC62828, 0xFF8E24AA};
        return colors[Mth.clamp(level, 0, 9)];
    }
    private static String shortName(Specimen specimen) {
        String full = specimen.entityType().getDescription().getString();
        int comma = full.indexOf(", ");
        return comma > 0 ? full.substring(0, comma) : full;
    }
    private static String epithet(Specimen specimen) {
        String full = specimen.entityType().getDescription().getString();
        int comma = full.indexOf(", ");
        return comma > 0 ? full.substring(comma + 2) : "";
    }

    // --- layout ---
    private int winW() { return compact ? Math.min(width - 16, 300) : Math.min(width - 16, 470); }
    private int winH() { return compact ? Math.min(height - 16, 210) : Math.min(height - 16, 300); }
    private int winX() { return (width - winW()) / 2; }
    private int winY() { return (height - winH()) / 2; }
    private int tabBarH() { return compact ? 12 : 16; }
    private int navY() { return winY() + tabBarH(); }
    private int bodyY() { return navY() + 20; }
    private int sidebarW() { return compact ? 0 : 108; }
    private int contentX() { return winX() + sidebarW(); }
    private int contentW() { return winW() - sidebarW(); }
    private int contentH() { return winY() + winH() - bodyY(); }
    private Tab tab() { return tabs.get(active); }
    private List<String> analysed() { return source.analysed(); }
    private boolean has(Specimen specimen) { return analysed().contains(specimen.id()); }

    @Override protected void init() {
        int left = winX() + 64;
        address = new EditBox(font, left + 4, navY() + 6, winW() - 64 - 62, 10, Component.translatable("database.ucdm.address"));
        address.setBordered(false);
        address.setMaxLength(96);
        address.setTextColor(0xFFE6EDF3);
        addRenderableWidget(address);
        syncAddress();
    }
    @Override public boolean isPauseScreen() { return false; }

    private void syncAddress() { if (address != null && !address.isFocused()) address.setValue(addressOf(tab().page())); }
    private static String addressOf(String page) {
        String prefix = Component.translatable("database.ucdm.address_prefix").getString();
        return page.equals(HOME) ? prefix : page.startsWith(SEARCH) ? prefix + "?" + page.substring(SEARCH.length()) : prefix + "/" + page;
    }
    /** What the address bar was given: a page address, an id or a name, or anything else as a search. */
    private String parse(String typed) {
        String text = typed.trim();
        String prefix = Component.translatable("database.ucdm.address_prefix").getString();
        for (String p : new String[]{prefix, "ucdm://database", "ucdm://banco-de-dados"}) if (text.toLowerCase(Locale.ROOT).startsWith(p)) { text = text.substring(p.length()); break; }
        if (text.startsWith("/")) text = text.substring(1);
        if (text.startsWith("?")) text = text.substring(1);
        if (text.isEmpty() || text.equalsIgnoreCase("home") || text.equalsIgnoreCase("inicio") || text.equalsIgnoreCase("início")) return HOME;
        for (Specimen specimen : Specimens.ALL) if (specimen.id().equalsIgnoreCase(text) || shortName(specimen).equalsIgnoreCase(text)) return specimen.id();
        return SEARCH + text;
    }

    private void open(String page, boolean newTab) {
        if (newTab && !compact && tabs.size() < MAX_TABS) { Tab tab = new Tab(); tab.go(page); tabs.add(tab); active = tabs.size() - 1; }
        else tab().go(page);
        if (address != null) address.setFocused(false);
        syncAddress();
        click();
    }
    private void newTab() { if (compact || tabs.size() >= MAX_TABS) return; tabs.add(new Tab()); active = tabs.size() - 1; syncAddress(); }
    private void closeTab(int index) {
        if (tabs.size() <= 1) { onClose(); return; }
        tabs.remove(index);
        if (active >= tabs.size() || active > index) active = Math.max(0, active - 1);
        syncAddress();
    }
    private void back() { if (tab().index > 0) { tab().index--; tab().scroll = 0; syncAddress(); } }
    private void forward() { if (tab().index < tab().history.size() - 1) { tab().index++; tab().scroll = 0; syncAddress(); } }
    private void click() { Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.25F)); }

    // --- input ---
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0, alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        if (address.isFocused() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) { open(parse(address.getValue()), false); return true; }
        if (address.isFocused() && key == GLFW.GLFW_KEY_ESCAPE) { address.setFocused(false); syncAddress(); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_T) { newTab(); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_W) { closeTab(active); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_L) { address.setFocused(true); setFocused(address); address.moveCursorToEnd(false); address.setHighlightPos(0); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_TAB && tabs.size() > 1) { active = (active + 1) % tabs.size(); syncAddress(); return true; }
        if (!address.isFocused()) {
            if (alt && key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_BACKSPACE) { back(); return true; }
            if (alt && key == GLFW.GLFW_KEY_RIGHT) { forward(); return true; }
            if (key == GLFW.GLFW_KEY_F5) { tab().scroll = 0; return true; }
            if (key == GLFW.GLFW_KEY_HOME) { open(HOME, false); return true; }
            if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_PAGE_DOWN) { scroll(key == GLFW.GLFW_KEY_DOWN ? 12 : contentH() - 20); return true; }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_PAGE_UP) { scroll(key == GLFW.GLFW_KEY_UP ? -12 : -(contentH() - 20)); return true; }
        }
        return super.keyPressed(key, scan, modifiers);
    }
    private void scroll(double by) { tab().scroll = Mth.clamp(tab().scroll + by, 0, Math.max(0, contentHeight - contentH())); }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        if (!compact && mouseX < contentX() && mouseY >= bodyY()) {
            sidebarScroll = Mth.clamp(sidebarScroll - dy * 14, 0, Math.max(0, sidebarHeight - contentH()));
            return true;
        }
        scroll(-dy * 16);
        return true;
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (address.isMouseOver(mouseX, mouseY) && button == 0) {
            boolean wasFocused = address.isFocused();
            boolean handled = super.mouseClicked(mouseX, mouseY, button);
            if (!wasFocused) { address.moveCursorToEnd(false); address.setHighlightPos(0); }
            return handled;
        }
        if (address.isFocused()) { address.setFocused(false); setFocused(null); syncAddress(); }
        boolean newTab = button == 2 || button == 0 && hasControlDown();
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!hit.over(mouseX, mouseY) || button != 0 && button != 2) continue;
            if (hit.action() != null) { if (button == 0) { hit.action().run(); click(); } return true; }
            open(hit.page(), newTab);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // --- drawing ---
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int x = winX(), y = winY(), w = winW(), h = winH();
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF0B0C0E);
        g.fill(x, y, x + w, y + h, CHROME);
        g.fill(x, y, x + w, y + tabBarH(), TAB_BAR);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (!source.exists()) { onClose(); return; }
        hits.clear();
        hoveredItem = ItemStack.EMPTY;
        renderBackground(g, mouseX, mouseY, partial);
        tabStrip(g, mouseX, mouseY);
        navBar(g, mouseX, mouseY);
        if (!compact) sidebar(g, mouseX, mouseY);
        int cx = contentX(), cy = bodyY(), cw = contentW(), ch = contentH();
        g.fill(cx, cy, cx + cw, cy + ch, PAGE);
        g.enableScissor(cx, cy, cx + cw, cy + ch);
        int top = cy - (int) tab().scroll, first = hits.size();
        int end = !source.online() ? offlinePage(g, cx, top, cw)
                : page(g, tab().page(), cx, top, cw, mouseX, mouseY);
        contentHeight = end - top;
        g.disableScissor();
        // Links are only clickable where they show: cut them to the page area, so a half-hidden one never covers the toolbar.
        for (int i = hits.size() - 1; i >= first; i--) {
            Hit hit = hits.get(i);
            int y0 = Math.max(hit.y0(), cy), y1 = Math.min(hit.y1(), cy + ch);
            if (y0 >= y1) hits.remove(i); else hits.set(i, new Hit(hit.x0(), y0, hit.x1(), y1, hit.page(), hit.action()));
        }
        scrollbar(g, cx + cw - 3, cy, ch, tab().scroll, contentHeight);
        for (var renderable : renderables) renderable.render(g, mouseX, mouseY, partial);
        if (assistant && source.online()) nexus(g, mouseX, mouseY);
        if (!hoveredItem.isEmpty()) g.renderTooltip(font, hoveredItem, mouseX, mouseY);
    }

    private void scrollbar(GuiGraphics g, int x, int y, int h, double scroll, int total) {
        if (total <= h) return;
        int bar = Math.max(12, h * h / total), at = y + (int) ((h - bar) * scroll / (total - h));
        g.fill(x, y, x + 3, y + h, 0x18000000);
        g.fill(x, at, x + 3, at + bar, 0x60000000);
    }

    private void tabStrip(GuiGraphics g, int mouseX, int mouseY) {
        int x = winX() + 4, y = winY() + 2, h = tabBarH() - 2;
        if (compact) {
            // The terminal's title bar: device name and charge.
            small(g, Component.literal("UCDM // ").append(source.device()), winX() + 6, winY() + 3, 0xFF7FD6F5);
            return;
        }
        int room = winW() - 30, w = Math.min(112, room / tabs.size());
        for (int i = 0; i < tabs.size(); i++) {
            int tx = x + i * w;
            boolean on = i == active, over = mouseX >= tx && mouseX < tx + w - 2 && mouseY >= y && mouseY < y + h;
            g.fill(tx, y, tx + w - 2, y + h, on ? TAB_ACTIVE : over ? 0xFF30343B : TAB);
            if (on) g.fill(tx, y, tx + w - 2, y + 1, 0xFF4FB3E8);
            g.fill(tx + 4, y + 4, tx + 9, y + 9, on ? 0xFF4FB3E8 : 0xFF5C6773);   // the site icon
            String title = font.plainSubstrByWidth(tabTitle(tabs.get(i).page()).getString(), (int) ((w - 30) / 0.75F));
            small(g, Component.literal(title), tx + 12, y + 4, on ? 0xFFE6EDF3 : 0xFF9AA5B1);
            int closeX = tx + w - 11;
            final int index = i;
            boolean overClose = mouseX >= closeX - 1 && mouseX < closeX + 7 && mouseY >= y + 2 && mouseY < y + 11;
            if (overClose) g.fill(closeX - 1, y + 2, closeX + 7, y + 11, 0xFF4A505A);
            small(g, Component.literal("×"), closeX + 1, y + 3, 0xFFB8C1CC);
            hits.add(new Hit(tx, y, closeX - 1, y + h, null, () -> { active = index; syncAddress(); }));
            hits.add(new Hit(closeX - 1, y + 2, closeX + 7, y + 11, null, () -> closeTab(index)));
        }
        int plus = x + tabs.size() * w + 2;
        boolean over = mouseX >= plus && mouseX < plus + 11 && mouseY >= y + 1 && mouseY < y + 12;
        if (over) g.fill(plus, y + 1, plus + 11, y + 12, 0xFF30343B);
        g.drawString(font, "+", plus + 3, y + 3, 0xFFB8C1CC, false);
        hits.add(new Hit(plus, y + 1, plus + 11, y + 12, null, this::newTab));
    }

    private Component tabTitle(String page) {
        if (page.equals(HOME)) return Component.translatable("database.ucdm.home");
        if (page.startsWith(SEARCH)) return Component.translatable("database.ucdm.search_title", page.substring(SEARCH.length()));
        return Specimens.byId(page).filter(this::has).map(s -> (Component) Component.literal(shortName(s))).orElse(Component.translatable("database.ucdm.locked_title"));
    }

    private void navBar(GuiGraphics g, int mouseX, int mouseY) {
        int x = winX() + 4, y = navY() + 3;
        String[] icons = {"◀", "▶", "⟳", "⌂"};
        Runnable[] actions = {this::back, this::forward, () -> tab().scroll = 0, () -> open(HOME, false)};
        boolean[] enabled = {tab().index > 0, tab().index < tab().history.size() - 1, true, true};
        for (int i = 0; i < 4; i++) {
            int bx = x + i * 15;
            boolean over = enabled[i] && mouseX >= bx && mouseX < bx + 14 && mouseY >= y && mouseY < y + 14;
            if (over) g.fill(bx, y, bx + 14, y + 14, 0xFF353A42);
            g.drawCenteredString(font, icons[i], bx + 7, y + 3, enabled[i] ? 0xFFD0D7DE : 0xFF4A515A);
            if (enabled[i]) hits.add(new Hit(bx, y, bx + 14, y + 14, null, actions[i]));
        }
        // The address field, with a padlock-like Foundation badge.
        int fx = winX() + 64, fw = winW() - 64 - 58;
        g.fill(fx, y, fx + fw, y + 14, address.isFocused() ? 0xFF0F1114 : FIELD);
        if (address.isFocused()) { g.fill(fx, y, fx + fw, y + 1, 0xFF4FB3E8); g.fill(fx, y + 13, fx + fw, y + 14, 0xFF4FB3E8); }
        address.setX(fx + 4); address.setY(y + 3); address.setWidth(fw - 8);
        // Energy readout on the right.
        int energy = source.energy(), capacity = Math.max(1, source.capacity());
        int percent = Math.round(100F * energy / capacity), ex = winX() + winW() - 52;
        int color = !source.online() ? 0xFFE5534B : percent < 20 ? 0xFFFFC857 : 0xFF6BE07A;
        g.fill(ex, y + 4, ex + 5, y + 9, color);
        small(g, Component.literal("⚡ " + percent + "%"), ex + 8, y + 4, 0xFFD0D7DE);
    }

    private void sidebar(GuiGraphics g, int mouseX, int mouseY) {
        int x = winX(), y = bodyY(), w = sidebarW(), h = contentH();
        g.fill(x, y, x + w, y + h, 0xFF23272D);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF15171B);
        g.enableScissor(x, y, x + w - 1, y + h);
        int row = y + 4 - (int) sidebarScroll;
        small(g, Component.translatable("database.ucdm.sidebar").withStyle(ChatFormatting.BOLD), x + 6, row, 0xFF9AA5B1);
        Component count = Component.literal(analysed().size() + "/" + Specimens.ALL.size());
        small(g, count, x + w - 8 - (int) (font.width(count) * 0.75F), row, 0xFF6BB8E0);
        row += 10;
        Specimens.Kind group = null;
        for (Specimen specimen : Specimens.ALL) {
            if (specimen.kind() != group) {
                group = specimen.kind();
                row += 2;
                small(g, Component.translatable("database.ucdm.group." + group.name().toLowerCase(Locale.ROOT)), x + 6, row, 0xFF5C6773);
                row += 9;
            }
            boolean known = has(specimen), current = specimen.id().equals(tab().page());
            boolean over = mouseX >= x && mouseX < x + w - 1 && mouseY >= row && mouseY < row + 12 && mouseY >= y && mouseY < y + h;
            if (current) g.fill(x, row, x + w - 1, row + 12, 0xFF2F4A5E);
            else if (over) g.fill(x, row, x + w - 1, row + 12, 0xFF2C3138);
            if (known) item(g, new ItemStack(specimen.icon().get()), x + 5, row + 1, 0.625F);
            else { g.fill(x + 5, row + 2, x + 13, row + 10, 0xFF39404A); small(g, Component.literal("?"), x + 7, row + 3, 0xFF7D8894); }
            String name = known ? shortName(specimen) : "???";
            small(g, Component.literal(font.plainSubstrByWidth(name, (int) ((w - 24) / 0.75F))), x + 17, row + 3, known ? (current ? 0xFFFFFFFF : 0xFFC9D1D9) : 0xFF5C6773);
            hits.add(new Hit(x, Math.max(row, y), x + w - 1, Math.min(row + 12, y + h), specimen.id(), null));
            row += 12;
        }
        sidebarHeight = row + (int) sidebarScroll - y + 4;
        g.disableScissor();
        scrollbar(g, x + w - 4, y, h, sidebarScroll, sidebarHeight);
    }

    // --- pages ---
    private int page(GuiGraphics g, String page, int x, int y, int w, int mouseX, int mouseY) {
        if (page.equals(HOME)) return homePage(g, x, y, w, mouseX, mouseY);
        if (page.startsWith(SEARCH)) return searchPage(g, page.substring(SEARCH.length()), x, y, w, mouseX, mouseY);
        var specimen = Specimens.byId(page);
        if (specimen.isEmpty()) return notFoundPage(g, x, y, w, mouseX, mouseY, Component.translatable("database.ucdm.not_found", page));
        if (!has(specimen.get())) return lockedPage(g, specimen.get(), x, y, w, mouseX, mouseY);
        return specimenPage(g, specimen.get(), x, y, w, mouseX, mouseY);
    }

    /** The Foundation's banner at the top of every page. */
    private int banner(GuiGraphics g, int x, int y, int w, Component subtitle) {
        g.fillGradient(x, y, x + w, y + (compact ? 22 : 28), BRAND, 0xFF124B6B);
        g.fill(x + 8, y + 6, x + 22, y + (compact ? 16 : 20), 0xFF4FB3E8);
        g.drawString(font, "U", x + 12, y + (compact ? 7 : 9), BRAND, false);
        g.drawString(font, Component.translatable("database.ucdm.foundation").withStyle(ChatFormatting.BOLD), x + 27, y + (compact ? 4 : 6), 0xFFFFFFFF, false);
        small(g, subtitle, x + 27, y + (compact ? 13 : 17), 0xFFA8D8F0);
        return y + (compact ? 22 : 28);
    }

    private int homePage(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY) {
        int pad = compact ? 6 : 10;
        y = banner(g, x, y, w, Component.translatable("database.ucdm.subtitle"));
        y += 6;
        y = paragraph(g, Component.translatable(compact ? "database.ucdm.home.intro_terminal" : "database.ucdm.home.intro"), x + pad, y, w - pad * 2, 0.75F, TEXT) + 6;
        // Progress through the catalogue.
        int done = analysed().size(), total = Specimens.ALL.size();
        y = paragraph(g, Component.translatable("database.ucdm.home.progress", done, total), x + pad, y, w - pad * 2, 0.75F, MUTED) + 2;
        g.fill(x + pad, y, x + w - pad, y + 5, 0xFFDCE3E9);
        g.fill(x + pad, y, x + pad + (w - pad * 2) * done / total, y + 5, ACCENT);
        y += 9;
        y = paragraph(g, Component.translatable("database.ucdm.home.device", source.device(), EnergyBuffer.format(source.energy()), EnergyBuffer.format(source.capacity())),
                x + pad, y, w - pad * 2, 0.75F, MUTED) + 5;
        Specimens.Kind group = null;
        int cols = Math.max(1, (w - pad * 2 + 4) / (compact ? 92 : 110)), cardW = (w - pad * 2 - (cols - 1) * 4) / cols, col = 0;
        for (Specimen specimen : Specimens.ALL) {
            if (specimen.kind() != group) {
                if (col != 0) { y += 26; col = 0; }
                group = specimen.kind();
                y = heading(g, Component.translatable("database.ucdm.group." + group.name().toLowerCase(Locale.ROOT)), x + pad, y + 2, w - pad * 2);
            }
            card(g, specimen, x + pad + col * (cardW + 4), y, cardW, mouseX, mouseY);
            if (++col == cols) { col = 0; y += 26; }
        }
        if (col != 0) y += 26;
        if (!compact) y = paragraph(g, Component.translatable("database.ucdm.home.tip").withStyle(ChatFormatting.ITALIC), x + pad, y + 4, w - pad * 2, 0.75F, MUTED) + 2;
        return y + 8;
    }

    /** A specimen tile: its egg and name, or a blank "???" while it has not been analysed. */
    private void card(GuiGraphics g, Specimen specimen, int x, int y, int w, int mouseX, int mouseY) {
        boolean known = has(specimen), over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 22;
        g.fill(x, y, x + w, y + 22, over ? 0xFFB9D3E6 : CARD_EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + 21, known ? CARD : 0xFFEDF0F3);
        if (known) g.renderItem(new ItemStack(specimen.icon().get()), x + 3, y + 3);
        else { g.fill(x + 4, y + 4, x + 18, y + 18, 0xFFD5DBE1); g.drawString(font, "?", x + 9, y + 7, MUTED, false); }
        String name = known ? shortName(specimen) : "???";
        g.drawString(font, font.plainSubstrByWidth(name, w - 26), x + 22, y + 3, known ? (over ? LINK : TEXT) : MUTED, false);
        small(g, Component.literal("#" + String.format("%02d", specimen.number()) + (known ? "" : " · ")).append(known ? Component.empty()
                : Component.translatable("database.ucdm.unanalysed")), x + 22, y + 13, MUTED);
        hits.add(new Hit(x, y, x + w, y + 22, specimen.id(), null));
    }

    private int searchPage(GuiGraphics g, String query, int x, int y, int w, int mouseX, int mouseY) {
        int pad = compact ? 6 : 10;
        y = banner(g, x, y, w, Component.translatable("database.ucdm.search_title", query));
        y += 8;
        String needle = query.toLowerCase(Locale.ROOT);
        List<Specimen> found = new ArrayList<>();
        for (Specimen specimen : Specimens.ALL) {
            if (!has(specimen)) continue;
            String haystack = (specimen.id() + " " + specimen.entityType().getDescription().getString() + " " + classification(specimen).getString()).toLowerCase(Locale.ROOT);
            if (haystack.contains(needle)) found.add(specimen);
        }
        small(g, Component.translatable("database.ucdm.search_count", found.size()), x + pad, y, MUTED);
        y += 12;
        for (Specimen specimen : found) {
            boolean over = mouseX >= x + pad && mouseX < x + w - pad && mouseY >= y && mouseY < y + 24;
            if (over) g.fill(x + pad - 2, y - 1, x + w - pad + 2, y + 23, 0xFFE4EEF6);
            g.renderItem(new ItemStack(specimen.icon().get()), x + pad, y + 2);
            g.drawString(font, Component.literal(shortName(specimen)).withStyle(ChatFormatting.UNDERLINE), x + pad + 20, y + 2, LINK, false);
            small(g, classification(specimen), x + pad + 20, y + 13, MUTED);
            hits.add(new Hit(x + pad, y, x + w - pad, y + 24, specimen.id(), null));
            y += 26;
        }
        if (found.isEmpty()) y = paragraph(g, Component.translatable("database.ucdm.search_none"), x + pad, y, w - pad * 2, 0.75F, MUTED);
        return y + 8;
    }

    private int lockedPage(GuiGraphics g, Specimen specimen, int x, int y, int w, int mouseX, int mouseY) {
        int pad = compact ? 6 : 10;
        y = banner(g, x, y, w, Component.literal("#" + String.format("%02d", specimen.number())));
        y += 14;
        // A padlock drawn with fills.
        int lx = x + w / 2 - 8;
        g.fill(lx + 3, y, lx + 13, y + 2, MUTED); g.fill(lx + 3, y, lx + 5, y + 8, MUTED); g.fill(lx + 11, y, lx + 13, y + 8, MUTED);
        g.fill(lx, y + 7, lx + 16, y + 19, MUTED); g.fill(lx + 7, y + 11, lx + 9, y + 15, PAGE);
        y += 26;
        Component title = Component.translatable("database.ucdm.locked_title").withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, x + w / 2 - font.width(title) / 2, y, TEXT, false);
        y += 14;
        y = paragraph(g, Component.translatable(compact ? "database.ucdm.locked_terminal" : "database.ucdm.locked"), x + pad + 10, y, w - pad * 2 - 20, 0.75F, MUTED) + 8;
        return link(g, Component.translatable("database.ucdm.back_home"), HOME, x + w / 2 - (int) (font.width(Component.translatable("database.ucdm.back_home")) * 0.75F / 2), y, mouseX, mouseY) + 14;
    }

    private int notFoundPage(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY, Component message) {
        y = banner(g, x, y, w, Component.literal("404"));
        y += 16;
        y = paragraph(g, message, x + 12, y, w - 24, 0.8F, TEXT) + 8;
        return link(g, Component.translatable("database.ucdm.back_home"), HOME, x + 12, y, mouseX, mouseY) + 14;
    }

    private int offlinePage(GuiGraphics g, int x, int y, int w) {
        int mid = x + w / 2;
        y += compact ? 24 : 40;
        // An unplugged bolt.
        g.fill(mid - 14, y, mid + 14, y + 28, 0xFFDCE3E9);
        g.drawCenteredString(font, Component.literal("⚡"), mid, y + 10, 0xFF9AA5B1);
        y += 38;
        Component title = Component.translatable("database.ucdm.offline_title").withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, mid - font.width(title) / 2, y, TEXT, false);
        y += 14;
        y = paragraph(g, Component.translatable(compact ? "database.ucdm.offline_terminal" : "database.ucdm.offline"), x + 24, y, w - 48, 0.75F, MUTED);
        small(g, Component.translatable("database.ucdm.offline_code"), x + 24, y + 6, 0xFFA0AEBB);
        return y + 20;
    }

    private int specimenPage(GuiGraphics g, Specimen specimen, int x, int y, int w, int mouseX, int mouseY) {
        int pad = compact ? 6 : 10, inner = w - pad * 2;
        String id = specimen.id();
        // Header: number, name, epithet and class, with the portrait on the right.
        int portraitW = compact ? 74 : 104, portraitH = compact ? 62 : 84, headerH = portraitH + 8;
        g.fillGradient(x, y, x + w, y + headerH, BRAND, 0xFF16405A);
        int px = x + w - pad - portraitW, py = y + 4;
        g.fill(px - 1, py - 1, px + portraitW + 1, py + portraitH + 1, 0xFF3C7FA3);
        g.fillGradient(px, py, px + portraitW, py + portraitH, 0xFF1F5A7D, 0xFF0E2A3B);
        SpecimenPortrait.draw(g, specimen.entityType(), px, py, portraitW, portraitH, 145);
        int tx = x + pad, textW = w - pad * 3 - portraitW;
        small(g, Component.translatable("database.ucdm.record", String.format("%02d", specimen.number())), tx, y + 6, 0xFF7FC8EC);
        float nameScale = compact ? 1.1F : 1.4F;
        g.pose().pushPose(); g.pose().translate(tx, y + 15, 0); g.pose().scale(nameScale, nameScale, 1);
        g.drawString(font, font.plainSubstrByWidth(shortName(specimen), (int) (textW / nameScale)), 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
        int hy = y + 15 + (int) (10 * nameScale) + 2;
        if (!epithet(specimen).isEmpty()) hy = paragraph(g, Component.literal(epithet(specimen)).withStyle(ChatFormatting.ITALIC), tx, hy, textW, 0.7F, 0xFFBFE3F5) + 2;
        hy = chip(g, classification(specimen), tx, hy + 1, 0xFF2A6D93, 0xFFFFFFFF) + 3;
        // Threat gauge.
        small(g, Component.translatable("database.ucdm.stat.threat", specimen.danger()), tx, hy, 0xFFBFE3F5);
        for (int i = 0; i < 10; i++) g.fill(tx + i * 7, hy + 8, tx + i * 7 + 5, hy + 12, i < specimen.danger() ? threatColor(i) : 0xFF2B4B60);
        y += headerH + 6;

        y = section(g, "summary", id, x + pad, y, inner);
        // Technical sheet from the creature's real attributes.
        y = heading(g, Component.translatable("database.ucdm.section.sheet"), x + pad, y, inner);
        AttributeSupplier attributes = DefaultAttributes.getSupplier(specimen.type().get());
        String[][] stats = {
                {"health", number(value(attributes, Attributes.MAX_HEALTH)) + " (" + number(value(attributes, Attributes.MAX_HEALTH) / 2) + " ❤)"},
                {"damage", value(attributes, Attributes.ATTACK_DAMAGE) > 0 ? number(value(attributes, Attributes.ATTACK_DAMAGE)) : Component.translatable("field_guide.ucdm.harmless").getString()},
                {"armor", number(value(attributes, Attributes.ARMOR))},
                {"speed", number(value(attributes, Attributes.MOVEMENT_SPEED))},
                {"knockback", Math.round(value(attributes, Attributes.KNOCKBACK_RESISTANCE) * 100) + "%"},
                {"size", number(Math.round(specimen.entityType().getWidth() * 100) / 100.0) + " × " + number(Math.round(specimen.entityType().getHeight() * 100) / 100.0)}};
        int colW = compact ? inner : inner / 2;
        for (int i = 0; i < stats.length; i++) {
            int sx = x + pad + (compact ? 0 : (i % 2) * colW), sy = y + (compact ? i : i / 2) * 11;
            g.fill(sx, sy, sx + colW - 4, sy + 10, (compact ? i : i / 2) % 2 == 0 ? 0xFFE8EDF2 : 0xFFF0F3F6);
            small(g, Component.translatable("database.ucdm.stat." + stats[i][0]), sx + 3, sy + 2, MUTED);
            Component value = Component.literal(stats[i][1]);
            small(g, value, sx + colW - 8 - (int) (font.width(value) * 0.75F), sy + 2, TEXT);
        }
        y += (compact ? stats.length : (stats.length + 1) / 2) * 11 + 6;
        // What its primordial energy turns into, if it has any to spend.
        var releases = net.megonha.ucdm.entity.Releases.of(specimen.type().get());
        if (!releases.isEmpty()) {
            y = heading(g, Component.translatable("database.ucdm.section.releases"), x + pad, y, inner);
            int rx = x + pad;
            for (var release : releases) {
                Component label = Component.translatable("release.ucdm." + release.id()); int chipW = (int) (font.width(label) * 0.75F) + 6;
                if (rx + chipW > x + w - pad) { rx = x + pad; y += 12; }
                boolean bright = (release.color >> 16 & 255) * 0.3 + (release.color >> 8 & 255) * 0.59 + (release.color & 255) * 0.11 > 140;
                chip(g, label, rx, y, 0xFF000000 | release.color, bright ? 0xFF1B2733 : 0xFFFFFFFF); rx += chipW + 4;
            }
            y += 15;
        }

        for (String section : new String[]{"origin", "behavior", "abilities", "defenses"}) y = section(g, section, id, x + pad, y, inner);
        // Drops.
        y = heading(g, Component.translatable("database.ucdm.section.drops"), x + pad, y, inner);
        int ix = x + pad;
        for (Supplier<? extends Item> drop : specimen.drops()) {
            ItemStack stack = new ItemStack(drop.get());
            g.fill(ix, y, ix + 18, y + 18, CARD_EDGE); g.fill(ix + 1, y + 1, ix + 17, y + 17, CARD);
            g.renderItem(stack, ix + 1, y + 1);
            if (mouseX >= ix && mouseX < ix + 18 && mouseY >= y && mouseY < y + 18 && mouseY >= bodyY() && mouseY < bodyY() + contentH()) hoveredItem = stack;
            ix += 20;
        }
        y += 24;
        y = section(g, "tactics", id, x + pad, y, inner);
        // Connections: a note on how they are related, then a link to each page.
        y = heading(g, Component.translatable("database.ucdm.section.connections"), x + pad, y, inner);
        y = paragraph(g, Component.translatable("database.ucdm." + id + ".connections"), x + pad, y, inner, 0.75F, TEXT) + 4;
        int lx = x + pad;
        for (String other : specimen.related()) {
            var related = Specimens.byId(other);
            if (related.isEmpty()) continue;
            boolean known = has(related.get());
            Component label = Component.literal(known ? shortName(related.get()) : "???");
            int chipW = (int) (font.width(label) * 0.75F) + 22;
            if (lx + chipW > x + w - pad) { lx = x + pad; y += 16; }
            boolean over = mouseX >= lx && mouseX < lx + chipW && mouseY >= y && mouseY < y + 14;
            g.fill(lx, y, lx + chipW, y + 14, over ? 0xFFB9D3E6 : CHIP);
            if (known) item(g, new ItemStack(related.get().icon().get()), lx + 2, y + 1, 0.75F);
            small(g, known ? label.copy().withStyle(ChatFormatting.UNDERLINE) : label, lx + 16, y + 4, known ? LINK : MUTED);
            hits.add(new Hit(lx, y, lx + chipW, y + 14, other, null));
            lx += chipW + 4;
        }
        y += 22;
        g.fill(x + pad, y, x + w - pad, y + 1, CARD_EDGE);
        // Wrapped to the page: on the terminal's narrow screen this line used to run off the edge.
        return paragraph(g, Component.translatable("database.ucdm.footer"), x + pad, y + 4, w - pad * 2, 0.75F, 0xFF9AA5B1) + 8;
    }

    private static double value(AttributeSupplier attributes, Holder<Attribute> attribute) {
        return attributes.hasAttribute(attribute) ? attributes.getBaseValue(attribute) : 0;
    }

    // --- text helpers ---
    private int section(GuiGraphics g, String section, String id, int x, int y, int w) {
        y = heading(g, Component.translatable("database.ucdm.section." + section), x, y, w);
        return paragraph(g, Component.translatable("database.ucdm." + id + "." + section), x, y, w, 0.75F, TEXT) + 6;
    }
    private int heading(GuiGraphics g, Component text, int x, int y, int w) {
        g.drawString(font, text.copy().withStyle(ChatFormatting.BOLD), x, y, BRAND, false);
        g.fill(x, y + 10, x + w, y + 11, 0xFFC9D6E0);
        return y + 14;
    }
    private int chip(GuiGraphics g, Component text, int x, int y, int background, int color) {
        int w = (int) (font.width(text) * 0.75F) + 6;
        g.fill(x, y, x + w, y + 9, background);
        small(g, text, x + 3, y + 2, color);
        return y + 9;
    }
    private int link(GuiGraphics g, Component text, String page, int x, int y, int mouseX, int mouseY) {
        int w = (int) (font.width(text) * 0.75F);
        boolean over = mouseX >= x && mouseX < x + w && mouseY >= y - 1 && mouseY < y + 8;
        small(g, text.copy().withStyle(ChatFormatting.UNDERLINE), x, y, over ? ACCENT : LINK);
        hits.add(new Hit(x, y - 1, x + w, y + 8, page, null));
        return y + 9;
    }
    /** Wrapped text at the given scale; returns the y below it. Line breaks in the text start new lines. */
    private int paragraph(GuiGraphics g, Component text, int x, int y, int w, float scale, int color) {
        List<FormattedCharSequence> lines = font.split(text, (int) (w / scale));
        g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(scale, scale, 1);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), 0, i * 10, color, false);
        g.pose().popPose();
        return y + (int) Math.ceil(lines.size() * 10 * scale);
    }
    private void small(GuiGraphics g, Component text, int x, int y, int color) {
        g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }
    private void item(GuiGraphics g, ItemStack stack, int x, int y, float scale) {
        g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(scale, scale, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }
}
