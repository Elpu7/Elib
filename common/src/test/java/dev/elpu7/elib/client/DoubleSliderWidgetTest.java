package dev.elpu7.elib.client;

import dev.elpu7.elib.client.gui.DoubleSliderWidget;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class DoubleSliderWidgetTest {
    @Test
    void includesBothEndpointsWhenTheMaximumIsOffStep() {
        var slider = slider(0, 10, 3, 10);
        assertEquals(10, slider.getActualValue());
        slider.syncFromValue(8);
        assertEquals(9, slider.getActualValue());
        slider.syncFromValue(-1);
        assertEquals(0, slider.getActualValue());
        slider.syncFromValue(11);
        assertEquals(10, slider.getActualValue());
        assertEquals("10.0", slider.getMessage().getString());
    }

    @Test
    void acceptsContinuousAndVeryLargeFiniteRanges() {
        assertEquals(0.25, slider(0, 1, 0, 0.25).getActualValue());
        assertEquals(0.5, slider(0, 1, 1e-30, 0.5).getActualValue());
        assertEquals(0, slider(-Double.MAX_VALUE, Double.MAX_VALUE, 0, 0).getActualValue());
    }

    @Test
    void wheelOverSliderDoesNotConsumeScrollOrChangeValue() {
        var slider = slider(0, 10, 1, 5);
        assertFalse(slider.mouseScrolled(50, 10, 0, 1));
        assertFalse(slider.mouseScrolled(50, 10, 0, -1));
        assertEquals(5, slider.getActualValue());
    }

    private static DoubleSliderWidget slider(double min, double max, double step, double initial) {
        return new DoubleSliderWidget(0, 0, 150, 20, min, max, step, initial,
            value -> Component.literal(Double.toString(value)), null,
            value -> { throw new AssertionError("Construction and sync must not notify listeners"); });
    }
}
