package dev.elpu7.elib.client;

import dev.elpu7.elib.client.gui.ConfigWidgets;
import dev.elpu7.elib.client.gui.DoubleSliderWidget;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Builds a client config screen backed by caller-supplied getters and setters.
 * Labels and tooltips can be translatable components. The caller owns validation,
 * persistence and default values. Screen construction and use are client-side.
 */
public final class ConfigScreenBuilder {
    private static final int ROW_HEIGHT = 24;
    private static final int BUTTON_HEIGHT = 20;
    private static final int SIDE_MARGIN = 14;
    private static final int BUTTON_GAP = ElibScreenStyle.BUTTON_GAP;

    private final Component title;
    private final List<Item> items = new ArrayList<>();
    private Runnable reset;
    private BooleanSupplier done = () -> true;

    /**
     * Starts a new screen definition.
     * @param title title used visually and for screen narration
     */
    public ConfigScreenBuilder(Component title) {
        this.title = Objects.requireNonNull(title, "title");
    }

    /**
     * Starts a new group with a full-width heading. Subsequent settings are
     * laid out in that group until the next heading.
     * @param heading the group title
     * @return this builder
     */
    public ConfigScreenBuilder group(Component heading) {
        items.add(new Group(Objects.requireNonNull(heading, "heading")));
        return this;
    }

    /**
     * Adds an On/Off button.
     * @param label option caption
     * @param tooltip optional description, or {@code null}
     * @param get reads the current value
     * @param set applies a user-selected value
     * @return this builder
     */
    public ConfigScreenBuilder booleanOption(Component label, Component tooltip,
                                              BooleanSupplier get, Consumer<Boolean> set) {
        Objects.requireNonNull(get, "get");
        return choice(label, tooltip, List.of(false, true), ConfigWidgets::booleanValue, get::getAsBoolean, set);
    }

    /**
     * Adds a slider with inclusive endpoints. The formatter supplies only the
     * value text; the screen adds the caption.
     * @param label option caption
     * @param tooltip optional description, or {@code null}
     * @param min minimum value
     * @param max maximum value
     * @param step value increment, or zero for continuous values
     * @param get reads the current value
     * @param set applies a user-selected value
     * @param format converts a value to display text
     * @return this builder
     */
    public ConfigScreenBuilder doubleSlider(Component label, Component tooltip, double min, double max, double step,
                                             DoubleSupplier get, DoubleConsumer set, DoubleFunction<Component> format) {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(get, "get");
        Objects.requireNonNull(set, "set");
        Objects.requireNonNull(format, "format");
        if (!Double.isFinite(min) || !Double.isFinite(max) || min >= max || !Double.isFinite(step) || step < 0) {
            throw new IllegalArgumentException("Expected a finite slider range with min < max and a non-negative step");
        }
        items.add(new Setting(font -> {
            DoubleFunction<Component> message = value -> Options.genericValueLabel(label, format.apply(value));
            Tooltip help = tooltip(tooltip);
            double current = get.getAsDouble();
            DoubleSliderWidget slider = new DoubleSliderWidget(
                0, 0, ElibScreenStyle.BUTTON_WIDTH, BUTTON_HEIGHT, min, max, step, current,
                message, ignored -> help, set);
            int preferred = Math.max(font.width(slider.getMessage()),
                Math.max(font.width(message.apply(min)), font.width(message.apply(max)))) + 12;
            return new Control(slider, () -> slider.syncFromValue(get.getAsDouble()), preferred);
        }));
        return this;
    }

    /**
     * Adds a slider that selects whole numbers with inclusive endpoints.
     * @param label option caption
     * @param tooltip optional description, or {@code null}
     * @param min minimum value
     * @param max maximum value
     * @param get reads the current value
     * @param set applies a user-selected value
     * @param format converts a value to display text, without the caption
     * @return this builder
     */
    public ConfigScreenBuilder integerSlider(Component label, Component tooltip, int min, int max,
                                              IntSupplier get, IntConsumer set, IntFunction<Component> format) {
        Objects.requireNonNull(get, "get");
        Objects.requireNonNull(set, "set");
        Objects.requireNonNull(format, "format");
        return doubleSlider(label, tooltip, min, max, 1, get::getAsInt,
            value -> set.accept((int) Math.round(value)), value -> format.apply((int) Math.round(value)));
    }

