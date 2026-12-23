package io.github.brainage04.hudrendererlib.mixin;

import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import me.shedaniel.clothconfig2.api.AbstractConfigEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Cloth Config wraps a tooltip at the width of the screen, so a long one covers its setting. */
@Mixin(AbstractConfigEntry.class)
abstract class AbstractConfigEntryMixin {
    @ModifyArg(
            method = "wrapLinesToScreen",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lme/shedaniel/clothconfig2/api/AbstractConfigEntry;wrapLines([Lnet/minecraft/network/chat/Component;I)[Lnet/minecraft/util/FormattedCharSequence;"),
            index = 1)
    private int wrapLinesToScreen$width(final int width) {
        return Math.min(width, HudElementEditor.TOOLTIP_TEXT_WIDTH);
    }
}
