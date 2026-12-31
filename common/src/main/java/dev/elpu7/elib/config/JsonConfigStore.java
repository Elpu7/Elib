package dev.elpu7.elib.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Stores one JSON configuration file. The caller owns the configuration type,
 * defaults, validation, and the point at which the configuration is saved.
 * Validation must modify the supplied object in place, so references held by
 * screens and controllers remain valid.
 *
 * @param <T> the mod's configuration type
 */
public final class JsonConfigStore<T> {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson VERSIONED_GSON = new GsonBuilder()
        .setStrictness(Strictness.STRICT).setPrettyPrinting().serializeNulls().create();

    private final Path path;
    private final Class<T> type;
    private final Supplier<T> defaults;
    private final Consumer<T> sanitize;
    private final Logger logger;
    private final ConfigMigrations migrations;
    private T config;
    private boolean saveBlocked;

    /**
     * Creates a store with the caller's defaults and validation rules.
     *
     * @param path file to read and write
     * @param type configuration class used for JSON deserialization
     * @param defaults supplies a new default configuration
     * @param sanitize validates or repairs a configuration in place
     * @param logger receives read and write errors
     */
    public JsonConfigStore(
        Path path,
        Class<T> type,
        Supplier<T> defaults,
        Consumer<T> sanitize,
        Logger logger
    ) {
        this(path, type, defaults, sanitize, logger, null);
    }

    /**
     * Creates a store with optional schema migrations. In versioned mode, JSON
     * roots must be objects and {@link ConfigMigrations#VERSION_KEY} is reserved.
     * Call {@link #load()} before editing an existing configuration.
     *
     * @param path file to read and write
     * @param type configuration class used for JSON deserialization
     * @param defaults supplies a new default configuration
     * @param sanitize validates or repairs a configuration in place
     * @param logger receives read and write errors
     * @param migrations the schema migration chain, or {@code null} for unversioned storage
     */
    public JsonConfigStore(
        Path path,
        Class<T> type,
        Supplier<T> defaults,
        Consumer<T> sanitize,
        Logger logger,
        ConfigMigrations migrations
    ) {
        this.path = Objects.requireNonNull(path, "path").toAbsolutePath().normalize();
        this.type = Objects.requireNonNull(type, "type");
        this.defaults = Objects.requireNonNull(defaults, "defaults");
        this.sanitize = Objects.requireNonNull(sanitize, "sanitize");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.migrations = migrations;
        this.config = newDefaults();
    }

    /**
     * Gets the active configuration object, which the caller may edit before saving.
     *
     * @return the current, mutable configuration object
     */
    public T get() {
        return config;
    }

    /**
     * Gets the file used by this store.
     *
     * @return the normalized absolute path of the configuration file
     */
    public Path path() {
        return path;
    }

    /**
     * Loads the file, creating it with defaults only when it is missing.
     * An unversioned store backs up malformed files before saving defaults.
     * An unreadable file is left in place and defaults are used only in memory.
     * If reading or backing up fails, saves are blocked until a subsequent
     * load succeeds.
     * A versioned store backs up successfully migrated files before replacing
     * them. Invalid, unsupported or failed migrations leave the source intact.
     */
    public void load() {
        String source;
        try {
            // Read first so Gson cannot wrap a filesystem error as a JSON parse error.
            source = Files.readString(path);
        } catch (NoSuchFileException exception) {
            // A dangling symbolic link must not be replaced with a new file.
            saveBlocked = !Files.notExists(path, LinkOption.NOFOLLOW_LINKS);
            config = newDefaults();
            if (!saveBlocked) {
                save();
            }
            return;
        } catch (IOException | SecurityException exception) {
            saveBlocked = true;
            logger.error("Failed to read config {}; using defaults without overwriting it", path, exception);
            config = newDefaults();
            return;
        }

        try {
            if (migrations == null) {
                T loaded = Objects.requireNonNull(GSON.fromJson(source, type), "Config file contains null");
                sanitize.accept(loaded);
                config = loaded;
            } else {
                config = loadVersioned(source);
            }
            saveBlocked = false;
        } catch (IOException | RuntimeException exception) {
            if (migrations != null) {
                saveBlocked = true;
                logger.error("Failed to load versioned config {}; leaving it intact", path, exception);
            } else {
                logger.error("Failed to parse config {}; using defaults", path, exception);
                saveBlocked = !backupBrokenConfig();
            }
            config = newDefaults();
            if (!saveBlocked) {
                save();
            }
        }
    }

