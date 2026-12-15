package dev.elpu7.elib.client;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ElibSettingsManagerTest {
    @TempDir
    Path directory;

    @Test
    void keepsAtLeastOneAvailableWayToOpenSettings() throws Exception {
        Path configFile = directory.resolve("elib.json");
        Files.writeString(configFile, "{\"showOptionsButton\":false,\"modMenuIntegration\":false,\"noFog\":true}");
        ElibSettingsManager.initialize(directory);

        assertTrue(ElibSettingsManager.shouldShowOptionsButton());
        assertTrue(ElibSettingsManager.get().showOptionsButton);
        assertTrue(ElibSettingsManager.get().configNotifications);
        assertEquals("auto", ElibSettingsManager.languagePreference());
        assertFalse(ElibSettingsManager.get().noDarknessAndBlindness);
        assertEquals(List.of(true, true, true, true, true), fogSettings(ElibSettingsManager.get()));
        assertFalse(ElibSettingsManager.get().noPumpkinOverlay);
        assertFalse(ElibSettingsManager.setShowOptionsButton(false));

        ElibSettingsManager.markModMenuAvailable();
        assertTrue(ElibSettingsManager.setModMenuIntegration(true));
        assertFalse(JsonParser.parseString(Files.readString(configFile)).getAsJsonObject().has("noFog"));
        ElibSettingsManager.markModMenuRegistered();
        assertTrue(ElibSettingsManager.setShowOptionsButton(false));
        assertFalse(ElibSettingsManager.setModMenuIntegration(false));
        assertFalse(ElibSettingsManager.shouldShowOptionsButton());

        assertTrue(ElibSettingsManager.setShowOptionsButton(true));
        assertTrue(ElibSettingsManager.setModMenuIntegration(false));
        assertTrue(ElibSettingsManager.setConfigNotifications(false));
        assertFalse(ElibSettingsManager.get().configNotifications);
        assertFalse(ElibSettingsManager.setShowOptionsButton(false));
        assertTrue(Files.readString(configFile)
            .contains("\"modMenuIntegration\": false"));
        assertTrue(ElibSettingsManager.setLanguage("fi_fi"));
        assertEquals("fi_fi", ElibSettingsManager.languagePreference());
        assertTrue(Files.readString(configFile).contains("\"language\": \"fi_fi\""));

        ElibSettingsManager.get().noDarknessAndBlindness = true;
        ElibSettingsManager.get().noDistanceFog = false;
        ElibSettingsManager.get().noWaterFog = false;
        ElibSettingsManager.get().noPumpkinOverlay = true;
        assertTrue(ElibSettingsManager.save());
        ElibSettings saved = new Gson().fromJson(Files.readString(configFile), ElibSettings.class);
        assertTrue(saved.noDarknessAndBlindness);
        assertEquals(List.of(false, true, false, true, true), fogSettings(saved));
        assertTrue(saved.noPumpkinOverlay);

        verifyFailedChangesKeepLiveSettings(configFile);

        ElibSettingsManager.get().noDistanceFog = true;
        ElibSettingsManager.get().noWaterFog = true;
        assertTrue(ElibSettingsManager.resetToDefaults());
        assertTrue(ElibSettingsManager.get().showOptionsButton);
        assertTrue(ElibSettingsManager.get().modMenuIntegration);
        assertTrue(ElibSettingsManager.get().configNotifications);
        assertEquals("auto", ElibSettingsManager.languagePreference());
        assertFalse(ElibSettingsManager.get().noDarknessAndBlindness);
        assertEquals(List.of(false, false, false, false, false), fogSettings(ElibSettingsManager.get()));
        assertFalse(ElibSettingsManager.get().noPumpkinOverlay);
    }

    private static void verifyFailedChangesKeepLiveSettings(Path configFile) throws Exception {
        ElibSettings live = ElibSettingsManager.get();
        Gson gson = new Gson();
        String previous = gson.toJson(live);
        Path saved = Files.move(configFile, configFile.resolveSibling("original.json"));
        Files.createDirectory(configFile);
        try {
            assertFalse(ElibSettingsManager.setModMenuIntegration(true));
            assertEquals(previous, gson.toJson(live));
            assertFalse(ElibSettingsManager.setConfigNotifications(true));
            assertEquals(previous, gson.toJson(live));
            assertFalse(ElibSettingsManager.setLanguage("de_de"));
            assertEquals(previous, gson.toJson(live));
            assertFalse(ElibSettingsManager.resetToDefaults());
            assertSame(live, ElibSettingsManager.get());
            assertEquals(previous, gson.toJson(live));
            live.modMenuIntegration = true;
            assertFalse(ElibSettingsManager.setShowOptionsButton(false));
            assertTrue(live.showOptionsButton);
            live.modMenuIntegration = false;
        } finally {
            Files.delete(configFile);
            Files.move(saved, configFile);
        }
        assertEquals(previous, gson.toJson(gson.fromJson(Files.readString(configFile), ElibSettings.class)));
    }

    private static List<Boolean> fogSettings(ElibSettings settings) {
        return List.of(settings.noDistanceFog, settings.noAtmosphericFog, settings.noWaterFog,
            settings.noLavaFog, settings.noPowderSnowFog);
    }
}
