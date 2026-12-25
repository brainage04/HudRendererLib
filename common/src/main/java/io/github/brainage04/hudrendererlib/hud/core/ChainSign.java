package io.github.brainage04.hudrendererlib.hud.core;

import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Ease;
import net.minecraft.util.Mth;

/** Prototype: three looks for the motion of a link's sign. Distances are in dots of the sign. */
final class ChainSign {
    static final int SLAM = 0;
    static final int GRAPPLE = 1;
    static final int PIXELS = 2;

    private static final int COLOUR = 0xffffffff;
    static final int LINK_MILLIS = 900;
    private static final int TORN_MILLIS = 800;

    /** Two rings and the link between them, seen from its side. */
    private static final float SPACING = 4.0F;

    private static final String[] SIGN = {
        ".#####...#####.",
        "#.....#.#.....#",
        "#...#######...#",
        "#.....#.#.....#",
        ".#####...#####.",
    };
    private static final int LENGTH = 15;
    private static final int THICKNESS = 5;

    /** The links of a long chain, against those of the sign. */
    private static final float HEAVY = 1.6F;

    private static final int SPARKS = 16;
    private static final float GRAVITY = 420.0F;

    /** How far the drag stretches the chain before it breaks, in pixels of the GUI. */
    private static final float[] REACH = {30.0F, 38.0F, 30.0F};

    private int left;
    private int top;
    private boolean isAcross;

    private float pullX;
    private float pullY;
    private boolean isBroken;
    private long breakMillis;

    void place(final ElementCorners a, final ElementCorners b, final boolean isAcrossEdge) {
        final int middleX;
        final int middleY;
        if (isAcrossEdge) {
            final ElementCorners smaller = a.right - a.left <= b.right - b.left ? a : b;
            middleX = smaller.left + smaller.right;
            middleY = Math.max(a.top, b.top) + Math.min(a.bottom, b.bottom);
        } else {
            final ElementCorners smaller = a.bottom - a.top <= b.bottom - b.top ? a : b;
            middleX = Math.max(a.left, b.left) + Math.min(a.right, b.right);
            middleY = smaller.top + smaller.bottom;
        }
        final int scale = guiScale();
        final int length = LENGTH * dot(scale);
        final int thickness = THICKNESS * dot(scale);
        this.isAcross = isAcrossEdge;
        this.left = (middleX * scale - (isAcrossEdge ? length : thickness)) / 2;
        this.top = (middleY * scale - (isAcrossEdge ? thickness : length)) / 2;
    }

    void draw(final GuiGraphicsExtractor context) {
        this.begin(context);
        chain(context, 0.0F, 0.0F, this.axis(), 1.0F, 1.0F, 1.0F);
        end(context);
    }

    // ---------------------------------------------------------------- linking

    void drawLinking(final GuiGraphicsExtractor context, final long millis) {
        this.begin(context);
        switch (HudElementEditor.chainLook) {
            case GRAPPLE -> this.grapple(context, millis);
            case PIXELS -> this.assemble(context, millis);
            default -> this.slam(context, millis);
        }
        end(context);
    }

    private void slam(final GuiGraphicsExtractor context, final float t) {
        final float impact = 240.0F;
        final float axis = this.axis();
        final float ax = Mth.cos(axis);
        final float ay = Mth.sin(axis);
        if (t < impact) {
            final float u = t / impact;
            final float fall = u * u * u;
            final float away = 1.0F - fall;
            final float arc = Mth.sin(Mth.PI * u) * 16.0F;
            final float size = 1.5F + 1.7F * away;
            final float alpha = Math.min(1.0F, u * 5.0F);
            for (int side = -1; side <= 1; side += 2) {
                // from the middle of its element, out along the edge, and in
                final float along = side * (SPACING + 10.0F * away + arc);
                final float across = side * 34.0F * away;
                ring(
                        context,
                        ax * along - ay * across,
                        ay * along + ax * across,
                        axis + side * Mth.TWO_PI * 1.25F * away,
                        size,
                        size,
                        alpha);
            }
            return;
        }
        final float s = t - impact;
        final float squash = 0.5F * decay(s, 110.0F) * Mth.cos(s * Mth.TWO_PI / 160.0F);
        final float pop = 1.0F + 1.2F * decay(s, 75.0F);
        final float swing = 0.6F * decay(s, 130.0F) * Mth.sin(s * Mth.TWO_PI / 230.0F);
        flash(context, s, 1.0F);
        sparks(context, 0.0F, 0.0F, s, 130.0F, 0.0F, 0.0F);
        chain(
                context,
                0.0F,
                0.0F,
                axis + swing,
                pop * (1.0F - squash),
                pop * (1.0F + squash),
                1.0F);
    }

