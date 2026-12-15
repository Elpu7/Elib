package dev.elpu7.elib.client;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class ElibModsScreen extends Screen {
    private static final Component TITLE = Component.translatable("screen.elib.title");
    private static final Component NO_MODS = Component.translatable("screen.elib.no_mods");
    private static final int MOD_BUTTON_WIDTH = 200;
    private static final int MOD_BUTTON_HEIGHT = 30;
    private static final int ICON_SIZE = MOD_BUTTON_HEIGHT;

    private final Screen parent;
    private final Screen rootParent;
    private ModList list;

    public ElibModsScreen(Screen parent, Screen rootParent) {
        super(TITLE);
        this.parent = parent;
        this.rootParent = rootParent;
    }

    @Override
    protected void init() {
        double scroll = list == null ? 0 : list.scrollAmount();
        list = addRenderableWidget(new ModList());
        list.setScrollAmount(scroll);

        int footerY = ElibScreenStyle.footerButtonY(height);
        addRenderableWidget(Button.builder(TITLE, button -> onClose())
            .bounds(ElibScreenStyle.leftButtonX(width), footerY,
                ElibScreenStyle.BUTTON_WIDTH, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.elib.done"), button ->
            minecraft.gui.setScreen(rootParent))
            .bounds(ElibScreenStyle.rightButtonX(width), footerY,
                ElibScreenStyle.BUTTON_WIDTH, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        ElibScreenStyle.drawBackdrop(graphics, width, height);
        graphics.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);
        if (list.children().isEmpty()) {
            graphics.centeredText(font, NO_MODS, width / 2, 45, 0xFFFFFFFF);
        }
        super.extractRenderState(graphics);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private final class ModList extends ContainerObjectSelectionList<ModEntry> {
        ModList() {
            super(ElibModsScreen.this.minecraft, ElibModsScreen.this.width,
                ElibModsScreen.this.height - ElibScreenStyle.HEADER_HEIGHT - ElibScreenStyle.FOOTER_HEIGHT,
                ElibScreenStyle.HEADER_HEIGHT, MOD_BUTTON_HEIGHT + 6);
            centerListVertically = false;
            for (var entry : ElibConfigRegistry.entries()) {
                addEntry(new ModEntry(entry));
            }
        }

        @Override
        public int getRowWidth() {
            return MOD_BUTTON_WIDTH + 2 * (ICON_SIZE + 12);
        }

        // The parent screen already draws the list background and separators.
        @Override
        protected void extractListBackground(GuiGraphicsExtractor graphics) {
        }

        @Override
        protected void extractListSeparators(GuiGraphicsExtractor graphics) {
        }
    }

    private final class ModEntry extends ContainerObjectSelectionList.Entry<ModEntry> {
        private final Button button;
        private final Identifier icon;

        ModEntry(ElibConfigRegistry.Entry entry) {
            icon = entry.icon();
            Component label = entry.version().isBlank() ? entry.name() : Component.empty()
                .append(entry.name())
                .append(Component.literal("  " + entry.version()).withStyle(ChatFormatting.GRAY));
            button = Button.builder(label, ignored ->
                minecraft.gui.setScreen(entry.createScreen(ElibModsScreen.this)))
                .size(MOD_BUTTON_WIDTH, MOD_BUTTON_HEIGHT).build();
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            int x = getContentXMiddle() - MOD_BUTTON_WIDTH / 2;
            int y = getContentYMiddle() - MOD_BUTTON_HEIGHT / 2;
            button.setPosition(x, y);
            button.extractRenderState(graphics);
            if (icon != null) {
                int iconX = x - ICON_SIZE - 12;
                graphics.outline(iconX - 1, y - 1, ICON_SIZE + 2, ICON_SIZE + 2, 0xFF777777);
                graphics.blit(icon, iconX, y, iconX + ICON_SIZE, y + ICON_SIZE, 0.0F, 1.0F, 0.0F, 1.0F);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(button);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(button);
        }
    }
}