    /**
     * Adds a button that cycles through enum values in the supplied order.
     * @param <E> enum type
     * @param label option caption
     * @param tooltip optional description, or {@code null}
     * @param values allowed enum values in cycle order
     * @param get reads the current enum value
     * @param set applies a user-selected value
     * @param format converts a value to display text, without the caption
     * @return this builder
     */
    public <E extends Enum<E>> ConfigScreenBuilder enumOption(Component label, Component tooltip, List<E> values,
                                                              Supplier<E> get, Consumer<E> set,
                                                              Function<E, Component> format) {
        return choice(label, tooltip, List.copyOf(values), format, get, set);
    }

    private <V> ConfigScreenBuilder choice(Component label, Component tooltip, List<V> values,
                                           Function<V, Component> format, Supplier<V> get, Consumer<V> set) {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(get, "get");
        Objects.requireNonNull(set, "set");
        if (values.isEmpty() || values.stream().distinct().count() != values.size()) {
            throw new IllegalArgumentException("Expected non-empty and distinct option values");
        }
        items.add(new Setting(font -> {
            List<Component> captions = values.stream().map(value -> Options.genericValueLabel(label,
                format.apply(value))).toList();
            int preferred = captions.stream().mapToInt(font::width).max().orElseThrow() + 12;
            Supplier<Component> current = () -> captions.get(Math.max(0, values.indexOf(get.get())));
            Button widget = Button.builder(current.get(), button -> {
                int next = (values.indexOf(get.get()) + 1) % values.size();
                set.accept(values.get(next));
                button.setMessage(current.get());
            }).tooltip(tooltip(tooltip)).build();
            return new Control(widget, () -> widget.setMessage(current.get()), preferred);
        }));
        return this;
    }

    /**
     * Adds a Reset to Defaults button. The callback restores the model and
     * the screen rereads its getters without firing the setters.
     * @param action restores the caller's defaults
     * @return this builder
     */
    public ConfigScreenBuilder onReset(Runnable action) {
        reset = Objects.requireNonNull(action, "action");
        return this;
    }

    /**
     * Sets the action used by Done and Escape. Return false to keep the screen
     * open, for example when validation or saving fails.
     * @param action optionally validates or saves the caller's settings
     * @return this builder
     */
    public ConfigScreenBuilder onDone(BooleanSupplier action) {
        done = Objects.requireNonNull(action, "action");
        return this;
    }

    /**
     * Creates a screen from the current definition. To expose it from Elib's
     * mod list, use this builder inside an {@link ElibConfigRegistry} factory.
     * @param parent parent screen, or {@code null} to return directly to the game
     * @return a new config screen
     */
    public Screen build(Screen parent) {
        return new SettingsScreen(title, parent, List.copyOf(items), reset, done);
    }

    private static Tooltip tooltip(Component description) {
        return description == null ? null : Tooltip.create(description);
    }

    private sealed interface Item permits Group, Setting {
    }

    private record Group(Component title) implements Item {
    }

    private record Setting(Function<Font, Control> create) implements Item {
    }

    private record Control(AbstractWidget widget, Runnable refresh, int preferredWidth) {
    }

    record Columns(int count, int width) {
        static Columns forScreen(int width, int preferred) {
            int available = Math.max(12, width - SIDE_MARGIN * 2 - 4);
            return preferred <= (available - BUTTON_GAP) / 2
                ? new Columns(2, preferred)
                : new Columns(1, Math.min(Math.max(200, preferred), available));
        }

        int rowWidth() {
            return count * width + (count - 1) * BUTTON_GAP + 4;
        }
    }

    private static final class SettingsScreen extends Screen {
        private final Screen parent;
        private final List<Item> items;
        private final Runnable reset;
        private final BooleanSupplier done;
        private SettingsList settings;

