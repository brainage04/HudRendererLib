package io.github.brainage04.hudrendererlib.mixin;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class HudMixin {
    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void hudrendererlib$hideVanillaStatusEffects(
            final GuiGraphicsExtractor graphics,
            final DeltaTracker deltaTracker,
            final CallbackInfo ci) {
        if (HudRendererLib.shouldHideVanillaStatusEffects()) {
            ci.cancel();
        }
    }
}
