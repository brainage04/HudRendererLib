package io.github.brainage04.hudrendererlib;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import org.junit.jupiter.api.Test;

class HudRendererLibValuesTest {
    @Test
    void opacityStaysBetweenZeroAndOpaque() {
        assertEquals(0, HudRendererLib.opacityOf(-1));
        assertEquals(0, HudRendererLib.opacityOf(0));
        assertEquals(102, HudRendererLib.opacityOf(40));
        assertEquals(255, HudRendererLib.opacityOf(100));
        assertEquals(255, HudRendererLib.opacityOf(101));
    }

    @Test
    void textColourIgnoresBitsOutsideTheColour() {
        final CoreSettings settings =
                new CoreSettings("Colour", true, 0, 0, EnumElementAnchor.TOP_LEFT);
        settings.elementOverrides.textColour.enabled = true;
        for (int colour : new int[] {0, 0x123456, 0xFFFFFF, 0x1FFFFFF, -1}) {
            settings.elementOverrides.textColour.value = colour;
            final int drawn = HudRendererLib.getTextColour(settings);
            assertEquals(
                    HudRendererLib.OPAQUE_ALPHA, drawn & 0xFF000000, Integer.toHexString(colour));
            assertEquals(colour & 0xFFFFFF, drawn & 0xFFFFFF, Integer.toHexString(colour));
        }
    }
}
