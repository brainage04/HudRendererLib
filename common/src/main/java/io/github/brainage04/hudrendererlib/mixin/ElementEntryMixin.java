package io.github.brainage04.hudrendererlib.mixin;

import me.shedaniel.clothconfig2.gui.widget.DynamicElementListWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cloth Config 26.3.159 takes the focus from a group before it gives it back, and the group then
 * forgets which slider or text field was clicked. The game's own AbstractContainerEventHandler
 * leaves a focused widget alone.
 */
@Mixin(DynamicElementListWidget.ElementEntry.class)
abstract class ElementEntryMixin {
    @Shadow private @Nullable GuiEventListener focused;

    @Inject(
            method =
                    "setFocused(Lnet/minecraft/client/gui/components/events/GuiEventListener;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void setFocused$keep(final @Nullable GuiEventListener listener, final CallbackInfo ci) {
        if (listener == this.focused) {
            ci.cancel();
        }
    }
}
