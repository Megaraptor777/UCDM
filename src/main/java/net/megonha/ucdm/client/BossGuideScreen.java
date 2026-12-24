package net.megonha.ucdm.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.entity.BossLadder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * The Crooked Bestiary: a two-page field book in green, yellow and red on pale yellow paper. The tabs on top are the
 * steps of the cosmic hierarchy ({@link BossLadder}), plus a home page that explains the ladder. The left page lists
 * the step's bosses from the weakest to the strongest; the right page shows the chosen one turning slowly, its numbers
 * and six sections: story, abilities, defences, how to find it, drops and tactics. Steps the player has not opened yet
 * stay sealed (creative players read everything).
 */
public class BossGuideScreen extends Screen {
    private static final int W = 320, H = 200, PAGE_W = 144, TAB_W = 38, TAB_H = 16, ROW = 13, ROWS = 9;
    private static final int FRAME_DARK = 0xFF1F3A16, FRAME = 0xFF3B6B2A, GOLD = 0xFFE2B33C, PAGE = 0xFFFFF4CC, PAGE_SHADE = 0xFFF3E3A8,
            RED = 0xFFA8322A, DARK_RED = 0xFF6E1A14, INK = 0xFF3A2A14, GREEN = 0xFF2F6B22, FADED = 0xFF9C8A64, PICK = 0xFFF7D774;
    private static final String[] SECTIONS = {"lore", "abilities", "defenses", "summon", "drops", "tactics"};
    private static final Item[] SECTION_ICONS = {Items.WRITABLE_BOOK, Items.IRON_SWORD, Items.SHIELD, Items.ENDER_EYE, Items.CHEST, Items.COMPASS};
    private static final Map<String, List<Drop>> DROPS = new HashMap<>();
    private record Drop(ItemStack stack, int min, int max, double chance, boolean player) { }

    /** -1 is the home page; otherwise a {@link BossLadder.Step} ordinal. */
    private int tab = -1, section, scroll, maxScroll;
    private final int[] chosen = new int[BossLadder.Step.values().length];
    private final Map<String, LivingEntity> models = new HashMap<>();
    /** Bosses whose model failed to draw: they get a question mark instead of crashing the book. */
    private final java.util.Set<String> broken = new java.util.HashSet<>();
    private int left, top;

    public BossGuideScreen() { super(Component.translatable("book.ucdm.guide.title")); }
    public static void open() { Minecraft.getInstance().setScreen(new BossGuideScreen()); }

    @Override protected void init() {
        left = (width - W) / 2; top = Math.max(TAB_H + 2, (height - H) / 2 + TAB_H / 2);
        if (DROPS.isEmpty()) loadDrops();
    }
    @Override public boolean isPauseScreen() { return false; }

