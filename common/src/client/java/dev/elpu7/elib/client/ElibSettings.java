package dev.elpu7.elib.client;

import com.google.gson.annotations.SerializedName;

public final class ElibSettings {
    public boolean showOptionsButton = true;
    public boolean modMenuIntegration = true;
    public boolean configNotifications = true;
    public boolean noDarknessAndBlindness = false;
    public boolean noDistanceFog = false;
    public boolean noAtmosphericFog = false;
    public boolean noWaterFog = false;
    public boolean noLavaFog = false;
    public boolean noPowderSnowFog = false;
    public boolean noPumpkinOverlay = false;
    public String language = ElibLanguage.AUTOMATIC;

    @SerializedName("noFog")
    private Boolean legacyNoFog;

    void copyFrom(ElibSettings source) {
        showOptionsButton = source.showOptionsButton;
        modMenuIntegration = source.modMenuIntegration;
        configNotifications = source.configNotifications;
        noDarknessAndBlindness = source.noDarknessAndBlindness;
        noDistanceFog = source.noDistanceFog;
        noAtmosphericFog = source.noAtmosphericFog;
        noWaterFog = source.noWaterFog;
        noLavaFog = source.noLavaFog;
        noPowderSnowFog = source.noPowderSnowFog;
        noPumpkinOverlay = source.noPumpkinOverlay;
        language = source.language;
        legacyNoFog = source.legacyNoFog;
    }

    void migrateLegacyFog() {
        if (Boolean.TRUE.equals(legacyNoFog)) {
            setFogHidden(true);
        }
        // Gson omits the legacy key on subsequent saves.
        legacyNoFog = null;
    }

    void setFogHidden(boolean hidden) {
        noDistanceFog = hidden;
        noAtmosphericFog = hidden;
        noWaterFog = hidden;
        noLavaFog = hidden;
        noPowderSnowFog = hidden;
    }
}
