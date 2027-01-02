package io.github.brainage04.hudrendererlib.hud.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsElement;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HudElementEditorLinksTest {
    private List<CoreSettingsElement> savedElements;
    private Map<Integer, CoreSettingsElement> savedMap;

    @BeforeEach
    void saveElements() {
        this.savedElements = new ArrayList<>(HudElementEditor.ELEMENTS);
        this.savedMap = new HashMap<>(HudElementEditor.CORE_SETTINGS_ELEMENTS);
        HudElementEditor.ELEMENTS.clear();
        HudElementEditor.CORE_SETTINGS_ELEMENTS.clear();
    }

    @AfterEach
    void restoreElements() {
        HudElementEditor.ELEMENTS.clear();
        HudElementEditor.ELEMENTS.addAll(this.savedElements);
        HudElementEditor.CORE_SETTINGS_ELEMENTS.clear();
        HudElementEditor.CORE_SETTINGS_ELEMENTS.putAll(this.savedMap);
    }

    private static CoreSettings settings(final String name) {
        return new CoreSettings(name, true, 0, 0, EnumElementAnchor.TOP_LEFT);
    }

    private static CoreSettingsElement add(final CoreSettings settings) {
        final LinkedLayout.Node node = new LinkedLayout.Node(settings);
        node.show(20, 20);
        final CoreSettingsElement element = new CoreSettingsElement(new ElementCorners(), node);
        HudElementEditor.CORE_SETTINGS_ELEMENTS.put(settings.elementId, element);
        HudElementEditor.ELEMENTS.add(element);
        return element;
    }

    private static void assertLink(
            final CoreSettings settings, final String element, final EnumLinkSide side) {
        assertEquals(element, settings.link.element, settings.elementName);
        assertEquals(side, settings.link.side, settings.elementName);
    }

    @Test
    void unlinkingGivesThePlaceToTheElementOnTheSameSide() {
        final CoreSettings root = settings("Root");
        final CoreSettings follower = settings("Follower");
        final CoreSettings below = settings("Below");
        final CoreSettings right = settings("Right");
        add(root);
        add(follower);
        add(below);
        add(right);
        follower.link.set("Root", EnumLinkSide.RIGHT);
        below.link.set("Follower", EnumLinkSide.BELOW);
        right.link.set("Follower", EnumLinkSide.RIGHT);

        HudElementEditor.givePlaceToNext(follower);

        assertLink(follower, "", EnumLinkSide.NONE);
        assertLink(below, "Follower", EnumLinkSide.BELOW);
        assertLink(right, "Root", EnumLinkSide.RIGHT);
    }

    @Test
    void unlinkingAStackHandsItsPlaceToTheNextElementBelow() {
        final CoreSettings root = settings("Root");
        final CoreSettings middle = settings("Middle");
        final CoreSettings child = settings("Child");
        add(root);
        add(middle);
        add(child);
        middle.link.set("Root", EnumLinkSide.BELOW);
        child.link.set("Middle", EnumLinkSide.BELOW);

        HudElementEditor.givePlaceToNext(middle);

        assertLink(middle, "", EnumLinkSide.NONE);
        assertLink(child, "Root", EnumLinkSide.BELOW);
    }

    @Test
    void aCorruptLinkCycleTerminatesWhenLookingForTheEnd() {
        final CoreSettings a = settings("A");
        final CoreSettings b = settings("B");
        final CoreSettings c = settings("C");
        add(a);
        add(b);
        add(c);
        b.link.set("A", EnumLinkSide.BELOW);
        c.link.set("B", EnumLinkSide.BELOW);
        a.link.set("C", EnumLinkSide.BELOW);

        assertEquals("A", HudElementEditor.lastLinked("A", EnumLinkSide.BELOW));
    }

    @Test
    void snappingIncludesTheDistanceLimitButNotOnePixelBeyondIt() {
        final CoreSettings draggedSettings = settings("Dragged");
        final CoreSettings targetSettings = settings("Target");
        draggedSettings.x = 10;
        draggedSettings.y = 10;
        targetSettings.x = 10;
        targetSettings.y = 37;
        final LinkedLayout.Node draggedNode = new LinkedLayout.Node(draggedSettings);
        final LinkedLayout.Node targetNode = new LinkedLayout.Node(targetSettings);
        draggedNode.show(20, 20);
        targetNode.show(20, 20);
        final LinkedLayout layout = new LinkedLayout();
        layout.add(draggedNode);
        layout.add(targetNode);
        layout.arrange(400, 200, 5);
        final CoreSettingsElement dragged =
                new CoreSettingsElement(new ElementCorners(), draggedNode);
        final CoreSettingsElement target =
                new CoreSettingsElement(new ElementCorners(), targetNode);
        HudElementEditor.CORE_SETTINGS_ELEMENTS.put(draggedSettings.elementId, dragged);
        HudElementEditor.CORE_SETTINGS_ELEMENTS.put(targetSettings.elementId, target);
        HudElementEditor.ELEMENTS.add(dragged);
        HudElementEditor.ELEMENTS.add(target);

        assertNull(HudElementEditor.findSnap(dragged));
        targetSettings.y = 36;
        layout.arrange(400, 200, 5);
        final HudElementEditor.Snap snap = HudElementEditor.findSnap(dragged);
        assertNotNull(snap);
        assertEquals(EnumLinkSide.ABOVE, snap.side());
        assertEquals(targetSettings, snap.target().settings());
    }
}
