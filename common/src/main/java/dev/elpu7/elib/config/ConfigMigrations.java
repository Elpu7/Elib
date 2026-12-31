package dev.elpu7.elib.config;

import com.google.gson.JsonObject;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * An ordered, contiguous chain of JSON config migrations. The reserved root
 * property {@value #VERSION_KEY} identifies the schema. Untagged files are
 * interpreted as the configured legacy version.
 */
public final class ConfigMigrations {
    /** Reserved root property used by versioned stores. */
    public static final String VERSION_KEY = "_schemaVersion";

    private final int legacyVersion;
    private final int currentVersion;
    private final List<Step> steps;

    /**
     * Defines the supported schema range and validates the migration chain.
     * Each step advances exactly one version and modifies the supplied JSON
     * object in place. Steps should retain settings they do not recognize.
     *
     * @param legacyVersion version of untagged files and the oldest supported schema
     * @param currentVersion schema version written by the store
     * @param steps all steps in order from the legacy version to the current version
     * @throws IllegalArgumentException if the range or chain is invalid
     */
    public ConfigMigrations(int legacyVersion, int currentVersion, Step... steps) {
        this.steps = List.of(steps);
        if (legacyVersion < 0 || currentVersion < legacyVersion
            || currentVersion - legacyVersion != this.steps.size()) {
            throw new IllegalArgumentException("Expected one migration per schema version");
        }
        for (int i = 0; i < this.steps.size(); i++) {
            if (this.steps.get(i).fromVersion() != legacyVersion + i) {
                throw new IllegalArgumentException("Out-of-order migration at schema " + (legacyVersion + i));
            }
        }
        this.legacyVersion = legacyVersion;
        this.currentVersion = currentVersion;
    }

    /**
     * A transformation from a schema version to its immediate successor.
     *
     * @param fromVersion schema to transform
     * @param transform edits a config document before it is deserialized
     */
    public record Step(int fromVersion, Consumer<JsonObject> transform) {
        /** Validates the step's version and callback. */
        public Step {
            if (fromVersion < 0 || fromVersion == Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Invalid migration source version");
            }
            Objects.requireNonNull(transform, "transform");
        }
    }

    int readVersion(JsonObject json) {
        var tag = json.get(VERSION_KEY);
        int version = legacyVersion;
        if (tag != null) {
            if (!tag.isJsonPrimitive() || !tag.getAsJsonPrimitive().isNumber()
                || !tag.getAsString().matches("0|[1-9][0-9]*")) {
                throw new IllegalArgumentException("Invalid config schema version");
            }
            version = Integer.parseInt(tag.getAsString());
        }
        if (version < legacyVersion || version > currentVersion) {
            throw new IllegalArgumentException("Unsupported config schema version " + version
                + " (supported: " + legacyVersion + "–" + currentVersion + ")");
        }
        return version;
    }

    boolean needsMigration(JsonObject json, int version) {
        return version != currentVersion || !json.has(VERSION_KEY);
    }

    void migrate(JsonObject json, int version) {
        json.remove(VERSION_KEY);
        for (int i = version - legacyVersion; i < steps.size(); i++) {
            steps.get(i).transform().accept(json);
        }
    }

    void stamp(JsonObject json) {
        json.addProperty(VERSION_KEY, currentVersion);
    }
}
