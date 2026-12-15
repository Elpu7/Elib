package dev.elpu7.elib.client;

import dev.elpu7.elib.config.JsonConfigStore;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ElibSettingsManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("elib");

    private static JsonConfigStore<ElibSettings> store;
    private static boolean modMenuAvailable;
    private static boolean modMenuRegistered;

    private ElibSettingsManager() {
    }

    public static void initialize(Path configDirectory) {
        if (store != null) {
            return;
        }

        Path configPath = Objects.requireNonNull(configDirectory, "configDirectory").resolve("elib.json");
        store = new JsonConfigStore<>(configPath, ElibSettings.class, ElibSettings::new,
            ElibSettingsManager::sanitize, LOGGER);
        store.load();
    }

    public static ElibSettings get() {
        return Objects.requireNonNull(store, "Elib settings have not been initialized").get();
    }

    public static boolean save() {
        return Objects.requireNonNull(store, "Elib settings have not been initialized").save();
    }

    public static void markModMenuAvailable() {
        modMenuAvailable = true;
    }

    public static boolean isModMenuAvailable() {
        return modMenuAvailable;
    }

    public static void markModMenuRegistered() {
        modMenuRegistered = true;
    }

    public static boolean shouldShowOptionsButton() {
        ElibSettings settings = get();
        return settings.showOptionsButton || !modMenuRegistered || !settings.modMenuIntegration;
    }

    public static boolean canHideOptionsButton() {
        return modMenuRegistered && get().modMenuIntegration;
    }

    public static boolean canDisableModMenuIntegration() {
        return get().showOptionsButton;
    }

    public static boolean setShowOptionsButton(boolean enabled) {
        if (!enabled && !canHideOptionsButton()) {
            return false;
        }
        return update(settings -> settings.showOptionsButton = enabled);
    }

    public static boolean setModMenuIntegration(boolean enabled) {
        if (!enabled && !canDisableModMenuIntegration()) {
            return false;
        }
        return update(settings -> settings.modMenuIntegration = enabled);
    }

    public static boolean setConfigNotifications(boolean enabled) {
        return update(settings -> settings.configNotifications = enabled);
    }

    /**
     * Gets the shared language preference without requiring settings to be initialized.
     * @return the saved locale code, or {@code auto} before client settings have loaded
     */
    public static String languagePreference() {
        return store == null ? ElibLanguage.AUTOMATIC : get().language;
    }

    /**
     * Saves the language shared by Elib and registered mods. Call {@link ElibLanguage#refresh()}
     * on the client thread after a successful change.
     *
     * @param language a supported locale code or {@code auto}
     * @return whether the preference was saved
     */
    public static boolean setLanguage(String language) {
        return update(settings -> settings.language = ElibLanguage.normalizePreference(language));
    }

    public static boolean resetToDefaults() {
        return update(settings -> settings.copyFrom(new ElibSettings()));
    }

    private static boolean update(Consumer<ElibSettings> change) {
        ElibSettings live = get();
        ElibSettings previous = new ElibSettings();
        previous.copyFrom(live);
        change.accept(live);
        if (save()) {
            return true;
        }
        // Open screens hold references to this instance.
        live.copyFrom(previous);
        return false;
    }

    private static void sanitize(ElibSettings settings) {
        settings.migrateLegacyFog();
        settings.language = ElibLanguage.normalizePreference(settings.language);
        if (!settings.showOptionsButton && !settings.modMenuIntegration) {
            settings.showOptionsButton = true;
        }
    }
}
