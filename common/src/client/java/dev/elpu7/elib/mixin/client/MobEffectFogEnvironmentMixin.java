package dev.elpu7.elib.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.elpu7.elib.client.ElibSettingsManager;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MobEffectFogEnvironment.class)
public abstract class MobEffectFogEnvironmentMixin {
    @Shadow public abstract Holder<MobEffect> getMobEffect();

    // Let vanilla select the next fog environment for both fog color and distance.
    @ModifyReturnValue(method = "isApplicable", at = @At("RETURN"))
    private boolean elib$filterEffectFog(boolean applicable) {
        if (!applicable || !ElibSettingsManager.get().noDarknessAndBlindness) {
            return applicable;
        }
        Holder<MobEffect> effect = getMobEffect();
        return effect != MobEffects.DARKNESS && effect != MobEffects.BLINDNESS;
    }
}