    // --- Data ---
    private static void loadDrops() {
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("ucdm", "bestiary/drops.json"));
            if (resource.isEmpty()) return;
            try (var reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
                JsonObject all = JsonParser.parseReader(reader).getAsJsonObject();
                for (var entry : all.entrySet()) {
                    List<Drop> drops = new ArrayList<>();
                    for (JsonElement element : entry.getValue().getAsJsonArray()) {
                        JsonObject drop = element.getAsJsonObject();
                        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(drop.get("item").getAsString()));
                        drops.add(new Drop(new ItemStack(item), drop.get("min").getAsInt(), drop.get("max").getAsInt(), drop.get("chance").getAsDouble(), drop.get("player").getAsBoolean()));
                    }
                    DROPS.put(entry.getKey(), drops);
                }
            }
        } catch (Exception ignored) { }
    }
    private BossLadder.Step step() { return BossLadder.Step.values()[tab]; }
    private List<BossLadder.Boss> bosses() { return BossLadder.of(step()); }
    private BossLadder.Boss boss() { List<BossLadder.Boss> list = bosses(); return list.get(Mth.clamp(chosen[tab], 0, list.size() - 1)); }
    private static boolean open(BossLadder.Step step) { return BossProgressClient.unlocked(step); }
    private static String entityId(BossLadder.Boss boss) { return BuiltInRegistries.ENTITY_TYPE.getKey(boss.type().get()).getPath(); }
    private static Component name(BossLadder.Boss boss) {
        return boss.inMod() ? Component.translatable("entity.ucdm." + entityId(boss)) : Component.translatable("bestiary.ucdm." + boss.id() + ".name");
    }
    private LivingEntity model(BossLadder.Boss boss) {
        if (!boss.inMod() || minecraft == null || minecraft.level == null || broken.contains(boss.id())) return null;
        LivingEntity model = models.get(boss.id());
        if (model != null) return model;
        try { model = boss.type().get().create(minecraft.level) instanceof LivingEntity living ? living : null; } catch (Exception failure) { model = null; }
        if (model == null) broken.add(boss.id()); else models.put(boss.id(), model);
        return model;
    }
    /** The text of a section: the story from the lore, everything else from the Foundation database. */
    private Component sectionText(BossLadder.Boss boss) {
        String id = boss.id(), key = SECTIONS[section];
        String database = "database.ucdm." + id + ".";
        return switch (key) {
            case "lore" -> I18n.exists("bestiary.ucdm." + id + ".lore") ? Component.translatable("bestiary.ucdm." + id + ".lore")
                    : Component.translatable(database + "summary");
            case "abilities" -> Component.translatable(database + "abilities");
            case "defenses" -> Component.translatable(database + "defenses");
            case "summon" -> Component.translatable(database + "origin");
            case "tactics" -> Component.translatable("bestiary.ucdm.behavior").withStyle(ChatFormatting.BOLD).append("\n")
                    .append(Component.translatable(database + "behavior").withStyle(style -> style.withBold(false)))
                    .append("\n\n").append(Component.translatable("bestiary.ucdm.section.tactics").withStyle(ChatFormatting.BOLD))
                    .append("\n").append(Component.translatable(database + "tactics").withStyle(style -> style.withBold(false)));
            default -> Component.empty();
        };
    }

    // --- Input ---
    private void click() { if (minecraft != null) minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F)); }
    private void chooseTab(int to) { if (to != tab) { tab = to; section = 0; scroll = 0; click(); } }
    private void chooseBoss(int index) { if (index != chosen[tab]) { chosen[tab] = index; section = 0; scroll = 0; click(); } }
    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int count = BossLadder.Step.values().length + 1;
        for (int i = 0; i < count; i++) {
            int x = tabX(i);
            if (mouseX >= x && mouseX < x + TAB_W - 2 && mouseY >= top - TAB_H && mouseY < top) { chooseTab(i - 1); return true; }
        }
        if (tab >= 0) {
            int lx = left + 10, ly = top + 36;
            List<BossLadder.Boss> list = bosses();
            for (int i = 0; i < Math.min(ROWS, list.size()); i++)
                if (mouseX >= lx && mouseX < lx + PAGE_W && mouseY >= ly + i * ROW && mouseY < ly + (i + 1) * ROW) { chooseBoss(i); return true; }
            int rx = left + 166, sy = top + 92;
            for (int i = 0; i < SECTIONS.length; i++)
                if (mouseX >= rx + i * 24 && mouseX < rx + i * 24 + 22 && mouseY >= sy && mouseY < sy + 18 && sectionEnabled(i)) {
                    if (section != i) { section = i; scroll = 0; click(); }
                    return true;
                }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (tab >= 0 && mouseX >= left + W / 2) { scroll = Mth.clamp(scroll - (int) (scrollY * 12), 0, maxScroll); return true; }
        if (tab >= 0 && mouseX < left + W / 2) { int size = bosses().size(); chooseBoss(Mth.clamp(chosen[tab] - (int) Math.signum(scrollY), 0, size - 1)); return true; }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        int steps = BossLadder.Step.values().length;
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_PAGE_DOWN) { chooseTab(Math.min(steps - 1, tab + 1)); return true; }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_PAGE_UP) { chooseTab(Math.max(-1, tab - 1)); return true; }
        if (tab >= 0 && key == GLFW.GLFW_KEY_DOWN) { chooseBoss(Math.min(bosses().size() - 1, chosen[tab] + 1)); return true; }
        if (tab >= 0 && key == GLFW.GLFW_KEY_UP) { chooseBoss(Math.max(0, chosen[tab] - 1)); return true; }
        if (tab >= 0 && key == GLFW.GLFW_KEY_TAB) { do section = (section + 1) % SECTIONS.length; while (!sectionEnabled(section)); scroll = 0; click(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
    private boolean sectionEnabled(int index) {
        if (tab < 0) return false;
        BossLadder.Boss boss = boss();
        return open(boss.step()) && (boss.inMod() || index == 0);
    }

    // --- Drawing ---
    private int tabX(int index) { return left + 4 + index * TAB_W; }
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.renderBackground(graphics, mouseX, mouseY, partial);
        // cover: dark green leather with a gold rim, then the two pale yellow pages and the red spine
        graphics.fill(left - 4, top - 4, left + W + 4, top + H + 4, FRAME_DARK);
        graphics.fill(left - 3, top - 3, left + W + 3, top + H + 3, FRAME);
        graphics.renderOutline(left - 1, top - 1, W + 2, H + 2, GOLD);
        graphics.fill(left + 4, top + 4, left + W / 2 - 2, top + H - 4, PAGE);
        graphics.fill(left + W / 2 + 2, top + 4, left + W - 4, top + H - 4, PAGE);
        graphics.fill(left + W / 2 - 6, top + 4, left + W / 2 - 2, top + H - 4, PAGE_SHADE);
        graphics.fill(left + W / 2 + 2, top + 4, left + W / 2 + 6, top + H - 4, PAGE_SHADE);
        graphics.fill(left + W / 2 - 2, top + 2, left + W / 2 + 2, top + H - 2, DARK_RED);
        for (int corner = 0; corner < 4; corner++) {   // gold corner studs
            int cx = corner % 2 == 0 ? left - 3 : left + W - 1, cy = corner < 2 ? top - 3 : top + H - 1;
            graphics.fill(cx, cy, cx + 4, cy + 4, GOLD);
        }
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        renderTabs(graphics, mouseX, mouseY);
        if (tab < 0) renderHome(graphics);
        else { renderList(graphics, mouseX, mouseY); renderBoss(graphics, mouseX, mouseY, partial); }
    }

    private void renderTabs(GuiGraphics graphics, int mouseX, int mouseY) {
        BossLadder.Step[] steps = BossLadder.Step.values();
        for (int i = 0; i <= steps.length; i++) {
            int x = tabX(i), selected = tab == i - 1 ? 1 : 0;
            int color = i == 0 ? GOLD : steps[i - 1].color | 0xFF000000;
            boolean sealed = i > 0 && !open(steps[i - 1]);
            if (sealed) color = mix(color, 0xFF4A4A4A, 0.6F);
            int y0 = top - TAB_H - selected * 2;
            graphics.fill(x, y0, x + TAB_W - 2, top + selected, FRAME_DARK);
            graphics.fill(x + 1, y0 + 1, x + TAB_W - 3, top + selected, color);
            Component label = i == 0 ? Component.translatable("bestiary.ucdm.tab.home") : Component.translatable("ladder.ucdm.step." + steps[i - 1].key + ".short");
            int shift = sealed ? 8 : 0;   // room for the padlock
            float scale = Math.min(0.7F, (TAB_W - 6 - shift) / (float) font.width(label));
            float textWidth = font.width(label) * scale;
            graphics.pose().pushPose();
            graphics.pose().translate(x + 2 + shift + (TAB_W - 6 - shift - textWidth) / 2F, y0 + 5 + (0.7F - scale) * 5, 0); graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, label, 0, 0, i == 0 ? INK : 0xFFFFF4CC, false);
            graphics.pose().popPose();
            if (sealed) padlock(graphics, x + 3, y0 + 4, 0xFFFFF4CC);
            if (mouseX >= x && mouseX < x + TAB_W - 2 && mouseY >= y0 && mouseY < top) {
                Component tip = i == 0 ? Component.translatable("bestiary.ucdm.tab.home") : Component.translatable("ladder.ucdm.step." + steps[i - 1].key);
                graphics.renderTooltip(font, tip, mouseX, mouseY);
            }
        }
    }

    private void renderHome(GuiGraphics graphics) {
        int lx = left + 12, ly = top + 10;
        centered(graphics, Component.translatable("book.ucdm.guide.title").withStyle(ChatFormatting.BOLD), left + 10 + PAGE_W / 2, ly, RED, 1.0F);
        centered(graphics, Component.translatable("bestiary.ucdm.home.subtitle"), left + 10 + PAGE_W / 2, ly + 12, GREEN, 0.75F);
        Component intro = Component.translatable("bestiary.ucdm.home.intro");
        float scale = 0.75F;
        while (scale > 0.5F && measure(intro, PAGE_W - 6, scale) > top + H - 10 - (ly + 26)) scale -= 0.05F;
        wrapped(graphics, intro, lx, ly + 26, PAGE_W - 6, top + H - 8, scale, INK, 0);
        // the ladder, from the top step down to the common bosses
        int rx = left + 166;
        centered(graphics, Component.translatable("bestiary.ucdm.home.ladder").withStyle(ChatFormatting.BOLD), rx + PAGE_W / 2, ly, RED, 1.0F);
        BossLadder.Step[] steps = BossLadder.Step.values();
        for (int i = 0; i < steps.length; i++) {
            BossLadder.Step step = steps[steps.length - 1 - i];
            int y = ly + 16 + i * 24, color = step.color | 0xFF000000;
            boolean opened = open(step);
            graphics.fill(rx + 2, y, rx + PAGE_W - 4, y + 20, opened ? mix(color, PAGE, 0.75F) : 0xFFE4DDC6);
            graphics.fill(rx + 2, y, rx + 6, y + 20, opened ? color : 0xFF8A8A8A);
            List<BossLadder.Boss> list = BossLadder.of(step);
            long inMod = list.stream().filter(BossLadder.Boss::inMod).count(), defeated = list.stream().filter(b -> BossProgressClient.defeated(b.id())).count();
            text(graphics, Component.translatable("ladder.ucdm.step." + step.key), rx + 10, y + 3, opened ? INK : FADED, 0.75F);
            Component status = !opened ? Component.translatable("bestiary.ucdm.home.sealed")
                    : Component.translatable("bestiary.ucdm.home.progress", defeated, inMod);
            text(graphics, status, rx + 10, y + 12, opened ? GREEN : RED, 0.65F);
            if (!opened) padlock(graphics, rx + PAGE_W - 14, y + 6, 0xFF6A6A6A);
            else if (defeated > 0) check(graphics, rx + PAGE_W - 15, y + 6);
            if (i < steps.length - 1) graphics.fill(rx + PAGE_W / 2 - 1, y + 20, rx + PAGE_W / 2 + 1, y + 24, FRAME);
        }
    }

    private void renderList(GuiGraphics graphics, int mouseX, int mouseY) {
        BossLadder.Step step = step();
        int lx = left + 10, cx = lx + PAGE_W / 2;
        centered(graphics, Component.translatable("ladder.ucdm.step." + step.key).withStyle(ChatFormatting.BOLD), cx, top + 9, step.color | 0xFF000000, 0.9F);
        BossLadder.Step below = step.previous();
        Component requirement = below == null ? Component.translatable("bestiary.ucdm.requirement.none")
                : Component.translatable("bestiary.ucdm.requirement", Component.translatable("ladder.ucdm.step." + below.key + ".one"));
        boolean opened = open(step);
        centered(graphics, requirement, cx, top + 21, opened ? GREEN : RED, 0.65F);
        graphics.fill(lx + 6, top + 31, lx + PAGE_W - 6, top + 32, GOLD);
        List<BossLadder.Boss> list = bosses();
        for (int i = 0; i < Math.min(ROWS, list.size()); i++) {
            BossLadder.Boss boss = list.get(i);
            int y = top + 36 + i * ROW;
            boolean picked = chosen[tab] == i, hover = mouseX >= lx && mouseX < lx + PAGE_W && mouseY >= y && mouseY < y + ROW;
            if (picked) graphics.fill(lx, y, lx + PAGE_W, y + ROW - 1, PICK);
            else if (hover) graphics.fill(lx, y, lx + PAGE_W, y + ROW - 1, 0x40E2B33C);
            text(graphics, Component.literal((i + 1) + "."), lx + 2, y + 3, FADED, 0.7F);
            Component label = !opened ? Component.literal("???") : boss.inMod() ? shortName(boss) : shortName(boss).copy().withStyle(ChatFormatting.ITALIC);
            text(graphics, label, lx + 14, y + 3, !opened || !boss.inMod() ? FADED : INK, 0.75F);
            if (!opened) padlock(graphics, lx + PAGE_W - 10, y + 2, 0xFF8A7A5A);
            else if (!boss.inMod()) text(graphics, Component.translatable("bestiary.ucdm.soon.short"), lx + PAGE_W - 8 - (int) (font.width(Component.translatable("bestiary.ucdm.soon.short")) * 0.6F), y + 4, RED, 0.6F);
            else if (BossProgressClient.defeated(boss.id())) check(graphics, lx + PAGE_W - 11, y + 2);
        }
        wrapped(graphics, Component.translatable("ladder.ucdm.step." + step.key + ".desc"), lx + 2, top + 36 + ROWS * ROW + 2, PAGE_W - 4, top + H - 8, 0.6F, FADED, 0);
    }
    /** The name up to its comma ("Vankyu, o Demônio do Fogo Frio" becomes "Vankyu") for the list. */
    private static Component shortName(BossLadder.Boss boss) {
        String full = name(boss).getString();
        int comma = full.indexOf(',');
        return Component.literal(comma > 0 ? full.substring(0, comma) : full);
    }

    private void renderBoss(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        BossLadder.Boss boss = boss();
        int rx = left + 166, cx = rx + PAGE_W / 2;
        boolean opened = open(boss.step());
        if (!opened) {   // a sealed page: just the lock and what opens it
            centered(graphics, Component.literal("???").withStyle(ChatFormatting.BOLD), cx, top + 12, FADED, 1.0F);
            graphics.pose().pushPose(); graphics.pose().translate(cx - 15, top + 40, 0); graphics.pose().scale(4, 4, 1);
            padlock(graphics, 0, 0, 0xFF8A7A5A); graphics.pose().popPose();
            centered(graphics, Component.translatable("bestiary.ucdm.locked.title").withStyle(ChatFormatting.BOLD), cx, top + 92, RED, 0.85F);
            BossLadder.Step below = boss.step().previous();
            wrapped(graphics, Component.translatable("bestiary.ucdm.locked.text", Component.translatable("ladder.ucdm.step." + below.key + ".one")),
                    rx + 6, top + 106, PAGE_W - 10, top + H - 8, 0.75F, INK, 0);
            return;
        }
        // name, up to two lines
        List<FormattedCharSequence> lines = font.split(name(boss).copy().withStyle(ChatFormatting.BOLD), (int) ((PAGE_W - 6) / 0.8F));
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            int w = (int) (font.width(lines.get(i)) * 0.8F);
            graphics.pose().pushPose(); graphics.pose().translate(cx - w / 2F, top + 8 + i * 9, 0); graphics.pose().scale(0.8F, 0.8F, 1);
            graphics.drawString(font, lines.get(i), 0, 0, RED, false); graphics.pose().popPose();
        }
        // the model, turning slowly in its frame
        int mx = rx + 2, my = top + 28, mw = 64, mh = 60;
        graphics.fill(mx, my, mx + mw, my + mh, 0xFFE9DDB0);
        graphics.renderOutline(mx, my, mw, mh, FRAME);
        LivingEntity model = model(boss);
        if (model != null) drawModel(graphics, model, mx, my, mw, mh, partial);
        else centered(graphics, Component.literal("?").withStyle(ChatFormatting.BOLD), mx + mw / 2, my + mh / 2 - 8, FADED, 2.0F);
        if (!boss.inMod()) {
            graphics.pose().pushPose(); graphics.pose().translate(mx + mw / 2F, my + mh / 2F, 200); graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-18));
            Component stamp = Component.translatable("bestiary.ucdm.soon").withStyle(ChatFormatting.BOLD);
            int sw = font.width(stamp);
            graphics.fill(-sw / 2 - 3, -6, sw / 2 + 3, 7, 0xCCFFF4CC); graphics.renderOutline(-sw / 2 - 3, -6, sw + 6, 13, RED);
            graphics.drawString(font, stamp, -sw / 2, -3, RED, false);
            graphics.pose().popPose();
        }
        // numbers
        int sx = mx + mw + 4, sy = my + 1;
        if (boss.inMod() && model != null) {
            stat(graphics, "health", (int) model.getAttributeValue(Attributes.MAX_HEALTH), sx, sy, 0xFFC0392B);
            stat(graphics, "damage", model.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? (int) model.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0, sx, sy + 12, 0xFFD4A017);
            stat(graphics, "armor", (int) model.getAttributeValue(Attributes.ARMOR), sx, sy + 24, 0xFF5B7F95);
            text(graphics, Component.translatable("bestiary.ucdm.stat.speed", String.format("%.2f", model.getAttributeValue(Attributes.MOVEMENT_SPEED))), sx, sy + 36, INK, 0.65F);
            boolean beaten = BossProgressClient.defeated(boss.id());
            text(graphics, Component.translatable(beaten ? "bestiary.ucdm.defeated" : "bestiary.ucdm.not_defeated"), sx, sy + 48, beaten ? GREEN : RED, 0.65F);
        } else wrapped(graphics, Component.translatable("bestiary.ucdm.soon.text"), sx, sy, PAGE_W - mw - 8, my + mh, 0.6F, INK, 0);
        // section tabs
        int tabY = top + 92;
        for (int i = 0; i < SECTIONS.length; i++) {
            int x = rx + i * 24;
            boolean enabled = sectionEnabled(i), picked = section == i;
            graphics.fill(x, tabY, x + 22, tabY + 18, picked ? GOLD : enabled ? 0xFF7FA35E : 0xFFCFC6A8);
            graphics.renderOutline(x, tabY, 22, 18, picked ? DARK_RED : FRAME_DARK);
            graphics.renderItem(new ItemStack(SECTION_ICONS[i]), x + 3, tabY + 1);
            if (!enabled) {   // over the icon
                graphics.pose().pushPose(); graphics.pose().translate(0, 0, 250);
                graphics.fill(x + 1, tabY + 1, x + 21, tabY + 17, 0xB0E4DDC6);
                graphics.pose().popPose();
            }
            if (mouseX >= x && mouseX < x + 22 && mouseY >= tabY && mouseY < tabY + 18)
                graphics.renderTooltip(font, Component.translatable("bestiary.ucdm.section." + SECTIONS[i]), mouseX, mouseY);
        }
        // the section itself, scrolled with the mouse wheel
        int textTop = tabY + 22, textBottom = top + H - 8;
        text(graphics, Component.translatable("bestiary.ucdm.section." + SECTIONS[section]).withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE), rx + 2, textTop, DARK_RED, 0.75F);
        graphics.enableScissor(rx, textTop + 9, rx + PAGE_W, textBottom);
        int used = SECTIONS[section].equals("drops") ? drawDrops(graphics, boss, rx + 2, textTop + 11 - scroll, mouseX, mouseY)
                : wrapped(graphics, sectionText(boss), rx + 2, textTop + 11, PAGE_W - 6, Integer.MAX_VALUE, 0.7F, INK, scroll);
        graphics.disableScissor();
        maxScroll = Math.max(0, used - (textBottom - textTop - 11));
        if (maxScroll > 0) {   // scroll bar
            int barTop = textTop + 10, barH = textBottom - barTop, knob = Math.max(8, barH * barH / (barH + maxScroll));
            int knobY = barTop + (barH - knob) * scroll / maxScroll;
            graphics.fill(rx + PAGE_W - 2, barTop, rx + PAGE_W, textBottom, PAGE_SHADE);
            graphics.fill(rx + PAGE_W - 2, knobY, rx + PAGE_W, knobY + knob, FRAME);
        }
    }

    private int drawDrops(GuiGraphics graphics, BossLadder.Boss boss, int x, int y, int mouseX, int mouseY) {
        List<Drop> drops = DROPS.getOrDefault(boss.id(), List.of());
        int startY = y;
        for (Drop drop : drops) {
            graphics.renderItem(drop.stack(), x, y);
            text(graphics, drop.stack().getHoverName(), x + 19, y + 1, INK, 0.7F);
            String count = drop.min() == drop.max() ? "×" + drop.min() : "×" + drop.min() + "–" + drop.max();
            MutableComponent detail = Component.literal(count);
            if (drop.chance() < 0.999) detail.append("  ").append(Component.translatable("bestiary.ucdm.drops.chance", String.format("%.0f", drop.chance() * 100)));
            if (drop.player()) detail.append("  ").append(Component.translatable("bestiary.ucdm.drops.player"));
            text(graphics, detail, x + 19, y + 9, GREEN, 0.6F);
            y += 19;
        }
        if (drops.isEmpty()) { text(graphics, Component.translatable("bestiary.ucdm.drops.none"), x, y, FADED, 0.7F); y += 10; }
        return y - startY;
    }

    /** Draws the boss as the inventory draws the player, fitted to the frame and turning around. */
    private void drawModel(GuiGraphics graphics, LivingEntity entity, int x, int y, int w, int h, float partial) {
        try {
            float height = Math.max(0.5F, SpecimenPortrait.height(entity)), width = Math.max(0.5F, SpecimenPortrait.width(entity));
            float scale = Math.min((h - 8) / (height * 1.1F), (w - 8) / (width * 1.6F));
            float angle = (minecraft.level.getGameTime() + partial) * 1.2F;
            entity.yBodyRot = 0; entity.yBodyRotO = 0; entity.setYRot(0); entity.yRotO = 0; entity.yHeadRot = 0; entity.yHeadRotO = 0; entity.setXRot(0);
            Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-12)).rotateY((float) Math.toRadians(angle));
            graphics.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
            InventoryScreen.renderEntityInInventory(graphics, x + w / 2F, y + h - 4, scale, new Vector3f(0, 0, 0), pose, null, entity);
            graphics.disableScissor();
        } catch (Exception failure) {
            graphics.disableScissor();
            broken.add(bossKey(entity));
        }
    }
    private static String bossKey(Entity entity) { var boss = BossLadder.of(entity.getType()); return boss == null ? "" : boss.id(); }

    // --- Small pieces ---
    private void stat(GuiGraphics graphics, String key, int value, int x, int y, int color) {
        graphics.fill(x, y + 1, x + 4, y + 7, color);
        text(graphics, Component.translatable("bestiary.ucdm.stat." + key, String.format("%,d", value)), x + 7, y + 1, INK, 0.65F);
    }
    private void text(GuiGraphics graphics, Component text, int x, int y, int color, float scale) {
        graphics.pose().pushPose(); graphics.pose().translate(x, y, 0); graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, color, false); graphics.pose().popPose();
    }
    private void centered(GuiGraphics graphics, Component text, int cx, int y, int color, float scale) {
        scale = Math.min(scale, (PAGE_W - 6) / (float) Math.max(1, font.width(text)));
        text(graphics, text, (int) (cx - font.width(text) * scale / 2), y, color, scale);
    }
    /** Wrapped text from {@code y - offset}, drawn only between {@code y} and {@code bottom}; returns its full height. */
    private int wrapped(GuiGraphics graphics, Component text, int x, int y, int width, int bottom, float scale, int color, int offset) {
        List<FormattedCharSequence> rows = new ArrayList<>();
        for (String paragraph : text.getString().split("\n", -1)) {
            if (paragraph.isEmpty()) { rows.add(FormattedCharSequence.EMPTY); continue; }
            rows.addAll(font.split(Component.literal(paragraph).withStyle(text.getStyle()), (int) (width / scale)));
        }
        float line = 9 * scale + 1;
        for (int i = 0; i < rows.size(); i++) {
            float ry = y + i * line - offset;
            if (ry + line < y - 12 || ry > bottom) continue;
            graphics.pose().pushPose(); graphics.pose().translate(x, ry, 0); graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, rows.get(i), 0, 0, color, false); graphics.pose().popPose();
        }
        return (int) Math.ceil(rows.size() * line);
    }
    private int measure(Component text, int width, float scale) {
        int rows = 0;
        for (String paragraph : text.getString().split("\n", -1))
            rows += paragraph.isEmpty() ? 1 : font.split(Component.literal(paragraph), (int) (width / scale)).size();
        return (int) Math.ceil(rows * (9 * scale + 1));
    }
    private static void padlock(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x + 1, y, x + 5, y + 1, color); graphics.fill(x + 1, y, x + 2, y + 3, color); graphics.fill(x + 4, y, x + 5, y + 3, color);
        graphics.fill(x, y + 3, x + 6, y + 8, color); graphics.fill(x + 2, y + 5, x + 4, y + 6, 0xFF3A2A14);
    }
    private static void check(GuiGraphics graphics, int x, int y) {
        int c = 0xFF2F8B22;
        graphics.fill(x, y + 4, x + 2, y + 6, c); graphics.fill(x + 2, y + 6, x + 4, y + 8, c);
        graphics.fill(x + 4, y + 4, x + 6, y + 6, c); graphics.fill(x + 6, y + 2, x + 8, y + 4, c); graphics.fill(x + 8, y, x + 10, y + 2, c);
    }
    private static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), bl = (int) Mth.lerp(t, a & 255, b & 255);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }
}
