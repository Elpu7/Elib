package dev.elpu7.elib.mixin.client;

import dev.elpu7.elib.client.ElibSettingsManager;
import dev.elpu7.elib.client.ElibVisualTweaks;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow @Final private GameRenderState gameRenderState;

    @Inject(method = "extractCamera", at = @At("TAIL"))
    private void elib$applyCameraSettings(CallbackInfo ci) {
        ElibVisualTweaks.applyCameraSettings(gameRenderState.levelRenderState.cameraRenderState,
            ElibSettingsManager.get());
    }
}
