package io.github.brainage04.hudrendererlib.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.SubtitleOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SubtitleOverlay.class)
public class SubtitleOverlayMixin {
    /** The game moves the pose to the middle of each line. */
    @WrapOperation(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
    private void extractRenderState$background(
            final GuiGraphicsExtractor graphics,
            final int left,
            final int top,
            final int right,
            final int bottom,
            final int colour,
            final Operation<Void> original) {
        final int x = Math.round(graphics.pose().m20());
        final int y = Math.round(graphics.pose().m21());
        VanillaHud.add(
                VanillaHud.EnumRegion.SUBTITLES, x + left, y + top, x + right, y + bottom);
        original.call(graphics, left, top, right, bottom, colour);
    }
}
