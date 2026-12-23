package io.github.brainage04.hudrendererlib.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(BossHealthOverlay.class)
abstract class BossHealthOverlayMixin {
    @ModifyArg(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"),
            index = 2)
    private int extractRenderState$name(
            final Font font, final Component text, final int x, final int y, final int colour) {
        VanillaHud.add(
                VanillaHud.EnumRegion.BOSS_BARS, x, y, x + font.width(text), y + font.lineHeight);
        return x;
    }

    @ModifyArg(
            method =
                    "extractBar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IILnet/minecraft/world/BossEvent;I[Lnet/minecraft/resources/Identifier;[Lnet/minecraft/resources/Identifier;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIII)V"),
            index = 6)
    private int extractBar$bar(
            final RenderPipeline pipeline,
            final Identifier sprite,
            final int spriteWidth,
            final int spriteHeight,
            final int textureX,
            final int textureY,
            final int x,
            final int y,
            final int width,
            final int height) {
        VanillaHud.add(VanillaHud.EnumRegion.BOSS_BARS, x, y, x + width, y + height);
        return x;
    }
}
