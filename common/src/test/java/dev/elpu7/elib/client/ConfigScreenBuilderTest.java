package dev.elpu7.elib.client;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ConfigScreenBuilderTest {
    @Test
    void selectsTwoColumnsOnlyWhenBothTranslatedLabelsFit() {
        var wide = ConfigScreenBuilder.Columns.forScreen(400, 180);
        assertEquals(2, wide.count());
        assertEquals(180, wide.width());
        assertEquals(372, wide.rowWidth());

        var narrow = ConfigScreenBuilder.Columns.forScreen(300, 180);
        assertEquals(1, narrow.count());
        assertTrue(narrow.rowWidth() <= 300 - 28);

        var longTranslation = ConfigScreenBuilder.Columns.forScreen(400, 500);
        assertEquals(1, longTranslation.count());
        assertEquals(372, longTranslation.rowWidth());
    }

    @Test
    void validatesInvalidNumericOptionsAtDefinitionTime() {
        Component caption = Component.literal("Test");
        var builder = new ConfigScreenBuilder(caption);
        assertThrows(IllegalArgumentException.class, () -> builder.doubleSlider(
            caption, null, 0, 1, Double.NaN, () -> 0, value -> { }, value -> caption));
        assertThrows(IllegalArgumentException.class, () -> builder.integerSlider(
            caption, null, 10, 0, () -> 0, value -> { }, value -> caption));
    }

    @Test
    void rejectsEmptyAndDuplicateEnumValues() {
        Component caption = Component.literal("Test");
        var builder = new ConfigScreenBuilder(caption);
        assertThrows(IllegalArgumentException.class, () -> builder.enumOption(
            caption, null, List.<Order>of(), () -> Order.FIRST, value -> { }, value -> caption));
        assertThrows(IllegalArgumentException.class, () -> builder.enumOption(
            caption, null, List.of(Order.FIRST, Order.FIRST), () -> Order.FIRST, value -> { }, value -> caption));
    }

    private enum Order {
        FIRST, SECOND
    }
}
