package dev.elpu7.elib.client;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class ElibQolScreen extends Screen {
    private static final String KEY_PREFIX = "screen.elib.qol.";
    static final Component TITLE = Component.translatable(KEY_PREFIX + "title");
    private static final Component EFFECTS_TITLE = Component.translatable(KEY_PREFIX + "effects");
    private static final Component FOG_TITLE = Component.translatable(KEY_PREFIX + "fog");
    private static final Component VISIBLE = Component.translatable(KEY_PREFIX + "visible");
    private static final Component HIDDEN = Component.translatable(KEY_PREFIX + "hidden");
    private static final int LIST_WIDTH = 208;
    private static final int MIN_STATE_WIDTH = 52;
    private static final int LABEL_INDENT = 8;
    private static final int LABEL_GAP = 8;

    private final Screen parent;
    private boolean saveFailed;

    ElibQolScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    @Override
    protected void repositionElements() {
        rebuildWidgets();
    }

    @Override
    protected void init() {
        var layout = new HeaderAndFooterLayout(this);
        layout.addTitleHeader(title, font);
        var list = layout.addToContents(new SettingsList(layout));

        ElibSettings settings = ElibSettingsManager.get();
        list.addHeading(EFFECTS_TITLE);
        list.addOption("darkness_and_blindness",
            () -> settings.noDarknessAndBlindness, value -> settings.noDarknessAndBlindness = value);
        list.addOption("pumpkin_mask", () -> settings.noPumpkinOverlay, value -> settings.noPumpkinOverlay = value);

        list.addHeading(FOG_TITLE);
        list.addOption("fog.distance", () -> settings.noDistanceFog, value -> settings.noDistanceFog = value);
        list.addOption("fog.atmosphere", () -> settings.noAtmosphericFog, value -> settings.noAtmosphericFog = value);
        list.addOption("fog.water", () -> settings.noWaterFog, value -> settings.noWaterFog = value);
        list.addOption("fog.lava", () -> settings.noLavaFog, value -> settings.noLavaFog = value);
        list.addOption("fog.powder_snow", () -> settings.noPowderSnowFog, value -> settings.noPowderSnowFog = value);

        layout.addToFooter(Button.builder(Component.translatable("screen.elib.done"), button -> onClose())
            .width(list.getRowWidth()).build());
        layout.arrangeElements();
        layout.visitWidgets(this::addRenderableWidget);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (saveFailed) {
            graphics.centeredText(font, Component.translatable(KEY_PREFIX + "save_failed"),
                width / 2, 23, 0xFFFF5555);
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private final class SettingsList extends ContainerObjectSelectionList<SettingsEntry> {
        private final int headingHeight;
        private final int groupGap;
        private final int stateWidth;

        private SettingsList(HeaderAndFooterLayout layout) {
            // Keep each 20px control visible together at the usual minimum scale.
            super(ElibQolScreen.this.minecraft, ElibQolScreen.this.width, layout.getContentHeight(),
                layout.getHeaderHeight(), layout.getContentHeight() < 202 ? 21 : 22);
            this.centerListVertically = false;
            this.headingHeight = defaultEntryHeight == 21 ? 11 : 18;
            // Reserve room for seven controls, two headings and the vanilla list's padding.
            int remainingHeight = layout.getContentHeight() - 7 * defaultEntryHeight - 2 * headingHeight - 4;
            this.groupGap = Math.clamp(remainingHeight, 0, 8);
            this.stateWidth = Math.max(MIN_STATE_WIDTH, Math.max(font.width(VISIBLE), font.width(HIDDEN)) + 10);
        }

        @Override
        public int getRowWidth() {
            return Math.min(LIST_WIDTH, ElibQolScreen.this.width - 24);
        }

        private void addHeading(Component title) {
            int topPadding = children().isEmpty() ? 0 : groupGap;
            var heading = new StringWidget(title.copy().withStyle(ChatFormatting.BOLD), font);
            addEntry(new HeadingEntry(heading, topPadding), headingHeight + topPadding);
        }

        private void addOption(String option, BooleanSupplier isHidden, Consumer<Boolean> setHidden) {
            Component name = Component.translatable(KEY_PREFIX + option);
            int labelWidth = getRowWidth() - stateWidth - LABEL_GAP - LABEL_INDENT;
            var label = new StringWidget(labelWidth, Button.DEFAULT_HEIGHT, name, font).setMaxWidth(labelWidth);
            var builder = CycleButton.booleanBuilder(VISIBLE, HIDDEN, !isHidden.getAsBoolean()).displayOnlyValue();
            String tooltipKey = KEY_PREFIX + option + ".tooltip";
            if (Language.getInstance().has(tooltipKey)) {
                Component description = CommonComponents.joinLines(name, Component.translatable(tooltipKey));
                Tooltip tooltip = Tooltip.create(description);
                builder.withTooltip(value -> tooltip);
                label.setTooltip(Tooltip.create(description));
            }
            if (option.startsWith("fog.")) {
                builder.withCustomNarration(button ->
                    CommonComponents.joinForNarration(FOG_TITLE, button.createDefaultNarrationMessage()));
            }

            var button = builder.create(0, 0, stateWidth, Button.DEFAULT_HEIGHT, name, (widget, visible) -> {
                    boolean previous = isHidden.getAsBoolean();
                    setHidden.accept(!visible);
                    saveFailed = !ElibSettingsManager.save();
                    if (saveFailed) {
                        setHidden.accept(previous);
                        widget.setValue(!previous);
                    }
                });
            addEntry(new OptionEntry(label, button));
        }
    }

    private abstract static class SettingsEntry extends ContainerObjectSelectionList.Entry<SettingsEntry> {
        protected final AbstractWidget widget;

        private SettingsEntry(AbstractWidget widget) {
            this.widget = widget;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(widget);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(widget);
        }
    }

    private static final class HeadingEntry extends SettingsEntry {
        private final int topPadding;

        private HeadingEntry(StringWidget heading, int topPadding) {
            super(heading);
            this.topPadding = topPadding;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            widget.setPosition(getX(), getY() + (getHeight() + topPadding - widget.getHeight()) / 2);
            widget.extractRenderState(graphics);
        }
    }

    private final class OptionEntry extends SettingsEntry {
        private final StringWidget label;

        private OptionEntry(StringWidget label, CycleButton<Boolean> button) {
            super(button);
            this.label = label;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            int y = getY() + (getHeight() - widget.getHeight()) / 2;
            label.setPosition(getX() + LABEL_INDENT, y);
            widget.setPosition(getX() + getWidth() - widget.getWidth(), y);
            label.extractRenderState(graphics);
            widget.extractRenderState(graphics);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (super.mouseClicked(event, doubleClick)) {
                return true;
            }
            if (!widget.isActive() || !event.isLeftMouse() || !isMouseOver(event.x(), event.y())) {
                return false;
            }
            widget.playDownSound(minecraft.getSoundManager());
            widget.onClick(event, doubleClick);
            setFocused(widget);
            setDragging(true);
            return true;
        }
    }
}
