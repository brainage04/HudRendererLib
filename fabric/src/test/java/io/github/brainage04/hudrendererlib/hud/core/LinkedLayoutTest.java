package io.github.brainage04.hudrendererlib.hud.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import org.junit.jupiter.api.Test;

class LinkedLayoutTest {
    private static final int SCREEN_WIDTH = 400;
    private static final int SCREEN_HEIGHT = 200;
    private static final int MARGIN = 5;

    private final LinkedLayout layout = new LinkedLayout();

    private LinkedLayout.Node node(
            final String name, final EnumElementAnchor anchor, final int width, final int height) {
        final int x = anchor.isRight() ? -MARGIN : MARGIN;
        final int y = anchor.isBottom() ? -MARGIN : MARGIN;
        final LinkedLayout.Node node =
                new LinkedLayout.Node(new CoreSettings(name, true, x, y, anchor));
        node.show(width, height);
        this.layout.add(node);
        return node;
    }

    private LinkedLayout.Node node(
            final String name,
            final int width,
            final int height,
            final String to,
            final EnumLinkSide side) {
        final LinkedLayout.Node node = this.node(name, EnumElementAnchor.TOP_LEFT, width, height);
        node.settings().linkedTo(to, side);
        return node;
    }

    private void arrange() {
        this.layout.arrange(SCREEN_WIDTH, SCREEN_HEIGHT, MARGIN);
    }

    private static void assertBox(
            final LinkedLayout.Node node,
            final int left,
            final int top,
            final int right,
            final int bottom) {
        assertEquals(
                "%d,%d %d,%d".formatted(left, top, right, bottom),
                "%d,%d %d,%d".formatted(node.left(), node.top(), node.right(), node.bottom()),
                node.settings().elementName);
    }

    @Test
    void aStackIsAsWideAsItsWidestElement() {
        final var top = this.node("a", EnumElementAnchor.TOP_RIGHT, 50, 20);
        final var middle = this.node("b", 90, 30, "a", EnumLinkSide.BELOW);
        final var last = this.node("c", 40, 10, "b", EnumLinkSide.BELOW);
        this.arrange();
        assertBox(top, 305, 5, 395, 25);
        assertBox(middle, 305, 25, 395, 55);
        assertBox(last, 305, 55, 395, 65);
    }

    @Test
    void elementsBesideAStackTouchItAndStartLevel() {
        final var root = this.node("a", EnumElementAnchor.TOP_LEFT, 50, 20);
        this.node("wide", 80, 20, "a", EnumLinkSide.BELOW);
        final var beside = this.node("b", 60, 90, "a", EnumLinkSide.RIGHT);
        final var below = this.node("c", 70, 10, "b", EnumLinkSide.BELOW);
        this.arrange();
        assertBox(root, 5, 5, 85, 25);
        assertBox(beside, 85, 5, 155, 95);
        assertBox(below, 85, 95, 155, 105);
    }

    @Test
    void anElementBesideAStackIsLeftOutWithoutRoom() {
        this.node("a", EnumElementAnchor.TOP_LEFT, 200, 20);
        final var beside = this.node("b", 60, 20, "a", EnumLinkSide.RIGHT);
        this.node("other", EnumElementAnchor.TOP_RIGHT, 130, 20);
        this.arrange();
        assertBox(beside, 205, 5, 265, 25);
        beside.show(61, 20);
        this.arrange();
        assertTrue(beside.isLeftOut());
    }

    @Test
    void anElementBesideAStackIsLeftOutWhenItWouldLeaveTheScreen() {
        final var root = this.node("a", EnumElementAnchor.TOP_LEFT, 300, 20);
        final var beside = this.node("b", 150, 20, "a", EnumLinkSide.RIGHT);
        this.arrange();
        assertBox(root, 5, 5, 305, 25);
        assertTrue(beside.isLeftOut());
        this.layout.setEdited(true);
        this.arrange();
        assertBox(beside, 305, 5, 455, 25);
    }

