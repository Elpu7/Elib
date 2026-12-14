package dev.elpu7.elib.client;

import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.FogType;

/** Adjusts only the client render state, leaving the camera entity and its effects intact. */
public final class ElibVisualTweaks {
    private static final Identifier PUMPKIN = Identifier.withDefaultNamespace("textures/misc/pumpkinblur.png");

    private ElibVisualTweaks() {
    }

    public static boolean hideOverlay(Identifier texture, ElibSettings settings) {
        return settings.noPumpkinOverlay && PUMPKIN.equals(texture);
    }

    // Lava and powder snow take priority over status effects and also hide the sky.
    // Let vanilla choose effect fog first when the current medium's fog is hidden.
    public static FogType visibleFogType(FogType type, ElibSettings settings) {
        return switch (type) {
            case LAVA -> settings.noLavaFog ? FogType.ATMOSPHERIC : type;
            case POWDER_SNOW -> settings.noPowderSnowFog ? FogType.ATMOSPHERIC : type;
            default -> type;
        };
    }

    public static void applyCameraSettings(CameraRenderState camera, ElibSettings settings) {
        if (settings.noDarknessAndBlindness) {
            camera.entityRenderState.doesMobEffectBlockSky = false;
        }
        // Match vanilla's FogMode.NONE distances without replacing the world's background color.
        FogData fog = camera.fogData;
        if (settings.noDistanceFog) {
            fog.renderDistanceStart = Float.MAX_VALUE;
            fog.renderDistanceEnd = Float.MAX_VALUE;
        }
        if (settings.noAtmosphericFog) {
            fog.shouldCreateBossFog = false;
        }

        FogType type = camera.fogType;
        boolean hideEnvironment = switch (type) {
            case NONE, ATMOSPHERIC -> settings.noAtmosphericFog;
            case WATER -> settings.noWaterFog;
            case LAVA -> settings.noLavaFog;
            case POWDER_SNOW -> settings.noPowderSnowFog;
        };
        camera.fogType = visibleFogType(type, settings);
        // Blindness and Darkness use the same distance fields as environmental fog.
        if (hideEnvironment && !camera.entityRenderState.doesMobEffectBlockSky) {
            fog.environmentalStart = Float.MAX_VALUE;
            fog.environmentalEnd = Float.MAX_VALUE;
            fog.skyEnd = Float.MAX_VALUE;
            fog.cloudEnd = Float.MAX_VALUE;
        }
    }
}
