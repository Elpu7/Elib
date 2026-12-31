package dev.elpu7.elib.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class VersionedJsonConfigStoreTest {
    @TempDir
    Path directory;

    @Test
    void rejectsGapsDuplicateOrOutOfOrderSteps() {
        var zero = new ConfigMigrations.Step(0, json -> { });
        var one = new ConfigMigrations.Step(1, json -> { });
        assertThrows(IllegalArgumentException.class, () -> new ConfigMigrations(0, 2, zero));
        assertThrows(IllegalArgumentException.class, () -> new ConfigMigrations(0, 2, one, zero));
        assertThrows(IllegalArgumentException.class, () -> new ConfigMigrations(0, 2, zero, zero));
        assertThrows(IllegalArgumentException.class, () -> new ConfigMigrations(2, 1));
        assertThrows(IllegalArgumentException.class, () -> new ConfigMigrations.Step(-1, json -> { }));
        assertThrows(NullPointerException.class, () -> new ConfigMigrations.Step(0, null));
    }

    @Test
    void migratesUntaggedSettingsBeforeDeserializingAndPreservesUnknownValues() throws IOException {
        Path path = directory.resolve("settings.json");
        String original = """
            {
              "oldSpeed": "7",
              "unrecognized": {"label": "custom", "unset": null}
            }
            """;
        Files.writeString(path, original);
        AtomicInteger steps = new AtomicInteger();
        var migrations = new ConfigMigrations(0, 2,
            new ConfigMigrations.Step(0, json -> {
                assertEquals(0, steps.getAndIncrement());
                json.addProperty("speed", json.remove("oldSpeed").getAsInt());
            }),
            new ConfigMigrations.Step(1, json -> {
                assertEquals(1, steps.getAndIncrement());
                json.addProperty("badge", "selected");
            }));
        var store = store(path, migrations);

        store.load();
        assertEquals(7, store.get().speed);
        assertEquals("selected", store.get().badge);
        assertEquals(2, steps.get());
        JsonObject saved = read(path);
        assertEquals(2, saved.get("_schemaVersion").getAsInt());
        assertEquals(7, saved.get("speed").getAsInt());
        assertFalse(saved.has("oldSpeed"));
        assertTrue(saved.getAsJsonObject("unrecognized").get("unset").isJsonNull());
        assertEquals("custom", saved.getAsJsonObject("unrecognized").get("label").getAsString());
        assertEquals(List.of(original), backups());

        store.load();
        assertEquals(2, steps.get());
        assertEquals(List.of(original), backups());
    }

    @Test
    void startsAtStoredVersionAndLoadsLatestWithoutRewriting() throws IOException {
        Path path = directory.resolve("settings.json");
        Files.writeString(path, "{\"_schemaVersion\":1,\"speed\":7}");
        var store = store(path, new ConfigMigrations(0, 2,
            new ConfigMigrations.Step(0, json -> { throw new AssertionError("obsolete step ran"); }),
            new ConfigMigrations.Step(1, json -> json.addProperty("badge", "migrated"))));

        store.load();
        assertEquals("migrated", store.get().badge);
        assertEquals(7, store.get().speed);
        assertEquals(2, read(path).get("_schemaVersion").getAsInt());
        String migrated = Files.readString(path);
        store.load();
        assertEquals(migrated, Files.readString(path));
        assertEquals(1, backups().size());
    }

    @Test
    void createsMissingFileAtCurrentSchemaWithoutRunningOldSteps() throws IOException {
        Path path = directory.resolve("settings.json");
        var store = store(path, new ConfigMigrations(1, 2,
            new ConfigMigrations.Step(1, json -> { throw new AssertionError("new file migrated"); })));
        store.load();
        assertEquals(5, store.get().speed);
        assertEquals(2, read(path).get("_schemaVersion").getAsInt());
        assertTrue(backups().isEmpty());
    }

    @Test
    void throwingMigrationLeavesOriginalAndBlocksSave() throws IOException {
        Path path = directory.resolve("settings.json");
        String original = "{\"speed\":7}";
        Files.writeString(path, original);
        var store = store(path, new ConfigMigrations(0, 2,
            new ConfigMigrations.Step(0, json -> json.addProperty("speed", 3)),
            new ConfigMigrations.Step(1, json -> { throw new IllegalStateException("migration failed"); })));

        store.load();
        assertEquals(5, store.get().speed);
        assertFalse(store.save());
        assertEquals(original, Files.readString(path));
        assertTrue(backups().isEmpty());

        Files.writeString(path, "{\"_schemaVersion\":2,\"speed\":7}");
        store.load();
        assertEquals(7, store.get().speed);
        assertTrue(store.save());
    }

    @Test
    void rejectsInvalidSchemaAndUndeserializableMigration() throws IOException {
        Path path = directory.resolve("settings.json");
        var store = store(path, new ConfigMigrations(0, 1,
            new ConfigMigrations.Step(0, json -> json.add("speed", new JsonObject()))));

        for (String invalid : List.of("[]", "{broken!", "{\"_schemaVersion\":null}",
                                      "{\"_schemaVersion\":\"1\"}", "{\"_schemaVersion\":1.5}", "{}")) {
            Files.writeString(path, invalid);
            store.load();
            assertFalse(store.save(), invalid);
            assertEquals(invalid, Files.readString(path));
        }
        assertTrue(backups().isEmpty());
    }

    @Test
    void refusesToOverwriteFutureSchemaEvenBeforeLoading() throws IOException {
        Path path = directory.resolve("settings.json");
        String future = "{\"_schemaVersion\":2,\"newOption\":true}";
        Files.writeString(path, future);
        var store = store(path, new ConfigMigrations(1, 1));

        assertFalse(store.save());
        store.load();
        assertEquals(5, store.get().speed);
        assertFalse(store.save());
        assertEquals(future, Files.readString(path));
        assertTrue(backups().isEmpty());
    }

    @Test
    void refusesToOverwriteLegacyFileBeforeItHasBeenMigrated() throws IOException {
        Path path = directory.resolve("settings.json");
        String original = "{\"speed\":7}";
        Files.writeString(path, original);
        var store = store(path, new ConfigMigrations(0, 0));
        assertFalse(store.save());
        assertEquals(original, Files.readString(path));
        store.load();
        assertEquals(7, store.get().speed);
        assertTrue(store.save());
        assertEquals(List.of(original), backups());
    }

    @Test
    void checksForNewerFileAgainBeforeSave() throws IOException {
        Path path = directory.resolve("settings.json");
        var store = store(path, new ConfigMigrations(1, 1));
        store.load();
        String future = "{\"_schemaVersion\":2,\"speed\":9}";
        Files.writeString(path, future);

        store.get().speed = 2;
        assertFalse(store.save());
        assertEquals(future, Files.readString(path));
    }

    @Test
    void migratesAndSavesThroughSymlinkWithoutReplacingIt() throws IOException {
        Path target = directory.resolve("target.json");
        Path link = Files.createSymbolicLink(directory.resolve("settings.json"), target.getFileName());
        String original = "{\"speed\":7}";
        Files.writeString(target, original);
        var store = store(link, new ConfigMigrations(1, 1));

        store.load();
        assertEquals(List.of(original), backups());
        assertEquals(7, store.get().speed);
        assertEquals(1, read(target).get("_schemaVersion").getAsInt());
        store.get().speed = 8;
        assertTrue(store.save());
        assertTrue(Files.isSymbolicLink(link));
        assertEquals(8, read(target).get("speed").getAsInt());
    }

    @Test
    void failedConcurrentReplacementKeepsTheNewFileAndTheOriginalBackup() throws IOException {
        Path path = directory.resolve("settings.json");
        String original = "{\"speed\":7}";
        String replacement = "{\"_schemaVersion\":3,\"speed\":10}";
        Files.writeString(path, original);
        var store = store(path, new ConfigMigrations(0, 1, new ConfigMigrations.Step(0, json -> {
            try {
                Files.writeString(path, replacement);
            } catch (IOException exception) {
                throw new AssertionError(exception);
            }
        })));

        store.load();
        assertEquals(replacement, Files.readString(path));
        assertEquals(List.of(original), backups());
        assertFalse(store.save());
        try (Stream<Path> paths = Files.list(directory)) {
            assertFalse(paths.anyMatch(file -> file.toString().endsWith(".tmp")));
        }
    }

    @Test
    void oldConstructorStillUsesPlainJson() throws IOException {
        Path path = directory.resolve("settings.json");
        var store = new JsonConfigStore<>(path, Settings.class, Settings::new, value -> { },
            LoggerFactory.getLogger(VersionedJsonConfigStoreTest.class));
        store.load();
        assertNull(read(path).get("_schemaVersion"));
    }

    private List<String> backups() throws IOException {
        try (Stream<Path> paths = Files.list(directory)) {
            List<Path> backups = paths.filter(path -> path.getFileName().toString().contains(".pre-migration-")).toList();
            var contents = new ArrayList<String>();
            for (Path path : backups) {
                contents.add(Files.readString(path));
            }
            return contents;
        }
    }

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static JsonConfigStore<Settings> store(Path path, ConfigMigrations migrations) {
        return new JsonConfigStore<>(path, Settings.class, Settings::new,
            value -> value.speed = Math.clamp(value.speed, 1, 10),
            LoggerFactory.getLogger(VersionedJsonConfigStoreTest.class), migrations);
    }

    private static final class Settings {
        int speed = 5;
        String badge = "default";
    }
}
