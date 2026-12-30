package dev.elpu7.elib.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ElibScreenStyleTest {
    @Test
    void keepsBothFooterButtonsInBoundsAcrossGuiWidths() {
        for (int width : new int[] {160, 240, 320, 427, 640, 960}) {
            int button = ElibScreenStyle.buttonWidth(width);
            int left = ElibScreenStyle.leftButtonX(width);
            int right = ElibScreenStyle.rightButtonX(width);
            assertTrue(left >= 8);
            assertEquals(ElibScreenStyle.BUTTON_GAP, right - left - button);
            assertTrue(right + button <= width - 8);
        }
    }

    @Test
    void boundsTheScrollableAreaBetweenHeaderAndFooter() {
        assertEquals(0, ElibScreenStyle.contentHeight(60));
        assertEquals(114, ElibScreenStyle.contentHeight(180));
        assertEquals(174, ElibScreenStyle.contentHeight(240));
    }
}
