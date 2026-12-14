package dev.elpu7.elib.mixin.client;

import dev.elpu7.elib.client.ElibSettingsManager;
import dev.elpu7.elib.client.ElibVisualTweaks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true)
    private void elib$hidePumpkinOverlay(GuiGraphicsExtractor graphics, Identifier texture,
                                         float opacity, CallbackInfo ci) {
        if (ElibVisualTweaks.hideOverlay(texture, ElibSettingsManager.get())) {
            ci.cancel();
        }
    }
}
