package io.github.brainage04.hudrendererlib.hud.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import org.junit.jupiter.api.Test;

class HudRendererGeometryTest {
    @Test
    void cornersWithPaddingHaveTheSamePaddingOnEverySide() {
        final CoreSettings settings =
                new CoreSettings("Padded", true, 0, 0, EnumElementAnchor.TOP_LEFT);
        settings.elementOverrides.padding.enabled = true;
        settings.elementOverrides.padding.value = 2;

        final ElementCorners corners = HudRenderer.getCornersWithPadding(10, 20, 110, 80, settings);

        assertEquals(6, corners.left);
        assertEquals(16, corners.top);
        assertEquals(114, corners.right);
        assertEquals(84, corners.bottom);
    }
}
