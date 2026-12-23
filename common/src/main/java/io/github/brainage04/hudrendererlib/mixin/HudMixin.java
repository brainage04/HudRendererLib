package io.github.brainage04.hudrendererlib.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class HudMixin {
    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void extractEffects$head(
            final GuiGraphicsExtractor graphics,
            final DeltaTracker deltaTracker,
            final CallbackInfo ci) {
        if (HudRendererLib.shouldHideVanillaStatusEffects()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void extractRenderState$head(
            final GuiGraphicsExtractor graphics,
            final DeltaTracker deltaTracker,
            final CallbackInfo ci) {
        VanillaHud.startFrame();
    }

    @ModifyArg(
            method = "extractEffects",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"),
            index = 2)
    private int extractEffects$background(
            final RenderPipeline pipeline,
            final Identifier sprite,
            final int x,
            final int y,
            final int width,
            final int height) {
        VanillaHud.addEffect(x, y, x + width, y + height);
        return x;
    }

    @ModifyArg(
            method = "displayScoreboardSidebar",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"),
            index = 0)
    private int displayScoreboardSidebar$background(
            final int left, final int top, final int right, final int bottom, final int colour) {
        VanillaHud.add(VanillaHud.Region.SCOREBOARD, left, top, right, bottom);
        return left;
    }

    @ModifyArg(
            method = "extractDemoOverlay",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"),
            index = 2)
    private int extractDemoOverlay$text(
            final Font font,
            final Component text,
            final int x,
            final int y,
            final int width,
            final int colour) {
        VanillaHud.add(VanillaHud.Region.DEMO_TIME, x, y, x + width, y + font.lineHeight);
        return x;
    }
}
