package io.github.brainage04.hudrendererlib.hud.core;

import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Places the boxes of elements that are linked to each other. Elements above and below each other
 * are a column. All that do not keep their own width are as wide as the widest one. An element that
 * is not shown leaves no gap: one that hangs on it takes its place. A column that is too high for
 * its place gets lower where its elements allow it, and then loses elements. Knows nothing of the
 * game but what it is given.
 */
@ApiStatus.Internal
public final class LinkedLayout {
    /** Who takes the place of an element that is not shown, among those that hang on it. */
    private static final List<EnumLinkSide> HEIRS =
            List.of(EnumLinkSide.BELOW, EnumLinkSide.ABOVE, EnumLinkSide.RIGHT, EnumLinkSide.LEFT);

    // Hud.java:447 (26.3): the size of the crosshair's texture, whose last three rows are empty
    static final int CROSSHAIR_SIZE = 15;

    static final int CROSSHAIR_END = 12;

    /** Stacks at the top are placed after the others. */
    private static final int LAST_RANK = 3;

    /** An element, its size, and the place that it gets. */
    public static class Node {
        private final CoreSettings settings;

        private boolean isShown;
        private int offsetX;
        private int ownWidth;
        private int ownHeight;

        /** Set by an element that draws at a place of its own choice. */
        private boolean isFixed;

        /** The most that the game's own HUD leaves to the column of this element. */
        private int limit = Integer.MAX_VALUE;

        /** The height that the column has at the place that it got in this frame. */
        private int heldHeight = Integer.MAX_VALUE;

        /** Whether it stays left out until the next frame, also when there is room again. */
        private boolean staysOut;

        private int left;
        private int top;
        private int width;
        private int height;
        private boolean isLeftOut;
        private boolean isLinked;
        private Column column;

        private @Nullable Node parent;
        private EnumLinkSide side = EnumLinkSide.NONE;
        private final Map<EnumLinkSide, Node> children = new EnumMap<>(EnumLinkSide.class);

        /** The first element of the stack when all of it is shown, which has the position. */
        private Node origin = this;

        public Node(final CoreSettings settings) {
            this.settings = settings;
        }

        public CoreSettings settings() {
            return this.settings;
        }

        /** The size of the box that shows everything. Returns whether that is new. */
        public boolean show(final int newWidth, final int newHeight) {
            final boolean isNew =
                    !this.isShown
                            || this.isFixed
                            || this.offsetX != this.settings.offsetX
                            || this.ownWidth != newWidth
                            || this.ownHeight != newHeight;
            this.isShown = true;
            this.isFixed = false;
            this.offsetX = this.settings.offsetX;
            this.ownWidth = newWidth;
            this.ownHeight = newHeight;
            return isNew;
        }

        void showAt(final int newLeft, final int newTop, final int newWidth, final int newHeight) {
            this.show(newWidth, newHeight);
            this.isFixed = true;
            this.left = newLeft;
            this.top = newTop;
        }

        /** Returns whether it was shown. */
        public boolean hide() {
            final boolean wasShown = this.isShown;
            this.isShown = false;
            return wasShown;
        }

        /** The least height that the box can have. */
        protected int leastHeight(final int fullHeight) {
            return fullHeight;
        }

        /** The height of the box when it may be {@code maxHeight} high, which is enough. */
        protected int heightWithin(final int fullHeight, final int maxHeight) {
            return Math.min(fullHeight, maxHeight);
        }

        public boolean isDrawn() {
            return this.isShown && this.settings.enabled && !this.isLeftOut;
        }

        public boolean isLeftOut() {
            return this.isLeftOut;
        }

        public boolean isFixed() {
            return this.isFixed;
        }

        /** Whether another element hangs on this one, or the other way round. */
        public boolean isLinked() {
            return this.isLinked;
        }

        public int left() {
            return this.left;
        }

        public int top() {
            return this.top;
        }

        public int right() {
            return this.left + this.width;
        }

        public int bottom() {
            return this.top + this.height;
        }

        void setLimit(final int maxHeight) {
            this.limit = maxHeight;
        }

        void hold(final int columnHeight) {
            this.heldHeight = columnHeight;
        }

        /** Whether the column has room for all of its elements at this height. */
        boolean fitsIn(final int maxHeight) {
            return this.column.leastHeight() <= maxHeight;
        }

