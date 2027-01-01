package io.github.brainage04.hudrendererlib.util;

import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.ConfigHolder;
import net.minecraft.world.InteractionResult;

public class ConfigUtils {
    private static final Set<Class<? extends ConfigData>> configClasses = new HashSet<>();
    private static final Set<String> unrepairedConfigs = new TreeSet<>();
    private static ConfigHolder<HudRendererLibConfig> holder;

    public static void addConfigClass(final Class<? extends ConfigData> configClass) {
        configClasses.add(configClass);
    }

    @SuppressWarnings({"SameReturnValue", "unused"})
    public static <T extends ConfigData> InteractionResult onSave(
            final ConfigHolder<T> configHolder, final T config) {
        HudElementEditor.populateCoreSettingsElements();

        return InteractionResult.SUCCESS;
    }

    /** Returns whether it is new, so it is logged once instead of on every save. */
    public static boolean addUnrepairedConfig(
            final String configName, final Class<? extends ConfigData> configClass) {
        return unrepairedConfigs.add(configName + " of " + configClass.getName());
    }

    public static Set<String> unrepairedConfigs() {
        return unrepairedConfigs;
    }

    public static HudRendererLibConfig getConfig() {
        if (holder == null) {
            holder = AutoConfig.getConfigHolder(HudRendererLibConfig.class);
        }
        return holder.getConfig();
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
            AutoConfig.getConfigHolder(configClass).load();
        }
        HudElementEditor.populateCoreSettingsElements();
    }
}
