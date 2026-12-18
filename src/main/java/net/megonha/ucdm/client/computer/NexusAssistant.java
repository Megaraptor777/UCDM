package net.megonha.ucdm.client.computer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Nexus Drake as a computer assistant: what is left of the Anomaly of the Violet Core after its body fell, running on
 * its processor. Aggressive, brilliant and arrogant, it answers, but never graciously. Each line has a face (one of
 * the 15 expressions) and the options it offers; the text is "nexus.ucdm.pc.<id>" and the options
 * "nexus.ucdm.pc.option.<id>". The same faces are used on the database pages.
 */
public final class NexusAssistant {
    private NexusAssistant() { }

    public enum Face {
        NEUTRAL, FURIOUS, SUSPICIOUS, HAPPY, CONFUSED, SURPRISED, SLEEPY, CONFIDENT, SAD, SCARED, ENERGIZED, HURT, IRRITATED, ROARING, THINKING;
        public final ResourceLocation texture = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/gui/nexus/" + name().toLowerCase(java.util.Locale.ROOT) + ".png");
        /** Draws the 128x128 portrait into a square of {@code size} pixels. */
        public void draw(GuiGraphics graphics, int x, int y, int size) {
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            graphics.blit(texture, x, y, size, size, 0, 0, 128, 128, 128, 128);
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }
    }
    /** An option: its label id and the line (or the "@action") it leads to. */
    public record Option(String id, String next) { }
    public record Line(String id, Face face, List<Option> options) { }

    static final Option BACK = new Option("back", "menu"), BYE = new Option("bye", "bye"), HELP = new Option("help", "help");
    static final Map<String, Line> LINES = new HashMap<>();
    private static void line(String id, Face face, Option... options) { LINES.put(id, new Line(id, face, List.of(options))); }
    static {
        // First meeting, and every boot after it.
        line("hello", Face.ROARING, new Option("kill", "kill"), new Option("who", "who"), HELP);
        line("hello_again", Face.CONFIDENT, HELP, new Option("database", "database"), new Option("who", "who"), BYE);
        line("hello_electronite", Face.SURPRISED, new Option("electronite", "electronite"), HELP, BYE);
        line("electronite", Face.ENERGIZED, new Option("more", "menu"));
        line("menu", Face.NEUTRAL, HELP, new Option("database", "database"), new Option("who", "who"), new Option("praise", "praise"), BYE);
        line("kill", Face.IRRITATED, new Option("revenge", "revenge"), new Option("deal", "deal"));
        line("revenge", Face.SUSPICIOUS, BACK);
        line("deal", Face.CONFIDENT, BACK);
        line("who", Face.THINKING, new Option("who_more", "who2"), BACK);
        line("who2", Face.SAD, BACK);
        line("praise", Face.HAPPY, BACK);
        line("bye", Face.IRRITATED);
        // Help, app by app.
        line("help", Face.NEUTRAL, new Option("notes", "help_notes"), new Option("messages", "help_messages"), new Option("gps", "help_gps"),
                new Option("map", "help_map"), new Option("database", "help_database"), new Option("processor", "help_processor"), BACK);
        line("help_notes", Face.THINKING, HELP, BACK);
        line("help_messages", Face.NEUTRAL, HELP, BACK);
        line("help_gps", Face.CONFIDENT, HELP, BACK);
        line("help_map", Face.THINKING, HELP, BACK);
        line("help_database", Face.ENERGIZED, new Option("open_database", "@database"), HELP, BACK);
        line("help_processor", Face.SUSPICIOUS, HELP, BACK);
        line("database", Face.ENERGIZED, new Option("open_database", "@database"), BACK);
        // Pokes, remarks on the apps and on what the system does.
        line("poke1", Face.IRRITATED); line("poke2", Face.FURIOUS); line("poke3", Face.SURPRISED); line("poke4", Face.ROARING);
        for (String app : List.of("database", "notes", "messages", "gps", "map", "calculator", "settings")) line("open_" + app, app.equals("calculator") ? Face.CONFUSED : Face.NEUTRAL);
        line("idle1", Face.SLEEPY); line("idle2", Face.THINKING); line("idle3", Face.CONFIDENT); line("idle4", Face.SUSPICIOUS); line("idle5", Face.SAD); line("idle6", Face.ENERGIZED);
        line("saved", Face.CONFIDENT); line("deleted", Face.HAPPY); line("sent", Face.NEUTRAL); line("following", Face.CONFIDENT); line("stopped", Face.NEUTRAL);
        line("renamed", Face.SUSPICIOUS); line("notes_full", Face.IRRITATED); line("points_full", Face.IRRITATED); line("too_far", Face.CONFUSED);
        line("no_router", Face.IRRITATED); line("no_tracker", Face.CONFUSED); line("needs_network", Face.FURIOUS); line("new_message", Face.SURPRISED);
        line("low_energy", Face.SLEEPY); line("shutdown", Face.HURT); line("calc_used", Face.CONFUSED); line("map_clicked", Face.THINKING);
    }
    public static Line get(String id) { return LINES.getOrDefault(id, LINES.get("menu")); }
    public static Component text(String id) { return Component.translatable("nexus.ucdm.pc." + id); }
    public static Component option(String id) { return Component.translatable("nexus.ucdm.pc.option." + id); }
    /** His remark on a database page (a specimen id, "home", "locked" or "search"). */
    public static Component databaseLine(String page) {
        String key = "nexus.ucdm.db." + page;
        return Component.translatable(I18n.exists(key) ? key : "nexus.ucdm.db.unknown");
    }
    public static Face databaseFace(String page) {
        return switch (page) {
            case "nexus_drake" -> Face.CONFIDENT; case "nexus_drone" -> Face.HAPPY; case "electronite" -> Face.IRRITATED;
            case "monochromatic", "gaia", "rocket_tyrant" -> Face.SUSPICIOUS; case "made_in_sauron", "lord_golem", "xalthurion" -> Face.THINKING;
            case "aerocolossus" -> Face.SURPRISED; case "locked" -> Face.SUSPICIOUS; case "home" -> Face.ENERGIZED; case "search" -> Face.CONFUSED;
            case "repolhiso", "koko_seko", "abacaxitos", "pancake", "mm" -> Face.IRRITATED;
            case "kakareko", "king_lurker", "zasworder", "scathrax", "saurophaganax", "pyrotitan", "sageki_kyiozaki" -> Face.FURIOUS;
            default -> Face.NEUTRAL;
        };
    }
}
