package io.github.brainage04.hudrendererlib.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.TextList;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Measures the space between the letters and the edges of a box in the pixels of a screenshot, and
 * that the editor's sign of a link covers no letter.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's GameTest API is marked unstable
public final class TextBoxClientGameTest implements FabricClientGameTest {
    private static final int OPAQUE = 100;

    /** The letters are white, and their shadow is a quarter as bright. */
    private static final int LEAST_BRIGHTNESS = 200;

    /** The editor darkens the letters of the elements, so they are not white. */
    private static final int CHAIN_COLOUR = 0xffffff;

    private static final int CHAIN_DOTS = 37;

    /**
     * Moments of a new link, in milliseconds: the chain appears, still away from the other links,
     * is thrown, swings round, and is over.
     */
    private static final int APPEARING = 20;

    private static final int THROWN = 60;

    private static final int SWINGING = 250;
    private static final int OVER = 900;

    /** A broken chain is still white, then fading. */
    private static final int WHIPPING = 60;

    private static final int FADING = 700;

    /** Around an edge, in pixels of the GUI. */
    private static final int EDGE = 6;

    /** Drags that pull the chain longer, and one that breaks it. */
    private static final int PULL = 15;

    private static final int LONG_PULL = 30;
    private static final int DRAG = 40;

    private static final int SHADES = 256;

    /** Reaches both sides of its box, and has tails below the letters. */
    private static final String FULL_LINE = "WgjpqyWgjpqyW";

    private static final String SHORT_LINE = "FPS: 60";
    private static final int MOST_LINES = 3;

    /** At the largest one, the GUI is 480x270 pixels. */
    private static final int MOST_SCALE = 4;

    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;

    /** How far an element draws its box away from its place. */
    private static final int MOVED = 5;

    private static final Probe<ProbeConfig> PROBE = new Probe<>(ProbeConfig.class);
    private static final Probe<LinkedConfig> LINKED = new Probe<>(LinkedConfig.class);
    private static final Probe<LastConfig> LAST = new Probe<>(LastConfig.class);

