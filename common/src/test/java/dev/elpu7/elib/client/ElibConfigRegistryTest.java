package dev.elpu7.elib.client;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class ElibConfigRegistryTest {
    @Test
    void invalidNamespaceLeavesRegistryUnchanged() {
        var before = ElibConfigRegistry.entries();
        assertThrows(IllegalArgumentException.class, () ->
            ElibConfigRegistry.register("My Mod", Component.literal("Test"), null, parent -> parent));
        assertEquals(before, ElibConfigRegistry.entries());
    }
}
