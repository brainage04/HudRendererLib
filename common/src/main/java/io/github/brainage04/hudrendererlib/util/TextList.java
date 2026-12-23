package io.github.brainage04.hudrendererlib.util;

import java.util.ArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class TextList extends ArrayList<Component> {
    private int middleShift;

    /**
     * How far right an element in the middle of the screen moves, so that the line its names and
     * values meet at is in the middle instead of its box.
     */
    public int getMiddleShift() {
        return this.middleShift;
    }

    void setMiddleShift(final int middleShift) {
        this.middleShift = middleShift;
    }

    @SuppressWarnings("UnusedReturnValue")
    public boolean add(final String string) {
        return this.add(Component.literal(string));
    }

    @SuppressWarnings("UnusedReturnValue")
    public boolean addEmpty() {
        return this.add(Component.empty());
    }

    @SuppressWarnings("UnusedReturnValue")
    public boolean addHeader(final Component text) {
        return this.add(Component.empty().append(text).withStyle(ChatFormatting.BOLD));
    }

    public boolean addHeader(final MutableComponent text) {
        return this.add(text.withStyle(ChatFormatting.BOLD));
    }

    @SuppressWarnings("unused")
    public boolean addHeader(final String string) {
        return this.addHeader(Component.literal(string));
    }
}
