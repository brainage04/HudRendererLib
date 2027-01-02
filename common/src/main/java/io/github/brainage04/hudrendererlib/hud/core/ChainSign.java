package io.github.brainage04.hudrendererlib.hud.core;

import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Ease;
import net.minecraft.util.Mth;

/**
 * The sign of a link in the element editor: two links of a chain, along the edge between the
 * elements. When elements are linked, a long chain shoots across the edge and reels itself in. A
 * drag that unlinks them pulls the chain longer until it breaks.
 *
 * <p>Lengths are in dots of the sign, angles in radians and times in milliseconds, unless they say
 * otherwise.
 */
final class ChainSign {
    private static final int COLOUR = 0xffffffff;

    static final int LINK_MILLIS = 900;
    private static final int BROKEN_MILLIS = 800;
    private static final float FADE_MILLIS = 300.0F;
    private static final float MILLIS_PER_SECOND = 1000.0F;

    /** A link seen from the front. From its side it is one dot high. */
    private static final int LINK_LENGTH = 7;

    private static final int LINK_HEIGHT = 5;

    /** From the middle of one link to the next. */
    private static final float SPACING = 4.0F;

    private static final int LENGTH = 15;

    /** The links of the long chain, against those of the sign. */
    private static final float LONG_CHAIN_SIZE = 1.6F;

    private static final float LEAST_STRETCH = 0.6F;

    private static final float THROW_MILLIS = 170.0F;
    private static final float THROW_REACH = 36.0F;
    private static final float THROW_WAVE = 8.0F;
    private static final float THROW_CALM = 0.6F;
    private static final float WAVE_MILLIS = 28.0F;
    private static final float WAVES = 1.5F;

    private static final float REEL_MILLIS = 190.0F;
    private static final float REEL_WAVE = 9.0F;
    private static final float REEL_WAVE_MILLIS = 24.0F;
    private static final float REELED_SIZE = 1.3F;
    private static final float SWING_MILLIS = 330.0F;
    private static final float SWING_DECAY = 120.0F;

    private static final float JOLT = 0.4F;
    private static final float JOLT_MILLIS = 130.0F;
    private static final float JOLT_DECAY = 90.0F;
    private static final float POP = 0.8F;
    private static final float POP_DECAY = 80.0F;

    /** How far a drag pulls the chain before it breaks, in pixels of the GUI. */
    private static final float BREAKING_DISTANCE = 38.0F;

    private static final float GROWTH = 3.0F;
    private static final float HUM = 3.2F;
    private static final float HUM_SPEED = 0.19F;

    private static final float LINK_DELAY = 14.0F;
    private static final float HANG_MILLIS = 360.0F;
    private static final float HANG_DECAY = 130.0F;
    private static final float CURL = 0.7F;
    private static final float CURL_MILLIS = 45.0F;
    private static final float CURL_DECAY = 160.0F;
    private static final float CURL_START = 60.0F;
    private static final float CURL_SHIFT = 0.8F;
    private static final float FALL_START = 320.0F;

    /** Dots per second, for each second. */
    private static final float CHAIN_GRAVITY = 672.0F;

    private static final float SPARK_GRAVITY = 294.0F;

    private static final int SPARKS = 16;
    private static final float SPARK_LIFE = 260.0F;
    private static final float SPARK_LIFE_SPREAD = 240.0F;
    private static final float HIT_SPARK_REACH = 21.12F;

    /** Dots per second, back from where the chain bites. */
    private static final float HIT_SPARK_SPEED = 40.0F;

    private static final float BREAK_SPARK_REACH = 45.76F;
    private static final float SPARK_SPREAD = 0.8F;
    private static final float LEAST_REACH = 0.5F;
    private static final float SPARK_DECAY = 220.0F;
    private static final float SPARK_SIZE = 0.8F;
    private static final float SPARK_SHRINKING = 2.0F;

    /** A spark fades in the second half of its life. */
    private static final float SPARK_FADE = 2.0F;

    /** Different numbers from {@link #noise} for the way, the life and the reach of a spark. */
    private static final int LIFE_NOISE = 20;

    private static final int REACH_NOISE = 40;