    @Test
    void aStackIsLinkedAboveAnotherWithAllOfItsElements() {
        final var last = this.node("a", 50, 10, "b", EnumLinkSide.BELOW);
        final var first = this.node("b", 60, 20, "c", EnumLinkSide.ABOVE);
        final var root = this.node("c", EnumElementAnchor.LEFT, 70, 30);
        this.arrange();
        // the root is in the middle of the screen, and the others are above it
        assertBox(root, 5, 90, 75, 120);
        assertBox(last, 5, 80, 75, 90);
        assertBox(first, 5, 60, 75, 80);
    }

    @Test
    void aStackIsLinkedBelowAnotherWithAllOfItsElements() {
        final var first = this.node("a", 50, 10, "b", EnumLinkSide.ABOVE);
        final var last = this.node("b", 60, 20, "c", EnumLinkSide.BELOW);
        final var root = this.node("c", EnumElementAnchor.TOP_LEFT, 70, 30);
        this.arrange();
        assertBox(root, 5, 5, 75, 35);
        assertBox(first, 5, 35, 75, 45);
        assertBox(last, 5, 45, 75, 65);
    }

    @Test
    void aRowIsLinkedBesideAnotherWithAllOfItsElements() {
        final var right = this.node("a", 50, 10, "b", EnumLinkSide.RIGHT);
        final var left = this.node("b", 60, 20, "c", EnumLinkSide.LEFT);
        final var root = this.node("c", EnumElementAnchor.TOP_RIGHT, 70, 30);
        this.arrange();
        assertBox(left, 215, 5, 275, 25);
        assertBox(right, 275, 5, 325, 15);
        assertBox(root, 325, 5, 395, 35);
    }

    @Test
    void theNextElementTakesThePlaceOfOneThatIsNotShown() {
        final var root = this.node("a", EnumElementAnchor.TOP_RIGHT, 50, 20);
        final var below = this.node("b", 60, 30, "a", EnumLinkSide.BELOW);
        final var beside = this.node("c", 40, 10, "a", EnumLinkSide.LEFT);
        final var belowBeside = this.node("d", 40, 10, "c", EnumLinkSide.BELOW);
        root.hide();
        this.arrange();
        assertBox(below, 335, 5, 395, 35);
        assertBox(beside, 295, 5, 335, 15);
        below.settings().enabled = false;
        this.arrange();
        assertBox(beside, 355, 5, 395, 15);
        assertBox(belowBeside, 355, 15, 395, 25);
        beside.hide();
        this.arrange();
        assertBox(belowBeside, 355, 5, 395, 15);
    }

    @Test
    void aLoopIsNotClosed() {
        final var first = this.node("a", 50, 20, "c", EnumLinkSide.BELOW);
        final var second = this.node("b", 50, 20, "a", EnumLinkSide.BELOW);
        final var third = this.node("c", 50, 20, "b", EnumLinkSide.BELOW);
        this.node("self", 10, 10, "self", EnumLinkSide.RIGHT);
        this.node("orphan", 10, 10, "missing", EnumLinkSide.RIGHT);
        this.arrange();
        final int height =
                Math.max(first.bottom(), Math.max(second.bottom(), third.bottom()))
                        - Math.min(first.top(), Math.min(second.top(), third.top()));
        assertEquals(60, height);
    }

    @Test
    void twoElementsAtOneSideAreBehindEachOther() {
        this.node("a", EnumElementAnchor.TOP_LEFT, 50, 20);
        final var first = this.node("b", 50, 20, "a", EnumLinkSide.BELOW);
        final var second = this.node("c", 50, 20, "a", EnumLinkSide.BELOW);
        final var between = this.node("d", 50, 20, "b", EnumLinkSide.ABOVE);
        this.arrange();
        assertBox(between, 5, 25, 55, 45);
        assertBox(first, 5, 45, 55, 65);
        assertBox(second, 5, 65, 55, 85);
    }

