package io.github.brainage04.hudrendererlib.util;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import java.util.HashSet;
import java.util.Set;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.ConfigHolder;
import net.minecraft.world.InteractionResult;

public class ConfigUtils {
    private static final Set<Class<? extends ConfigData>> configClasses = new HashSet<>();

    public static void addConfigClass(final Class<? extends ConfigData> configClass) {
        configClasses.add(configClass);
    }

    @SuppressWarnings({"SameReturnValue", "unused"})
    public static <T extends ConfigData> InteractionResult onSave(
            final ConfigHolder<T> configHolder, final T config) {
        HudElementEditor.populateCoreSettingsElements();

        return InteractionResult.SUCCESS;
    }

    public static HudRendererLibConfig getConfig() {
        return AutoConfig.getConfigHolder(HudRendererLibConfig.class).getConfig();
    }

    public static void saveConfigClasses() {
        for (Class<? extends ConfigData> configClass : configClasses) {
            AutoConfig.getConfigHolder(configClass).save();
        }
    }

    /**
     * The editor's element map is rebuilt here instead of in a load listener: AutoConfig calls load
     * listeners before it replaces the holder's config, so the registered elements would still
     * report the old config's settings.
     */
    public static void loadConfigClasses() {
        for (Class<? extends ConfigData> configClass : configClasses) {
            final ConfigHolder<? extends ConfigData> holder =
                    AutoConfig.getConfigHolder(configClass);
            try {
                holder.load();
            } catch (RuntimeException exception) {
                HudRendererLib.LOGGER.error(
                        "Could not load the config of {}, using the defaults",
                        configClass.getName(),
                        exception);
                holder.resetToDefault();
            }
        }
        HudElementEditor.populateCoreSettingsElements();
    }
}
