package io.github.brainage04.hudrendererlib.forge;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import me.shedaniel.autoconfig.AutoConfigClient;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(HudRendererLib.MOD_ID)
public final class HudRendererLibForge {
    public HudRendererLibForge(final FMLJavaModLoadingContext context) {
        context.registerDisplayTest(IExtensionPoint.DisplayTest.IGNORE_ALL_VERSION);
        if (!FMLEnvironment.dist.isClient()) {
            return;
        }
        HudRendererLib.initialize(new ForgeHudRendererPlatform());
        ConfigScreenHandler.ConfigScreenFactory.register(
                context,
                parent ->
                        AutoConfigClient.getConfigScreen(HudRendererLibConfig.class, parent).get());
    }
}
