package dev.elpu7.elib.client;

import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ElibConfigScreen extends Screen {
    private static final Component TITLE = Component.translatable("screen.elib.title");
    private static final Component MODS_BUTTON = Component.translatable("screen.elib.mods_button");
    private static final Component RESTART_NOTE = Component.translatable("screen.elib.modmenu_restart");
    private static final Component KEEP_ENTRYPOINT = Component.translatable("screen.elib.keep_entrypoint");
    private static final Component MODMENU_UNAVAILABLE = Component.translatable("screen.elib.modmenu_unavailable");

    private final Screen parent;
    private boolean saveFailed;
    private ConfigList list;

    public ElibConfigScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    @Override
    protected void init() {
        double scroll = list == null ? 0 : list.scrollAmount();
        list = addRenderableWidget(new ConfigList());
        Button optionsButton = Button.builder(optionsButtonText(), button -> {
            refreshButtons(ElibSettingsManager.setShowOptionsButton(!ElibSettingsManager.get().showOptionsButton));
        }).build();

        Button modMenuButton = Button.builder(modMenuButtonText(), button -> {
            refreshButtons(ElibSettingsManager.setModMenuIntegration(!ElibSettingsManager.get().modMenuIntegration));
        }).build();

        Button notificationsButton = Button.builder(configNotificationsButtonText(), button -> {
            refreshButtons(ElibSettingsManager.setConfigNotifications(!ElibSettingsManager.get().configNotifications));
        }).build();

        Button modsButton = Button.builder(MODS_BUTTON, button ->
            minecraft.gui.setScreen(new ElibModsScreen(this, parent))).build();

        Component languageName = ElibLanguage.AUTOMATIC.equals(ElibSettingsManager.languagePreference())
            ? Component.translatable("screen.elib.language.auto")
            : Component.literal(ElibLanguage.choices().stream()
                .filter(choice -> choice.code().equals(ElibSettingsManager.languagePreference()))
                .findFirst().orElseThrow().name());
        Button languageButton = Button.builder(Component.translatable("screen.elib.language", languageName),
            button -> minecraft.gui.setScreen(new ElibLanguageScreen(this)))
            .tooltip(Tooltip.create(Component.translatable("screen.elib.language.info"))).build();
        Button qolButton = Button.builder(ElibQolScreen.TITLE,
            button -> minecraft.gui.setScreen(new ElibQolScreen(this))).build();

        list.addPair(optionsButton, modMenuButton);
        list.addPair(notificationsButton, modsButton);
        list.addRow(list.getRowWidth(), languageButton);
        list.addRow(ElibScreenStyle.buttonWidth(width), qolButton);
        list.setScrollAmount(scroll);

        optionsButton.active = !ElibSettingsManager.get().showOptionsButton
            || ElibSettingsManager.canHideOptionsButton();
        modMenuButton.active = ElibSettingsManager.isModMenuAvailable()
            && (!ElibSettingsManager.get().modMenuIntegration
                || ElibSettingsManager.canDisableModMenuIntegration());
        if (!optionsButton.active) {
            optionsButton.setTooltip(Tooltip.create(KEEP_ENTRYPOINT));
        }
        if (!modMenuButton.active) {
            modMenuButton.setTooltip(Tooltip.create(ElibSettingsManager.isModMenuAvailable()
                ? KEEP_ENTRYPOINT : MODMENU_UNAVAILABLE));
        } else {
            modMenuButton.setTooltip(Tooltip.create(RESTART_NOTE));
        }

        int footerY = ElibScreenStyle.footerButtonY(height);
        addRenderableWidget(Button.builder(Component.translatable("screen.elib.reset_defaults"), button -> {
            boolean notificationsWereEnabled = ElibSettingsManager.get().configNotifications;
            boolean saved = ElibSettingsManager.resetToDefaults();
            if (saved) {
                ElibLanguage.refresh();
                if (notificationsWereEnabled) {
                    ElibConfigNotifications.reset();
                }
            }
            refreshButtons(saved);
        }).bounds(ElibScreenStyle.leftButtonX(width), footerY,
            ElibScreenStyle.buttonWidth(width), 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.elib.done"), button -> onClose())
            .bounds(ElibScreenStyle.rightButtonX(width), footerY,
                ElibScreenStyle.buttonWidth(width), 20).build());
    }

    @Override
    protected void repositionElements() {
        rebuildWidgets();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        ElibScreenStyle.drawBackdrop(graphics, width, height);
        graphics.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);
        super.extractRenderState(graphics);
        if (saveFailed) {
            graphics.centeredText(font, Component.translatable("screen.elib.qol.save_failed"),
                width / 2, 22, 0xFFFF5555);
        }
    }

    private void refreshButtons(boolean saved) {
        saveFailed = !saved;
        if (saved) {
            rebuildWidgets();
        }
    }

    private static Component optionsButtonText() {
        return Component.translatable("screen.elib.options_button", onOff(ElibSettingsManager.get().showOptionsButton));
    }

    private static Component modMenuButtonText() {
        return Component.translatable("screen.elib.modmenu_integration", onOff(ElibSettingsManager.get().modMenuIntegration));
    }

    private static Component configNotificationsButtonText() {
        return Component.translatable("screen.elib.config_notifications",
            onOff(ElibSettingsManager.get().configNotifications));
    }

    private static Component onOff(boolean enabled) {
        return Component.translatable(enabled ? "screen.elib.on" : "screen.elib.off");
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private final class ConfigList extends ContainerObjectSelectionList<ConfigRow> {
        ConfigList() {
            super(ElibConfigScreen.this.minecraft, ElibConfigScreen.this.width,
                ElibScreenStyle.contentHeight(ElibConfigScreen.this.height), ElibScreenStyle.HEADER_HEIGHT, 28);
            centerListVertically = false;
        }

        @Override
        public int getRowWidth() {
            return Math.min(ElibScreenStyle.BUTTON_WIDTH * 2 + ElibScreenStyle.BUTTON_GAP,
                ElibConfigScreen.this.width - 24);
        }

        void addPair(Button first, Button second) {
            int pairWidth = (getRowWidth() - ElibScreenStyle.BUTTON_GAP) / 2;
            if (pairWidth >= Math.max(font.width(first.getMessage()), font.width(second.getMessage())) + 12) {
                addRow(pairWidth, first, second);
            } else {
                addRow(getRowWidth(), first);
                addRow(getRowWidth(), second);
            }
        }

        void addRow(int buttonWidth, Button... buttons) {
            for (Button button : buttons) {
                button.setWidth(buttonWidth);
            }
            addEntry(new ConfigRow(List.of(buttons)));
        }

        @Override
        protected void extractListBackground(GuiGraphicsExtractor graphics) {
        }

        @Override
        protected void extractListSeparators(GuiGraphicsExtractor graphics) {
        }
    }

    private static final class ConfigRow extends ContainerObjectSelectionList.Entry<ConfigRow> {
        private final List<Button> buttons;

        ConfigRow(List<Button> buttons) {
            this.buttons = buttons;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            int rowWidth = buttons.size() * buttons.getFirst().getWidth()
                + (buttons.size() - 1) * ElibScreenStyle.BUTTON_GAP;
            int x = getContentXMiddle() - rowWidth / 2;
            for (Button button : buttons) {
                button.setPosition(x, getContentYMiddle() - button.getHeight() / 2);
                button.extractRenderState(graphics);
                x += button.getWidth() + ElibScreenStyle.BUTTON_GAP;
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return buttons;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return buttons;
        }
    }
}
