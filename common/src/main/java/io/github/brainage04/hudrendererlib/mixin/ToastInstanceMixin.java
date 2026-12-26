package io.github.brainage04.hudrendererlib.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.brainage04.hudrendererlib.hud.core.IToastBounds;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import net.minecraft.client.gui.components.toasts.Toast;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.components.toasts.ToastManager$ToastInstance")
abstract class ToastInstanceMixin implements IToastBounds {
    @Shadow @Final private int firstSlotIndex;
    @Shadow @Final private int occupiedSlotCount;

    @Shadow
    public abstract Toast getToast();

    @Override
    public void hudrendererlib$addBounds(final int screenWidth) {
        final Toast toast = this.getToast();
        final int left = (int) toast.xPos(screenWidth, 1.0F);
        final int top = (int) toast.yPos(this.firstSlotIndex);
        VanillaHud.add(
                VanillaHud.EnumRegion.TOASTS,
                left,
                top,
                left + toast.width(),
                top + toast.height());
    }

    @ModifyExpressionValue(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/gui/components/toasts/Toast;yPos(I)F"))
    private float extractRenderState$toastY(final float top) {
        return this.occupiedSlotCount == 0 ? top : top + VanillaHud.toastOffset();
    }
}
