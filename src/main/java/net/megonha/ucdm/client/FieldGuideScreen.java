package net.megonha.ucdm.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * The UCDM Field Guide: a leather-bound naturalist's notebook drawn in code as an open two-page spread. The first
 * spread is the index (click a creature to jump to it); then each creature gets its own spread: on the left a still
 * drawing of the real model, its disposition, health, damage, speed class and danger; on the right its behaviour,
 * habitat, diet, abilities, drops and a field tip. Numbers come from the creature's actual attributes.
 * A page fills in as the creature is studied: meeting one gives the drawing, behaviour and habitat; a field camera
 * photo adds the numbers; slaying one adds the diet, abilities, drops and tip. The full dossier lives in the UCDM
 * Foundation database (DatabaseScreen).
 */
public class FieldGuideScreen extends Screen {
    private static final int W = 312, H = 216, PAGE_W = 138, ROW = 17, PER_PAGE = 10;
    private static final int LEATHER = 0xFF2E4A24, LEATHER_DARK = 0xFF1B2C15, PAPER = 0xFFF3E8CC, PAPER_SHADE = 0xFFE4D6B2,
            INK = 0xFF2A1E14, TITLE = 0xFF6A1F12, HEADER = 0xFF3B5A1F, FAINT = 0xFF8A7A5C;
    enum Disposition { PEACEFUL(0xFF4E8F35), NEUTRAL(0xFFC08A1A), HOSTILE(0xFFA82424);
        final int color; Disposition(int color) { this.color = color; } }
    /** One catalogued creature. Its drawing is framed by the model as drawn (measured from the still pose, not the
     *  hitbox): height and length in blocks set the scale, and shiftX/shiftY (blocks) centre the silhouette, since the
     *  tilted view lifts the tail end of a long creature and drops its head end. */
    record Entry(String id, Supplier<? extends EntityType<? extends LivingEntity>> type, Supplier<? extends Item> egg, Disposition disposition,
                 int danger, float height, float length, float shiftX, float shiftY, List<Supplier<? extends Item>> drops) { }
    static final List<Entry> ENTRIES = List.of(
            new Entry("repolhiso", UCDM.REPOLHISO, UCDM.REPOLHISO_EGG, Disposition.PEACEFUL, 0, 1.19F, 1.07F, 0.01F, -0.18F, List.of(UCDM.CABBAGE)),
            new Entry("koko_seko", UCDM.KOKO_SEKO, UCDM.KOKO_SEKO_EGG, Disposition.PEACEFUL, 0, 1.63F, 1.44F, 0.01F, -0.29F, List.of(UCDM.FERTILIZER)),
            new Entry("applenite", net.megonha.ucdm.entity.MonsterUpdate4.APPLENITE, net.megonha.ucdm.entity.MonsterUpdate4.APPLENITE_EGG, Disposition.PEACEFUL, 0, 1.89F, 1.41F, 0.02F, -0.27F, List.of(() -> Items.APPLE)),
            new Entry("beterabix", net.megonha.ucdm.entity.MonsterUpdate4.BETERABIX, net.megonha.ucdm.entity.MonsterUpdate4.BETERABIX_EGG, Disposition.NEUTRAL, 1, 2.33F, 1.36F, 0.04F, -0.3F, List.of(() -> Items.BEETROOT)),
            new Entry("abacaxitos", UCDM.ABACAXITOS, UCDM.ABACAXITOS_EGG, Disposition.NEUTRAL, 2, 3.45F, 1.89F, 0.03F, -0.46F, List.of(UCDM.PINEAPPLE)),
            new Entry("sukito", UCDM.SUKITO, UCDM.SUKITO_EGG, Disposition.HOSTILE, 2, 2.5F, 1.7F, 0F, 0F, List.of(UCDM.ORANGE, UCDM.ORANGE_JUICE, () -> Items.SUGAR, () -> Items.ICE)),
            new Entry("jumpy_lurker", UCDM.JUMPY_LURKER, UCDM.JUMPY_LURKER_EGG, Disposition.HOSTILE, 3, 1.7F, 2.87F, 0.02F, -0.15F,
                    List.of(() -> Items.STRING, () -> Items.LEATHER, () -> Items.ROTTEN_FLESH, UCDM.JUMPY_LURKER_TENDON)),
            new Entry("chupacabra", UCDM.CHUPACABRA, UCDM.CHUPACABRA_EGG, Disposition.HOSTILE, 3, 2.75F, 3.7F, 0.1F, -0.25F,
                    List.of(() -> Items.ROTTEN_FLESH, () -> Items.BONE, UCDM.CHUPACABRA_FANG)),
            new Entry("arvoris", net.megonha.ucdm.entity.MonsterUpdate3.ARVORIS, net.megonha.ucdm.entity.MonsterUpdate3.ARVORIS_EGG, Disposition.HOSTILE, 3, 2.33F, 2.2F, 0.04F, -0.3F,
                    List.of(() -> Items.ROTTEN_FLESH, () -> Items.BONE, () -> Items.OAK_SAPLING)),
            new Entry("mm", net.megonha.ucdm.entity.MonsterUpdate3.MM, net.megonha.ucdm.entity.MonsterUpdate3.MM_EGG, Disposition.HOSTILE, 3, 3.88F, 3.17F, 0.03F, -0.52F, List.of(() -> Items.SUGAR, net.megonha.ucdm.entity.MonsterUpdate3.CHEWING_GUM, () -> Items.HONEY_BOTTLE)),
            new Entry("pancake", UCDM.PANCAKE_MONSTER, UCDM.PANCAKE_EGG, Disposition.HOSTILE, 3, 5.57F, 3.85F, -0F, -0.79F, List.of(UCDM.PANCAKE, () -> Items.SUGAR)),
            new Entry("terrashark", net.megonha.ucdm.entity.MonsterUpdate3.TERRASHARK, net.megonha.ucdm.entity.MonsterUpdate3.TERRASHARK_EGG, Disposition.HOSTILE, 3, 3.2F, 6.25F, -0.1F, -0.36F,
                    List.of(UCDM.DIAMOND_FRAGMENT, () -> Items.COD, () -> Items.SALMON, () -> Items.DIAMOND)),
            new Entry("speedon", net.megonha.ucdm.entity.MonsterUpdate4.SPEEDON, net.megonha.ucdm.entity.MonsterUpdate4.SPEEDON_EGG, Disposition.HOSTILE, 3, 2.62F, 4.53F, -0.26F, -0.3F,
                    List.of(UCDM.SPEEDON_PLUME, () -> Items.GLOWSTONE_DUST, () -> Items.BONE, net.megonha.ucdm.material.Materials.LIGHTNING_SHARD)),
            new Entry("harker", UCDM.HARKER, UCDM.HARKER_EGG, Disposition.HOSTILE, 4, 2.2F, 3F, 0.15F, -0.25F,
                    List.of(UCDM.ALPHA_FANG, () -> Items.BONE, () -> Items.LEATHER, () -> Items.ROTTEN_FLESH)),
            new Entry("flighter", net.megonha.ucdm.entity.MonsterUpdate3.FLIGHTER, net.megonha.ucdm.entity.MonsterUpdate3.FLIGHTER_EGG, Disposition.HOSTILE, 4, 2.43F, 5.59F, 0.1F, -0.7F,
                    List.of(() -> Items.ROTTEN_FLESH, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate3.WING_FRAGMENT)),
            new Entry("snakarrot", net.megonha.ucdm.entity.MonsterUpdate5.SNAKARROT, net.megonha.ucdm.entity.MonsterUpdate5.SNAKARROT_EGG, Disposition.HOSTILE, 4, 6.1F, 5F, 1.1F, -0.5F, List.of(UCDM.SNAKARROT_GREENS, () -> Items.CARROT)),
            new Entry("bananosaurus", net.megonha.ucdm.entity.MonsterUpdate3.BANANOSAURUS, net.megonha.ucdm.entity.MonsterUpdate3.BANANOSAURUS_EGG, Disposition.NEUTRAL, 4, 6.52F, 11.77F, 0F, -0.6F,
                    List.of(net.megonha.ucdm.entity.MonsterUpdate3.BANANA, net.megonha.ucdm.entity.MonsterUpdate3.BANANA_SAPLING_ITEM, UCDM.SAIL_SPINE)),
            new Entry("morangoceratops", net.megonha.ucdm.entity.MonsterUpdate5.MORANGOCERATOPS, net.megonha.ucdm.entity.MonsterUpdate5.MORANGOCERATOPS_EGG, Disposition.NEUTRAL, 4, 5.5F, 8.15F, 0.29F, -0.87F, List.of(net.megonha.ucdm.entity.MonsterUpdate5.STRAWBERRY)),
            new Entry("killer_kazuo", net.megonha.ucdm.entity.MonsterUpdate4.KILLER_KAZUO, net.megonha.ucdm.entity.MonsterUpdate4.KILLER_KAZUO_EGG, Disposition.HOSTILE, 4, 5.38F, 5.55F, 0.03F, -0.49F,
                    List.of(() -> Items.LEATHER, net.megonha.ucdm.entity.MonsterUpdate3.BANANA, () -> Items.BEEF, net.megonha.ucdm.entity.MonsterUpdate4.KAZUO_TENDON)),
            new Entry("pipimentox", net.megonha.ucdm.entity.MonsterUpdate5.PIPIMENTOX, net.megonha.ucdm.entity.MonsterUpdate5.PIPIMENTOX_EGG, Disposition.HOSTILE, 4, 7.3F, 5.04F, -0.39F, -0.77F, List.of(net.megonha.ucdm.entity.MonsterUpdate5.PEPPER)),
            new Entry("anker", net.megonha.ucdm.entity.MonsterUpdate6.ANKER, net.megonha.ucdm.entity.MonsterUpdate6.ANKER_EGG, Disposition.NEUTRAL, 5, 8.02F, 10.41F, 0.86F, -0.78F, List.of(() -> Items.BEEF, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate6.CLUB_FRAGMENT)),
            new Entry("stonestake", net.megonha.ucdm.entity.MonsterUpdate6.STONESTAKE, net.megonha.ucdm.entity.MonsterUpdate6.STONESTAKE_EGG, Disposition.HOSTILE, 5, 4.51F, 6.41F, -0.4F, -0.77F, List.of(() -> Items.COBBLESTONE, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate6.HORN_SHARD)),
            new Entry("bogaras", UCDM.BOGARAS, UCDM.BOGARAS_EGG, Disposition.HOSTILE, 5, 4.1F, 5.8F, 0.02F, -0.43F, List.of(() -> Items.COD, () -> Items.KELP, UCDM.BOGARAS_SCALE, net.megonha.ucdm.item.FlippersItem.MEMBRANE)),
            new Entry("arkarnis", net.megonha.ucdm.entity.MonsterUpdate3.ARKARNIS, net.megonha.ucdm.entity.MonsterUpdate3.ARKARNIS_EGG, Disposition.HOSTILE, 5, 5.93F, 5.4F, 0.42F, -0.73F,
                    List.of(() -> Items.ROTTEN_FLESH, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate3.ARKARNIS_HIDE, net.megonha.ucdm.arsenal.Arsenal.ARKARNIS_CLAW)),
            new Entry("grim_lurker", UCDM.GRIM_LURKER, UCDM.GRIM_LURKER_EGG, Disposition.HOSTILE, 5, 4.02F, 6.07F, 0.1F, -0.6F,
                    List.of(() -> Items.STRING, () -> Items.LEATHER, () -> Items.ROTTEN_FLESH, net.megonha.ucdm.entity.MonsterUpdate3.LURKER_HIDE)),
            new Entry("mogger", net.megonha.ucdm.entity.MonsterUpdate7.MOGGER, net.megonha.ucdm.entity.MonsterUpdate7.MOGGER_EGG, Disposition.HOSTILE, 2, 1.6F, 1.7F, 0F, 0.02F, List.of(() -> Items.ICE, () -> Items.SNOWBALL, net.megonha.ucdm.entity.MonsterUpdate7.ICE_DUST)),
            new Entry("megaloraptor", net.megonha.ucdm.entity.MonsterUpdate7.MEGALORAPTOR, net.megonha.ucdm.entity.MonsterUpdate7.MEGALORAPTOR_EGG, Disposition.HOSTILE, 3, 2.4F, 4.7F, -0.2F, -0.25F, List.of(() -> Items.BEEF, () -> Items.BONE, net.megonha.ucdm.material.Materials.MEGANIUM)),
            new Entry("ultravenator", net.megonha.ucdm.entity.MonsterUpdate7.ULTRAVENATOR, net.megonha.ucdm.entity.MonsterUpdate7.ULTRAVENATOR_EGG, Disposition.HOSTILE, 5, 3.12F, 6.1F, -0.26F, -0.32F, List.of(() -> Items.BEEF, () -> Items.BONE, net.megonha.ucdm.material.Materials.MEGANIUM)),
            new Entry("boongalong", net.megonha.ucdm.entity.MonsterUpdate7.BOONGALONG, net.megonha.ucdm.entity.MonsterUpdate7.BOONGALONG_EGG, Disposition.HOSTILE, 3, 2.7F, 4.6F, 0.1F, -0.3F, List.of(() -> Items.FIRE_CHARGE, net.megonha.ucdm.entity.MonsterUpdate7.BOONGALONG_SCALE)),
            new Entry("berinkong", net.megonha.ucdm.entity.MonsterUpdate7.BERINKONG, net.megonha.ucdm.entity.MonsterUpdate7.BERINKONG_EGG, Disposition.HOSTILE, 4, 6.48F, 5.1F, 0.02F, -0.45F, List.of(() -> Items.LEATHER, net.megonha.ucdm.entity.MonsterUpdate3.BANANA, () -> Items.BEEF, net.megonha.ucdm.entity.MonsterUpdate7.PURPLE_YEAST)),
            new Entry("fire_lurker", net.megonha.ucdm.entity.MonsterUpdate7.FIRE_LURKER, net.megonha.ucdm.entity.MonsterUpdate7.FIRE_LURKER_EGG, Disposition.HOSTILE, 5, 4.24F, 5.65F, 0.08F, -0.65F, List.of(() -> Items.LEATHER, () -> Items.BLAZE_POWDER, () -> Items.COOKED_BEEF)),
            new Entry("ice_lurker", net.megonha.ucdm.entity.MonsterUpdate7.ICE_LURKER, net.megonha.ucdm.entity.MonsterUpdate7.ICE_LURKER_EGG, Disposition.HOSTILE, 5, 3.86F, 5.13F, 0.28F, -0.59F, List.of(() -> Items.ICE, () -> Items.SNOWBALL, net.megonha.ucdm.entity.MonsterUpdate7.FROZEN_SCALE)),
            new Entry("stegas", net.megonha.ucdm.entity.MonsterUpdate8.STEGAS, net.megonha.ucdm.entity.MonsterUpdate8.STEGAS_EGG, Disposition.NEUTRAL, 5, 6.3F, 12.6F, 0.3F, -0.5F, List.of(net.megonha.ucdm.entity.MonsterUpdate8.STEGAS_MEAT, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate8.STEGAS_PLATE_FRAGMENT)),
            new Entry("sauronyx", net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX, net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_EGG, Disposition.HOSTILE, 5, 9.1F, 15.8F, 0.1F, -0.3F,
                    List.of(net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_SCALE_ITEM, net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_TOOTH, () -> Items.BONE, () -> Items.BEEF)),
            new Entry("rusted", net.megonha.ucdm.entity.MonsterUpdate8.RUSTED, net.megonha.ucdm.entity.MonsterUpdate8.RUSTED_EGG, Disposition.HOSTILE, 5, 9.1F, 15.8F, 0.1F, -0.3F,
                    List.of(net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_SCALE_ITEM, net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_TOOTH, () -> Items.BONE, () -> Items.BEEF)),
            new Entry("shogalla", net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA, net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA_EGG, Disposition.HOSTILE, 6, 15.07F, 13.3F, 0.54F, -2.32F,
                    List.of(net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA_SCALE_ITEM, net.megonha.ucdm.entity.MonsterUpdate8.FIRE_GLAND, net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA_STEAK, () -> Items.MAGMA_BLOCK, () -> Items.OBSIDIAN)),
            new Entry("ulliemurus", net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS, net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS_EGG, Disposition.NEUTRAL, 6, 16.4F, 11.74F, 0.09F, -1.05F, List.of(net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS_SCALE_ITEM, net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS_MEAT, () -> Items.BONE)),
            new Entry("lushzard", net.megonha.ucdm.entity.MonsterUpdate11.LUSHZARD, net.megonha.ucdm.entity.MonsterUpdate11.LUSHZARD_EGG, Disposition.NEUTRAL, 1, 1.72F, 1.17F, 0.12F, -0.22F, List.of(() -> Items.MOSS_BLOCK, () -> Items.BEEF, () -> Items.COBBLED_DEEPSLATE)),
            new Entry("gigahorn", net.megonha.ucdm.entity.MonsterUpdate11.GIGAHORN, net.megonha.ucdm.entity.MonsterUpdate11.GIGAHORN_EGG, Disposition.NEUTRAL, 3, 1.81F, 1.67F, 0.08F, -0.26F, List.of(net.megonha.ucdm.entity.MonsterUpdate11.PURPLE_CHITIN, net.megonha.ucdm.entity.MonsterUpdate11.GIGAHORN_HORN, () -> Items.BONE)),
            new Entry("tattletoad", net.megonha.ucdm.entity.MonsterUpdate11.TATTLETOAD, net.megonha.ucdm.entity.MonsterUpdate11.TATTLETOAD_EGG, Disposition.NEUTRAL, 3, 2.74F, 1.57F, 0.05F, -0.37F, List.of(() -> Items.SUGAR_CANE, () -> Items.LILY_PAD, () -> Items.SLIME_BALL)),
            new Entry("turcrab", net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB, net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB_EGG, Disposition.NEUTRAL, 4, 2.0F, 3.4F, -0.06F, -0.23F, List.of(net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB_CARAPACE, net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB_MEAT, () -> Items.SEAGRASS, () -> Items.SEA_PICKLE)),
            new Entry("terrachio", net.megonha.ucdm.entity.MonsterUpdate11.TERRACHIO, net.megonha.ucdm.entity.MonsterUpdate11.TERRACHIO_EGG, Disposition.HOSTILE, 4, 3.33F, 4.74F, -0.20F, -0.45F, List.of(() -> Items.CLAY_BALL, () -> Items.DIRT, () -> Items.IRON_INGOT)),
            new Entry("giga_lurker", net.megonha.ucdm.entity.MonsterUpdate4.GIGA_LURKER, net.megonha.ucdm.entity.MonsterUpdate4.GIGA_LURKER_EGG, Disposition.HOSTILE, 6, 10.46F, 17.24F, 0.25F, -1.2F,
                    List.of(net.megonha.ucdm.entity.MonsterUpdate3.LURKER_HIDE, net.megonha.ucdm.entity.MonsterUpdate4.VENOM_GLAND, net.megonha.ucdm.entity.MonsterUpdate4.GIGA_LURKER_HORN, () -> Items.STRING, () -> Items.LEATHER, () -> Items.ROTTEN_FLESH)));
    /** Sections of the right page, and whether each needs a kill to be read. */
    private static final String[] SECTIONS = {"behavior", "habitat", "diet", "abilities"};
    private static final boolean[] NEEDS_KILL = {false, false, true, true};

