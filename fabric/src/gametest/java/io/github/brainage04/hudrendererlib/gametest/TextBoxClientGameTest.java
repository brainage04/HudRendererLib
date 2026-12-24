package io.github.brainage04.hudrendererlib.gametest;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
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
import java.util.List;
import javax.imageio.ImageIO;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.network.chat.Component;

/** Measures the space between the letters and the edges of a box in the pixels of a screenshot. */
@SuppressWarnings("UnstableApiUsage") // Fabric's GameTest API is marked unstable
public final class TextBoxClientGameTest implements FabricClientGameTest {
    private static final int OPAQUE = 100;

    /** The letters are white, and their shadow is a quarter as bright. */
    private static final int LEAST_BRIGHTNESS = 200;

    private static final Probe PROBE = new Probe();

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
                    context.runOnClient(
                            _ -> {
                                config.backdropOpacity = opacity;
                                config.elementPadding = padding;
                                PROBE.getElementConfig().coreSettings.enabled = false;
                            });
                });
        if (!this.faults.isEmpty()) {
            throw new AssertionError("Uneven text boxes:\n" + String.join("\n", this.faults));
        }
    }

    /**
     * @param tail the rows that the last line has below its letters
     */
    private void check(final ClientGameTestContext context, final int tail, final String... lines) {
        context.runOnClient(_ -> PROBE.lines = List.of(lines));
        context.waitTicks(3);
        final CoreSettings settings =
                context.computeOnClient(_ -> PROBE.getElementConfig().coreSettings);
        final ElementCorners box =
                context.computeOnClient(
                        _ ->
                                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId)
                                        .corners);
        final int space = context.computeOnClient(_ -> HudRenderer.boxPadding(settings));
        final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        final BufferedImage image;
        try {
            image = ImageIO.read(context.takeScreenshot("text-box").toFile());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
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

    private static final class Probe implements IBasicCoreHudElement<ProbeConfig> {
        private List<String> lines = List.of();

        @Override
        public TextList getLines() {
            final TextList texts = new TextList();
            this.lines.forEach(line -> texts.add(Component.literal(line)));
            return texts;
        }

        @Override
        public ProbeConfig getElementConfig() {
            return AutoConfig.getConfigHolder(ProbeConfig.class).getConfig();
        }
    }

    @Config(name = "hudrendererlib-text-box")
    public static final class ProbeConfig implements ConfigData, ICoreSettingsContainer {
        public CoreSettings coreSettings =
                new CoreSettings("Text box", true, 40, 40, EnumElementAnchor.TOP_LEFT);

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
