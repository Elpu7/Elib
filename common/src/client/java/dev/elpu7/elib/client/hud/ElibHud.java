package dev.elpu7.elib.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Client-side overlays shared by Fabric, Quilt and NeoForge. Elements run
 * after the vanilla HUD and before Minecraft extracts the screen above it.
 */
public final class ElibHud {
    private static final Map<Identifier, Entry> ENTRIES = new HashMap<>();
    private static final Context CONTEXT = new Context();
    private static volatile List<Entry> ordered = List.of();

    private ElibHud() {
    }

    /**
     * Registers or replaces a HUD element. Lower orders draw first. Ties
     * are resolved by namespace, then by path, in lexicographic order.
     * Registry changes made during rendering take effect on the next frame.
     *
     * @param id namespaced element ID
     * @param order draw order
     * @param visible condition evaluated on the client during HUD extraction
     * @param draw draws the element into the current GUI render state
     */
    public static synchronized void register(Identifier id, int order, Predicate<Context> visible,
                                             Consumer<Context> draw) {
        Entry entry = new Entry(Objects.requireNonNull(id, "id"), order,
            Objects.requireNonNull(visible, "visible"), Objects.requireNonNull(draw, "draw"));
        ENTRIES.put(id, entry);
        publishOrder();
    }

    /**
     * Removes an element by ID.
     * @param id namespaced element ID
     * @return whether the element was registered
     */
    public static synchronized boolean unregister(Identifier id) {
        if (ENTRIES.remove(Objects.requireNonNull(id, "id")) == null) {
            return false;
        }
        publishOrder();
        return true;
    }

    private static void publishOrder() {
        ordered = ENTRIES.values().stream().sorted(Comparator.comparingInt(Entry::order)
            .thenComparing(entry -> entry.id().getNamespace())
            .thenComparing(entry -> entry.id().getPath())).toList();
    }

    static List<Entry> orderedEntries() {
        return ordered;
    }

    record Entry(Identifier id, int order, Predicate<Context> visible, Consumer<Context> draw) {
    }

    /**
     * Internal hook called from Minecraft's HUD extraction. Mods register
     * callbacks with {@link #register} instead of calling this method.
     *
     * @param minecraft client instance
     * @param graphics active GUI extractor
     * @param hudHidden the vanilla HUD visibility flag
     */
    public static void extract(Minecraft minecraft, GuiGraphicsExtractor graphics, boolean hudHidden) {
        List<Entry> entries = orderedEntries();
        if (entries.isEmpty() || hudHidden || minecraft.level == null || minecraft.player == null
            || minecraft.gui.screen() instanceof LevelLoadingScreen) {
            return;
        }
        CONTEXT.minecraft = minecraft;
        CONTEXT.graphics = graphics;
        try {
            for (int i = 0; i < entries.size(); i++) {
                Entry entry = entries.get(i);
                if (entry.visible().test(CONTEXT)) {
                    // Render state may batch by pipeline within a stratum.
                    graphics.nextStratum();
                    entry.draw().accept(CONTEXT);
                }
            }
        } finally {
            CONTEXT.graphics = null;
            CONTEXT.minecraft = null;
        }
    }

    /**
     * The current HUD frame. Use this view, and its extractor, only inside
     * the callback. Minecraft supplies all dimensions in scaled GUI pixels.
     */
    public static final class Context {
        private Minecraft minecraft;
        private GuiGraphicsExtractor graphics;

        private Context() {
        }

        /**
         * Gets the current client.
         * @return client state for visibility and layout decisions
         */
        public Minecraft minecraft() {
            graphics();
            return minecraft;
        }

        /**
         * Gets the frame's GUI graphics extractor.
         * @return the active Minecraft extractor for drawing
         */
        public GuiGraphicsExtractor graphics() {
            if (graphics == null) {
                throw new IllegalStateException("HUD context is only valid during extraction");
            }
            return graphics;
        }

        /**
         * Gets the frame's timing information.
         * @return the current frame and game tick timing
         */
        public DeltaTracker deltaTracker() {
            return graphics().deltaTracker();
        }

        /**
         * Gets the viewport width.
         * @return scaled viewport width
         */
        public int width() {
            return graphics().guiWidth();
        }

        /**
         * Gets the viewport height.
         * @return scaled viewport height
         */
        public int height() {
            return graphics().guiHeight();
        }

        /**
         * Gets the GUI scale factor.
         * @return the effective GUI scale selected by Minecraft
         */
        public int guiScale() {
            return minecraft().getWindow().getGuiScale();
        }

        /**
         * Measures a translated or literal label.
         * @param label text to measure
         * @return scaled GUI pixels
         */
        public int textWidth(Component label) {
            return minecraft().font.width(label);
        }

        /**
         * Draws a text label using the game's font.
         * @param label text to draw
         * @param x left edge
         * @param y top edge
         * @param argb text color including alpha
         * @param shadow whether to draw a text shadow
         */
        public void text(Component label, int x, int y, int argb, boolean shadow) {
            graphics().text(minecraft.font, label, x, y, argb, shadow);
        }

        /**
         * Draws a solid or translucent background.
         * @param x left edge
         * @param y top edge
         * @param width width in GUI pixels
         * @param height height in GUI pixels
         * @param argb background color including alpha
         */
        public void background(int x, int y, int width, int height, int argb) {
            graphics().fill(x, y, x + width, y + height, argb);
        }
    }
}
