package io.github.brainage04.hudrendererlib.hud.core;

import net.minecraft.client.gui.navigation.ScreenRectangle;

/** What {@link LayoutChecks} reads from a text that the game is about to draw. */
public interface IMeasuredText {
    String hudrendererlib$text();

    /** All of the text, also what a clip area hides. */
    ScreenRectangle hudrendererlib$bounds();
}