    private void grapple(final GuiGraphicsExtractor context, final float t) {
        final float hit = 170.0F;
        final float axis = this.axis();
        final float normal = axis + Mth.HALF_PI;
        final float nx = Mth.cos(normal);
        final float ny = Mth.sin(normal);
        final float far = 36.0F;
        if (t < hit) {
            final float u = Ease.outCubic(t / hit);
            final float head = -far + 2.0F * far * u;
            rope(
                    context,
                    -nx * far,
                    -ny * far,
                    nx * head,
                    ny * head,
                    8.0F * (1.0F - u * 0.6F),
                    t / 28.0F,
                    HEAVY);
            return;
        }
        final float s = t - hit;
        final float reel = Math.min(1.0F, s / 190.0F);
        final float length = Mth.lerp(reel * reel, far, SPACING);
        final float turn = Mth.HALF_PI * decay(s, 120.0F) * Mth.cos(s * Mth.TWO_PI / 330.0F);
        final float dx = Mth.cos(axis + turn) * length;
        final float dy = Mth.sin(axis + turn) * length;
        if (reel < 1.0F) {
            flashAt(context, nx * far, ny * far, s, 0.6F);
            sparks(context, nx * far, ny * far, s, 60.0F, -nx * 40.0F, -ny * 40.0F);
            rope(
                    context,
                    -dx,
                    -dy,
                    dx,
                    dy,
                    9.0F * (1.0F - reel),
                    s / 24.0F,
                    Mth.lerp(reel * reel, HEAVY, 1.3F));
            return;
        }
        final float r = s - 190.0F;
        final float jolt = 0.4F * decay(r, 90.0F) * Mth.cos(r * Mth.TWO_PI / 130.0F);
        final float pop = 1.0F + 0.8F * decay(r, 80.0F);
        flash(context, r, 0.8F);
        chain(context, 0.0F, 0.0F, axis + turn, pop * (1.0F - jolt), pop * (1.0F + jolt), 1.0F);
    }

    private void assemble(final GuiGraphicsExtractor context, final float t) {
        final float whole = 380.0F;
        final float axis = this.axis();
        if (t < whole) {
            int index = 0;
            for (int row = 0; row < THICKNESS; row++) {
                for (int column = 0; column < LENGTH; column++) {
                    if (SIGN[row].charAt(column) != '#') {
                        continue;
                    }
                    final float delay = noise(index) * 130.0F;
                    final float u = Mth.clamp((t - delay) / (whole - 130.0F), 0.0F, 1.0F);
                    final float away = 1.0F - u * u;
                    final float x = column + 0.5F - LENGTH / 2.0F;
                    final float y = row + 0.5F - THICKNESS / 2.0F;
                    final float home = (float) Math.atan2(y, x);
                    final float radius =
                            Mth.sqrt(x * x + y * y) + away * (26.0F + 20.0F * noise(index + 50));
                    final float angle = axis + home + away * 3.6F;
                    final float size = 1.0F + 2.2F * away;
                    dotAt(
                            context,
                            Mth.cos(angle) * radius,
                            Mth.sin(angle) * radius,
                            axis * (1.0F - away),
                            size,
                            Math.min(1.0F, u * 6.0F));
                    index++;
                }
            }
            return;
        }
        final float s = t - whole;
        final float pulse = 0.9F * decay(s, 85.0F) * Mth.cos(s * Mth.TWO_PI / 190.0F);
        wave(context, s);
        flash(context, s, 1.2F);
        chain(context, 0.0F, 0.0F, axis, 1.0F + pulse, 1.0F + pulse, 1.0F);
    }

    // ---------------------------------------------------------------- pulling and tearing

    /** At the place of the last {@link #place}. */
    void grab() {
        this.isBroken = false;
        this.pullX = 0.0F;
        this.pullY = 0.0F;
    }

