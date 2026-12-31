package dev.elpu7.elib.client.hud;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ElibHudTest {
    private static final Identifier FIRST = Identifier.fromNamespaceAndPath("alpha", "other");
    private static final Identifier SECOND = Identifier.fromNamespaceAndPath("zeta", "a");
    private static final Identifier THIRD = Identifier.fromNamespaceAndPath("zeta", "b");

    @AfterEach
    void removeFixtures() {
        ElibHud.unregister(FIRST);
        ElibHud.unregister(SECOND);
        ElibHud.unregister(THIRD);
    }

    @Test
    void orderDoesNotDependOnRegistrationOrder() {
        ElibHud.register(THIRD, 1, frame -> true, frame -> { });
        ElibHud.register(SECOND, 1, frame -> false, frame -> { });
        ElibHud.register(FIRST, 1, frame -> true, frame -> { });
        assertEquals(List.of(FIRST, SECOND, THIRD), orderedIds(ElibHud.orderedEntries()));
        assertFalse(ElibHud.orderedEntries().get(1).visible().test(null));

        ElibHud.register(THIRD, -1, frame -> true, frame -> { });
        assertEquals(List.of(THIRD, FIRST, SECOND), orderedIds(ElibHud.orderedEntries()));
    }

    @Test
    void unregisterKeepsCurrentFrameSnapshotStable() {
        ElibHud.register(FIRST, 0, frame -> true, frame -> { });
        var snapshot = ElibHud.orderedEntries();
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        assertTrue(ElibHud.unregister(FIRST));
        assertFalse(ElibHud.unregister(FIRST));
        assertTrue(ElibHud.orderedEntries().isEmpty());
        assertEquals(List.of(FIRST), orderedIds(snapshot));
    }

    @Test
    void anchorsUseScaledViewportAndSignedOffsets() {
        int[] x = {4, 144, 285};
        int[] y = {-6, 74, 155};
        int i = 0;
        for (HudAnchor anchor : HudAnchor.values()) {
            assertEquals(x[i % 3], anchor.x(321, 40, 4), anchor.name());
            assertEquals(y[i / 3], anchor.y(181, 20, -6), anchor.name());
            i++;
        }
        assertEquals(-1, HudAnchor.CENTER.x(39, 40, 0));
        assertEquals(0, HudAnchor.BOTTOM_RIGHT.y(20, 20, 0));
    }

    private static List<Identifier> orderedIds(List<ElibHud.Entry> entries) {
        return entries.stream().map(ElibHud.Entry::id).toList();
    }
}
