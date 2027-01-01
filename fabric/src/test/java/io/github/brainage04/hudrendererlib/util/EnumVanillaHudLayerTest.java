package io.github.brainage04.hudrendererlib.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class EnumVanillaHudLayerTest {
    @Test
    void resolvesFabricAndNeoForgeIdsToTheSameLayer() {
        assertEquals(
                EnumVanillaHudLayer.SCOREBOARD,
                EnumVanillaHudLayer.fromId(Identifier.withDefaultNamespace("scoreboard")));
        assertEquals(
                EnumVanillaHudLayer.SCOREBOARD,
                EnumVanillaHudLayer.fromId(Identifier.withDefaultNamespace("scoreboard_sidebar")));
        assertEquals(
                EnumVanillaHudLayer.STATUS_EFFECTS,
                EnumVanillaHudLayer.fromId(Identifier.withDefaultNamespace("mob_effects")));
        assertEquals(
                EnumVanillaHudLayer.STATUS_EFFECTS,
                EnumVanillaHudLayer.fromId(Identifier.withDefaultNamespace("effects")));
        assertEquals(
                EnumVanillaHudLayer.PLAYER_LIST,
                EnumVanillaHudLayer.fromId(Identifier.withDefaultNamespace("tab_list")));
        assertEquals(
                EnumVanillaHudLayer.INFO_BAR_FOREGROUND,
                EnumVanillaHudLayer.fromId(Identifier.withDefaultNamespace("info_bar_foreground")));
        assertEquals(
                EnumVanillaHudLayer.INFO_BAR_FOREGROUND,
                EnumVanillaHudLayer.fromId(Identifier.withDefaultNamespace("contextual_info_bar")));
    }

    @Test
    void rejectsUnknownAndNonVanillaIdsNamingTheId() {
        final IllegalArgumentException unknown =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                new LayerInfo(
                                        Identifier.withDefaultNamespace("scoreboard_side"), true));
        assertTrue(
                unknown.getMessage().contains("minecraft:scoreboard_side"), unknown.getMessage());

        assertThrows(
                IllegalArgumentException.class,
                () ->
                        EnumVanillaHudLayer.fromId(
                                Identifier.fromNamespaceAndPath("othermod", "chat")));
    }
}
