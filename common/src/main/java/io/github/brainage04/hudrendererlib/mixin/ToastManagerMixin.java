package io.github.brainage04.hudrendererlib.mixin;

import io.github.brainage04.hudrendererlib.hud.core.IToastBounds;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ToastManager.class)
abstract class ToastManagerMixin {
    @Shadow @Final private List<IToastBounds> visibleToasts;

    @Inject(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;nextStratum()V"))
    private void extractRenderState$placeToasts(
            final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
        VanillaHud.placeToasts(this.visibleToasts, graphics.guiWidth(), graphics.guiHeight());
    }
}
