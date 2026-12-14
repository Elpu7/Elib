package dev.elpu7.elib.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.elpu7.elib.client.ElibSettingsManager;
import dev.elpu7.elib.client.ElibVisualTweaks;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @ModifyReturnValue(method = "getFogType", at = @At("RETURN"))
    private FogType elib$selectFogType(FogType type) {
        return ElibVisualTweaks.visibleFogType(type, ElibSettingsManager.get());
    }

    // Darkness also blocks Night Vision's color correction independently of fog selection.
    @ModifyExpressionValue(method = "computeFogColor",
        slice = @Slice(from = @At(value = "FIELD",
            target = "Lnet/minecraft/world/effect/MobEffects;DARKNESS:Lnet/minecraft/core/Holder;")),
        at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean elib$darknessBlocksNightVision(boolean hasDarkness) {
        return hasDarkness && !ElibSettingsManager.get().noDarknessAndBlindness;
    }
}
