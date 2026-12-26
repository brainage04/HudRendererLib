package io.github.brainage04.hudrendererlib.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.components.toasts.ToastManager$ToastInstance")
abstract class ToastInstanceMixin {
    @Shadow @Final private int occupiedSlotCount;

    @Shadow
    public abstract Toast getToast();

    @ModifyExpressionValue(
            method = "extractRenderState",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/toasts/Toast;yPos(I)F"))
    private float extractRenderState$toastY(
            final float top, final GuiGraphicsExtractor graphics, final int screenWidth) {
        return this.occupiedSlotCount == 0
                ? top
                : VanillaHud.toastY(this.getToast(), screenWidth, top);
    }
}