    private final Map<EntityType<?>, LivingEntity> models = new HashMap<>();
    private int page;
    private PageButton forward, back;

    public FieldGuideScreen() { super(Component.translatable("field_guide.ucdm.title")); }
    public static void open() { Minecraft.getInstance().setScreen(new FieldGuideScreen()); }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    /** The index takes the first spread (intro on the left, ten creatures on the right) and, past ten, more spreads of twenty. */
    private static int indexSpreads() { return 1 + (Math.max(0, ENTRIES.size() - PER_PAGE) + 2 * PER_PAGE - 1) / (2 * PER_PAGE); }
    private int pages() { return unlocked().size() + indexSpreads(); }
    static boolean known(Entry entry) { return FieldGuideToast.KNOWN.contains(entry.id()); }
    static boolean photographed(Entry entry) { return FieldGuideToast.PHOTOGRAPHED.contains(entry.id()); }
    static boolean killed(Entry entry) { return FieldGuideToast.KILLED.contains(entry.id()); }
    /** Only creatures the player has met in person get a page; the rest stay "???" in the index. */
    private static List<Entry> unlocked() { return ENTRIES.stream().filter(FieldGuideScreen::known).toList(); }

    @Override protected void init() {
        forward = addRenderableWidget(new PageButton(left() + W - 34, top() + H - 18, true, b -> turn(1), true));
        back = addRenderableWidget(new PageButton(left() + 10, top() + H - 18, false, b -> turn(-1), true));
        updateButtons();
    }
    private void turn(int by) { goTo(page + by); }
    private void goTo(int target) { page = Mth.clamp(target, 0, pages() - 1); updateButtons(); }
    private void updateButtons() { forward.visible = page < pages() - 1; back.visible = page > 0; }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_RIGHT) { turn(1); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_LEFT) { turn(-1); return true; }
        if (key == GLFW.GLFW_KEY_HOME) { goTo(0); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean isPauseScreen() { return false; }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && page < indexSpreads()) {
            int index = indexEntryAt(mouseX, mouseY);
            if (index >= 0 && known(ENTRIES.get(index))) { goTo(unlocked().indexOf(ENTRIES.get(index)) + indexSpreads()); return true; }
        }
        if (button == 0 && page >= indexSpreads() && overBackLink(mouseX, mouseY)) { goTo(0); return true; }
        return super.mouseClicked(mouseX, mouseY, button);
    }
    private int rightX() { return left() + W / 2 + 9; }
    private int leftX() { return left() + 11; }
    /** The index rows shown on this spread: {entry, x, y}. */
    private List<int[]> indexSlots() {
        List<int[]> slots = new java.util.ArrayList<>();
        int first = page == 0 ? 0 : PER_PAGE + (page - 1) * 2 * PER_PAGE;
        int[] columns = page == 0 ? new int[]{rightX()} : new int[]{leftX(), rightX()};
        int i = first;
        for (int column : columns)
            for (int row = 0; row < PER_PAGE && i < ENTRIES.size(); row++, i++) slots.add(new int[]{i, column, top() + 30 + row * ROW});
        return slots;
    }
    private int indexEntryAt(double mouseX, double mouseY) {
        for (int[] slot : indexSlots())
            if (mouseX >= slot[1] - 2 && mouseX < slot[1] + PAGE_W && mouseY >= slot[2] - 1 && mouseY < slot[2] + ROW - 1) return slot[0];
        return -1;
    }
    private boolean overBackLink(double mouseX, double mouseY) {
        int x = rightX() + PAGE_W - font.width(Component.translatable("field_guide.ucdm.back")) - 2, y = top() + 9;
        return mouseX >= x - 2 && mouseX <= rightX() + PAGE_W && mouseY >= y - 2 && mouseY <= y + 10;
    }

    // --- drawing ---
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int x = left(), y = top();
        // Leather cover peeking around the pages, with stitched-looking corners.
        g.fill(x - 7, y - 7, x + W + 7, y + H + 7, LEATHER_DARK);
        g.fill(x - 6, y - 6, x + W + 6, y + H + 6, LEATHER);
        for (int[] c : new int[][]{{x - 6, y - 6}, {x + W - 2, y - 6}, {x - 6, y + H - 2}, {x + W - 2, y + H - 2}}) g.fill(c[0], c[1], c[0] + 8, c[1] + 8, 0xFFB58B3A);
        // Two pages, slightly shaded toward the spine.
        g.fill(x, y, x + W / 2 - 1, y + H, PAPER);
        g.fill(x + W / 2 + 1, y, x + W, y + H, PAPER);
        g.fillGradient(x + W / 2 - 14, y, x + W / 2 - 1, y + H, 0x00000000, 0x30553D1A);
        g.fillGradient(x + W / 2 + 1, y, x + W / 2 + 14, y + H, 0x30553D1A, 0x00000000);
        g.fill(x + W / 2 - 1, y, x + W / 2 + 1, y + H, 0xFF6B5532);
        g.fill(x, y + H - 2, x + W, y + H, PAPER_SHADE);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        Component number = Component.literal((page + 1) + " / " + pages());
        g.drawString(font, number, left() + W / 2 - font.width(number) / 2, top() + H - 13, FAINT, false);
        List<Entry> unlocked = unlocked();
        if (page < indexSpreads() || page - indexSpreads() >= unlocked.size()) renderIndex(g, mouseX, mouseY);
        else renderCreature(g, unlocked.get(page - indexSpreads()), mouseX, mouseY);
    }

    private void renderIndex(GuiGraphics g, int mouseX, int mouseY) {
        int x = leftX(), y = top() + 12;
        if (page > 0) {   // the index continues: a heading on each page
            for (int column : new int[]{leftX(), rightX()}) {
                g.drawString(font, Component.translatable("field_guide.ucdm.index").withStyle(ChatFormatting.BOLD), column, y, HEADER, false);
                drawSmall(g, Component.translatable("field_guide.ucdm.index_more").withStyle(ChatFormatting.ITALIC), column, y + 10, FAINT);
            }
            indexRows(g, mouseX, mouseY);
            return;
        }
        Component title = Component.translatable("field_guide.ucdm.title");
        g.pose().pushPose(); g.pose().translate(x + PAGE_W / 2F, y, 0); g.pose().scale(1.25F, 1.25F, 1);
        g.drawString(font, title, -font.width(title) / 2, 0, TITLE, false);
        g.pose().popPose();
        Component subtitle = Component.translatable("field_guide.ucdm.subtitle").withStyle(ChatFormatting.ITALIC);
        drawSmallCentered(g, subtitle, x + PAGE_W / 2, y + 16, FAINT);
        g.fill(x + 10, y + 26, x + PAGE_W - 10, y + 27, 0x60553D1A);
        paragraph(g, Component.translatable("field_guide.ucdm.intro"), x, y + 32, top() + H - 18, 0.75F, INK);

        int rx = rightX(), ry = top() + 12;
        Component heading = Component.translatable("field_guide.ucdm.index").withStyle(ChatFormatting.BOLD);
        g.drawString(font, heading, rx, ry, HEADER, false);
        // The count goes beside the heading when there is room, otherwise on its own line under it, never over it.
        Component count = Component.literal(unlocked().size() + "/" + ENTRIES.size());
        if (font.width(heading) + font.width(count) + 8 <= PAGE_W) g.drawString(font, count, rx + PAGE_W - font.width(count) - 2, ry, FAINT, false);
        else drawSmall(g, count, rx + PAGE_W - (int) (font.width(count) * 0.75F) - 2, ry + 10, FAINT);
        indexRows(g, mouseX, mouseY);
    }

    private void indexRows(GuiGraphics g, int mouseX, int mouseY) {
        int hovered = indexEntryAt(mouseX, mouseY);
        for (int[] slot : indexSlots()) {
            int i = slot[0], rx = slot[1], ey = slot[2];
            Entry entry = ENTRIES.get(i);
            if (!known(entry)) {
                // Not met yet: a blank plate in place of the egg, and no name.
                g.fill(rx, ey, rx + 16, ey + 16, 0xFFB9A986);
                g.fill(rx + 1, ey + 1, rx + 15, ey + 15, PAPER_SHADE);
                g.drawString(font, "?", rx + 6, ey + 4, FAINT, false);
                g.drawString(font, Component.translatable("field_guide.ucdm.unknown"), rx + 20, ey - 1, FAINT, false);
                drawSmall(g, Component.translatable("field_guide.ucdm.undiscovered").withStyle(ChatFormatting.ITALIC), rx + 20, ey + 8, FAINT);
                continue;
            }
            if (i == hovered) g.fill(rx - 2, ey - 1, rx + PAGE_W, ey + ROW - 1, 0x22553D1A);
            g.renderItem(new ItemStack(entry.egg().get()), rx, ey);
            // Met, photographed, slain: one dot each, so it is clear which pages still have blanks.
            boolean[] steps = {true, photographed(entry), killed(entry)};
            for (int step = 0; step < 3; step++) {
                int px = rx + PAGE_W - 16 + step * 5;
                g.fill(px, ey + 1, px + 4, ey + 5, 0xFF6B5532);
                g.fill(px + 1, ey + 2, px + 3, ey + 4, steps[step] ? 0xFF4E8F35 : PAPER_SHADE);
            }
            g.drawString(font, Component.translatable("entity.ucdm." + entry.id()), rx + 20, ey - 1, i == hovered ? TITLE : INK, false);
            Component detail = Component.translatable("field_guide.ucdm.disposition." + entry.disposition().name().toLowerCase())
                    .append(" · ").append(Component.translatable("field_guide.ucdm.speed." + speedClass(entry)));
            drawSmall(g, detail, rx + 20, ey + 8, entry.disposition().color);
        }
    }

    private void renderCreature(GuiGraphics g, Entry entry, int mouseX, int mouseY) {
        int x = leftX(), y = top() + 9;
        Component name = Component.translatable("entity.ucdm." + entry.id());
        g.pose().pushPose(); g.pose().translate(x + PAGE_W / 2F, y, 0); g.pose().scale(1.3F, 1.3F, 1);
        g.drawString(font, name, -font.width(name) / 2, 0, TITLE, false);
        g.pose().popPose();
        drawSmallCentered(g, Component.translatable("field_guide.ucdm." + entry.id() + ".latin").withStyle(ChatFormatting.ITALIC), x + PAGE_W / 2, y + 14, FAINT);

        // The drawing: a framed vignette with the still model inside.
        int bx = x + 4, by = top() + 32, bw = PAGE_W - 8, bh = 82;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0x50553D1A);
        g.fill(bx, by, bx + bw, by + bh, 0xFFEBDDB9);
        g.fillGradient(bx, by + bh - 22, bx + bw, by + bh, 0x00000000, 0x22553D1A);
        drawModel(g, entry, bx, by, bw, bh);

        // Disposition chip and the numbers.
        Component disposition = Component.translatable("field_guide.ucdm.disposition." + entry.disposition().name().toLowerCase());
        int chipW = (int) (font.width(disposition) * 0.75F) + 8, cy = by + bh + 5;
        g.fill(x + PAGE_W / 2 - chipW / 2, cy, x + PAGE_W / 2 + chipW / 2, cy + 9, entry.disposition().color);
        drawSmallCentered(g, disposition, x + PAGE_W / 2, cy + 2, 0xFFFFFFFF);

        int sy = cy + 14;
        if (!photographed(entry)) {
            locked(g, Component.translatable("field_guide.ucdm.locked.photo"), x + 4, sy + 4, PAGE_W - 8, 42);
        } else stats(g, entry, x, sy);

        // Right page: what it does, where it lives, what it eats, what it can do, what it leaves and a tip.
        int rx = rightX(), ry = top() + 9, bottom = top() + H - 16;
        Component backLink = Component.translatable("field_guide.ucdm.back");
        boolean overBack = overBackLink(mouseX, mouseY);
        g.drawString(font, backLink, rx + PAGE_W - font.width(backLink), ry, overBack ? TITLE : FAINT, false);
        progress(g, entry, rx, ry + 1);
        ry += 12;
        boolean slain = killed(entry);
        for (int i = 0; i < SECTIONS.length; i++) {
            String section = SECTIONS[i];
            if (ry > bottom - 12) break;
            boolean blank = NEEDS_KILL[i] && !slain;
            g.drawString(font, Component.translatable("field_guide.ucdm.section." + section).withStyle(ChatFormatting.BOLD), rx, ry, HEADER, false);
            Component text = blank ? Component.translatable("field_guide.ucdm.locked.kill").withStyle(ChatFormatting.ITALIC)
                    : Component.translatable("field_guide.ucdm." + entry.id() + "." + section);
            ry = paragraph(g, text, rx, ry + 10, bottom - 30, 0.65F, blank ? FAINT : INK) + 3;
        }
        g.drawString(font, Component.translatable("field_guide.ucdm.section.drops").withStyle(ChatFormatting.BOLD), rx, ry, HEADER, false);
        if (!slain) {
            paragraph(g, Component.translatable("field_guide.ucdm.locked.kill").withStyle(ChatFormatting.ITALIC), rx, ry + 10, bottom, 0.65F, FAINT);
            return;
        }
        ItemStack hoveredDrop = ItemStack.EMPTY;
        int ix = rx;
        for (Supplier<? extends Item> drop : entry.drops()) {
            ItemStack stack = new ItemStack(drop.get());
            g.renderItem(stack, ix, ry + 9);
            if (mouseX >= ix && mouseX < ix + 16 && mouseY >= ry + 9 && mouseY < ry + 25) hoveredDrop = stack;
            ix += 18;
        }
        paragraph(g, Component.translatable("field_guide.ucdm." + entry.id() + ".tip").withStyle(ChatFormatting.ITALIC), ix + 2, ry + 10, bottom, 0.6F, FAINT, rx + PAGE_W - ix - 2);
        if (!hoveredDrop.isEmpty()) g.renderTooltip(font, hoveredDrop, mouseX, mouseY);
    }

    /** Health, damage, speed and danger: written down once the creature has been photographed. */
    private void stats(GuiGraphics g, Entry entry, int x, int sy) {
        AttributeSupplier attributes = DefaultAttributes.getSupplier(entry.type().get());
        double health = value(attributes, Attributes.MAX_HEALTH), damage = value(attributes, Attributes.ATTACK_DAMAGE);
        stat(g, x, sy, "health", Component.translatable("field_guide.ucdm.health_value", format(health), format(health / 2)));
        stat(g, x, sy + 10, "damage", damage > 0 ? Component.literal(format(damage)) : Component.translatable("field_guide.ucdm.harmless"));
        String speedClass = speedClass(entry);
        stat(g, x, sy + 20, "speed", Component.translatable("field_guide.ucdm.speed." + speedClass));
        // The gauges sit on their own line under the values, so long words like "Muito rápido" never cover them.
        int level = switch (speedClass) { case "slow" -> 1; case "fast" -> 2; case "very_fast" -> 3; default -> 4; };
        pips(g, x + 62, sy + 30, level, 4, 0xFF3B7A9A);
        stat(g, x, sy + 40, "danger", Component.empty());
        pips(g, x + 62, sy + 41, entry.danger(), 5, 0xFFA82424);
    }

    /** "Met, photographed, slain" ticks under the page header. */
    private void progress(GuiGraphics g, Entry entry, int x, int y) {
        boolean[] steps = {true, photographed(entry), killed(entry)};
        String[] keys = {"met", "photographed", "killed"};
        for (int i = 0; i < 3; i++) {
            Component step = Component.literal(steps[i] ? "✔ " : "✘ ").append(Component.translatable("field_guide.ucdm.step." + keys[i]));
            drawSmall(g, step, x, y, steps[i] ? 0xFF4E8F35 : FAINT);
            x += (int) (font.width(step) * 0.75F) + 4;
        }
    }

    /** A dashed blank where a part of the page has not been filled in yet. */
    private void locked(GuiGraphics g, Component text, int x, int y, int w, int h) {
        for (int i = 0; i < w; i += 4) { g.fill(x + i, y, x + i + 2, y + 1, 0x80553D1A); g.fill(x + i, y + h, x + i + 2, y + h + 1, 0x80553D1A); }
        for (int i = 0; i < h; i += 4) { g.fill(x, y + i, x + 1, y + i + 2, 0x80553D1A); g.fill(x + w, y + i, x + w + 1, y + i + 2, 0x80553D1A); }
        paragraph(g, text.copy().withStyle(ChatFormatting.ITALIC), x + 5, y + 8, y + h, 0.7F, FAINT, w - 10);
    }

    private void drawModel(GuiGraphics g, Entry entry, int bx, int by, int bw, int bh) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        LivingEntity model = models.computeIfAbsent(entry.type().get(), type -> (LivingEntity) type.create(minecraft.level));
        if (model == null) return;
        // A still three-quarter view, scaled so the whole creature fits its frame.
        float scale = Math.min((bh - 12) / entry.height(), (bw - 10) / (entry.length() * 0.85F));
        float yaw = 145;
        model.yBodyRot = yaw; model.yBodyRotO = yaw; model.setYRot(yaw); model.yRotO = yaw;
        model.yHeadRot = yaw; model.yHeadRotO = yaw; model.setXRot(0); model.xRotO = 0;
        Quaternionf pose = new Quaternionf().rotateZ(Mth.PI).mul(new Quaternionf().rotateX(-12 * Mth.DEG_TO_RAD));
        g.enableScissor(bx, by, bx + bw, by + bh);
        InventoryScreen.renderEntityInInventory(g, bx + bw / 2F, by + bh / 2F + 2, scale, new Vector3f(entry.shiftX(), entry.height() / 2 + entry.shiftY(), 0), pose, null, model);
        g.disableScissor();
    }

    private static double value(AttributeSupplier attributes, Holder<Attribute> attribute) {
        return attributes.hasAttribute(attribute) ? attributes.getBaseValue(attribute) : 0;
    }
    /** Lento, rápido, muito rápido or supersônico, from the creature's movement speed attribute. */
    static String speedClass(Entry entry) {
        double speed = value(DefaultAttributes.getSupplier(entry.type().get()), Attributes.MOVEMENT_SPEED);
        return speed < 0.32 ? "slow" : speed < 0.40 ? "fast" : speed < 0.45 ? "very_fast" : "supersonic";
    }
    private static String format(double value) { return value == Math.floor(value) ? String.valueOf((int) value) : String.valueOf(value); }

    private void stat(GuiGraphics g, int x, int y, String key, Component value) {
        g.drawString(font, Component.translatable("field_guide.ucdm.stat." + key), x + 2, y, HEADER, false);
        g.drawString(font, value, x + 62, y, INK, false);
    }
    private static void pips(GuiGraphics g, int x, int y, int filled, int total, int color) {
        for (int i = 0; i < total; i++) {
            g.fill(x + i * 6, y, x + i * 6 + 5, y + 6, 0xFF6B5532);
            g.fill(x + i * 6 + 1, y + 1, x + i * 6 + 4, y + 5, i < filled ? color : 0xFFE4D6B2);
        }
    }
    private void drawSmall(GuiGraphics g, Component text, int x, int y, int color) {
        g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }
    private void drawSmallCentered(GuiGraphics g, Component text, int centre, int y, int color) {
        drawSmall(g, text, centre - (int) (font.width(text) * 0.75F / 2), y, color);
    }
    private int paragraph(GuiGraphics g, Component text, int x, int top, int bottom, float size, int color) {
        return paragraph(g, text, x, top, bottom, size, color, PAGE_W);
    }
    /** Small handwriting wrapped to the given width; returns the y just below the last line drawn. */
    private int paragraph(GuiGraphics g, Component text, int x, int top, int bottom, float size, int color, int width) {
        g.pose().pushPose();
        g.pose().translate(x, top, 0); g.pose().scale(size, size, 1);
        int line = 0;
        for (FormattedCharSequence row : font.split(text, (int) (width / size))) {
            if (top + (line + 1) * 9 * size > bottom) break;
            g.drawString(font, row, 0, line++ * 9, color, false);
        }
        g.pose().popPose();
        return top + (int) Math.ceil(line * 9 * size);
    }
}
