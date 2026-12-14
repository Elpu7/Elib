package dev.elpu7.elib.client;

import java.util.Map;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.FogType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ElibVisualTweaksTest {
    private static final Map<FogType, Integer> MEDIUM_FLAGS = Map.of(
        FogType.NONE, 2, FogType.ATMOSPHERIC, 2, FogType.WATER, 4, FogType.LAVA, 8, FogType.POWDER_SNOW, 16);

    @Test
    void distanceEnvironmentAndStatusFogCanBeChangedIndependently() {
        for (FogType type : FogType.values()) {
            for (int flags = 0; flags < 128; flags++) {
                checkFogSettings(type, flags);
            }
        }
    }

    private static void checkFogSettings(FogType type, int flags) {
        ElibSettings settings = new ElibSettings();
        settings.noDistanceFog = (flags & 1) != 0;
        settings.noAtmosphericFog = (flags & 2) != 0;
        settings.noWaterFog = (flags & 4) != 0;
        settings.noLavaFog = (flags & 8) != 0;
        settings.noPowderSnowFog = (flags & 16) != 0;
        settings.noDarknessAndBlindness = (flags & 32) != 0;
        boolean effectActive = (flags & 64) != 0;
        var camera = new CameraRenderState();
        camera.fogType = type;
        camera.entityRenderState.doesMobEffectBlockSky = effectActive;
        var fog = camera.fogData;
        fog.renderDistanceStart = 100;
        fog.renderDistanceEnd = 120;
        fog.shouldCreateBossFog = true;
        fog.environmentalStart = 5;
        fog.environmentalEnd = 10;
        fog.skyEnd = 20;
        fog.cloudEnd = 30;
        fog.color.set(0.1F, 0.2F, 0.3F, 1.0F);

        boolean hideMedium = (flags & MEDIUM_FLAGS.get(type)) != 0;
        boolean keepEffect = effectActive && !settings.noDarknessAndBlindness;
        boolean clearEnvironment = hideMedium && !keepEffect;
        FogType visibleType = hideMedium && (type == FogType.LAVA || type == FogType.POWDER_SNOW)
            ? FogType.ATMOSPHERIC : type;

        String context = type + " with flags " + flags;
        assertEquals(visibleType, ElibVisualTweaks.visibleFogType(type, settings), context);
        ElibVisualTweaks.applyCameraSettings(camera, settings);
        assertEquals(visibleType, camera.fogType, context);
        assertEquals(keepEffect, camera.entityRenderState.doesMobEffectBlockSky, context);
        assertEquals(settings.noDistanceFog ? Float.MAX_VALUE : 100, fog.renderDistanceStart, context);
        assertEquals(settings.noDistanceFog ? Float.MAX_VALUE : 120, fog.renderDistanceEnd, context);
        assertEquals(!settings.noAtmosphericFog, fog.shouldCreateBossFog, context);
        assertEquals(clearEnvironment ? Float.MAX_VALUE : 5, fog.environmentalStart, context);
        assertEquals(clearEnvironment ? Float.MAX_VALUE : 10, fog.environmentalEnd, context);
        assertEquals(clearEnvironment ? Float.MAX_VALUE : 20, fog.skyEnd, context);
        assertEquals(clearEnvironment ? Float.MAX_VALUE : 30, fog.cloudEnd, context);
        assertEquals(0.1F, fog.color.x, context);
    }

    @Test
    void onlyHidesTheVanillaPumpkinTextureWhenEnabled() {
        ElibSettings settings = new ElibSettings();
        Identifier pumpkin = Identifier.withDefaultNamespace("textures/misc/pumpkinblur.png");
        assertFalse(ElibVisualTweaks.hideOverlay(pumpkin, settings));
        settings.noPumpkinOverlay = true;
        assertTrue(ElibVisualTweaks.hideOverlay(pumpkin, settings));
        assertFalse(ElibVisualTweaks.hideOverlay(
            Identifier.withDefaultNamespace("textures/misc/powder_snow_outline.png"), settings));
        assertFalse(ElibVisualTweaks.hideOverlay(
            Identifier.fromNamespaceAndPath("other", pumpkin.getPath()), settings));
    }
}