        /** The column that this element is in while it is drawn. */
        Column column() {
            return this.column;
        }

        /** The element that this one hangs on now, or null for the first of a stack. */
        @Nullable
        Node parent() {
            return this.parent;
        }

        /** The side of {@link #parent} that this one is on. */
        EnumLinkSide side() {
            return this.side;
        }

        boolean isFollower() {
            return this.parent != null;
        }

        /** Whether its column hangs on the side of another one. */
        boolean isBeside() {
            return this.column != this.root().column;
        }

        /** The first element of the stack that is drawn. */
        Node root() {
            Node root = this;
            while (root.parent != null) {
                root = root.parent;
            }
            return root;
        }

        /** The element with the position that this one follows. */
        Node origin() {
            return this.root().origin;
        }

        private boolean hangsOn(final Node other) {
            for (Node node = this; node != null; node = node.parent) {
                if (node == other) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Elements above each other, from the top down. */
    static final class Column {
        private final List<Node> nodes = new ArrayList<>();
        private int left;
        private int top;
        private int width;
        private int height;
        private int raise;

        List<Node> nodes() {
            return this.nodes;
        }

        int left() {
            return this.left;
        }

        int top() {
            return this.top;
        }

        int width() {
            return this.width;
        }

        int height() {
            return this.height;
        }

        /** How far it is above its position, because other boxes are there. */
        int raise() {
            return this.raise;
        }

        int leastHeight() {
            int leastHeight = 0;
            for (Node node : this.nodes) {
                leastHeight += node.leastHeight(node.ownHeight);
            }
            return leastHeight;
        }
    }

    private final List<Node> nodes = new ArrayList<>();
    private final Map<String, Node> byName = new HashMap<>();
    private final List<Node> roots = new ArrayList<>();
    private final List<Node> placed = new ArrayList<>();

    /** The stack that ends the room of the column that is placed now. */
    private @Nullable Column below;

    private int screenWidth;
    private int screenHeight;
    private int margin;

    /** Whether the player moves elements now. Then none that is alone disappears under another. */
    private boolean isEdited;

    // the game's attack indicator below the crosshair with the space around it, or empty
    private int indicatorLeft;
    private int indicatorTop;
    private int indicatorRight;
    private int indicatorBottom;

    // the game's hearts and food above the hotbar
    private int barsLeft;
    private int barsTop;
    private int barsRight;

    private boolean endsAtBars;

    // the sides of a column with all that hangs on it
    private int spanLeft;
    private int spanRight;

    void setEdited(final boolean isInEditor) {
        this.isEdited = isInEditor;
    }

    void setIndicator(final int left, final int top, final int right, final int bottom) {
        this.indicatorLeft = left;
        this.indicatorTop = top;
        this.indicatorRight = right;
        this.indicatorBottom = bottom;
    }

    /** Ends the room of the stacks that start below the crosshair. */
    void setBars(final int left, final int top, final int right) {
        this.barsLeft = left;
        this.barsTop = top;
        this.barsRight = right;
    }

    /** Whether a box that starts below the crosshair would cover the attack indicator. */
    private boolean isUnderIndicator(final Node root, final Column column) {
        return startsBelowCrosshair(root.origin.settings)
                && column.left < this.indicatorRight
                && this.indicatorLeft < column.left + column.width
                && column.top < this.indicatorBottom
                && this.indicatorTop < column.top + root.ownHeight;
    }

    public void clear() {
        this.nodes.clear();
    }

    public void add(final Node node) {
        this.nodes.add(node);
    }

    public List<Node> nodes() {
        return this.nodes;
    }

    /** Forgets what the game's own HUD left to the columns. */
    void resetLimits() {
        for (Node node : this.nodes) {
            node.limit = Integer.MAX_VALUE;
            node.heldHeight = Integer.MAX_VALUE;
            node.staysOut = false;
        }
    }

    /** So that no element comes back and moves others that already have their place. */
    void keepLeftOut() {
        for (Node node : this.nodes) {
            node.staysOut |= node.isLeftOut;
        }
    }

    public void arrange(final int newScreenWidth, final int newScreenHeight, final int newMargin) {
        this.screenWidth = newScreenWidth;
        this.screenHeight = newScreenHeight;
        this.margin = newMargin;
        for (Node node : this.nodes) {
            node.isLeftOut = node.staysOut;
        }
        this.connect();
        for (Node node : this.nodes) {
            node.isLinked = node.parent != null || !node.children.isEmpty();
        }
        // an element that is left out makes room for others, so everything is placed again
        while (!this.placeAll()) {
            this.connect();
        }
    }

    /** Turns the links into a tree for each stack. A link that would close a loop is ignored. */
    private void connect() {
        this.byName.clear();
        for (Node node : this.nodes) {
            node.parent = null;
            node.side = EnumLinkSide.NONE;
            node.children.clear();
            node.origin = node;
            this.byName.putIfAbsent(node.settings.elementName, node);
        }
        for (Node node : this.nodes) {
            final EnumLinkSide side = node.settings.link.side;
            final Node parent = this.byName.get(node.settings.link.element);
            if (side != EnumLinkSide.NONE
                    && parent != null
                    && !node.isFixed
                    && !parent.isFixed
                    && !parent.hangsOn(node)) {
                attach(node, parent, side);
            }
        }
    }

    /** At a side that is taken, the element goes behind the ones that are there. */
    private static void attach(final Node node, final Node to, final EnumLinkSide side) {
        final Node parent = to.parent;
        if (parent != null && to.side.opposite() == side) {
            final EnumLinkSide parentSide = to.side;
            put(node, parent, parentSide);
            attach(to, node, parentSide);
            return;
        }
        Node last = to;
        while (last.children.get(side) != null) {
            last = last.children.get(side);
        }
        put(node, last, side);
    }

    /**
     * What hangs on the side of {@code node} that now touches {@code parent} goes in between, so
     * that both keep their order.
     */
    private static void put(final Node node, final Node parent, final EnumLinkSide side) {
        Node nearest = node;
        Node next = node.children.remove(side.opposite());
        while (next != null) {
            nearest.parent = next;
            nearest.side = side;
            next.children.put(side, nearest);
            nearest = next;
            next = next.children.remove(side.opposite());
        }
        nearest.parent = parent;
        nearest.side = side;
        parent.children.put(side, nearest);
    }

    private void closeGaps() {
        for (Node node : this.nodes) {
            if (!node.isDrawn()) {
                takeOut(node);
            }
        }
    }

    private static void takeOut(final Node node) {
        final List<Node> others = new ArrayList<>();
        Node heir = null;
        for (EnumLinkSide side : HEIRS) {
            final Node child = node.children.get(side);
            if (child != null && heir == null) {
                heir = child;
            } else if (child != null) {
                others.add(child);
            }
        }
        node.children.clear();
        final Node parent = node.parent;
        node.parent = null;
        if (parent != null) {
            parent.children.remove(node.side);
        }
        if (heir == null) {
            return;
        }
        if (parent == null) {
            heir.parent = null;
            heir.side = EnumLinkSide.NONE;
            heir.origin = node.origin;
        } else {
            put(heir, parent, node.side);
        }
        for (Node other : others) {
            attach(other, heir, other.side);
        }
    }

    /** Returns false when an element had to be left out. */
    private boolean placeAll() {
        this.closeGaps();
        this.placed.clear();
        this.roots.clear();
        for (Node node : this.nodes) {
            if (node.isDrawn() && node.parent == null) {
                if (node.isFixed) {
                    node.width = node.ownWidth;
                    node.height = node.ownHeight;
                    node.column = columnOf(node);
                    this.placed.add(node);
                } else {
                    this.roots.add(node);
                }
            }
        }
        // what grows from a corner or the top keeps clear of what is there already
        this.roots.sort(
                Comparator.comparingInt((Node node) -> rank(node.origin.settings.elementAnchor))
                        .thenComparing(node -> !node.children.isEmpty()));
        for (Node root : this.roots) {
            if (!this.placeRoot(root)) {
                return false;
            }
        }
        return true;
    }

    private static int rank(final EnumElementAnchor anchor) {
        if (anchor == EnumElementAnchor.BOTTOM) {
            return 0;
        }
        return anchor.isTop() ? LAST_RANK : anchor.isBottom() ? 2 : 1;
    }

    private static boolean startsBelowCrosshair(final CoreSettings position) {
        return position.startsBelowCrosshair && position.elementAnchor == EnumElementAnchor.CENTER;
    }

    /** Where a box of this height starts when its Y coordinate is 0. */
    static int startY(
            final CoreSettings position,
            final int height,
            final int screenHeight,
            final int margin) {
        return startsBelowCrosshair(position)
                ? (screenHeight - CROSSHAIR_SIZE) / 2 + CROSSHAIR_END + margin
                : position.elementAnchor.offsetY(screenHeight - height);
    }

    private static Column columnOf(final Node head) {
        final Column column = new Column();
        for (Node node = head; node != null; node = node.children.get(EnumLinkSide.ABOVE)) {
            column.nodes.addFirst(node);
        }
        for (Node node = head.children.get(EnumLinkSide.BELOW);
                node != null;
                node = node.children.get(EnumLinkSide.BELOW)) {
            column.nodes.add(node);
        }
        for (Node node : column.nodes) {
            node.column = column;
            column.width = Math.max(column.width, node.ownWidth);
        }
        return column;
    }

    /** Whether the column covers an element that is at its place below the crosshair. */
    private boolean reachesCrosshair(final Column column) {
        for (Node other : this.placed) {
            final CoreSettings position = other.root().origin.settings;
            if (startsBelowCrosshair(position)
                    && position.x == 0
                    && position.y == 0
                    && other.left < column.left + column.width
                    && column.left < other.right()
                    && other.top < column.top + column.height
                    && column.top < other.bottom()) {
                return true;
            }
        }
        return false;
    }

    /** The column of the first element of a stack, with its place from left to right. */
    private Column columnAt(final Node root) {
        final CoreSettings position = root.origin.settings;
        final Column column = columnOf(root);
        column.left =
                position.x
                        + position.offsetX
                        + position.elementAnchor.offsetX(this.screenWidth - column.width);
        this.spanLeft = column.left;
        this.spanRight = column.left + column.width;
        this.span(root, column.left, column.width, position.elementAnchor);
        final int left = column.left - this.spanLeft;
        final int width = this.spanRight - this.spanLeft;
        if (leaves(this.spanLeft, width, this.screenWidth)) {
            column.left = this.pulledBack(this.spanLeft, width, this.screenWidth) + left;
        } else if (leaves(column.left, column.width, this.screenWidth)) {
            column.left = this.pulledBack(column.left, column.width, this.screenWidth);
        }
        return column;
    }

    /** Widens the span to all that hangs on a column, wherever its links turn. */
    private void span(
            final Node head, final int left, final int width, final EnumElementAnchor anchor) {
        this.spanLeft = Math.min(this.spanLeft, left);
        this.spanRight = Math.max(this.spanRight, left + width);
        for (Node node = head; node != null; node = node.children.get(EnumLinkSide.ABOVE)) {
            this.spanBeside(node, left, width, anchor);
        }
        for (Node node = head.children.get(EnumLinkSide.BELOW);
                node != null;
                node = node.children.get(EnumLinkSide.BELOW)) {
            this.spanBeside(node, left, width, anchor);
        }
    }

    private void spanBeside(
            final Node node, final int left, final int width, final EnumElementAnchor anchor) {
        final int nodeWidth = node.settings.keepsOwnWidth ? node.ownWidth : width;
        final int nodeLeft = left + anchor.offsetX(width - nodeWidth);
        final Node onRight = node.children.get(EnumLinkSide.RIGHT);
        if (onRight != null) {
            this.span(onRight, nodeLeft + nodeWidth, widthOf(onRight), anchor);
        }
        final Node onLeft = node.children.get(EnumLinkSide.LEFT);
        if (onLeft != null) {
            final int leftWidth = widthOf(onLeft);
            this.span(onLeft, nodeLeft - leftWidth, leftWidth, anchor);
        }
    }

    private static int widthOf(final Node head) {
        int width = 0;
        for (Node node = head; node != null; node = node.children.get(EnumLinkSide.ABOVE)) {
            width = Math.max(width, node.ownWidth);
        }
        for (Node node = head; node != null; node = node.children.get(EnumLinkSide.BELOW)) {
            width = Math.max(width, node.ownWidth);
        }
        return width;
    }

    /** Whether a box that has room on the screen is partly outside, at a place of a larger GUI. */
    private static boolean leaves(final int start, final int size, final int screenSize) {
        return size <= screenSize && (start < 0 || start + size > screenSize);
    }

    /** The nearest start that keeps the margin at both ends, or as much of it as there is. */
    private int pulledBack(final int start, final int size, final int screenSize) {
        final int space = Math.max(0, Math.min((screenSize - size) / 2, this.margin));
        return Math.max(space, Math.min(start, screenSize - space - size));
    }

    private boolean placeRoot(final Node root) {
        this.below = null;
        this.endsAtBars = false;
        final CoreSettings position = root.origin.settings;
        final EnumElementAnchor anchor = position.elementAnchor;
        final Column column = this.columnAt(root);
        final int rootHeight = root.leastHeight(root.ownHeight);
        if (anchor.isBottom()) {
            int end = this.screenHeight + position.y;
            if (leaves(end - rootHeight, rootHeight, this.screenHeight)) {
                final int height = column.leastHeight();
                end = this.pulledBack(end - height, height, this.screenHeight) + height;
            }
            column.raise = this.raise(column, end);
            final int bottom = end - column.raise;
            final int ceiling = this.ceiling(column, bottom);
            if (!this.setHeights(column, bottom - ceiling)) {
                return false;
            }
            column.top = bottom - column.height;
            if (column.top < ceiling
                    && !this.isEdited
                    && (column.raise > 0 || this.reachesCrosshair(column))) {
                nextToLeaveOut(column).isLeftOut = true;
                return false;
            }
        } else {
            column.top =
                    position.y + startY(position, root.ownHeight, this.screenHeight, this.margin);
            final boolean isOutside = leaves(column.top, rootHeight, this.screenHeight);
            if (this.isUnderIndicator(root, column)) {
                column.top = this.indicatorBottom;
            }
            if (!anchor.isTop()) {
                for (Node node : column.nodes) {
                    if (node == root) {
                        break;
                    }
                    column.top -= node.ownHeight;
                }
            }
            if (isOutside) {
                column.top = this.pulledBack(column.top, column.leastHeight(), this.screenHeight);
            }
            if (!this.setHeights(column, this.floor(column) - column.top)) {
                return false;
            }
        }
        return this.stack(column, anchor);
    }

    /** One that the player put higher up stays there, also over another. */
    private boolean isAtTheEnd(final Column column, final int bottom) {
        return bottom + column.nodes.getLast().ownHeight > this.screenHeight - this.margin;
    }

    /**
     * The start of the screen, or the end of the last box above the bottom of the column. A stack
     * that grows down from the top keeps the room for its elements that are left out last.
     */
    private int ceiling(final Column column, final int bottom) {
        int ceiling = this.margin;
        final int lowestTop = bottom - column.nodes.getLast().ownHeight;
        for (Node other : this.placed) {
            if (other.left < column.left + column.width
                    && column.left < other.right()
                    && other.top < bottom
                    && (other.bottom() <= lowestTop || this.isAtTheEnd(column, bottom))) {
                ceiling = Math.max(ceiling, Math.min(bottom, other.bottom()));
            }
        }
        for (Node root : this.roots) {
            final CoreSettings position = root.origin.settings;
            if (!position.elementAnchor.isTop()) {
                continue;
            }
            final Column other = this.columnAt(root);
            if (other.left < column.left + column.width && column.left < other.left + other.width) {
                int lastOrder = Integer.MAX_VALUE;
                for (Node node : other.nodes) {
                    lastOrder = Math.min(lastOrder, node.settings.leaveOutOrder);
                }
                int end = position.y;
                for (Node node : other.nodes) {
                    if (node.settings.leaveOutOrder == lastOrder) {
                        end += node.leastHeight(node.ownHeight);
                    }
                }
                ceiling = Math.max(ceiling, Math.min(bottom, end));
            }
        }
        return ceiling;
    }

    /** How far a column goes up from {@code bottom} to stand on what is at the bottom already. */
    private int raise(final Column column, final int bottom) {
        final int lowestHeight = column.nodes.getLast().ownHeight;
        int end = bottom;
        boolean isRaised = this.isAtTheEnd(column, bottom);
        while (isRaised) {
            isRaised = false;
            for (Node other : this.placed) {
                if ((other.root().origin.settings.elementAnchor.isBottom()
                                || other.bottom() >= bottom)
                        && other.left < column.left + column.width
                        && column.left < other.right()
                        && other.top < end
                        && end - lowestHeight < other.bottom()) {
                    end = other.top;
                    isRaised = true;
                }
            }
        }
        return bottom - end;
    }

    /** Gives the elements their boxes, then places what is beside them, from the bottom up. */
    private boolean stack(final Column column, final EnumElementAnchor anchor) {
        int top = column.top;
        for (Node node : column.nodes) {
            node.width = node.settings.keepsOwnWidth ? node.ownWidth : column.width;
            node.left = column.left + anchor.offsetX(column.width - node.width);
            node.top = top;
            top += node.height;
            this.placed.add(node);
        }
        for (Node node : column.nodes.reversed()) {
            for (EnumLinkSide side : List.of(EnumLinkSide.RIGHT, EnumLinkSide.LEFT)) {
                final Node beside = node.children.get(side);
                if (beside != null && !this.placeBeside(beside, node, side, anchor)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean placeBeside(
            final Node head,
            final Node parent,
            final EnumLinkSide side,
            final EnumElementAnchor anchor) {
        final Column column = columnOf(head);
        column.left = side == EnumLinkSide.RIGHT ? parent.right() : parent.left - column.width;
        column.top = parent.top;
        if (anchor.isBottom()) {
            int fullHeight = 0;
            for (Node node : column.nodes) {
                fullHeight += node.ownHeight;
            }
            column.top =
                    Math.max(this.margin, Math.min(parent.top, this.floor(column) - fullHeight));
        }
        if (!this.setHeights(column, this.floor(column) - column.top)) {
            return false;
        }
        if (!this.isEdited && leaves(column.left, column.width, this.screenWidth)) {
            nextToLeaveOut(column).isLeftOut = true;
            return false;
        }
        for (Node other : this.placed) {
            if (other.left < column.left + column.width
                    && column.left < other.right()
                    && other.top < column.top + column.height
                    && column.top < other.bottom()) {
                nextToLeaveOut(column).isLeftOut = true;
                return false;
            }
        }
        return this.stack(column, anchor);
    }

    /** The end of the screen, or the first box that starts below the top of the column. */
    private int floor(final Column column) {
        int floor = this.screenHeight - this.margin;
        this.below = null;
        this.endsAtBars =
                !this.isEdited
                        && startsBelowCrosshair(column.nodes.getFirst().root().origin.settings)
                        && column.top < this.barsTop
                        && this.barsLeft < column.left + column.width
                        && column.left < this.barsRight;
        if (this.endsAtBars) {
            floor = Math.min(floor, this.barsTop);
        }
        for (Node other : this.placed) {
            if (other.left < column.left + column.width
                    && column.left < other.right()
                    && other.top > column.top
                    && other.top < floor) {
                floor = other.top;
                this.below = other.isFixed ? null : other.column;
            }
        }
        return floor;
    }

    /**
     * Shares {@code room} between the elements. Returns false when one had to be left out. One
     * alone is only left out when the game's own HUD takes its place.
     */
    private boolean setHeights(final Column column, final int room) {
        int limit = room;
        int leastHeight = 0;
        boolean isLimited = this.endsAtBars;
        for (Node node : column.nodes) {
            isLimited |= node.limit != Integer.MAX_VALUE;
            limit = Math.min(limit, Math.min(node.limit, node.heldHeight));
            node.height = node.leastHeight(node.ownHeight);
            leastHeight += node.height;
        }
        if (leastHeight > limit && (column.nodes.size() > 1 || isLimited)) {
            final Node next = nextToLeaveOut(column);
            final Node other = this.below == null ? next : nextToLeaveOut(this.below);
            (other.settings.leaveOutOrder > next.settings.leaveOutOrder ? other : next).isLeftOut =
                    true;
            return false;
        }
        int spare = Math.max(0, limit - leastHeight);
        column.height = 0;
        final List<Node> firstServed = new ArrayList<>(column.nodes);
        firstServed.sort(Comparator.comparingInt(node -> node.settings.leaveOutOrder));
        for (Node node : firstServed) {
            final int height = node.heightWithin(node.ownHeight, node.height + spare);
            spare -= height - node.height;
            node.height = height;
            column.height += height;
        }
        return true;
    }

    /** The highest order, and the last one among equals. */
    private static Node nextToLeaveOut(final Column column) {
        Node next = column.nodes.getFirst();
        for (Node node : column.nodes) {
            if (node.settings.leaveOutOrder >= next.settings.leaveOutOrder) {
                next = node;
            }
        }
        return next;
    }
}