    private final List<String> faults = new ArrayList<>();

    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "HudRendererLib text box GameTest",
                _ -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    final HudRendererLibConfig config =
                            context.computeOnClient(_ -> ConfigUtils.getConfig());
                    final int opacity = config.backdropOpacity;
                    final int padding = config.elementPadding;
                    context.runOnClient(
                            _ -> {
                                HudRendererLib.register(
                                        ProbeConfig.class, GsonConfigSerializer::new);
                                HudRendererLib.registerHudElement(PROBE);
                                HudRendererLib.register(
                                        LinkedConfig.class, GsonConfigSerializer::new);
                                HudRendererLib.registerHudElement(LINKED);
                                HudRendererLib.register(
                                        LastConfig.class, GsonConfigSerializer::new);
                                HudRendererLib.registerHudElement(LAST);
                                HudElementEditor.populateCoreSettingsElements();
                                config.backdropOpacity = OPAQUE;
                            });
                    for (int space : new int[] {padding, padding + 1}) {
                        context.runOnClient(_ -> config.elementPadding = space);
                        this.check(context, 0, "FPS: 60");
                        this.check(context, 0, "FPS: 60", "X: 12", "E: 7");
                        this.check(context, 1, "Walking");
                        this.check(context, 1, "FPS: 60", "Walking");
                    }
                    for (EnumLinkSide side : EnumLinkSide.values()) {
                        if (side == EnumLinkSide.NONE) {
                            continue;
                        }
                        context.runOnClient(_ -> config.elementPadding = padding);
                        for (int lines = 1; lines <= MOST_LINES; lines++) {
                            for (int linked = 1; linked <= MOST_LINES; linked++) {
                                this.checkSign(context, side, lines, linked, true);
                            }
                        }
                        for (int space = 0; space <= padding + 1; space++) {
                            final int changed = space;
                            context.runOnClient(_ -> config.elementPadding = changed);
                            this.checkSign(context, side, 1, 1, space >= padding);
                        }
                    }
                    context.runOnClient(_ -> config.elementPadding = padding);
                    this.checkMiddles(context);
                    this.checkMotion(context);
                    context.runOnClient(
                            _ -> {
                                config.backdropOpacity = opacity;
                                config.elementPadding = padding;
                                PROBE.settings().enabled = false;
                                LINKED.settings().enabled = false;
                                LAST.settings().enabled = false;
                            });
                });
        if (!this.faults.isEmpty()) {
            throw new AssertionError(
                    "Uneven text boxes or covered letters:\n" + String.join("\n", this.faults));
        }
    }

    /**
     * @param tail the rows that the last line has below its letters
     */
    private void check(final ClientGameTestContext context, final int tail, final String... lines) {
        context.runOnClient(_ -> PROBE.lines = List.of(lines));
        context.waitTicks(3);
        final CoreSettings settings = context.computeOnClient(_ -> PROBE.settings());
        final ElementCorners box = context.computeOnClient(_ -> PROBE.box());
        final int space = context.computeOnClient(_ -> HudRenderer.boxPadding(settings));
        final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        final BufferedImage image = picture(context, "text-box");
        int left = Integer.MAX_VALUE;
        int top = Integer.MAX_VALUE;
        int right = 0;
        int bottom = 0;
        for (int y = box.top * scale; y < box.bottom * scale; y++) {
            for (int x = box.left * scale; x < box.right * scale; x++) {
                if ((image.getRGB(x, y) & 0xFF) >= LEAST_BRIGHTNESS) {
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x + 1);
                    bottom = Math.max(bottom, y + 1);
                }
            }
        }
        final List<Integer> spaces =
                List.of(
                        left - box.left * scale,
                        top - box.top * scale,
                        box.right * scale - right,
                        box.bottom * scale - bottom);
        final List<Integer> expected =
                List.of(space * scale, space * scale, space * scale, (space - tail) * scale);
        System.out.printf("[STDOUT]: text box %s: %s%n", List.of(lines), spaces);
        if (!spaces.equals(expected)) {
            this.faults.add(
                    "%s: %s pixels at the left, top, right and bottom, not %s"
                            .formatted(List.of(lines), spaces, expected));
        }
    }

    private void checkMiddles(final ClientGameTestContext context) {
        final int width = context.computeOnClient(client -> client.getWindow().getScreenWidth());
        final int height = context.computeOnClient(client -> client.getWindow().getScreenHeight());
        final int before = context.computeOnClient(client -> client.options.guiScale().get());
        context.getInput().resizeWindow(WIDTH, HEIGHT);
        for (int scale = 1; scale <= MOST_SCALE; scale++) {
            setScale(context, scale);
            for (EnumLinkSide side : EnumLinkSide.values()) {
                if (side == EnumLinkSide.NONE) {
                    continue;
                }
                for (boolean isSmaller : new boolean[] {false, true}) {
                    this.checkMiddle(context, side, LINKED, isSmaller, 0);
                    this.checkMiddle(context, side, LINKED, isSmaller, MOVED);
                    // the one between them has nothing to show
                    this.checkMiddle(context, side, LAST, isSmaller, 0);
                }
            }
        }
        this.checkOnTop(context);
        this.checkHidden(context);
        setScale(context, before);
        context.getInput().resizeWindow(width, height);
    }

    /** The sign is drawn after everything else in the editor, here after a button. */
    private void checkOnTop(final ClientGameTestContext context) {
        final HudRendererLibConfig config = context.computeOnClient(_ -> ConfigUtils.getConfig());
        final CoreSettings settings = context.computeOnClient(_ -> PROBE.settings());
        final boolean isAvoiding = config.avoidVanillaHud;
        final int x = settings.x;
        final int y = settings.y;
        openEditor(context, null);
        final ElementCorners button =
                context.computeOnClient(
                        client -> {
                            final var help = ((HudElementEditor) client.gui.screen()).helpButton;
                            return new ElementCorners(
                                    help.getX(), help.getY(), help.getRight(), help.getBottom());
                        });
        // closing the editor puts back what changed while it was open
        context.setScreen(() -> null);
        final int middle = (button.top + button.bottom) / 2;
        context.runOnClient(
                client -> {
                    config.avoidVanillaHud = false;
                    settings.x = button.left;
                    settings.y =
                            middle - HudRenderer.textBoxHeight(client.font, MOST_LINES, settings);
                });
        this.checkMiddle(context, EnumLinkSide.BELOW, LINKED, true, 0);
        final ElementCorners upper = context.computeOnClient(_ -> copy(PROBE.box()));
        if (upper.bottom != middle || upper.left != button.left) {
            this.faults.add("The sign was not on the button when its draw order was tested");
        }
        context.runOnClient(
                _ -> {
                    config.avoidVanillaHud = isAvoiding;
                    settings.x = x;
                    settings.y = y;
                });
    }

    /** F1 leaves no element in the editor that a sign could be on. */
    private void checkHidden(final ClientGameTestContext context) {
        context.getInput().pressKey(options -> options.keyToggleGui);
        openEditor(context, null);
        final BufferedImage editor = picture(context, "link-hidden");
        final int buttons =
                context.computeOnClient(
                        client ->
                                ((HudElementEditor) client.gui.screen()).button1.getY()
                                        * client.getWindow().getGuiScale());
        context.setScreen(() -> null);
        context.getInput().pressKey(options -> options.keyToggleGui);
        for (int y = 0; y < buttons; y++) {
            for (int x = 0; x < editor.getWidth(); x++) {
                if ((editor.getRGB(x, y) & 0xFFFFFF) == CHAIN_COLOUR) {
                    this.faults.add("With F1, there is a sign at %d,%d".formatted(x, y));
                    return;
                }
            }
        }
    }

    private static void setScale(final ClientGameTestContext context, final int scale) {
        context.runOnClient(
                client -> {
                    // film-setting: the signs are measured at every GUI scale, outside recordings
                    client.options.guiScale().set(scale);
                    client.resizeGui();
                });
    }

    /** Measures where the editor draws the sign between the first element and this one. */
    private void checkMiddle(
            final ClientGameTestContext context,
            final EnumLinkSide side,
            final Probe<?> linked,
            final boolean isSmaller,
            final int moved) {
        final List<String> small = List.of(SHORT_LINE);
        final List<String> large = Collections.nCopies(MOST_LINES, FULL_LINE);
        context.runOnClient(
                _ -> {
                    LINKED.lines = List.of();
                    LINKED.settings().enabled = true;
                    LINKED.settings().link.set(PROBE.settings().elementName, side);
                    LAST.lines = List.of();
                    LAST.settings().enabled = true;
                    LAST.settings().link.set(LINKED.settings().elementName, side);
                    PROBE.lines = isSmaller ? large : small;
                    linked.lines = isSmaller ? small : large;
                    linked.moved = moved;
                });
        openEditor(context, linked);
        final BufferedImage editor = picture(context, "link-middle");
        final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        final ElementCorners a = context.computeOnClient(_ -> copy(PROBE.box()));
        final ElementCorners b = context.computeOnClient(_ -> copy(linked.box()));
        context.setScreen(() -> null);
        context.runOnClient(_ -> linked.moved = 0);

        int dots = 0;
        int left = Integer.MAX_VALUE;
        int top = Integer.MAX_VALUE;
        int right = 0;
        int bottom = 0;
        for (int y = Math.min(a.top, b.top) * scale;
                y < Math.max(a.bottom, b.bottom) * scale;
                y++) {
            for (int x = Math.min(a.left, b.left) * scale;
                    x < Math.max(a.right, b.right) * scale;
                    x++) {
                if ((isInside(a, x, y, scale) || isInside(b, x, y, scale))
                        && (editor.getRGB(x, y) & 0xFFFFFF) == CHAIN_COLOUR) {
                    dots++;
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x + 1);
                    bottom = Math.max(bottom, y + 1);
                }
            }
        }
        final boolean isAcross = side == EnumLinkSide.ABOVE || side == EnumLinkSide.BELOW;
        final ElementCorners smaller = isSmaller ? b : a;
        final int expectedX =
                isAcross
                        ? smaller.left + smaller.right
                        : Math.max(a.left, b.left) + Math.min(a.right, b.right);
        final int expectedY =
                isAcross
                        ? Math.max(a.top, b.top) + Math.min(a.bottom, b.bottom)
                        : smaller.top + smaller.bottom;
        final String where =
                "scale %d, %s %s, %s one is smaller, moved by %d"
                        .formatted(
                                scale,
                                linked.settings().elementName,
                                side,
                                isSmaller ? "this" : "the other",
                                moved);
        System.out.printf(
                "[STDOUT]: link middle, %s: %d,%d, expected %d,%d (in half pixels)%n",
                where, left + right, top + bottom, expectedX * scale, expectedY * scale);
        if (dots != chainPixels(scale)) {
            this.faults.add(
                    "%s: the sign shows %d of its %d pixels"
                            .formatted(where, dots, chainPixels(scale)));
        }
        // half a pixel of the screen is all that can be left over
        if (Math.abs(left + right - expectedX * scale) > 1
                || Math.abs(top + bottom - expectedY * scale) > 1) {
            this.faults.add(
                    "%s: the middle of the sign is %d,%d, not %d,%d (in half pixels)"
                            .formatted(
                                    where,
                                    left + right,
                                    top + bottom,
                                    expectedX * scale,
                                    expectedY * scale));
        }
    }

    /** Links and unlinks with the mouse, while the clock of the signs stands still. */
    private void checkMotion(final ClientGameTestContext context) {
        final AtomicLong clock = new AtomicLong(OVER);
        context.runOnClient(
                _ -> {
                    PROBE.lines = List.of(FULL_LINE);
                    LINKED.lines = List.of(SHORT_LINE);
                    LINKED.settings().link.clear();
                    LINKED.settings().x = PROBE.settings().x;
                    LINKED.settings().y = PROBE.settings().y + DRAG;
                    LAST.lines = List.of(SHORT_LINE);
                    LAST.settings().link.set(LINKED.settings().elementName, EnumLinkSide.BELOW);
                });
        context.setScreen(
                () ->
                        new HudElementEditor() {
                            // not marked as an override, so that this test also runs, and fails,
                            // without the motion
                            protected long millis() {
                                return clock.get();
                            }
                        });
        context.waitTicks(3);

        final ElementCorners upper = context.computeOnClient(_ -> copy(PROBE.box()));
        final int distance = context.computeOnClient(_ -> PROBE.box().bottom - LINKED.box().top);
        grab(context, LINKED);
        drag(context, LINKED, distance);
        drop(context);
        // as wide as the chain can swing, and clear of the white text of the tooltip
        final ElementCorners column = context.computeOnClient(_ -> copy(LINKED.box()));
        final int lowerEdge = column.bottom;
        final Sign other = sign(context, clock, APPEARING, "other", column, lowerEdge);
        final Sign thrown =
                sign(context, clock, THROWN - APPEARING, "thrown", column, upper.bottom);
        final Sign swinging =
                sign(context, clock, SWINGING - THROWN, "swinging", column, upper.bottom);
        final Sign rest = sign(context, clock, OVER - SWINGING, "rest", column, upper.bottom);
        System.out.printf(
                "[STDOUT]: linking: %s, %s, %s, and the other link %s%n",
                thrown, swinging, rest, other);
        this.expect(
                thrown.top < rest.top && thrown.bottom > rest.bottom,
                "The chain is not thrown across the edge");
        this.expect(other.dots == CHAIN_DOTS, "A link that was there already moves");
        this.expect(
                swinging.left < rest.left && swinging.right > rest.right,
                "The chain does not swing round to the edge");
        this.expect(rest.dots == CHAIN_DOTS, "After the motion the sign is not whole and white");

        grab(context, LAST);
        final int grabbed = context.computeOnClient(_ -> LAST.box().top);
        drag(context, LAST, PULL);
        final int reach = EDGE + DRAG;
        final Sign pulled = sign(context, clock, 0, "pulled", column, lowerEdge, reach);
        drag(context, LAST, LONG_PULL);
        final Sign longer = sign(context, clock, OVER, "longer", column, lowerEdge, reach);
        final Sign kept = sign(context, clock, 0, "kept", column, upper.bottom);
        final int dragged = context.computeOnClient(_ -> LAST.box().top);
        System.out.printf(
                "[STDOUT]: pulling: %s, %s, and the other link %s%n", pulled, longer, kept);
        this.expect(pulled.bottom > pulled.top, "A chain that is pulled does not show");
        this.expect(longer.bottom > pulled.bottom, "The chain does not get longer with the drag");
        this.expect(kept.dots == CHAIN_DOTS, "Unlinking moves another link");
        this.expect(dragged == grabbed + LONG_PULL, "The chain holds the element back");

        drag(context, LAST, DRAG);
        final Sign whipping = sign(context, clock, WHIPPING, "whipping", column, lowerEdge, reach);
        // it stays broken when the drag goes back
        drag(context, LAST, LONG_PULL);
        final Sign fading =
                sign(context, clock, FADING - WHIPPING, "fading", column, lowerEdge, reach);
        System.out.printf("[STDOUT]: breaking: %s, %s%n", whipping, fading);
        this.expect(whipping.dots > 0, "The halves of the broken chain do not show");
        this.expect(fading.dots == 0, "The broken chain does not fade");

        // back in the middle of the motion
        drag(context, LAST, 0);
        drop(context);
        final Sign again = sign(context, clock, OVER, "again", column, lowerEdge);
        this.expect(
                again.dots == CHAIN_DOTS && again.left == rest.left && again.right == rest.right,
                "A link that is made again while the chain breaks does not come to rest");

        // back at once, while the broken chain would still be there
        grab(context, LAST);
        drag(context, LAST, DRAG);
        drag(context, LAST, 0);
        drop(context);
        final Sign renewed = sign(context, clock, THROWN, "renewed", column, lowerEdge);
        this.expect(
                renewed.dots == thrown.dots,
                "A broken chain stays beside that of a new link: %d dots instead of %d"
                        .formatted(renewed.dots, thrown.dots));
        clock.addAndGet(OVER);

        grab(context, LAST);
        drag(context, LAST, LONG_PULL);
        // only the button that drags the element lets go of it
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        final Sign held = sign(context, clock, OVER, "held", column, lowerEdge, reach);
        this.expect(held.dots > 0, "Another mouse button breaks the chain");
        // let go before it breaks by itself
        drop(context);
        clock.addAndGet(OVER);
        context.waitTicks(2);
        final BufferedImage after = picture(context, "link-motion-broken");
        clock.addAndGet(OVER);
        context.waitTicks(2);
        final BufferedImage later = picture(context, "link-motion-gone");
        final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        boolean isSame = true;
        for (int y = upper.top * scale; y < (lowerEdge + EDGE) * scale; y++) {
            for (int x = upper.left * scale; x < upper.right * scale; x++) {
                isSame &= after.getRGB(x, y) == later.getRGB(x, y);
            }
        }
        this.expect(isSame, "Something of a broken chain stays");

        // a stack whose dragged element has another one on top, which gets between it and the
        // target
        context.runOnClient(
                _ -> {
                    LINKED.settings().link.clear();
                    LINKED.settings().x = PROBE.settings().x;
                    LINKED.settings().y = PROBE.settings().y + 2 * DRAG;
                    LAST.settings().link.set(LINKED.settings().elementName, EnumLinkSide.ABOVE);
                });
        context.waitTicks(2);
        final int stackDistance = context.computeOnClient(_ -> PROBE.box().bottom - LAST.box().top);
        grab(context, LINKED);
        drag(context, LINKED, stackDistance);
        drop(context);
        final int innerEdge = context.computeOnClient(_ -> LAST.box().bottom);
        final Sign inner = sign(context, clock, APPEARING, "inner", column, innerEdge);
        final Sign joining =
                sign(context, clock, THROWN - APPEARING, "joining", column, upper.bottom);
        System.out.printf("[STDOUT]: a stack: %s, and inside it %s%n", joining, inner);
        this.expect(
                joining.top < rest.top && joining.bottom > rest.bottom,
                "The new link of a stack does not move");
        this.expect(inner.dots == CHAIN_DOTS, "A link inside of a dropped stack moves");
        context.setScreen(() -> null);
        context.runOnClient(_ -> LINKED.settings().link.clear());
    }

    private void expect(final boolean isRight, final String fault) {
        if (!isRight) {
            this.faults.add(fault);
        }
    }

    private static void grab(final ClientGameTestContext context, final Probe<?> probe) {
        context.runOnClient(_ -> probe.grabbedAt = copy(probe.box()));
        moveMouse(context, probe, 0);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private static void drag(
            final ClientGameTestContext context, final Probe<?> probe, final int down) {
        moveMouse(context, probe, down);
    }

    /** Leaves the element selected, but without the frame around the one below the mouse. */
    private static void drop(final ClientGameTestContext context) {
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().setCursorPos(1.0, 1.0);
        context.waitTicks(2);
    }

    /** To the place where the element was grabbed, or this far below it. */
    private static void moveMouse(
            final ClientGameTestContext context, final Probe<?> probe, final int down) {
        final double scale =
                context.computeOnClient(client -> client.getWindow().getGuiScale()).doubleValue();
        final ElementCorners box = context.computeOnClient(_ -> probe.grabbedAt);
        context.getInput()
                .setCursorPos(
                        (box.left + box.right) / 2 * scale,
                        ((box.top + box.bottom) / 2 + down) * scale);
        context.waitTicks(2);
    }

    private static Sign sign(
            final ClientGameTestContext context,
            final AtomicLong clock,
            final int millis,
            final String name,
            final ElementCorners column,
            final int edge) {
        return sign(context, clock, millis, name, column, edge, EDGE);
    }

    /** What is white around an edge, down to this reach, this long after the last look. */
    private static Sign sign(
            final ClientGameTestContext context,
            final AtomicLong clock,
            final int millis,
            final String name,
            final ElementCorners column,
            final int edge,
            final int reach) {
        clock.addAndGet(millis);
        context.waitTicks(2);
        final BufferedImage image = picture(context, "link-motion-" + name);
        final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        final int dot = (scale + 1) / 2;
        int pixels = 0;
        int left = Integer.MAX_VALUE;
        int top = Integer.MAX_VALUE;
        int right = 0;
        int bottom = 0;
        for (int y = (edge - EDGE) * scale; y < (edge + reach) * scale; y++) {
            for (int x = column.left * scale; x < column.right * scale; x++) {
                if ((image.getRGB(x, y) & 0xFFFFFF) == CHAIN_COLOUR) {
                    pixels++;
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x + 1);
                    bottom = Math.max(bottom, y + 1);
                }
            }
        }
        return new Sign(pixels / (dot * dot), left, top, right, bottom);
    }

    private record Sign(int dots, int left, int top, int right, int bottom) {}

    private static boolean isInside(
            final ElementCorners box, final int x, final int y, final int scale) {
        return x >= box.left * scale
                && x < box.right * scale
                && y >= box.top * scale
                && y < box.bottom * scale;
    }

    private static ElementCorners copy(final ElementCorners box) {
        return new ElementCorners(box.left, box.top, box.right, box.bottom);
    }

    private static int chainPixels(final int scale) {
        final int dot = (scale + 1) / 2;
        return CHAIN_DOTS * dot * dot;
    }

    private static void openEditor(
            final ClientGameTestContext context, final @Nullable Probe<?> held) {
        context.setScreen(HudElementEditor::new);
        context.getInput().setCursorPos(1.0, 1.0);
        if (held != null) {
            context.runOnClient(
                    client ->
                            ((HudElementEditor) client.gui.screen()).selectedElementIndex =
                                    held.settings().elementId);
        }
        context.waitTicks(3);
    }

    /** Compares the letters of two linked elements in the editor with those in the game. */
    private void checkSign(
            final ClientGameTestContext context,
            final EnumLinkSide side,
            final int lines,
            final int linkedLines,
            final boolean hasRoom) {
        context.runOnClient(
                _ -> {
                    PROBE.lines = Collections.nCopies(lines, FULL_LINE);
                    LINKED.lines = Collections.nCopies(linkedLines, FULL_LINE);
                    LINKED.settings().enabled = true;
                    LINKED.settings().link.set(PROBE.settings().elementName, side);
                });
        context.waitTicks(3);
        final BufferedImage game = picture(context, "link-game");
        openEditor(context, null);
        final BufferedImage editor = picture(context, "link-" + side.name().toLowerCase());
        final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        final List<ElementCorners> boxes =
                context.computeOnClient(_ -> List.of(PROBE.box(), LINKED.box()));
        final int space = context.computeOnClient(_ -> HudRenderer.boxPadding(PROBE.settings()));
        context.setScreen(() -> null);

        int letters = 0;
        int covered = 0;
        int sign = 0;
        for (ElementCorners box : boxes) {
            // the game darkens everything behind a screen
            final int[] shades = new int[SHADES];
            int inBox = 0;
            for (int y = box.top * scale; y < box.bottom * scale; y++) {
                for (int x = box.left * scale; x < box.right * scale; x++) {
                    if ((editor.getRGB(x, y) & 0xFFFFFF) == CHAIN_COLOUR) {
                        sign++;
                    }
                    if (red(game, x, y) >= LEAST_BRIGHTNESS) {
                        shades[red(editor, x, y)]++;
                        inBox++;
                    }
                }
            }
            letters += inBox;
            covered += inBox - Arrays.stream(shades).max().orElseThrow();
        }
        final String where = "%d lines %s %d, space %d".formatted(linkedLines, side, lines, space);
        System.out.printf(
                "[STDOUT]: link sign, %s: %d pixels, covers %d of %d%n",
                where, sign, covered, letters);
        if (letters == 0 || covered > 0 || sign != (hasRoom ? chainPixels(scale) : 0)) {
            this.faults.add(
                    "%s: the sign has %d pixels and covers %d of the letters' %d"
                            .formatted(where, sign, covered, letters));
        }
    }

    private static int red(final BufferedImage image, final int x, final int y) {
        return image.getRGB(x, y) >> 16 & 0xFF;
    }

    private static BufferedImage picture(final ClientGameTestContext context, final String name) {
        try {
            return ImageIO.read(context.takeScreenshot(name).toFile());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static final class Probe<T extends ConfigData & ICoreSettingsContainer>
            implements IBasicCoreHudElement<T> {
        private final Class<T> config;
        private List<String> lines = List.of();
        private int moved;
        private ElementCorners grabbedAt = new ElementCorners();

        private Probe(final Class<T> config) {
            this.config = config;
        }

        private CoreSettings settings() {
            return this.getElementConfig().getCoreSettings();
        }

        private ElementCorners box() {
            return HudElementEditor.CORE_SETTINGS_ELEMENTS.get(this.settings().elementId).corners;
        }

        @Override
        public boolean keepsOwnWidth() {
            return true;
        }

        @Override
        public void extractRenderState(
                final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
            IBasicCoreHudElement.super.extractRenderState(graphics, deltaTracker);
            if (this.moved != 0) {
                final ElementCorners box = this.box();
                HudRenderer.setGrownBounds(
                        this.settings(),
                        new ElementCorners(
                                box.left + this.moved,
                                box.top + this.moved,
                                box.right + this.moved,
                                box.bottom + this.moved));
            }
        }

        @Override
        public TextList getLines() {
            final TextList texts = new TextList();
            this.lines.forEach(line -> texts.add(Component.literal(line)));
            return texts;
        }

        @Override
        public T getElementConfig() {
            return AutoConfig.getConfigHolder(this.config).getConfig();
        }
    }

    @Config(name = "hudrendererlib-text-box")
    public static final class ProbeConfig implements ConfigData, ICoreSettingsContainer {
        public CoreSettings coreSettings =
                new CoreSettings("Text box", true, 110, 80, EnumElementAnchor.TOP_LEFT);

        @Override
        public CoreSettings getCoreSettings() {
            return this.coreSettings;
        }

        @Override
        public void setCoreSettings(final CoreSettings settings) {
            this.coreSettings = settings;
        }
    }

    @Config(name = "hudrendererlib-linked-text-box")
    public static final class LinkedConfig implements ConfigData, ICoreSettingsContainer {
        public CoreSettings coreSettings =
                new CoreSettings("Linked text box", false, 0, 0, EnumElementAnchor.TOP_LEFT);

        @Override
        public CoreSettings getCoreSettings() {
            return this.coreSettings;
        }

        @Override
        public void setCoreSettings(final CoreSettings settings) {
            this.coreSettings = settings;
        }
    }

    @Config(name = "hudrendererlib-last-text-box")
    public static final class LastConfig implements ConfigData, ICoreSettingsContainer {
        public CoreSettings coreSettings =
                new CoreSettings("Last text box", false, 0, 0, EnumElementAnchor.TOP_LEFT);

        @Override
        public CoreSettings getCoreSettings() {
            return this.coreSettings;
        }

        @Override
        public void setCoreSettings(final CoreSettings settings) {
            this.coreSettings = settings;
        }
    }
}
