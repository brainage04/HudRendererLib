package io.github.brainage04.hudrendererlib.hud.core;

import net.minecraft.client.gui.navigation.ScreenRectangle;

/** What {@link LayoutChecks} reads from a text that the game is about to draw. */
public interface IMeasuredText {
    String hudrendererlib$text();

    /** Whether it is only the outline around another text. */
    boolean hudrendererlib$isOutline();

    /** All of its letters, also those that a clip area hides. */
    ScreenRectangle hudrendererlib$letters();
}
