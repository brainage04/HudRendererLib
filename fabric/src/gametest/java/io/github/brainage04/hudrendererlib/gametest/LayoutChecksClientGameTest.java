package io.github.brainage04.hudrendererlib.gametest;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.hud.core.LayoutChecks;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.TextList;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Shows elements with a long line and places from a larger GUI at every scale of two windows, and
 * then breaks each rule of {@link LayoutChecks} once.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class LayoutChecksClientGameTest implements FabricClientGameTest {
    /** The game itself shows the first one at scale 3 when 4 is set. */
    private static final int[][] WINDOWS = {{1280, 720}, {2560, 1440}};

    private static final int LARGEST_SCALE = 4;
    private static final int SETTLE_TICKS = 5;
    private static final String LONG_LINE = "Biome: The Longest Name of Any Biome ".repeat(4);
    private static final int WIDTH = 60;
    private static final int HEIGHT = 20;

    /** At the bottom right of a 2560x1440 GUI, and far outside of a smaller one. */
    private static final int FAR_X = 2400;

    private static final int FAR_Y = 1300;

    private static final Probe FIRST = new Probe(true);
    private static final Probe SECOND = new Probe(false);

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (GameTestRecorderEnvironment.isFilm()) {
            return;
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "HudRendererLib layout checks GameTest",
                _ -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    final int[] original =
                            context.computeOnClient(
                                    client ->
                                            new int[] {
                                                client.getWindow().getWidth(),
                                                client.getWindow().getHeight(),
                                                client.options.guiScale().get()
                                            });
                    final List<ICoreHudElement<?>> others = new ArrayList<>();
                    context.runOnClient(_ -> hideOthers(others));
                    try {
                        final List<String> faults = new ArrayList<>();
                        for (int[] window : WINDOWS) {
                            for (int scale = 1; scale <= LARGEST_SCALE; scale++) {
                                resize(context, window[0], window[1], scale);
                                final String where =
                                        "%dx%d at GUI scale %d: "
                                                .formatted(window[0], window[1], scale);
                                checkPlaces(context, where, faults);
                            }
                        }
                        if (!faults.isEmpty()) {
                            throw new AssertionError(String.join("\n", faults));
                        }
                        checkBrokenLayouts(context);
                    } finally {
                        context.runOnClient(
                                _ -> {
                                    FIRST.settings().enabled = false;
                                    SECOND.settings().enabled = false;
                                    others.forEach(
                                            element ->
                                                    element.getElementConfig()
                                                                    .getCoreSettings()
                                                                    .enabled =
                                                            true);
                                    ConfigUtils.saveConfigClasses();
                                });
                        resize(context, original[0], original[1], original[2]);
                    }
                });
    }

    private static void hideOthers(final List<ICoreHudElement<?>> others) {
        for (ICoreHudElement<?> element : HudRenderer.REGISTERED_ELEMENTS) {
            final ICoreSettingsContainer config = element.getElementConfig();
            if (config != null && config.getCoreSettings().enabled) {
                others.add(element);
                config.getCoreSettings().enabled = false;
            }
        }
        HudRendererLib.register(ProbeConfig.class, GsonConfigSerializer::new);
        AutoConfig.getConfigHolder(ProbeConfig.class).setConfig(new ProbeConfig());
        HudRendererLib.registerHudElement(FIRST);
        HudRendererLib.registerHudElement(SECOND);
        HudElementEditor.populateCoreSettingsElements();
        // closing the editor loads them again
        ConfigUtils.saveConfigClasses();
    }

    private static void checkPlaces(
            final ClientGameTestContext context, final String where, final List<String> faults) {
        for (int[] place : new int[][] {{0, 0}, {FAR_X, FAR_Y}}) {
            for (EnumElementAnchor anchor : EnumElementAnchor.values()) {
                final int x = anchor.isRight() ? -place[0] : place[0];
                final int y = anchor.isBottom() ? -place[1] : place[1];
                show(context, anchor, x, y, LONG_LINE);
                // the far place covers the middle of a large window, where the crosshair is
                context.runOnClient(
                        _ ->
                                LayoutChecks.hudFaults().stream()
                                        .filter(fault -> fault.contains(" leaves "))
                                        .map(fault -> where + anchor + ": " + fault)
                                        .forEach(faults::add));
            }
        }
        context.setScreen(HudElementEditor::new);
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(
                client -> {
                    LayoutChecks.screenFaults(client.gui.screen()).stream()
                            .map(fault -> where + "HUD editor: " + fault)
                            .forEach(faults::add);
                    ((HudElementEditor) client.gui.screen()).closeWithoutSaving();
                });
    }

    private static void checkBrokenLayouts(final ClientGameTestContext context) {
        show(context, EnumElementAnchor.TOP_LEFT, 5, 5, "Short");
        expect(context);
        SECOND.box = new ElementCorners(-1, 100, WIDTH, 100 + HEIGHT);
        expect(context, "Second probe [-1,100 to 60,120] leaves the window");
        SECOND.box = new ElementCorners(5, 5, WIDTH, HEIGHT);
        expect(context, "First probe [5,5 to ", " overlaps Second probe");
        final int[] middle =
                context.computeOnClient(
                        _ ->
                                new int[] {
                                    HudRenderer.getScaledWidth() / 2,
                                    HudRenderer.getScaledHeight() / 2
                                });
        SECOND.box =
                new ElementCorners(middle[0], middle[1], middle[0] + WIDTH, middle[1] + HEIGHT);
        expect(context, "Second probe", " overlaps the crosshair");
        SECOND.box =
                new ElementCorners(
                        middle[0], middle[1] * 2 - HEIGHT, middle[0] + WIDTH, middle[1] * 2);
        expect(context, "Second probe", " overlaps the game's HOTBAR");
        SECOND.box = new ElementCorners(100, 100, 100 + WIDTH, 100 + HEIGHT);
        expect(context);
        SECOND.text = "Wider than its box";
        expect(context, "\"Wider than its box\"", " leaves Second probe");
        SECOND.text = "";
        context.runOnClient(_ -> SECOND.settings().enabled = false);
        context.runOnClient(
                client -> {
                    final Screen screen = new BrokenScreen();
                    client.gui.setScreen(screen);
                    final String faults = String.join("\n", LayoutChecks.screenFaults(screen));
                    client.gui.setScreen(null);
                    if (!faults.matches(
                            "\"Cut\" .* leaves the window .*\n\"Too long a name\" .* leaves a"
                                    + " button .*")) {
                        throw new AssertionError("Wrong faults of the broken screen: " + faults);
                    }
                });
    }

    /** One fault with all of these parts, or no fault at all without any. */
    private static void expect(final ClientGameTestContext context, final String... parts) {
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(
                _ -> {
                    final List<String> faults = LayoutChecks.hudFaults();
                    if (parts.length == 0
                            ? !faults.isEmpty()
                            : faults.stream()
                                    .noneMatch(
                                            fault ->
                                                    Arrays.stream(parts)
                                                            .allMatch(fault::contains))) {
                        throw new AssertionError(
                                "Expected %s, but found %s"
                                        .formatted(Arrays.toString(parts), faults));
                    }
                });
    }

    private static void show(
            final ClientGameTestContext context,
            final EnumElementAnchor anchor,
            final int x,
            final int y,
            final String text) {
        context.runOnClient(
                _ -> {
                    FIRST.settings().elementAnchor = anchor;
                    FIRST.settings().x = x;
                    FIRST.settings().y = y;
                    FIRST.text = text;
                });
        context.waitTicks(SETTLE_TICKS);
    }

    private static void resize(
            final ClientGameTestContext context,
            final int width,
            final int height,
            final int scale) {
        context.getInput().resizeWindow(width, height);
        context.runOnClient(
                client -> {
                    // film-setting: every GUI size is checked, outside recordings
                    client.options.guiScale().set(scale);
                    client.resizeGui();
                });
        context.waitTicks(SETTLE_TICKS);
    }

    private static final class BrokenScreen extends Screen {
        private BrokenScreen() {
            super(Component.literal("Broken"));
        }

        @Override
        protected void init() {
            this.addRenderableWidget(
                    Button.builder(Component.literal("Too long a name"), _ -> {})
                            .bounds(WIDTH, WIDTH, HEIGHT, HEIGHT)
                            .build());
        }

        @Override
        public void extractRenderState(
                final GuiGraphicsExtractor graphics,
                final int mouseX,
                final int mouseY,
                final float partialTick) {
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
            graphics.text(this.font, "Cut", this.width - 1, 1, -1);
        }
    }

    @Config(name = "hudrendererlib-layout-checks")
    public static final class ProbeConfig implements ConfigData {
        public ProbeSettings first = new ProbeSettings("First probe");
        public ProbeSettings second = new ProbeSettings("Second probe");
    }

    public static final class ProbeSettings implements ICoreSettingsContainer {
        private CoreSettings coreSettings;

        private ProbeSettings(final String name) {
            this.coreSettings = new CoreSettings(name, true, 5, 5, EnumElementAnchor.TOP_LEFT);
        }

        @Override
        public CoreSettings getCoreSettings() {
            return this.coreSettings;
        }

        @Override
        public void setCoreSettings(final CoreSettings settings) {
            this.coreSettings = settings;
        }
    }

    /** The first one is placed by the library, and the second one draws where the test says. */
    private static final class Probe implements ICoreHudElement<ProbeSettings> {
        private final boolean isFirst;
        private String text = "";
        private ElementCorners box = new ElementCorners();

        private Probe(final boolean isFirst) {
            this.isFirst = isFirst;
        }

        private CoreSettings settings() {
            return this.getElementConfig().getCoreSettings();
        }

        @Override
        public ProbeSettings getElementConfig() {
            final ProbeConfig config = AutoConfig.getConfigHolder(ProbeConfig.class).getConfig();
            return this.isFirst ? config.first : config.second;
        }

        @Override
        public void render(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
            final TextList lines = new TextList();
            lines.add(Component.literal(this.text));
            if (this.isFirst) {
                HudRenderer.renderElement(
                        Minecraft.getInstance().font, graphics, lines, this.settings());
            } else {
                HudRenderer.setElementBounds(this.settings(), this.box);
                graphics.text(
                        Minecraft.getInstance().font, this.text, this.box.left, this.box.top, -1);
            }
        }
    }
}
