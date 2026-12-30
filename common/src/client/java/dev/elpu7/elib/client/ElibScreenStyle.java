package dev.elpu7.elib.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

final class ElibScreenStyle {
    static final int BUTTON_WIDTH = 150;
    static final int BUTTON_GAP = 8;
    static final int HEADER_HEIGHT = 33;
    static final int FOOTER_HEIGHT = 33;

    private ElibScreenStyle() {
    }

    static int leftButtonX(int width) {
        return (width - buttonWidth(width) * 2 - BUTTON_GAP) / 2;
    }

    static int rightButtonX(int width) {
        return leftButtonX(width) + buttonWidth(width) + BUTTON_GAP;
    }

    static int buttonWidth(int width) {
        return Math.min(BUTTON_WIDTH, Math.max(12, (width - 16 - BUTTON_GAP) / 2));
    }

    static int contentHeight(int height) {
        return Math.max(0, height - HEADER_HEIGHT - FOOTER_HEIGHT);
    }

    static int footerButtonY(int height) {
        return height - (FOOTER_HEIGHT + 20) / 2;
    }

    static void drawBackdrop(GuiGraphicsExtractor graphics, int width, int height) {
        boolean inWorld = Minecraft.getInstance().level != null;
        int listBottom = HEADER_HEIGHT + contentHeight(height);
        Identifier listBackground = inWorld
            ? Screen.INWORLD_MENU_LIST_BACKGROUND : Screen.MENU_LIST_BACKGROUND;
        Screen.extractMenuBackgroundTexture(graphics, listBackground,
            0, HEADER_HEIGHT, width, listBottom, width, listBottom - HEADER_HEIGHT);
        Screen.extractListSeparators(graphics, 0, HEADER_HEIGHT, listBottom, width, 2, inWorld);
    }
}
