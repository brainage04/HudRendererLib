package io.github.brainage04.hudrendererlib.gametest;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.UiChecks;
import java.util.ArrayList;
import java.util.List;
import me.shedaniel.autoconfig.AutoConfigClient;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.DeltaTracker;

/**
 * Gives the HUD editor and a stack of linked elements to UiChecks. It runs after {@link
 * HudRendererLibClientGameTest}, which registers the elements.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class UiChecksClientGameTest implements FabricClientGameTest {
    private static final String STACK = "Linked";

    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "HudRendererLib UI checks",
                _ -> {
                    final List<ICoreHudElement<?>> stack = new ArrayList<>();
                    for (var element : HudRenderer.REGISTERED_ELEMENTS) {
                        if (element.getElementConfig() != null
                                && String.valueOf(settings(element).elementName)
                                        .startsWith(STACK)) {
                            stack.add(element);
                        }
                    }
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
                    stack.forEach(
                            element ->
                                    checks.hud(
                                            settings(element).elementName,
                                            graphics ->
                                                    element.extractRenderState(
                                                            graphics, DeltaTracker.ONE)));
                    context.runOnClient(
                            _ -> stack.forEach(element -> settings(element).enabled = true));
                    checks.run(context);
                    context.runOnClient(
                            _ -> stack.forEach(element -> settings(element).enabled = false));
                });
    }

    private static CoreSettings settings(final ICoreHudElement<?> element) {
        return element.getElementConfig().getCoreSettings();
    }
}