    /** How far the drag has gone, in pixels of the GUI. */
    void pull(final long now, final double x, final double y) {
        if (this.isBroken) {
            return;
        }
        this.pullX = (float) x;
        this.pullY = (float) y;
        if (Math.hypot(x, y) >= REACH[HudElementEditor.chainLook]) {
            this.breakApart(now);
        }
    }

    void breakApart(final long now) {
        if (!this.isBroken) {
            this.isBroken = true;
            this.breakMillis = now;
        }
    }

    boolean drawTorn(final GuiGraphicsExtractor context, final long now) {
        final float t = this.isBroken ? now - this.breakMillis : 0.0F;
        if (t >= TORN_MILLIS) {
            return false;
        }
        final int scale = guiScale();
        final float perPixel = scale / (float) dot(scale);
        final float x = this.pullX * perPixel;
        final float y = this.pullY * perPixel;
        final float axis = this.axis();
        // the ring on the side that the drag goes to moves with it
        final float side = Mth.cos(axis) * x + Mth.sin(axis) * y >= 0.0F ? 1.0F : -1.0F;
        final float restX = Mth.cos(axis) * SPACING * side;
        final float restY = Mth.sin(axis) * SPACING * side;
        final float farX = restX + x;
        final float farY = restY + y;
        final float angle = (float) Math.atan2(farY + restY, farX + restX);
        final float tension =
                Math.min(
                        1.0F,
                        (float) Math.hypot(this.pullX, this.pullY)
                                / REACH[HudElementEditor.chainLook]);
        this.begin(context);
        switch (HudElementEditor.chainLook) {
            case GRAPPLE -> this.tearRope(context, now, t, -restX, -restY, farX, farY, tension);
            case PIXELS -> this.burst(context, now, t, x, y, side, tension);
            default -> this.tearRings(context, now, t, -restX, -restY, farX, farY, angle, tension);
        }
        end(context);
        return true;
    }

