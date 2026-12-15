package dev.elpu7.elib.client;

import net.minecraft.client.gui.components.Button;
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

    public ElibConfigScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    @Override
    protected void init() {
        Button optionsButton = addRenderableWidget(Button.builder(optionsButtonText(), button -> {
            refreshButtons(ElibSettingsManager.setShowOptionsButton(!ElibSettingsManager.get().showOptionsButton));
        }).bounds(ElibScreenStyle.leftButtonX(width), 38,
            ElibScreenStyle.BUTTON_WIDTH, 20).build());

        Button modMenuButton = addRenderableWidget(Button.builder(modMenuButtonText(), button -> {
            refreshButtons(ElibSettingsManager.setModMenuIntegration(!ElibSettingsManager.get().modMenuIntegration));
        }).bounds(ElibScreenStyle.rightButtonX(width), 38,
            ElibScreenStyle.BUTTON_WIDTH, 20).build());

        addRenderableWidget(Button.builder(configNotificationsButtonText(), button -> {
            refreshButtons(ElibSettingsManager.setConfigNotifications(!ElibSettingsManager.get().configNotifications));
        }).bounds(ElibScreenStyle.leftButtonX(width), 66,
            ElibScreenStyle.BUTTON_WIDTH, 20).build());

        addRenderableWidget(Button.builder(MODS_BUTTON, button ->
            minecraft.gui.setScreen(new ElibModsScreen(this, parent)))
            .bounds(ElibScreenStyle.rightButtonX(width), 66,
                ElibScreenStyle.BUTTON_WIDTH, 20).build());

        Component languageName = ElibLanguage.AUTOMATIC.equals(ElibSettingsManager.languagePreference())
            ? Component.translatable("screen.elib.language.auto")
            : Component.literal(ElibLanguage.choices().stream()
                .filter(choice -> choice.code().equals(ElibSettingsManager.languagePreference()))
                .findFirst().orElseThrow().name());
        addRenderableWidget(Button.builder(Component.translatable("screen.elib.language", languageName),
            button -> minecraft.gui.setScreen(new ElibLanguageScreen(this)))
            .bounds(ElibScreenStyle.leftButtonX(width), 94,
                ElibScreenStyle.BUTTON_WIDTH * 2 + ElibScreenStyle.BUTTON_GAP, 20)
            .tooltip(Tooltip.create(Component.translatable("screen.elib.language.info"))).build());

        addRenderableWidget(Button.builder(ElibQolScreen.TITLE,
            button -> minecraft.gui.setScreen(new ElibQolScreen(this)))
            .bounds((width - ElibScreenStyle.BUTTON_WIDTH) / 2, 122,
                ElibScreenStyle.BUTTON_WIDTH, Button.DEFAULT_HEIGHT).build());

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
            ElibScreenStyle.BUTTON_WIDTH, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.elib.done"), button -> onClose())
            .bounds(ElibScreenStyle.rightButtonX(width), footerY,
                ElibScreenStyle.BUTTON_WIDTH, 20).build());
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
}
