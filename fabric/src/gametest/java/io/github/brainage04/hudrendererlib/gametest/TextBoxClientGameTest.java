package io.github.brainage04.hudrendererlib.gametest;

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
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.imageio.ImageIO;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.network.chat.Component;

/**
 * Measures the space between the letters and the edges of a box in the pixels of a screenshot, and
 * that the editor's sign of a link covers no letter.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's GameTest API is marked unstable
public final class TextBoxClientGameTest implements FabricClientGameTest {
    private static final int OPAQUE = 100;

    /** The letters are white, and their shadow is a quarter as bright. */
    private static final int LEAST_BRIGHTNESS = 200;

    /** The editor's colour for a link, which is on nothing else in these pictures. */
    private static final int LINK_COLOUR = 0x7fd4ff;

    private static final int SHADES = 256;

    /** Reaches both sides of its box, and has tails below the letters. */
    private static final String FULL_LINE = "WgjpqyWgjpqyW";

    private static final int MOST_LINES = 3;

    private static final Probe<ProbeConfig> PROBE = new Probe<>(ProbeConfig.class);
    private static final Probe<LinkedConfig> LINKED = new Probe<>(LinkedConfig.class);

    private final List<String> faults = new ArrayList<>();

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (GameTestRecorderEnvironment.isFilm()) {
            return;
        }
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
                    context.runOnClient(
                            _ -> {
                                config.backdropOpacity = opacity;
                                config.elementPadding = padding;
                                PROBE.settings().enabled = false;
                                LINKED.settings().enabled = false;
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
        context.setScreen(HudElementEditor::new);
        context.getInput().setCursorPos(1.0, 1.0);
        context.waitTicks(3);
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
                    if ((editor.getRGB(x, y) & 0xFFFFFF) == LINK_COLOUR) {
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
        if (letters == 0 || covered > 0 || sign > 0 != hasRoom) {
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
}