    /**
     * Writes through a temporary file, leaving the previous file intact on failure.
     *
     * @return {@code true} if the configuration was written successfully
     */
    public boolean save() {
        if (saveBlocked) {
            logger.warn("Refusing to overwrite config {} after an unsuccessful load", path);
            return false;
        }
        try {
            sanitize.accept(config);
            Path target = Files.isSymbolicLink(path) ? path.toRealPath() : path;
            if (migrations == null) {
                write(target, config, null);
            } else {
                String previous = readExistingVersioned(target);
                JsonObject document = GSON.toJsonTree(config).getAsJsonObject();
                migrations.stamp(document);
                write(target, document, previous);
            }
            return true;
        } catch (IOException | RuntimeException exception) {
            logger.error("Failed to save config {}", path, exception);
            return false;
        }
    }

    private T loadVersioned(String source) throws IOException {
        JsonObject document = parseObject(source);
        int version = migrations.readVersion(document);
        boolean migrate = migrations.needsMigration(document, version);
        if (migrate) {
            migrations.migrate(document, version);
        } else {
            document.remove(ConfigMigrations.VERSION_KEY);
        }
        T loaded = Objects.requireNonNull(GSON.fromJson(document, type), "Config file contains null");
        sanitize.accept(loaded);
        if (migrate) {
            Path target = Files.isSymbolicLink(path) ? path.toRealPath() : path;
            // Write the edited JSON tree so unknown properties survive the migration.
            migrations.stamp(document);
            Path backup = Files.createTempFile(path.getParent(), path.getFileName() + ".pre-migration-", ".json");
            Files.writeString(backup, source);
            write(target, document, source);
        }
        return loaded;
    }

    private String readExistingVersioned(Path target) throws IOException {
        String contents;
        try {
            contents = Files.readString(target);
        } catch (NoSuchFileException exception) {
            if (Files.notExists(target, LinkOption.NOFOLLOW_LINKS)) {
                return null;
            }
            throw exception;
        }
        JsonObject document = parseObject(contents);
        if (migrations.needsMigration(document, migrations.readVersion(document))) {
            throw new IllegalStateException("Load the configuration before saving to migrate it safely");
        }
        return contents;
    }

    private static JsonObject parseObject(String source) {
        return Objects.requireNonNull(VERSIONED_GSON.fromJson(source, JsonObject.class),
            "Expected a JSON config object");
    }

    private void write(Path target, Object contents, String expected) throws IOException {
        Files.createDirectories(target.getParent());
        Path temporaryPath = Files.createTempFile(target.getParent(), target.getFileName() + "-", ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temporaryPath)) {
                (migrations == null ? GSON : VERSIONED_GSON).toJson(contents, writer);
            }
            if (expected != null && !Files.readString(target).equals(expected)) {
                throw new IOException("Config changed before replacement");
            }
            try {
                Files.move(temporaryPath, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryPath, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            try {
                Files.deleteIfExists(temporaryPath);
            } catch (IOException exception) {
                logger.warn("Failed to remove temporary config {}", temporaryPath, exception);
            }
        }
    }

    private T newDefaults() {
        T value = Objects.requireNonNull(defaults.get(), "defaults returned null");
        sanitize.accept(value);
        return value;
    }

    private boolean backupBrokenConfig() {
        Path backupPath = path.resolveSibling(path.getFileName() + ".broken-" + System.currentTimeMillis());
        try {
            // Keep the original in place until the replacement is ready.
            Files.copy(path, backupPath);
            logger.warn("Copied broken config {} to {}", path, backupPath);
            return true;
        } catch (IOException exception) {
            logger.error("Failed to back up broken config {}", path, exception);
            return false;
        }
    }
}
