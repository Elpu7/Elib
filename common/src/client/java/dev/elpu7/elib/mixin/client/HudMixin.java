package dev.elpu7.elib.mixin.client;

import dev.elpu7.elib.client.ElibSettingsManager;
import dev.elpu7.elib.client.ElibVisualTweaks;
import dev.elpu7.elib.client.hud.ElibHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class HudMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    public abstract boolean isHidden();

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void elib$extractHud(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        ElibHud.extract(minecraft, graphics, isHidden());
    }

    @Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true)
    private void elib$hidePumpkinOverlay(GuiGraphicsExtractor graphics, Identifier texture,
                                         float opacity, CallbackInfo ci) {
        if (ElibVisualTweaks.hideOverlay(texture, ElibSettingsManager.get())) {
            ci.cancel();
        }
    }
}