    private void tearRings(
            final GuiGraphicsExtractor context,
            final long now,
            final float t,
            final float ax,
            final float ay,
            final float bx,
            final float by,
            final float angle,
            final float tension) {
        final float dx = Mth.cos(angle);
        final float dy = Mth.sin(angle);
        if (!this.isBroken) {
            final float shake = 2.4F * tension * tension * Mth.sin(now * 0.23F);
            final float length = Mth.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay));
            final float thick = 1.0F + 0.5F * tension;
            context.pose().pushMatrix();
            context.pose().translate((ax + bx) / 2.0F - dy * shake, (ay + by) / 2.0F + dx * shake);
            context.pose().rotate(angle);
            stretched(context, -length / 2.0F - 3.5F, -0.5F, thick, tension);
            stretched(context, 0.5F, length / 2.0F + 3.5F, thick, tension);
            bar(context, -3.5F, -thick / 2.0F, 3.5F, thick / 2.0F);
            context.pose().popMatrix();
            return;
        }
        final float seconds = t / 1000.0F;
        final float alpha = fade(t);
        final float drop = GRAVITY * seconds * seconds / 2.0F;
        final float recoil = 1.5F * decay(t, 75.0F) * Mth.cos(t * Mth.TWO_PI / 130.0F);
        final float big = 1.9F;
        final float middleX = (ax + bx) / 2.0F;
        final float middleY = (ay + by) / 2.0F;
        flashAt(context, middleX, middleY, t, 1.0F);
        sparks(context, middleX, middleY, t, 130.0F, 0.0F, 0.0F);
        ring(
                context,
                ax - dx * 85.0F * seconds - 10.0F * seconds,
                ay - dy * 40.0F * seconds - 95.0F * seconds + drop,
                angle - 13.0F * seconds,
                big + recoil,
                big - recoil * 0.4F,
                alpha);
        ring(
                context,
                bx + dx * 95.0F * seconds + 10.0F * seconds,
                by + dy * 40.0F * seconds - 110.0F * seconds + drop,
                angle + 16.0F * seconds,
                big + recoil,
                big - recoil * 0.4F,
                alpha);
    }

    /** A ring of any length, whose metal gets no thinner. */
    private static void stretched(
            final GuiGraphicsExtractor context,
            final float from,
            final float to,
            final float thick,
            final float tension) {
        final float half = 2.5F - 0.5F * tension;
        bar(context, from + 1.0F, -half, to - 1.0F, -half + thick);
        bar(context, from + 1.0F, half - thick, to - 1.0F, half);
        bar(context, from, 1.0F - half, from + thick, half - 1.0F);
        bar(context, to - thick, 1.0F - half, to, half - 1.0F);
    }

    private static void bar(
            final GuiGraphicsExtractor context,
            final float fromX,
            final float fromY,
            final float toX,
            final float toY) {
        context.pose().pushMatrix();
        context.pose().translate(fromX, fromY);
        context.pose().scale(toX - fromX, toY - fromY);
        context.fill(0, 0, 1, 1, COLOUR);
        context.pose().popMatrix();
    }

    private void tearRope(
            final GuiGraphicsExtractor context,
            final long now,
            final float t,
            final float ax,
            final float ay,
            final float bx,
            final float by,
            final float tension) {
        if (!this.isBroken) {
            final float hum = 3.2F * tension * tension;
            rope(
                    context,
                    ax,
                    ay,
                    bx,
                    by,
                    hum * Mth.sin(now * 0.19F),
                    0.0F,
                    Mth.lerp(Math.min(1.0F, tension * 3.0F), 1.0F, HEAVY));
            return;
        }
        final float alpha = fade(t);
        final float middleX = (ax + bx) / 2.0F;
        final float middleY = (ay + by) / 2.0F;
        flashAt(context, middleX, middleY, t, 1.0F);
        sparks(context, middleX, middleY, t, 130.0F, 0.0F, 0.0F);
        final float length = Mth.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay));
        final int links = Math.max(1, Math.round(length / (SPACING * HEAVY) / 2.0F));
        final float angle = (float) Math.atan2(by - ay, bx - ax);
        whip(context, ax, ay, angle, links, t, alpha);
        whip(context, bx, by, angle + Mth.PI, links, t, alpha);
    }

    /** One half of a broken chain: it jumps back to its end, then hangs and falls. */
    private static void whip(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float angle,
            final int links,
            final float t,
            final float alpha) {
        final float down = Mth.HALF_PI;
        float turn = down - angle;
        turn -= Mth.TWO_PI * Math.round(turn / Mth.TWO_PI);
        final float late = Math.max(0.0F, t - 320.0F) / 1000.0F;
        final float drop = GRAVITY * 1.6F * late * late / 2.0F;
        float jointX = x;
        float jointY = y + drop;
        for (int i = 0; i < links; i++) {
            // the free end follows later and swings further
            final float own = Math.max(0.0F, t - i * 14.0F);
            final float swung = 1.0F - decay(own, 130.0F) * Mth.cos(own * Mth.TWO_PI / 360.0F);
            final float curl = Mth.sin(own / 45.0F - i * 0.8F) * 0.7F * decay(own, 160.0F);
            final float bend = angle + turn * swung + curl * Math.min(1.0F, own / 60.0F);
            link(context, i, jointX, jointY, bend, HEAVY, HEAVY, alpha);
            jointX += Mth.cos(bend) * SPACING * HEAVY;
            jointY += Mth.sin(bend) * SPACING * HEAVY;
        }
    }

    private void burst(
            final GuiGraphicsExtractor context,
            final long now,
            final float t,
            final float x,
            final float y,
            final float side,
            final float tension) {
        final float axis = this.axis();
        final float cos = Mth.cos(axis);
        final float sin = Mth.sin(axis);
        final float seconds = t / 1000.0F;
        final float alpha = this.isBroken ? fade(t) : 1.0F;
        if (this.isBroken) {
            flashAt(context, x / 2.0F, y / 2.0F, t, 1.3F);
        }
        int index = 0;
        for (int row = 0; row < THICKNESS; row++) {
            for (int column = 0; column < LENGTH; column++) {
                if (SIGN[row].charAt(column) != '#') {
                    continue;
                }
                final float u = column + 0.5F - LENGTH / 2.0F;
                final float v = row + 0.5F - THICKNESS / 2.0F;
                final float share = Mth.clamp(0.5F + side * u / LENGTH, 0.0F, 1.0F);
                final float jitter = 1.7F * tension * tension;
                float px =
                        cos * u
                                - sin * v
                                + x * share
                                + jitter * Mth.sin(now * 0.17F + index * 2.1F);
                float py =
                        sin * u
                                + cos * v
                                + y * share
                                + jitter * Mth.cos(now * 0.21F + index * 1.7F);
                float turn = axis;
                float size = 1.0F + 1.1F * tension;
                if (this.isBroken) {
                    final float way = Mth.TWO_PI * noise(index);
                    final float speed = 50.0F + 170.0F * noise(index + 50);
                    px += Mth.cos(way) * speed * seconds;
                    py +=
                            Mth.sin(way) * speed * seconds
                                    - 90.0F * seconds
                                    + GRAVITY * seconds * seconds / 2.0F;
                    turn += (noise(index + 99) - 0.5F) * 30.0F * seconds;
                    size = 2.1F + 1.6F * decay(t, 120.0F);
                }
                dotAt(context, px, py, turn, size, alpha);
                index++;
            }
        }
    }

    // ---------------------------------------------------------------- parts

    /** Pixels of the screen, with the middle of the sign as origin and a dot as unit. */
    private void begin(final GuiGraphicsExtractor context) {
        final int scale = guiScale();
        final int dot = dot(scale);
        context.pose().pushMatrix();
        context.pose().scale(1.0F / scale);
        context.pose()
                .translate(
                        this.left + (this.isAcross ? LENGTH : THICKNESS) * dot / 2.0F,
                        this.top + (this.isAcross ? THICKNESS : LENGTH) * dot / 2.0F);
        context.pose().scale(dot);
    }

    private static void end(final GuiGraphicsExtractor context) {
        context.pose().popMatrix();
    }

    private float axis() {
        return this.isAcross ? 0.0F : Mth.HALF_PI;
    }

    private static void chain(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float angle,
            final float along,
            final float across,
            final float alpha) {
        final int colour = ARGB.multiplyAlpha(COLOUR, alpha);
        context.pose().pushMatrix();
        context.pose().translate(x, y);
        context.pose().rotate(angle);
        context.pose().scale(along, across);
        context.pose().translate(-LENGTH / 2.0F, -THICKNESS / 2.0F);
        ringAt(context, 0, colour);
        ringAt(context, 8, colour);
        context.fill(4, 2, 6, 3, colour);
        context.fill(7, 2, 8, 3, colour);
        context.fill(9, 2, 11, 3, colour);
        context.pose().popMatrix();
    }

    private static void ringAt(final GuiGraphicsExtractor context, final int x, final int colour) {
        context.fill(x + 1, 0, x + 6, 1, colour);
        context.fill(x + 1, 4, x + 6, 5, colour);
        context.fill(x, 1, x + 1, 4, colour);
        context.fill(x + 6, 1, x + 7, 4, colour);
    }

    private static void ring(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float angle,
            final float along,
            final float across,
            final float alpha) {
        link(context, 0, x, y, angle, along, across, alpha);
    }

    /** Every second link is seen from its side. */
    private static void link(
            final GuiGraphicsExtractor context,
            final int index,
            final float x,
            final float y,
            final float angle,
            final float along,
            final float across,
            final float alpha) {
        if (alpha <= 0.0F) {
            return;
        }
        final int colour = ARGB.multiplyAlpha(COLOUR, alpha);
        context.pose().pushMatrix();
        context.pose().translate(x, y);
        context.pose().rotate(angle);
        context.pose().scale(along, across);
        context.pose().translate(-3.5F, index % 2 == 0 ? -2.5F : -0.5F);
        if (index % 2 == 0) {
            ringAt(context, 0, colour);
        } else {
            context.fill(0, 0, 7, 1, colour);
        }
        context.pose().popMatrix();
    }

    /** As many links as the way is long, on a wave between both ends. */
    private static void rope(
            final GuiGraphicsExtractor context,
            final float ax,
            final float ay,
            final float bx,
            final float by,
            final float wave,
            final float phase,
            final float size) {
        final float dx = bx - ax;
        final float dy = by - ay;
        final float length = Mth.sqrt(dx * dx + dy * dy);
        // an even number of steps, so that both ends are rings
        final int steps = Math.max(1, Math.round(length / (2.0F * SPACING * size))) * 2;
        final float angle = (float) Math.atan2(dy, dx);
        final float nx = -Mth.sin(angle);
        final float ny = Mth.cos(angle);
        final float stretch = Math.max(0.6F * size, length / (steps * SPACING));
        for (int i = 0; i <= steps; i++) {
            final float share = i / (float) steps;
            final float bow = Mth.sin(Mth.PI * share);
            final float offset =
                    phase == 0.0F
                            ? wave * bow
                            : wave * bow * Mth.sin(share * Mth.TWO_PI * 1.5F - phase);
            link(
                    context,
                    i,
                    ax + dx * share + nx * offset,
                    ay + dy * share + ny * offset,
                    angle,
                    stretch,
                    size,
                    1.0F);
        }
    }

    private static void dotAt(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float angle,
            final float size,
            final float alpha) {
        if (alpha <= 0.0F || size <= 0.0F) {
            return;
        }
        context.pose().pushMatrix();
        context.pose().translate(x, y);
        context.pose().rotate(angle);
        context.pose().scale(size);
        context.pose().translate(-0.5F, -0.5F);
        context.fill(0, 0, 1, 1, ARGB.multiplyAlpha(COLOUR, alpha));
        context.pose().popMatrix();
    }

    private static void sparks(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float t,
            final float speed,
            final float driftX,
            final float driftY) {
        final float seconds = t / 1000.0F;
        for (int i = 0; i < SPARKS; i++) {
            final float life = 260.0F + 240.0F * noise(i + 20);
            if (t >= life) {
                continue;
            }
            final float way = Mth.TWO_PI * (i + 0.8F * noise(i)) / SPARKS;
            final float own = speed * (0.5F + 0.8F * noise(i + 40));
            // fast at first, then slowed down by the air
            final float travel = own * 0.22F * (1.0F - decay(t, 220.0F));
            final float left = 1.0F - t / life;
            dotAt(
                    context,
                    x + Mth.cos(way) * travel * 1.6F + driftX * seconds,
                    y
                            + Mth.sin(way) * travel * 1.6F
                            + driftY * seconds
                            + GRAVITY * 0.35F * seconds * seconds,
                    way,
                    0.8F + 2.0F * left,
                    Math.min(1.0F, 2.0F * left));
        }
    }

    private static void flash(final GuiGraphicsExtractor context, final float t, final float size) {
        flashAt(context, 0.0F, 0.0F, t, size);
    }

    /** A star with four points. */
    private static void flashAt(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float t,
            final float size) {
        final float time = t / 130.0F;
        if (time >= 1.0F) {
            return;
        }
        final float alpha = 1.0F - time * time;
        final float reach = size * (14.0F + 18.0F * Ease.outCubic(time));
        final float width = size * 5.0F * (1.0F - time);
        star(context, x, y, reach, width, alpha);
        star(context, x, y, width, reach * 0.7F, alpha);
    }

    private static void star(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float width,
            final float height,
            final float alpha) {
        context.pose().pushMatrix();
        context.pose().translate(x, y);
        context.pose().scale(width, height);
        context.pose().translate(-0.5F, -0.5F);
        context.fill(0, 0, 1, 1, ARGB.multiplyAlpha(COLOUR, alpha));
        context.pose().popMatrix();
    }

    private static void wave(final GuiGraphicsExtractor context, final float t) {
        final float time = t / 340.0F;
        if (time >= 1.0F) {
            return;
        }
        final float radius = 6.0F + 26.0F * Ease.outCubic(time);
        final int dots = 28;
        for (int i = 0; i < dots; i++) {
            final float way = Mth.TWO_PI * i / dots;
            dotAt(
                    context,
                    Mth.cos(way) * radius,
                    Mth.sin(way) * radius,
                    way,
                    3.4F * (1.0F - time) + 0.6F,
                    1.0F - time);
        }
    }

    private static float decay(final float t, final float millis) {
        return (float) Math.exp(-t / millis);
    }

    private static float fade(final float t) {
        return Mth.clamp((TORN_MILLIS - t) / 300.0F, 0.0F, 1.0F);
    }

    private static float noise(final int index) {
        final double value = Math.sin(index * 12.9898 + 4.1414) * 43758.5453;
        return (float) (value - Math.floor(value));
    }

    private static int guiScale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    private static int dot(final int scale) {
        return (scale + 1) / 2;
    }
}
