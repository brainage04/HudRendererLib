package io.github.brainage04.hudrendererlib.gametest;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.EnumTextStyle;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.hud.core.IMeasuredText;
import io.github.brainage04.hudrendererlib.hud.core.LayoutChecks;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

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
    private static final String SHORT_LINE = "Short";
    private static final int MARGIN = 5;
    private static final int LONG_REPEATS = 80;
    private static final int WIDTH = 60;
    private static final int HEIGHT = 20;
    private static final int ABOVE_HOTBAR = 25;
    private static final String SCALED = "Scaled";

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
                server -> {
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
                        checkScreenVisibility(context);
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
                            faults.forEach(fault -> System.out.println("LAYOUT FAULT " + fault));
                            throw new AssertionError(
                                    faults.size() + " layout faults, listed above");
                        }
                        checkBrokenLayouts(context, server::runCommand);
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

    private static void checkScreenVisibility(final ClientGameTestContext context) {
        show(context, EnumElementAnchor.TOP_LEFT, MARGIN, MARGIN, "HUD");
        try {
            context.setScreen(() -> new ChatScreen("", false));
            expectHud(context, true);
            context.setScreen(HudElementEditor::new);
            expectHud(context, true);
            context.runOnClient(
                    client -> ((HudElementEditor) client.gui.screen()).closeWithoutSaving());
            context.setScreen(() -> new PauseScreen(true));
            expectHud(context, false);
        } finally {
            context.setScreen(() -> null);
        }
        expectHud(context, true);
    }

    private static void expectHud(final ClientGameTestContext context, final boolean visible) {
        context.runOnClient(_ -> FIRST.rendered = false);
        context.waitTicks(SETTLE_TICKS);
        if (!visible) {
            context.takeScreenshot("pause-menu");
        }
        context.runOnClient(
                client -> {
                    if (FIRST.rendered != visible) {
                        throw new AssertionError(
                                "Expected HUD visible=" + visible + " on " + client.gui.screen());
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
        SECOND.settings().linkedTo(FIRST.settings().elementName, EnumLinkSide.BELOW);
        HudElementEditor.populateCoreSettingsElements();
        // closing the editor loads them again
        ConfigUtils.saveConfigClasses();
    }

    private static void checkPlaces(
            final ClientGameTestContext context, final String where, final List<String> faults) {
        for (EnumElementAnchor anchor : EnumElementAnchor.values()) {
            // its place in the middle is on the crosshair
            if (anchor != EnumElementAnchor.CENTER) {
                checkPlace(context, where, anchor, MARGIN, MARGIN, SHORT_LINE, faults);
            }
            checkPlace(context, where, anchor, FAR_X, FAR_Y, SHORT_LINE, faults);
            checkPlace(context, where, anchor, 0, 0, LONG_LINE, faults);
            checkPlace(context, where, anchor, FAR_X, FAR_Y, LONG_LINE, faults);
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

    private static void checkPlace(
            final ClientGameTestContext context,
            final String where,
            final EnumElementAnchor anchor,
            final int x,
            final int y,
            final String text,
            final List<String> faults) {
        show(context, anchor, anchor.isRight() ? -x : x, anchor.isBottom() ? -y : y, text);
        context.runOnClient(
                client -> {
                    final String place = "%s%s %d,%d: ".formatted(where, anchor, x, y);
                    final List<String> found = LayoutChecks.hudFaults();
                    final boolean reachesCrosshair =
                            text.equals(LONG_LINE)
                                    && y == 0
                                    && !anchor.isTop()
                                    && !anchor.isBottom()
                                    && (anchor == EnumElementAnchor.CENTER
                                            || client.font.width(text)
                                                    > HudRenderer.getScaledWidth() / 2);
                    if (reachesCrosshair
                            && !found.removeIf(
                                    fault ->
                                            fault.startsWith("First probe")
                                                    && fault.contains(" overlaps the crosshair"))) {
                        faults.add(place + "the crosshair is not covered");
                    }
                    found.stream().map(place::concat).forEach(faults::add);
                    if (!FIRST.isShown() || !SECOND.isShown()) {
                        faults.add(place + "a probe is not shown");
                    }
                });
    }

    private static void checkBrokenLayouts(
            final ClientGameTestContext context, final Consumer<String> commands) {
        show(context, EnumElementAnchor.TOP_LEFT, MARGIN, MARGIN, SHORT_LINE);
        expect(context);
        final HudRendererLibConfig config = context.computeOnClient(_ -> ConfigUtils.getConfig());
        context.runOnClient(_ -> config.textStyle = EnumTextStyle.OUTLINE);
        expect(context);
        context.runOnClient(
                _ -> {
                    config.textStyle = EnumTextStyle.BACKDROP;
                    SECOND.settings().link.clear();
                });
        SECOND.box = new ElementCorners(-1, 100, WIDTH, 100 + HEIGHT);
        expect(context, "Second probe [-1,100 to 60,120] leaves the window");
        SECOND.box = new ElementCorners(5, 5, WIDTH, HEIGHT);
        expect(context, "First probe [5,5 to ", " overlaps Second probe");
        // film-setting: a hidden HUD has no faults, outside recordings
        context.runOnClient(client -> client.gui.hud.toggle());
        expect(context);
        // film-setting: a hidden HUD has no faults, outside recordings
        context.runOnClient(client -> client.gui.hud.toggle());
        context.runOnClient(_ -> FIRST.settings().elementAnchor = EnumElementAnchor.CENTER);
        expect(context, "First probe", " overlaps the crosshair");
        context.runOnClient(_ -> FIRST.settings().elementAnchor = EnumElementAnchor.TOP_LEFT);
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
        SECOND.box =
                new ElementCorners(
                        middle[0] - WIDTH,
                        middle[1] * 2 - ABOVE_HOTBAR - HEIGHT,
                        middle[0],
                        middle[1] * 2 - ABOVE_HOTBAR);
        expect(context, "Second probe", " overlaps the game's hearts, armor or food");
        commands.accept("gamemode creative @a");
        expect(context);
        commands.accept("gamemode survival @a");
        context.runOnClient(LayoutChecksClientGameTest::checkOtherLanguage);
        final int width = context.computeOnClient(client -> client.font.width(SCALED));
        SECOND.text = SCALED;
        SECOND.scale = 2;
        // the letters are 7 high, and an empty column is behind them
        SECOND.box = new ElementCorners(100, 100, 100 + width * 2 - 2, 114);
        expect(context);
        SECOND.box = new ElementCorners(100, 100, 100 + width * 2 - 2, 113);
        expect(context, "\"" + SCALED + "\"", " leaves Second probe");
        SECOND.scale = 1;
        SECOND.box = new ElementCorners(100, 100, 100 + WIDTH, 100 + HEIGHT);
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

    /** A language with other words of the same width shows at once. */
    private static void checkOtherLanguage(final Minecraft client) {
        final Language original = Language.getInstance();
        final TextList lines = new TextList();
        lines.add(Component.translatable("hudrendererlib.test.long"));
        try {
            for (String words :
                    List.of("abc de ".repeat(LONG_REPEATS), "cba ed ".repeat(LONG_REPEATS))) {
                Language.inject(new OneLine(original, words));
                final GuiRenderState state = new GuiRenderState();
                HudRenderer.drawLines(
                        client.font,
                        new GuiGraphicsExtractor(client, state, 0, 0),
                        lines,
                        new ElementCorners(0, 0, WIDTH, HEIGHT),
                        FIRST.settings());
                final StringBuilder drawn = new StringBuilder();
                state.forEachText(
                        text ->
                                drawn.append(((IMeasuredText) (Object) text).hudrendererlib$text())
                                        .append(' '));
                if (!drawn.toString().replace(" ", "").equals(words.replace(" ", ""))) {
                    throw new AssertionError("Expected " + words + ", but found " + drawn);
                }
            }
        } finally {
            Language.inject(original);
        }
    }

    private static final class OneLine extends Language {
        private final Language original;
        private final String words;

        private OneLine(final Language original, final String words) {
            this.original = original;
            this.words = words;
        }

        @Override
        public String getOrDefault(final String key, final String defaultValue) {
            return key.equals("hudrendererlib.test.long")
                    ? this.words
                    : this.original.getOrDefault(key, defaultValue);
        }

        @Override
        public boolean has(final String key) {
            return this.original.has(key);
        }

        @Override
        public boolean isDefaultRightToLeft() {
            return this.original.isDefaultRightToLeft();
        }

        @Override
        public FormattedCharSequence getVisualOrder(final FormattedText text) {
            return this.original.getVisualOrder(text);
        }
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
            // the game scrolls the name, which must not reach the edge of the window
            this.addRenderableWidget(
                    Button.builder(Component.literal("Too long a name"), _ -> {})
                            .bounds(this.width / 2, WIDTH, HEIGHT, HEIGHT)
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
        private boolean rendered;
        private String text = "";
        private int scale = 1;

        /** Where the second one draws, or null for its place below the first one. */
        private @Nullable ElementCorners box;

        private Probe(final boolean isFirst) {
            this.isFirst = isFirst;
        }

        private CoreSettings settings() {
            return this.getElementConfig().getCoreSettings();
        }

        private boolean isShown() {
            final ElementCorners corners =
                    HudElementEditor.CORE_SETTINGS_ELEMENTS.get(this.settings().elementId).corners;
            return !this.settings().hasNoRoom && corners.right > corners.left;
        }

        @Override
        public ProbeSettings getElementConfig() {
            final ProbeConfig config = AutoConfig.getConfigHolder(ProbeConfig.class).getConfig();
            return this.isFirst ? config.first : config.second;
        }

        @Override
        public void render(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
            final Font font = Minecraft.getInstance().font;
            if (this.isFirst) {
                this.rendered = true;
                final TextList lines = new TextList();
                lines.add(Component.literal(this.text));
                HudRenderer.renderElement(font, graphics, lines, this.settings());
            } else if (this.box == null) {
                final NumberLines lines = new NumberLines(this.settings());
                lines.line("second").label(FIRST.text + " ").value("1234");
                HudRenderer.renderElement(font, graphics, lines.build(), this.settings());
            } else {
                HudRenderer.setElementBounds(this.settings(), this.box);
                graphics.pose().pushMatrix();
                graphics.pose().translate(this.box.left, this.box.top);
                graphics.pose().scale(this.scale, this.scale);
                graphics.text(font, this.text, 0, 0, -1);
                graphics.pose().popMatrix();
            }
        }
    }
}
