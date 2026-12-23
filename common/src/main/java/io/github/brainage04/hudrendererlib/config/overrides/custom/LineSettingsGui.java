package io.github.brainage04.hudrendererlib.config.overrides.custom;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import me.shedaniel.autoconfig.AutoConfigClient;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.util.Utils;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

/** Shows {@link LineSettings} as one closed group, with a closed group of two rows per line. */
public final class LineSettingsGui {
    private static final int WIDEST_GAP = 10;
    private static final String TEXT = "text.hudrendererlib.line.";

    private LineSettingsGui() {}

    public static void register(final Class<? extends ConfigData> configClass) {
        AutoConfigClient.getGuiRegistry(configClass)
                .registerTypeProvider(
                        (name, field, config, defaults, registry) ->
                                entries(name, field, config, defaults),
                        LineSettings.class);
    }

    @SuppressWarnings("rawtypes") // the type of AutoConfig's GuiProvider
    private static List<AbstractConfigListEntry> entries(
            final String name, final Field field, final Object config, final Object defaults) {
        final LineSettings settings = Utils.getUnsafely(field, config, new LineSettings());
        final LineSettings defaultSettings = Utils.getUnsafely(field, defaults, new LineSettings());
        final ConfigEntryBuilder builder = ConfigEntryBuilder.create();
        final List<AbstractConfigListEntry> lines = new ArrayList<>();
        for (Map.Entry<String, LineSettings.Line> entry : settings.all().entrySet()) {
            final LineSettings.Line line = entry.getValue();
            lines.add(
                    builder.startSubCategory(
                                    Component.translatable(name + "." + entry.getKey()),
                                    defaultSettings.isResizable(entry.getKey())
                                            ? List.of(
                                                    size(
                                                            builder,
                                                            entry.getKey(),
                                                            line,
                                                            defaultSettings))
                                            : List.of(
                                                    name(
                                                            builder,
                                                            entry.getKey(),
                                                            line,
                                                            defaultSettings),
                                                    gap(
                                                            builder,
                                                            entry.getKey(),
                                                            line,
                                                            defaultSettings)))
                            .build());
        }
        return lines.isEmpty()
                ? List.of()
                : List.of(
                        builder.startSubCategory(Component.translatable(TEXT + "title"), lines)
                                .build());
    }

    private static AbstractConfigListEntry<?> name(
            final ConfigEntryBuilder builder,
            final String lineName,
            final LineSettings.Line line,
            final LineSettings defaults) {
        return builder.startBooleanToggle(Component.translatable(TEXT + "name"), line.showName)
                .setDefaultValue(defaults.showsName(lineName))
                .setSaveConsumer(value -> line.showName = value)
                .build();
    }

    private static AbstractConfigListEntry<?> gap(
            final ConfigEntryBuilder builder,
            final String lineName,
            final LineSettings.Line line,
            final LineSettings defaults) {
        return builder.startIntSlider(
                        Component.translatable(TEXT + "gap"),
                        line.gap,
                        LineSettings.DEFAULT_GAP,
                        WIDEST_GAP)
                .setDefaultValue(defaults.gap(lineName))
                .setTextGetter(LineSettingsGui::gapText)
                .setTooltip(Component.translatable(TEXT + "gap.@Tooltip"))
                .setSaveConsumer(value -> line.gap = value)
                .build();
    }

    private static AbstractConfigListEntry<?> size(
            final ConfigEntryBuilder builder,
            final String lineName,
            final LineSettings.Line line,
            final LineSettings defaults) {
        return builder.startIntSlider(
                        Component.translatable(TEXT + "size"),
                        line.size,
                        LineSettings.SMALLEST_SIZE,
                        LineSettings.FULL_SIZE)
                .setDefaultValue(defaults.size(lineName))
                .setTextGetter(value -> Component.translatable(TEXT + "size.percent", value))
                .setTooltip(Component.translatable(TEXT + "size.@Tooltip"))
                .setSaveConsumer(value -> line.size = value)
                .build();
    }

    private static Component gapText(final int gap) {
        return gap == LineSettings.DEFAULT_GAP
                ? Component.translatable(TEXT + "gap.default")
                : Component.translatable(TEXT + "gap.spaces", gap);
    }
}
