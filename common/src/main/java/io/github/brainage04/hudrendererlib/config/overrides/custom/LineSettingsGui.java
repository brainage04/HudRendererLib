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
            final AbstractConfigListEntry<?> showName =
                    builder.startBooleanToggle(
                                    Component.translatable(TEXT + "showName"), line.showName)
                            .setDefaultValue(defaultSettings.showsName(entry.getKey()))
                            .setSaveConsumer(value -> line.showName = value)
                            .build();
            final AbstractConfigListEntry<?> gap =
                    builder.startIntSlider(
                                    Component.translatable(TEXT + "gap"),
                                    line.gap,
                                    LineSettings.DEFAULT_GAP,
                                    WIDEST_GAP)
                            .setDefaultValue(defaultSettings.gap(entry.getKey()))
                            .setTextGetter(LineSettingsGui::gapText)
                            .setTooltip(Component.translatable(TEXT + "gap.@Tooltip"))
                            .setSaveConsumer(value -> line.gap = value)
                            .build();
            lines.add(
                    builder.startSubCategory(
                                    Component.translatable(name + "." + entry.getKey()),
                                    List.of(showName, gap))
                            .build());
        }
        return lines.isEmpty()
                ? List.of()
                : List.of(
                        builder.startSubCategory(Component.translatable(TEXT + "title"), lines)
                                .build());
    }

    private static Component gapText(final int gap) {
        return gap == LineSettings.DEFAULT_GAP
                ? Component.translatable(TEXT + "gap.default")
                : Component.translatable(TEXT + "gap.spaces", gap);
    }
}
