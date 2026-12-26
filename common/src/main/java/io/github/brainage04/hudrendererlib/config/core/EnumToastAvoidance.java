package io.github.brainage04.hudrendererlib.config.core;

import net.minecraft.client.resources.language.I18n;

public enum EnumToastAvoidance {
    MOVE_HUD,
    MOVE_TOASTS;

    @Override
    public String toString() {
        return switch (this) {
            case MOVE_HUD -> I18n.get("text.hudrendererlib.toast.move_hud");
            case MOVE_TOASTS -> I18n.get("text.hudrendererlib.toast.move_toasts");
        };
    }
}