    @Test
    void aStackAtTheBottomGrowsUp() {
        final var root = this.node("a", EnumElementAnchor.BOTTOM_LEFT, 50, 20);
        final var above = this.node("b", 60, 30, "a", EnumLinkSide.ABOVE);
        final var below = this.node("c", 60, 10, "a", EnumLinkSide.BELOW);
        this.arrange();
        assertBox(above, 5, 135, 65, 165);
        assertBox(root, 5, 165, 65, 185);
        assertBox(below, 5, 185, 65, 195);
    }

    @Test
    void aStackInACornerStandsOnTheBoxInItsWay() {
        final var stack = this.node("a", EnumElementAnchor.BOTTOM_RIGHT, 50, 20);
        final var above = this.node("b", 60, 30, "a", EnumLinkSide.ABOVE);
        final var middle = this.node("c", EnumElementAnchor.BOTTOM, 260, 25);
        this.arrange();
        // from 75 to 335, and the stack starts at 335
        assertBox(middle, 75, 170, 335, 195);
        assertBox(stack, 335, 175, 395, 195);
        middle.show(264, 25);
        this.arrange();
        assertBox(middle, 73, 170, 337, 195);
        assertBox(stack, 335, 150, 395, 170);
        assertBox(above, 335, 120, 395, 150);
        // higher up it stays where the player put it
        middle.settings().y = -100;
        stack.settings().y = -100;
        this.arrange();
        assertBox(stack, 335, 80, 395, 100);
        stack.settings().y = -MARGIN;
        // one from the middle of the screen that was moved down to the bottom
        middle.hide();
        final var moved = this.node("d", EnumElementAnchor.CENTER, 50, 20);
        moved.settings().x = 150;
        moved.settings().y = 85;
        this.arrange();
        assertBox(moved, 325, 175, 375, 195);
        assertBox(stack, 335, 155, 395, 175);
    }

    @Test
    void aStackFromALargerScreenComesBackWhole() {
        final var root = this.node("a", EnumElementAnchor.TOP_LEFT, 50, 20);
        final var below = this.node("b", 60, 30, "a", EnumLinkSide.BELOW);
        root.settings().x = 900;
        root.settings().y = 500;
        this.arrange();
        assertBox(root, 335, 145, 395, 165);
        assertBox(below, 335, 165, 395, 195);
        root.settings().elementAnchor = EnumElementAnchor.BOTTOM_RIGHT;
        root.settings().x = -900;
        root.settings().y = -500;
        this.arrange();
        assertBox(root, 5, 5, 65, 25);
        assertBox(below, 5, 25, 65, 55);
    }

    @Test
    void theGapBelowTheCrosshairDoesNotDependOnTheHeight() {
        final var first = this.node("a", EnumElementAnchor.CENTER, 50, 20);
        final var next = this.node("b", 50, 31, "a", EnumLinkSide.BELOW);
        first.settings().startsBelowCrosshair = true;
        first.settings().y = 0;
        // the last row of the crosshair is 103 of 200, and 104 of 201
        this.arrange();
        assertEquals(109, first.top());
        assertEquals(129, next.top());
        first.show(50, 45);
        this.arrange();
        assertEquals(109, first.top());
        first.hide();
        this.layout.arrange(SCREEN_WIDTH, SCREEN_HEIGHT + 1, MARGIN);
        assertEquals(110, next.top());
    }

    @Test
    void anElementBelowTheCrosshairMakesRoomForTheAttackIndicator() {
        final var element = this.node("a", EnumElementAnchor.CENTER, 50, 20);
        // in the middle of the screen, where the indicator is
        element.settings().x = 0;
        element.settings().startsBelowCrosshair = true;
        element.settings().y = 0;
        this.layout.setIndicator(192, 109, 208, 121);
        this.arrange();
        assertEquals(121, element.top());
        element.settings().y = -40;
        this.arrange();
        assertEquals(69, element.top());
        element.settings().y = 0;
        this.layout.setIndicator(0, 0, 0, 0);
        this.arrange();
        assertEquals(109, element.top());
    }

