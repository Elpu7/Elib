package dev.elpu7.elib.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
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

    private final Path path;
    private final Class<T> type;
    private final Supplier<T> defaults;
    private final Consumer<T> sanitize;
    private final Logger logger;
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
        this.path = Objects.requireNonNull(path, "path").toAbsolutePath().normalize();
        this.type = Objects.requireNonNull(type, "type");
        this.defaults = Objects.requireNonNull(defaults, "defaults");
        this.sanitize = Objects.requireNonNull(sanitize, "sanitize");
        this.logger = Objects.requireNonNull(logger, "logger");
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
     * A malformed file is backed up before defaults are saved. An unreadable
     * file is left in place and defaults are used only in memory. If reading or
     * backing up fails, saves are blocked until a subsequent load succeeds.
     */
    public void load() {
        try {
            // Read first so Gson cannot wrap a filesystem error as a JSON parse error.
            String json = Files.readString(path);
            T loaded = GSON.fromJson(json, type);
            if (loaded == null) {
                throw new IllegalArgumentException("Config file contains null");
            }
            sanitize.accept(loaded);
            config = loaded;
            saveBlocked = false;
        } catch (NoSuchFileException exception) {
            // A dangling symbolic link must not be replaced with a new file.
            saveBlocked = !Files.notExists(path, java.nio.file.LinkOption.NOFOLLOW_LINKS);
            config = newDefaults();
            if (!saveBlocked) {
                save();
            }
        } catch (IOException exception) {
            saveBlocked = true;
            logger.error("Failed to read config {}; using defaults without overwriting it", path, exception);
            config = newDefaults();
        } catch (RuntimeException exception) {
            logger.error("Failed to parse config {}; using defaults", path, exception);
            saveBlocked = !backupBrokenConfig();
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
            logger.warn("Refusing to overwrite unreadable or unbacked config {}", path);
            return false;
        }
        Path temporaryPath = null;

        try {
            sanitize.accept(config);
            Path target = Files.isSymbolicLink(path) ? path.toRealPath() : path;
            Files.createDirectories(target.getParent());
            temporaryPath = Files.createTempFile(target.getParent(), target.getFileName() + "-", ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporaryPath)) {
                GSON.toJson(config, writer);
            }

            try {
                Files.move(temporaryPath, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryPath, target, StandardCopyOption.REPLACE_EXISTING);
            }
            temporaryPath = null;
            return true;
        } catch (IOException | RuntimeException exception) {
            logger.error("Failed to save config {}", path, exception);
            return false;
        } finally {
            if (temporaryPath != null) {
                try {
                    Files.deleteIfExists(temporaryPath);
                } catch (IOException exception) {
                    logger.warn("Failed to remove temporary config {}", temporaryPath, exception);
                }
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
