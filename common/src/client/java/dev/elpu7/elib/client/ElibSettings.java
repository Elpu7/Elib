package dev.elpu7.elib.client;

public final class ElibSettings {
    public boolean showOptionsButton = true;
    public boolean modMenuIntegration = true;
    public boolean configNotifications = true;
    public String language = ElibLanguage.AUTOMATIC;

    void copyFrom(ElibSettings source) {
        showOptionsButton = source.showOptionsButton;
        modMenuIntegration = source.modMenuIntegration;
        configNotifications = source.configNotifications;
        language = source.language;
    }
}
