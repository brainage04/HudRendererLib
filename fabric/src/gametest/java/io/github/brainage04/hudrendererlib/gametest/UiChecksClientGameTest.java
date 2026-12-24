package io.github.brainage04.hudrendererlib.gametest;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.UiChecks;
import java.util.List;
import java.util.function.Function;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.AutoConfigClient;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.DeltaTracker;

/** The library draws no element of its own, so these lists stand in for a mod's. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class UiChecksClientGameTest implements FabricClientGameTest {
    private static final int MARGIN = 5;
    private static final String PLACE = "Checked place";
    private static final List<ListElement> ELEMENTS =
            List.of(
                    new ListElement(
                            config -> config.place, "X", "128.5", "Y", "-60.0", "Biome", "Plains"),
                    new ListElement(config -> config.speed, "Speed", "4.32 m/s", "FPS", "144"),
                    new ListElement(config -> config.food, "Steak", "26", "Golden Apple", "3"));

    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "HudRendererLib UI checks",
                _ -> {
                    context.runOnClient(_ -> showOnlyTheLists());
                    final UiChecks checks =
                            UiChecks.forMod(HudRendererLib.MOD_ID)
                                    .screen("HUD editor", HudElementEditor::new)
                                    .screen(
                                            "Settings",
                                            () ->
                                                    AutoConfigClient.getConfigScreen(
                                                                    HudRendererLibConfig.class,
                                                                    null)
                                                            .get());
                    for (ListElement element : ELEMENTS) {
                        checks.hud(
                                element.getElementConfig().getCoreSettings().elementName,
                                graphics -> element.extractRenderState(graphics, DeltaTracker.ONE));
                    }
                    checks.run(context);
                });
    }

    private static void showOnlyTheLists() {
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            if (element.getElementConfig() != null) {
                element.getElementConfig().getCoreSettings().enabled = false;
            }
        }
        HudRendererLib.register(ListConfig.class, GsonConfigSerializer::new);
        AutoConfig.getConfigHolder(ListConfig.class).setConfig(new ListConfig());
        ELEMENTS.forEach(HudRendererLib::registerHudElement);
        HudElementEditor.populateCoreSettingsElements();
    }

    @Config(name = "hudrendererlib-ui-checks")
    public static final class ListConfig implements ConfigData {
        public ListSettings place =
                new ListSettings(
                        new CoreSettings(PLACE, true, MARGIN, MARGIN, EnumElementAnchor.TOP_LEFT));
        public ListSettings speed =
                new ListSettings(
                        new CoreSettings(
                                        "Checked speed",
                                        true,
                                        MARGIN,
                                        MARGIN,
                                        EnumElementAnchor.TOP_LEFT)
                                .linkedTo(PLACE, EnumLinkSide.BELOW));
        public ListSettings food =
                new ListSettings(
                        new CoreSettings(
                                "Checked food",
                                true,
                                -MARGIN,
                                MARGIN,
                                EnumElementAnchor.TOP_RIGHT));
    }

    public static final class ListSettings implements ICoreSettingsContainer {
        private CoreSettings coreSettings;

        private ListSettings(final CoreSettings coreSettings) {
            this.coreSettings = coreSettings;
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

    private static final class ListElement implements IBasicCoreHudElement<ListSettings> {
        private final Function<ListConfig, ListSettings> settings;
        private final String[] namesAndValues;

        private ListElement(
                final Function<ListConfig, ListSettings> settings, final String... namesAndValues) {
            this.settings = settings;
            this.namesAndValues = namesAndValues;
        }

        @Override
        public boolean listsNamesAndValues() {
            return true;
        }

        @Override
        public ListSettings getElementConfig() {
            return this.settings.apply(AutoConfig.getConfigHolder(ListConfig.class).getConfig());
        }

        @Override
        public TextList getLines() {
            final NumberLines lines = new NumberLines(this.getElementConfig().getCoreSettings());
            for (int i = 0; i < this.namesAndValues.length; i += 2) {
                final String name = this.namesAndValues[i];
                lines.line(name).label(name + ": ").text(this.namesAndValues[i + 1]);
            }
            return lines.build();
        }
    }
}
