package io.github.brainage04.hudrendererlib.config.core;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import me.shedaniel.autoconfig.ConfigData;

public class CoreSettingsIdAssigner {
    public static final int INVALID_ID = 0;
    private static final int FIRST_ID = 1;
    private static int nextId = FIRST_ID;

    public static synchronized int assignIdIfUnset(final int current) {
        return current == INVALID_ID ? nextId++ : current;
    }

    public static <T extends ConfigData> void assignElementIds(final T config) {
        for (Class<?> type = config.getClass(); type != Object.class; type = type.getSuperclass()) {
            assignDeclaredElementIds(config, type);
        }
    }

    private static void assignDeclaredElementIds(final ConfigData config, final Class<?> type) {
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            field.setAccessible(true);

            try {
                final Object value = field.get(config);
                if (value instanceof ICoreSettingsContainer coreSettingsContainer) {
                    final CoreSettings coreSettings = coreSettingsContainer.getCoreSettings();
                    coreSettings.elementId =
                            assignIdIfUnset(coreSettingsContainer.getCoreSettings().elementId);
                    coreSettingsContainer.setCoreSettings(coreSettings);
                }
            } catch (IllegalAccessException e) {
                throw new RuntimeException("Failed to assign ID to " + field.getName(), e);
            }
        }
    }
}
