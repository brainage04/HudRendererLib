package io.github.brainage04.hudrendererlib.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IMeasuredText;
import io.github.brainage04.hudrendererlib.hud.core.TextOutline;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The game draws the outline of a glowing sign only in the world, not in its GUI. */
@Mixin(GuiTextRenderState.class)
public class GuiTextRenderStateMixin implements IMeasuredText {
    @Shadow @Final private Font font;
    @Shadow @Final private FormattedCharSequence text;
    @Shadow @Final public Matrix3x2fc pose;
    @Shadow @Final private int x;
    @Shadow @Final private int y;

    @Unique private final boolean hudrendererlib$isOutline = TextOutline.isDrawn();

    @WrapOperation(
            method = "ensurePrepared",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"))
    private Font.PreparedText ensurePrepared$outline(
            final Font font,
            final FormattedCharSequence text,
            final float x,
            final float y,
            final int colour,
            final boolean dropShadow,
            final boolean includeEmpty,
            final int backgroundColour,
            final Operation<Font.PreparedText> original) {
        return this.hudrendererlib$isOutline
                ? font.prepare8xTextOutline(text, x, y, colour)
                : original.call(
                        font, text, x, y, colour, dropShadow, includeEmpty, backgroundColour);
    }

    @Override
    public String hudrendererlib$text() {
        final StringBuilder letters = new StringBuilder();
        this.text.accept(
                (_, _, letter) -> {
                    letters.appendCodePoint(letter);
                    return true;
                });
        return letters.toString();
    }

    @Override
    public boolean hudrendererlib$isOutline() {
        return this.hudrendererlib$isOutline;
    }

    @Override
    public ScreenRectangle hudrendererlib$letters() {
        return new ScreenRectangle(
                        this.x,
                        this.y,
                        this.font.width(this.text) - HudRenderer.EMPTY_COLUMNS,
                        this.font.lineHeight - HudRenderer.EMPTY_ROWS)
                .transformMaxBounds(this.pose);
    }
}