    /** Any numbers do that leave no pattern between neighbouring indices. */
    private static final double NOISE_STEP = 12.9898;

    private static final double NOISE_START = 4.1414;
    private static final double NOISE_SIZE = 43758.5453;

    private static final float FLASH_MILLIS = 130.0F;
    private static final float FLASH_REACH = 14.0F;
    private static final float FLASH_GROWTH = 18.0F;
    private static final float FLASH_WIDTH = 5.0F;
    private static final float FLASH_HEIGHT = 0.7F;
    private static final float HIT_FLASH = 0.6F;
    private static final float HOOKED_FLASH = 0.8F;

    /** The upper left corner, in pixels of the screen. */
    private int left;

    private int top;
    private boolean isAcross;

    /** How far the drag has gone, in pixels of the GUI. */
    private float pullX;

    private float pullY;
    private long grabMillis;
    private boolean isBroken;
    private long breakMillis;

    /**
     * On the middle of the smaller box, between both. In pixels of the screen, because that middle
     * can be between two pixels of the GUI.
     */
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
        final int thickness = LINK_HEIGHT * dot(scale);
        this.isAcross = isAcrossEdge;
        this.left = (middleX * scale - (isAcrossEdge ? length : thickness)) / 2;
        this.top = (middleY * scale - (isAcrossEdge ? thickness : length)) / 2;
    }

    void draw(final GuiGraphicsExtractor context) {
        this.begin(context);
        drawSign(context, this.axis(), 1.0F, 1.0F);
        context.pose().popMatrix();
    }

    /** The chain comes from the upper or right element, and bites into the other one. */
    void drawLinking(final GuiGraphicsExtractor context, final long millis) {
        final float sinceHit = millis - THROW_MILLIS;
        this.begin(context);
        if (sinceHit < 0.0F) {
            this.drawThrow(context, millis);
        } else {
            this.drawReel(context, sinceHit);
        }
        context.pose().popMatrix();
    }

    private void drawThrow(final GuiGraphicsExtractor context, final float millis) {
        final float way = Ease.outCubic(millis / THROW_MILLIS);
        final float head = THROW_REACH * (2.0F * way - 1.0F);
        final float normalX = this.isAcross ? 0.0F : -1.0F;
        final float normalY = this.isAcross ? 1.0F : 0.0F;
        drawLongChain(
                context,
                -normalX * THROW_REACH,
                -normalY * THROW_REACH,
                normalX * head,
                normalY * head,
                THROW_WAVE * (1.0F - way * THROW_CALM),
                millis / WAVE_MILLIS,
                LONG_CHAIN_SIZE);
    }

    private void drawReel(final GuiGraphicsExtractor context, final float millis) {
        final float turn =
                Mth.HALF_PI
                        * decay(millis, SWING_DECAY)
                        * Mth.cos(millis * Mth.TWO_PI / SWING_MILLIS);
        final float angle = this.axis() + turn;
        final float hitX = this.isAcross ? 0.0F : -THROW_REACH;
        final float hitY = this.isAcross ? THROW_REACH : 0.0F;
        drawFlash(context, hitX, hitY, millis, HIT_FLASH);
        final float back = HIT_SPARK_SPEED * millis / MILLIS_PER_SECOND / THROW_REACH;
        drawSparks(context, hitX - hitX * back, hitY - hitY * back, millis, HIT_SPARK_REACH);
        final float way = millis / REEL_MILLIS;
        if (way >= 1.0F) {
            final float sinceHooked = millis - REEL_MILLIS;
            final float jolt =
                    JOLT
                            * decay(sinceHooked, JOLT_DECAY)
                            * Mth.cos(sinceHooked * Mth.TWO_PI / JOLT_MILLIS);
            final float size = 1.0F + POP * decay(sinceHooked, POP_DECAY);
            drawFlash(context, 0.0F, 0.0F, sinceHooked, HOOKED_FLASH);
            drawSign(context, angle, size * (1.0F - jolt), size * (1.0F + jolt));
            return;
        }
        final float reach = Mth.lerp(way * way, THROW_REACH, SPACING);
        final float endX = Mth.cos(angle) * reach;
        final float endY = Mth.sin(angle) * reach;
        drawLongChain(
                context,
                -endX,
                -endY,
                endX,
                endY,
                REEL_WAVE * (1.0F - way),
                millis / REEL_WAVE_MILLIS,
                Mth.lerp(way * way, LONG_CHAIN_SIZE, REELED_SIZE));
    }

    /** A drag takes hold of the chain at the place of the last {@link #place}. */
    void grab(final long now) {
        this.grabMillis = now;
        this.isBroken = false;
        this.pullX = 0.0F;
        this.pullY = 0.0F;
    }

    /** How far the drag has gone by now, in pixels of the GUI. */
    void pull(final long now, final double x, final double y) {
        if (this.isBroken) {
            return;
        }
        this.pullX = (float) x;
        this.pullY = (float) y;
        if (this.tension() >= 1.0F) {
            this.breakApart(now);
        }
    }

    void breakApart(final long now) {
        if (!this.isBroken) {
            this.isBroken = true;
            this.breakMillis = now;
        }
    }

    /** Whether there is still something to see. */
    boolean drawPulled(final GuiGraphicsExtractor context, final long now) {
        final float sinceBreak = this.isBroken ? now - this.breakMillis : 0.0F;
        if (sinceBreak >= BROKEN_MILLIS) {
            return false;
        }
        final int scale = guiScale();
        final float dotsPerPixel = scale / (float) dot(scale);
        final float x = this.pullX * dotsPerPixel;
        final float y = this.pullY * dotsPerPixel;
        // the end on the side that the drag goes to moves with it
        final float side = (this.isAcross ? x : y) >= 0.0F ? SPACING : -SPACING;
        final float startX = this.isAcross ? -side : 0.0F;
        final float startY = this.isAcross ? 0.0F : -side;
        final float endX = x - startX;
        final float endY = y - startY;
        this.begin(context);
        if (this.isBroken) {
            drawBroken(context, startX, startY, endX, endY, sinceBreak);
        } else {
            final float tension = this.tension();
            drawLongChain(
                    context,
                    startX,
                    startY,
                    endX,
                    endY,
                    HUM * tension * tension * Mth.sin((now - this.grabMillis) * HUM_SPEED),
                    Mth.lerp(Math.min(1.0F, tension * GROWTH), 1.0F, LONG_CHAIN_SIZE));
        }
        context.pose().popMatrix();
        return true;
    }

    /** From 0 to 1, where the chain breaks. */
    private float tension() {
        return length(this.pullX, this.pullY) / BREAKING_DISTANCE;
    }

    private static void drawBroken(
            final GuiGraphicsExtractor context,
            final float startX,
            final float startY,
            final float endX,
            final float endY,
            final float millis) {
        final float x = endX - startX;
        final float y = endY - startY;
        final float middleX = startX + x / 2.0F;
        final float middleY = startY + y / 2.0F;
        drawFlash(context, middleX, middleY, millis, 1.0F);
        drawSparks(context, middleX, middleY, millis, BREAK_SPARK_REACH);
        final int links =
                Math.max(1, Math.round(length(x, y) / (SPACING * LONG_CHAIN_SIZE) / 2.0F));
        final float angle = (float) Mth.atan2(y, x);
        drawHalf(context, startX, startY, angle, links, millis);
        drawHalf(context, endX, endY, angle + Mth.PI, links, millis);
    }

    /** One half of the broken chain: it whips back to its end, hangs there and falls. */
    private static void drawHalf(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float angle,
            final int links,
            final float millis) {
        final float down = Mth.HALF_PI - angle;
        final float turn = down - Mth.TWO_PI * Math.round(down / Mth.TWO_PI);
        final float falling = Math.max(0.0F, millis - FALL_START) / MILLIS_PER_SECOND;
        final float alpha = Math.clamp((BROKEN_MILLIS - millis) / FADE_MILLIS, 0.0F, 1.0F);
        float linkX = x;
        float linkY = y + CHAIN_GRAVITY * falling * falling / 2.0F;
        for (int link = 0; link < links; link++) {
            // the free end follows later
            final float own = Math.max(0.0F, millis - link * LINK_DELAY);
            final float swing =
                    1.0F - decay(own, HANG_DECAY) * Mth.cos(own * Mth.TWO_PI / HANG_MILLIS);
            final float curl =
                    CURL
                            * decay(own, CURL_DECAY)
                            * Math.min(1.0F, own / CURL_START)
                            * Mth.sin(own / CURL_MILLIS - link * CURL_SHIFT);
            final float bend = angle + turn * swing + curl;
            drawLink(context, link, linkX, linkY, bend, LONG_CHAIN_SIZE, LONG_CHAIN_SIZE, alpha);
            linkX += Mth.cos(bend) * SPACING * LONG_CHAIN_SIZE;
            linkY += Mth.sin(bend) * SPACING * LONG_CHAIN_SIZE;
        }
    }

    /** From here on in dots, around the middle of the sign. */
    private void begin(final GuiGraphicsExtractor context) {
        final int scale = guiScale();
        final int dot = dot(scale);
        context.pose().pushMatrix();
        context.pose().scale(1.0F / scale);
        context.pose()
                .translate(
                        this.left + (this.isAcross ? LENGTH : LINK_HEIGHT) * dot / 2.0F,
                        this.top + (this.isAcross ? LINK_HEIGHT : LENGTH) * dot / 2.0F);
        context.pose().scale(dot);
    }

    private float axis() {
        return this.isAcross ? 0.0F : Mth.HALF_PI;
    }

    /** Both rings, and between them the link that holds them, seen from its side. */
    private static void drawSign(
            final GuiGraphicsExtractor context,
            final float angle,
            final float along,
            final float across) {
        context.pose().pushMatrix();
        context.pose().rotate(angle);
        context.pose().scale(along, across);
        context.pose().translate(-LENGTH / 2.0F, -LINK_HEIGHT / 2.0F);
        fillRing(context, 0, COLOUR);
        fillRing(context, LENGTH - LINK_LENGTH, COLOUR);
        final int row = LINK_HEIGHT / 2;
        final int inside = (LENGTH - LINK_LENGTH) / 2;
        context.fill(inside, row, LINK_LENGTH - 1, row + 1, COLOUR);
        context.fill(LINK_LENGTH, row, LENGTH - LINK_LENGTH, row + 1, COLOUR);
        context.fill(LENGTH - LINK_LENGTH + 1, row, LENGTH - inside, row + 1, COLOUR);
        context.pose().popMatrix();
    }

    private static void fillRing(
            final GuiGraphicsExtractor context, final int x, final int colour) {
        final int right = x + LINK_LENGTH;
        context.fill(x + 1, 0, right - 1, 1, colour);
        context.fill(x + 1, LINK_HEIGHT - 1, right - 1, LINK_HEIGHT, colour);
        context.fill(x, 1, x + 1, LINK_HEIGHT - 1, colour);
        context.fill(right - 1, 1, right, LINK_HEIGHT - 1, colour);
    }

    /** A wave that runs along the chain, or with only its height one that swings as a whole. */
    private static void drawLongChain(
            final GuiGraphicsExtractor context,
            final float startX,
            final float startY,
            final float endX,
            final float endY,
            final float wave,
            final float phase,
            final float size) {
        final float x = endX - startX;
        final float y = endY - startY;
        final int steps = steps(length(x, y), size);
        for (int step = 0; step <= steps; step++) {
            final float share = step / (float) steps;
            final float offset =
                    wave * Mth.sin(Mth.PI * share) * Mth.sin(share * WAVES * Mth.TWO_PI - phase);
            drawStep(context, startX, startY, x, y, step, steps, offset, size);
        }
    }

    private static void drawLongChain(
            final GuiGraphicsExtractor context,
            final float startX,
            final float startY,
            final float endX,
            final float endY,
            final float bow,
            final float size) {
        final float x = endX - startX;
        final float y = endY - startY;
        final int steps = steps(length(x, y), size);
        for (int step = 0; step <= steps; step++) {
            final float offset = bow * Mth.sin(Mth.PI * step / steps);
            drawStep(context, startX, startY, x, y, step, steps, offset, size);
        }
    }

    /** An even number, so that both ends are rings. */
    private static int steps(final float length, final float size) {
        return Math.max(1, Math.round(length / (2.0F * SPACING * size))) * 2;
    }

    /** One link of a chain that goes this far from its start, beside the straight way. */
    private static void drawStep(
            final GuiGraphicsExtractor context,
            final float startX,
            final float startY,
            final float x,
            final float y,
            final int step,
            final int steps,
            final float offset,
            final float size) {
        final float share = step / (float) steps;
        final float angle = (float) Mth.atan2(y, x);
        drawLink(
                context,
                step,
                startX + x * share - Mth.sin(angle) * offset,
                startY + y * share + Mth.cos(angle) * offset,
                angle,
                Math.max(LEAST_STRETCH * size, length(x, y) / (steps * SPACING)),
                size,
                1.0F);
    }

    /** Every second link of a chain is seen from its side. */
    private static void drawLink(
            final GuiGraphicsExtractor context,
            final int index,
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
        if (index % 2 == 0) {
            context.pose().translate(-LINK_LENGTH / 2.0F, -LINK_HEIGHT / 2.0F);
            fillRing(context, 0, colour);
        } else {
            context.pose().translate(-LINK_LENGTH / 2.0F, -1.0F / 2.0F);
            context.fill(0, 0, LINK_LENGTH, 1, colour);
        }
        context.pose().popMatrix();
    }

    private static void drawSparks(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float millis,
            final float reach) {
        final float seconds = millis / MILLIS_PER_SECOND;
        final float drop = SPARK_GRAVITY * seconds * seconds / 2.0F;
        final float way = 1.0F - decay(millis, SPARK_DECAY);
        for (int spark = 0; spark < SPARKS; spark++) {
            final float life = SPARK_LIFE + SPARK_LIFE_SPREAD * noise(spark + LIFE_NOISE);
            final float rest = 1.0F - millis / life;
            if (rest <= 0.0F) {
                continue;
            }
            final float angle = Mth.TWO_PI * (spark + SPARK_SPREAD * noise(spark)) / SPARKS;
            final float distance =
                    reach * way * (LEAST_REACH + SPARK_SPREAD * noise(spark + REACH_NOISE));
            final float size = SPARK_SIZE + SPARK_SHRINKING * rest;
            fillAround(
                    context,
                    x + Mth.cos(angle) * distance,
                    y + Mth.sin(angle) * distance + drop,
                    size,
                    size,
                    Math.min(1.0F, SPARK_FADE * rest));
        }
    }

    /** A star with four points. */
    private static void drawFlash(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float millis,
            final float size) {
        final float time = millis / FLASH_MILLIS;
        if (time >= 1.0F) {
            return;
        }
        final float alpha = 1.0F - time * time;
        final float reach = size * (FLASH_REACH + FLASH_GROWTH * Ease.outCubic(time));
        final float width = size * FLASH_WIDTH * (1.0F - time);
        fillAround(context, x, y, reach, width, alpha);
        fillAround(context, x, y, width, reach * FLASH_HEIGHT, alpha);
    }

    private static void fillAround(
            final GuiGraphicsExtractor context,
            final float x,
            final float y,
            final float width,
            final float height,
            final float alpha) {
        context.pose().pushMatrix();
        context.pose().translate(x - width / 2.0F, y - height / 2.0F);
        context.pose().scale(width, height);
        context.fill(0, 0, 1, 1, ARGB.multiplyAlpha(COLOUR, alpha));
        context.pose().popMatrix();
    }

    private static float length(final float x, final float y) {
        return Mth.sqrt(x * x + y * y);
    }

    private static float decay(final float millis, final float duration) {
        return (float) Math.exp(-millis / duration);
    }

    /** From 0 to 1, the same for the same index. */
    private static float noise(final int index) {
        return (float) Mth.frac(Math.sin(index * NOISE_STEP + NOISE_START) * NOISE_SIZE);
    }

    private static int guiScale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    private static int dot(final int scale) {
        return (scale + 1) / 2;
    }
}