        private SettingsScreen(Component title, Screen parent, List<Item> items, Runnable reset,
                               BooleanSupplier done) {
            super(title);
            this.parent = parent;
            this.items = items;
            this.reset = reset;
            this.done = done;
        }

        @Override
        protected void init() {
            double scroll = settings == null ? 0 : settings.scrollAmount();
            List<Control> controls = new ArrayList<>();
            int preferred = ElibScreenStyle.BUTTON_WIDTH;
            for (Item item : items) {
                if (item instanceof Setting setting) {
                    Control control = setting.create().apply(font);
                    controls.add(control);
                    preferred = Math.max(preferred, control.preferredWidth());
                }
            }

            Columns columns = Columns.forScreen(width, preferred);
            settings = addRenderableWidget(new SettingsList(columns));
            List<AbstractWidget> row = new ArrayList<>(columns.count());
            int index = 0;
            for (Item item : items) {
                if (item instanceof Group group) {
                    settings.addRow(row);
                    settings.addRow(new Row(group.title(), List.of()));
                } else {
                    AbstractWidget widget = controls.get(index++).widget();
                    widget.setWidth(columns.width());
                    row.add(widget);
                    if (row.size() == columns.count()) {
                        settings.addRow(row);
                    }
                }
            }
            settings.addRow(row);
            settings.setScrollAmount(scroll);

            int buttonWidth = ElibScreenStyle.buttonWidth(width);
            int y = ElibScreenStyle.footerButtonY(height);
            if (reset != null) {
                addRenderableWidget(Button.builder(Component.translatable("screen.elib.reset_defaults"), button -> {
                    reset.run();
                    controls.forEach(control -> control.refresh().run());
                }).bounds(ElibScreenStyle.leftButtonX(width), y, buttonWidth, BUTTON_HEIGHT).build());
            }
            int doneX = reset == null ? (width - buttonWidth) / 2 : ElibScreenStyle.rightButtonX(width);
            addRenderableWidget(Button.builder(Component.translatable("screen.elib.done"), button -> onClose())
                .bounds(doneX, y, buttonWidth, BUTTON_HEIGHT).build());
        }

        @Override
        protected void repositionElements() {
            rebuildWidgets();
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics) {
            graphics.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
            super.extractRenderState(graphics);
        }

        @Override
        public void onClose() {
            if (done.getAsBoolean()) {
                minecraft.gui.setScreen(parent);
            }
        }

        private final class SettingsList extends ContainerObjectSelectionList<Row> {
            private final int rowWidth;

            private SettingsList(Columns columns) {
                super(SettingsScreen.this.minecraft, SettingsScreen.this.width,
                    ElibScreenStyle.contentHeight(SettingsScreen.this.height), ElibScreenStyle.HEADER_HEIGHT,
                    ROW_HEIGHT);
                rowWidth = columns.rowWidth();
                centerListVertically = false;
            }

            private void addRow(List<AbstractWidget> widgets) {
                if (!widgets.isEmpty()) {
                    addRow(new Row(null, List.copyOf(widgets)));
                    widgets.clear();
                }
            }

            private void addRow(Row row) {
                addEntry(row);
            }

            @Override
            public int getRowWidth() {
                return rowWidth;
            }
        }

        private final class Row extends ContainerObjectSelectionList.Entry<Row> {
            private final Component heading;
            private final List<AbstractWidget> widgets;

            private Row(Component heading, List<AbstractWidget> widgets) {
                this.heading = heading;
                this.widgets = widgets;
            }

            @Override
            public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
                int x = getContentX();
                if (heading != null) {
                    graphics.text(font, heading, x, getContentYMiddle() - font.lineHeight / 2, 0xFFFFFFFF);
                }
                for (AbstractWidget widget : widgets) {
                    widget.setPosition(x, getContentYMiddle() - BUTTON_HEIGHT / 2);
                    widget.extractRenderState(graphics);
                    x += widget.getWidth() + BUTTON_GAP;
                }
            }

            @Override
            public List<? extends GuiEventListener> children() {
                return widgets;
            }

            @Override
            public List<? extends NarratableEntry> narratables() {
                return widgets;
            }
        }
    }
}