    @Test
    void whatHangsBesideAnElementFromALargerScreenComesBackToo() {
        final var root = this.node("a", EnumElementAnchor.TOP_LEFT, 50, 20);
        final var right = this.node("b", 60, 20, "a", EnumLinkSide.RIGHT);
        final var left = this.node("c", 40, 20, "a", EnumLinkSide.LEFT);
        root.settings().x = 900;
        this.arrange();
        assertBox(right, 335, 5, 395, 25);
        assertBox(root, 285, 5, 335, 25);
        root.settings().x = -900;
        this.arrange();
        assertBox(left, 5, 5, 45, 25);
        assertBox(root, 45, 5, 95, 25);
        this.layout.arrange(SCREEN_WIDTH, SCREEN_HEIGHT, -MARGIN);
        assertBox(left, 0, 5, 40, 25);
        // the links turn back to the left below the right one
        this.node("d", 60, 20, "b", EnumLinkSide.BELOW);
        final var turned = this.node("e", 130, 20, "d", EnumLinkSide.LEFT);
        this.arrange();
        assertBox(turned, 5, 25, 135, 45);
        assertBox(root, 85, 5, 135, 25);
    }

    @Test
    void aStackBelowTheCrosshairEndsAboveTheHearts() {
        final var first = this.node("a", EnumElementAnchor.CENTER, 50, 20);
        final var next = this.node("b", 50, 20, "a", EnumLinkSide.BELOW);
        first.settings().startsBelowCrosshair = true;
        first.settings().x = 0;
        first.settings().y = 0;
        first.settings().leaveOutOrder = 1;
        this.layout.setBars(109, 149, 291);
        this.arrange();
        assertBox(first, 175, 109, 225, 129);
        assertBox(next, 175, 129, 225, 149);
        this.layout.setBars(109, 148, 291);
        this.arrange();
        assertTrue(first.isLeftOut());
        assertBox(next, 175, 109, 225, 129);
        next.show(50, 40);
        this.arrange();
        assertTrue(next.isLeftOut());
        first.settings().x = 1;
        this.arrange();
        assertTrue(next.isLeftOut());
        first.settings().x = 150;
        this.arrange();
        assertFalse(first.isLeftOut());
    }

    @Test
    void aStackThatIsTooHighGetsShorterAndThenLosesElements() {
        final var root = this.node("a", EnumElementAnchor.TOP_LEFT, 50, 100);
        final var list = new List("list", 5);
        list.settings().linkedTo("a", EnumLinkSide.BELOW);
        list.show(50, 80);
        this.layout.add(list);
        final var other = this.node("fixed", EnumElementAnchor.BOTTOM_LEFT, 60, 45);
        this.arrange();
        assertBox(list, 5, 105, 55, 145);
        assertBox(other, 5, 150, 65, 195);
        root.show(50, 130);
        this.arrange();
        assertTrue(list.isLeftOut());
        assertBox(root, 5, 5, 55, 135);
        root.hide();
        this.arrange();
        assertFalse(list.isLeftOut());
        assertBox(list, 5, 5, 55, 85);
    }

    /** Has rows of ten pixels, and needs two. */
    private static final class List extends LinkedLayout.Node {
        private static final int ROW = 10;

        private List(final String name, final int leaveOutOrder) {
            super(new CoreSettings(name, true, 0, 0, EnumElementAnchor.TOP_LEFT));
            this.settings().leaveOutOrder = leaveOutOrder;
        }

        @Override
        protected int leastHeight(final int fullHeight) {
            return Math.min(fullHeight, 2 * ROW);
        }

        @Override
        protected int heightWithin(final int fullHeight, final int maxHeight) {
            return Math.min(fullHeight, maxHeight / ROW * ROW);
        }
    }
}
