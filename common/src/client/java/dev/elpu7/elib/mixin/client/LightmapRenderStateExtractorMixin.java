package dev.elpu7.elib.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.elpu7.elib.client.ElibSettingsManager;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapRenderStateExtractorMixin {
    // The blend factor drives both the brightness reduction and the pulsing lightmap.
    @ModifyExpressionValue(method = "extract", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F"))
    private float elib$darknessBlend(float blend) {
        return ElibSettingsManager.get().noDarknessAndBlindness ? 0.0F : blend;
    }
}
